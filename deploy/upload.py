"""Uploads a prepared node folder to its server over SFTP, keeping what was set on the server by hand.

    python deploy/upload.py                     plan, ask, back up, upload, read back
    python deploy/upload.py --restore <folder>  put a backup back
    python deploy/upload.py --env .env.game2    another node

The env file holds PROD_SFTP_HOST, PROD_SFTP_PORT, PROD_SFTP_USER, PROD_SFTP_PASSWORD and PROD_SOURCE (the node folder).
Needs PyYAML and the OpenSSH client of Git. Player data, worlds and server.properties are never touched.
"""
import argparse
import io
import os
import re
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

import yaml

PLUGIN = "plugins/McParty/"
BIOME = "datapacks/datapack/data/mcparty/worldgen/biome/mcparty_sky_orc.json"
BUNDLED = ("messages.yml", "font-images.yml", "sounds.yml")
KEEP_IF_PRESENT = ("slots.yml", "elytra-courses.yml", "holograms.yml")
RATES = ("player-max-chunk-load-rate", "player-max-chunk-send-rate")


class Sftp:
    def __init__(self, env: dict[str, str]):
        git = Path(subprocess.run(["git", "--exec-path"], capture_output=True, text=True, check=True).stdout.strip())
        local = git.parents[2] / "usr/bin/sftp.exe"
        # BatchMode=no must come before -b, which would otherwise turn the password off
        self.command = [str(local) if local.exists() else "sftp", "-oBatchMode=no", "-oStrictHostKeyChecking=accept-new",
                        "-oPubkeyAuthentication=no", "-oNumberOfPasswordPrompts=1", "-oConnectTimeout=20",
                        "-P", env["PROD_SFTP_PORT"], "-b", "-", f"{env['PROD_SFTP_USER']}@{env['PROD_SFTP_HOST']}"]
        self.password = env["PROD_SFTP_PASSWORD"]

    def run(self, commands: list[str]) -> list[str]:
        """Runs the commands in one connection and returns the output of each; any failure stops the script."""
        with tempfile.TemporaryDirectory() as folder:
            askpass = Path(folder, "askpass.sh")
            askpass.write_text('#!/bin/sh\nprintf "%s\\n" "$DEPLOY_PASSWORD"\n', encoding="utf8", newline="\n")
            askpass.chmod(0o700)
            env = os.environ | {"SSH_ASKPASS": askpass.as_posix(), "SSH_ASKPASS_REQUIRE": "force",
                                "DEPLOY_PASSWORD": self.password}
            done = subprocess.run(self.command, input="\n".join(commands) + "\n", capture_output=True, text=True,
                                  encoding="utf8", errors="replace", env=env)
        if done.returncode != 0:
            sys.exit(f"SFTP lỗi:\n{done.stderr.strip()[-1500:]}")
        return re.split(r"^sftp> .*\n?", done.stdout, flags=re.M)[1:]

    def names(self, *folders: str) -> list[set[str]]:
        return [{line.strip().rsplit("/", 1)[-1] for line in out.splitlines() if line.strip()}
                for out in self.run([f'ls -1 "{folder}"' for folder in folders])]

    def fetch(self, paths: list[str], into: Path) -> None:
        for path in paths:
            (into / path).parent.mkdir(parents=True, exist_ok=True)
        if paths:
            self.run([f'get "{path}" "{(into / path).as_posix()}"' for path in paths])


def read_env(path: Path) -> dict[str, str]:
    pairs = (line.split("=", 1) for line in path.read_text(encoding="utf8").splitlines()
             if "=" in line and not line.lstrip().startswith("#"))
    return {key.strip(): re.sub(r"^(['\"])(.*)\1$", r"\2", value.strip()) for key, value in pairs}


def flat(node: dict, prefix: tuple = ()) -> dict[tuple, object]:
    out = {}
    for key, value in node.items():
        path = prefix + (str(key),)
        out.update(flat(value, path) if isinstance(value, dict) and value else {path: value})
    return out


def blocks(lines: list[str]) -> dict[tuple, tuple[int, int]]:
    """Line range of every key that holds a value or a list, by its path."""
    out, stack = {}, []
    for index, line in enumerate(lines):
        match = re.match(r"( *)([^\s#:'\"-][^:]*):(?: |$)(.*)", line)
        if not match:
            continue
        indent = len(match[1])
        while stack and stack[-1][0] >= indent:
            stack.pop()
        path = tuple(key for _, key in stack) + (match[2],)
        end = index + 1
        while end < len(lines) and re.match(rf" {{{indent},}}- ", lines[end]):
            end += 1
        if end > index + 1 or re.sub(r"^#.*", "", match[3]).strip():
            out[path] = (index, end)
        stack.append((indent, match[2]))
    return out


def merge_config(new: str, old: str) -> tuple[str, list[str]]:
    """The new file with its comments and keys, and every value the server has set differently."""
    fresh, theirs = flat(yaml.safe_load(new)), flat(yaml.safe_load(old))
    kept = [path for path in fresh if path in theirs and fresh[path] != theirs[path]]
    lines, old_lines = new.splitlines(), old.splitlines()
    at, old_at = blocks(lines), blocks(old_lines)
    for path in sorted(kept, key=lambda p: at[p], reverse=True):
        start, end = at[path]
        old_start, old_end = old_at[path]
        lines[start:end] = old_lines[old_start:old_end]
    merged = "\n".join(lines) + "\n"
    if flat(yaml.safe_load(merged)) != fresh | {path: theirs[path] for path in kept}:
        sys.exit("Không ghép được config.yml một cách an toàn, chưa thay đổi gì trên server.")
    notes = [f"giữ {'.'.join(path)} = {theirs[path]!r} (bản mới: {fresh[path]!r})" for path in kept]
    notes += [f"bỏ {'.'.join(path)}: bản mới không còn mục này" for path in theirs if path not in fresh]
    return merged, notes


def merge_maps(new: str, old: str) -> tuple[str, list[str]]:
    """Every new map, and the server's own version of each map it already has."""
    fresh, theirs = yaml.safe_load(new)["maps"], (yaml.safe_load(old) or {}).get("maps") or {}
    own = [name for name in theirs if fresh.get(name) != theirs[name]]
    notes = [f"thêm map {', '.join(name for name in fresh if name not in theirs)}"] if fresh.keys() - theirs.keys() else []
    if not own:
        return new, notes
    merged = yaml.safe_dump({"maps": fresh | theirs}, allow_unicode=True, sort_keys=False)
    return merged, notes + [f"giữ map đã sửa trên server: {', '.join(own)}"]


def set_rates(new: str, old: str) -> tuple[str, list[str]]:
    text, notes = old, []
    for key in RATES:
        value = re.search(rf"^  {key}: (\S+)", new, re.M)[1]
        text, count = re.subn(rf"^(  {key}: )(\S+)", rf"\g<1>{value}", text, flags=re.M)
        if count != 1:
            sys.exit(f"Không thấy {key} trong paper-global.yml của server, chưa thay đổi gì.")
        notes.append(f"{key}: {value}")
    return text, notes


def plan(sftp: Sftp, source: Path, backup: Path) -> dict[str, bytes]:
    """Downloads what may be replaced into the backup and returns the files that have to change."""
    plugins, data, templates = sftp.names("plugins", "plugins/McParty", "plugins/McParty/slime_worlds")
    jars = [name for name in plugins if re.fullmatch(r"McParty.*\.jar", name)]
    if len(jars) > 1:
        sys.exit(f"Server có nhiều file plugin McParty, hãy xóa bớt trong panel: {', '.join(jars)}")
    staged_jar = next((source / "plugins").glob("McParty*.jar"))
    jar = "plugins/" + (jars[0] if jars else staged_jar.name)

    current = ["server.properties", "config/paper-global.yml"] + ([jar] if jars else [])
    current += [PLUGIN + name for name in (*BUNDLED, "config.yml", "minigame-maps.yml") if name in data]
    sftp.fetch(current, backup)
    properties = (backup / "server.properties").read_text(encoding="utf8")
    level = (re.search(r"^level-name=(.+)$", properties, re.M) or [None, "world"])[1].strip()
    biome = f"{level}/{BIOME}"
    sftp.fetch([biome], backup)

    staged = {jar: staged_jar, biome: source / "world" / BIOME}
    staged |= {PLUGIN + name: source / PLUGIN / name for name in (*BUNDLED, "config.yml", "minigame-maps.yml")}
    staged["config/paper-global.yml"] = source / "config/paper-global.yml"
    staged |= {PLUGIN + "slime_worlds/" + file.name: file
               for file in sorted((source / PLUGIN / "slime_worlds").glob("*.slime")) if file.name not in templates}
    staged |= {PLUGIN + name: source / PLUGIN / name for name in KEEP_IF_PRESENT if name not in data}

    merges = {PLUGIN + "config.yml": merge_config, PLUGIN + "minigame-maps.yml": merge_maps,
              "config/paper-global.yml": set_rates}
    changes: dict[str, bytes] = {}
    for path, file in staged.items():
        content, notes, old = file.read_bytes(), [], backup / path
        if old.exists():
            if path in merges:
                text, notes = merges[path](content.decode("utf8").replace("\r\n", "\n"),
                                           old.read_bytes().decode("utf-8-sig").replace("\r\n", "\n"))
                content = text.encode("utf8")
            elif path.removeprefix(PLUGIN) in BUNDLED and jars:
                with zipfile.ZipFile(io.BytesIO((backup / jar).read_bytes())) as plugin:
                    name = path.removeprefix(PLUGIN)
                    shipped = plugin.read(name) if name in plugin.namelist() else b""
                if shipped.split() != old.read_bytes().split():
                    notes = ["CHÚ Ý: khác bản gốc của plugin trên server, có thể đã sửa tay. Bản cũ nằm trong thư mục sao lưu"]
            if content.replace(b"\r\n", b"\n") == old.read_bytes().replace(b"\r\n", b"\n"):
                continue
        changes[path] = content
        print(f"  {'thay' if old.exists() else 'thêm'}  {path}  ({len(content) / 1024:.0f} KB)")
        for note in notes:
            print(f"          {note}")
    # The jar goes last, so an interrupted upload leaves the old plugin with files it can still read
    return dict(sorted(changes.items(), key=lambda item: item[0] == jar))


def upload(sftp: Sftp, changes: dict[str, bytes]) -> None:
    with tempfile.TemporaryDirectory() as folder:
        out, back = Path(folder, "out"), Path(folder, "back")
        for path, content in changes.items():
            (out / path).parent.mkdir(parents=True, exist_ok=True)
            (out / path).write_bytes(content)
        sftp.run([f'put "{(out / path).as_posix()}" "{path}"' for path in changes])
        sftp.fetch(list(changes), back)
        broken = [path for path, content in changes.items() if (back / path).read_bytes() != content]
    if broken:
        sys.exit(f"File tải lên bị lệch, hãy chạy lại trước khi bật server: {', '.join(broken)}")


def main() -> None:
    sys.stdout.reconfigure(encoding="utf8")
    sys.stderr.reconfigure(encoding="utf8")
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("--env", type=Path, default=Path(__file__).parents[1] / ".env")
    args.add_argument("--restore", type=Path, metavar="FOLDER")
    options = args.parse_args()
    env = read_env(options.env)
    sftp, source = Sftp(env), Path(env["PROD_SOURCE"])

    print(f"Đang đọc {env['PROD_SFTP_HOST']}:{env['PROD_SFTP_PORT']} ...")
    if options.restore:
        changes = {file.relative_to(options.restore).as_posix(): file.read_bytes()
                   for file in options.restore.rglob("*") if file.is_file() and file.name != "server.properties"}
        print("\n".join(f"  trả lại  {path}" for path in changes))
    else:
        backup = source.with_name(source.name + "-backups") / time.strftime("%Y-%m-%d_%H-%M-%S")
        backup.mkdir(parents=True)
        changes = plan(sftp, source, backup)
        print(f"Bản cũ đã lưu ở {backup}")
    if not changes:
        sys.exit("Server đã giống bản mới, không có gì để tải lên.")

    if input("Server phải đang TẮT trong panel. Gõ 'ok' để tải lên: ").strip().lower() != "ok":
        sys.exit("Đã hủy, chưa thay đổi gì trên server.")
    upload(sftp, changes)
    print(f"Xong: {len(changes)} file đã lên và đọc lại khớp. Bật server trong panel để dùng bản mới.")


if __name__ == "__main__":
    main()
