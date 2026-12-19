# AGENTS.md — McParty

Instructions for AI coding agents working in this repository. Read this before planning, implementing, or refactoring.

---

## 1. Project overview

**McParty** is a Mario Party–style multiplayer minigame plugin for Minecraft.

| Item | Value |
|------|--------|
| Group / package root | `dev.epicc` |
| Main class | `dev.epicc.McPartyPlugin` |
| Artifact | `McParty-<version>.jar` |
| Design notes (product vision) | `mcparty.md` (Vietnamese; scale, Redis, multi-server — not all implemented yet) |

**Goal (current phase):** party rooms → load a board world → board race (everyone rolls at once, coin shop in a prep phase, placement bonus dice) → minigame between rounds → podium → cleanup/unload.

**Long-term vision** (see `mcparty.md`): 400+ players, Velocity proxy, lobby + game servers, MySQL stats, Redis matchmaking, 10–12 minigames. Do not implement that full stack unless the user asks; keep changes scoped.

---

## 2. Runtime requirements

| Requirement | Detail |
|-------------|--------|
| Server | **AdvancedSlimePaper (ASP)** — Paper fork with Slime Region Format API |
| Minecraft / API | Paper API **26.1.2** (`api-version: '26.1.2'`) |
| Java | **25** (toolchain + `options.release`) |
| Soft plugin depend | **PacketEvents** (`softdepend: [packetevents]`) — seamless same-env world teleports (no dirt screen) the faded racer view (`RacerSight`) and the Hot Potato holder's fire hidden from their own screen (`OwnFire`) |
| Optional path | If `slime.enabled: false` or ASP API init fails, parties use permanent board-slot worlds (no clone/unload) |

**Not plain Paper.** ASP API (`com.infernalsuite.asp.api`) is provided by the server. Loaders are **not** on the server — they must be shaded into this plugin.

Deployed template files (when slime is on):

```text
plugins/McParty/<slime.worlds-directory>/<template-name>.slime
# examples:
plugins/McParty/slime_worlds/party_board.slime
plugins/McParty/slime_worlds/beach.slime
```

Each board slot may store which template to clone (`slots.yml` → `slime-template`).
Path setup does not assign it (template is generated later). Empty field uses `slime.template-world`.

---

## 3. Build system

- Build tool: **Gradle** (Kotlin DSL), wrapper present (`gradlew` / `gradlew.bat`)
- Project files: `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`
- Encoding: UTF-8 (no BOM)

### Dependencies

| Dependency | Scope | Notes |
|------------|--------|--------|
| `io.papermc.paperweight.userdev` `paperDevBundle("26.1.2.build.+")` | compile only | Paper API plus Mojang-mapped server internals, which only `bot/` uses. Plugin 2.0.0-beta.23; beta.24 needs Gradle 9.7.1 |
| `com.infernalsuite.asp:api:4.2.0-SNAPSHOT` | `compileOnly` | ASP — server-provided |
| `com.infernalsuite.asp:file-loader:4.2.0-SNAPSHOT` | `implementation` | Shaded into jar |
| `org.xerial:sqlite-jdbc` | `testRuntimeOnly` | The server ships the driver (`libraries/org/xerial/sqlite-jdbc`, 3.49.1.0 on 26.1.2); not shaded |
| `packetevents-spigot` 2.7.0 | `compileOnly` | Soft-depend; not shaded — install PacketEvents on server for seamless world TP |

Repositories: Maven Central, PaperMC, InfernalSuite, CodeMC releases.

### Packaging

The `jar` task fat-jars `runtimeClasspath` (currently the file-loader) into `McParty-*-full.jar` with `DuplicatesStrategy.EXCLUDE`. Do not switch to a bare thin jar without keeping loaders shaded.

**ProGuard** (`com.guardsquare:proguard-gradle:7.9.1`) then shrinks and optimizes that fat jar (no obfuscation by default — see `proguard-rules.pro`). Deploy artifact:

```text
build/libs/McParty-<version>.jar
```

- `./gradlew.bat jar` — shaded only (`*-full.jar`)
- `./gradlew.bat proguard` / `assemble` / `packagePlugin` — optimized deploy jar

`plugin.yml` version is expanded from Gradle `version` via `processResources`.

### Verify after code changes

```bash
./gradlew.bat compileJava
# or full package (includes ProGuard):
./gradlew.bat assemble
```

Output: `build/libs/McParty-1.0.0-SNAPSHOT.jar` (version may change).

---

## 4. Source layout

```text
src/main/java/dev/epicc/
  McPartyPlugin.java          # Bootstrap: wire services, register commands/listeners
  board/                      # Board slots, path, turns, dice
  bot/                        # Fake players (real ServerPlayers), their actions and shared movement
    dice/                     # Dice presenter (multi-die), hats, skins (standard/bronze/silver/gold/chaos)
    economy/                  # Coin payouts, placement bonus dice, prep phase + coin shop, bounties
    spotlight/                # Landing spotlight: packet-only camera rig (NMS) and its shot paths
    recap/                    # Round recap: snake road layout, hop poses, packet-only pixel stage per viewer
    setup/                    # Path stick (blaze rod) builder (gold/yellow 3x3 pads)
  command/                    # /party, /partyadmin, /partyadmin bot, /hologram
  config/PluginConfig.java    # Typed config from config.yml
  containment/                # Slot boundary clamp
  hud/                        # Bukkit-free glyph advances (GlyphWidths) and pill/rule/panel markup (HudMarkup)
  minigame/                   # Minigame SPI, shared match engines, the first four games, manager
    greybox/                  # Bukkit-free voxel blueprints of the demo maps + painter
    lasertag/ shootingrange/ speedrace/ blockjump/ kingofthehill/ skywars/ wardenescape/ antwar/
                              # One package per marker-driven game: layout, settings, session
                              # speedrace/ also holds Red Light: LightRule, LightSchedule, LightRun, LightBot
    sumo/                     # Sumo, one more marker-driven game: pure floor-shrink rule (SumoFloor), layout, settings, session, bot
    brawl/                    # Brawl, marker-driven like them: layout, settings, mode, pure scoring, session, bot brain
    chairs/                   # Musical Chairs (marker-driven): ChairsRules (chair count, crowd-avoiding draw, claims, out order), layout, settings, session, bot
  party/                      # PartyInstance, PartyManager, state, settings
  player/PlayerSessionService.java  # player UUID → party UUID
  slime/SlimeWorldService.java      # ASP load / clone / unload
  seamless/                   # Optional PacketEvents RESPAWN cancel (no dirt screen)
  resourcepack/               # Local/external pack host + player prompt
  stats/                      # Career totals + minigame records (StatsService, SQLite StatsStore)
  store/                      # InstanceStore + in-memory impl
  sound/                      # SoundService (cues from sounds.yml, positional or private, camera-rig ears), Sfx keys

src/main/resources/
  plugin.yml
  config.yml
  glyph-widths.txt            # Client glyph advances of the default, small and title fonts (tools/glyph_widths.py)
  bot-motion.txt              # Camera and key habits of real players as quantiles, read by the bots (tools/bot_motion.py)

resourcepack/                 # Dice models bundled into the plugin JAR
tools/                        # Art generators; run from the repository root, read the PNG they render before keeping it
  palette.py                  # Design tokens shared by every art tool (brand gold, ink, pill tones, HUD ramps, icon tones)
  title_font.py               # `mcparty:title*` bitmap fonts (all-caps, Vietnamese marks, baked hue per font)
  small_font.py               # `mcparty:small` 5 px caps for labels (pills, short tags)
  glyph_widths.py             # Measures fonts like the client and writes glyph-widths.txt; rerun after any font change
  hud_sprites.py              # Pill / rule / divider tiles, the 9 px HUD icons and the 14 px title swap icon
  ui_icons.py                 # 16x16 item icons from layered grids (space pins, hotbar icons, the newer minigame icons, the reveal card of every minigame), lint + contact sheet
  dice_art.py                 # Dice faces (16 px, frame in the skin's tone), isometric skin icons, models and item definitions
  board_blocks.py             # Own block textures of board `orc` (red sand, bricks), models and the blockstates of their carrier blocks
  hud_preview.py              # Mock sidebars and action bar from the real PNGs and client metrics
  copy_check.py               # Flags art that matches a reference pack pixel for pixel
  bot_motion.py               # Downloads VPT action logs (cached in build/vpt) and writes bot-motion.txt
datapack/                     # `mcparty:mcparty_sky*` biomes (NOT bundled; copied into the level world by hand)
deploy/                       # Config templates for several game nodes behind Velocity; `upload.py` sends a prepared node folder over SFTP (`.env`) and keeps the values set on the host
loadtest/                     # Rust (azalea 0.16, protocol 775, pinned nightly): real-protocol client swarm that the server
                              # matchmakes like players; measures what NMS bots cannot (movement packets, tracking, encoding)
```

Persistent data at runtime:

| File / path | Purpose |
|-------------|---------|
| `plugins/McParty/config.yml` | Defaults from resources; `PluginConfig` reads once on enable |
| `plugins/McParty/messages.yml` | All player-facing text (MiniMessage); `MessageService` — reloaded with `/partyadmin reload` |
| `plugins/McParty/sounds.yml` | Every sound cue of the plugin by `Sfx` key (layers of sound, volume, pitch, delay); `SoundService` — reloaded with `/partyadmin reload` |
| `plugins/McParty/holograms.yml` | Persistent packet hologram definitions and dynamic content |
| `plugins/McParty/slots.yml` | Board slots (world name, bounds, path, spawn) — `BoardSlotRegistry` |
| `plugins/McParty/minigame-maps.yml` | Arena (template, spawn, boundary), name and markers of every map of the eight marker-driven minigames, plus further Hot Potato and Spleef maps — `ArenaMapStore` |
| `plugins/McParty/parkour.db` | SQLite parkour best times and attempt counts; schema versioned with SQLite `user_version` |
| `plugins/McParty/stats.db` | SQLite career totals (`player_stats`), per-player minigame bests (`minigame_records`), podium title counts (`player_titles`) and pending punishments (`punishments`); schema v2; own file so its `user_version` never meets the parkour schema |
| `plugins/McParty/slime_worlds/*.slime` | Template worlds for ASP FileLoader |

---

## 5. Architecture (what exists today)

### Bootstrap (`McPartyPlugin`)

`onEnable` constructs (order matters for wiring):

1. `PluginConfig`, then `SoundService` (passed to every service that plays a cue)
2. `SqliteParkourLeaderboardStore` (persistent parkour records), `SqliteStatsStore` (careers + minigame records)
3. `PlayerSessionService`, `InMemoryInstanceStore`
4. `BoardSlotRegistry` → `load()`
5. `SlimeWorldService` (ASP + FileLoader)
6. `SeamlessWorldChangeService` (PacketEvents hook if present)
7. `ResourcePackService` (local HTTP or external URL; optional)
8. `MinigameEventBus` (one shared listener for every session, holding the `RacerSight` and `OwnFire` packet hook `EntityFlagsListener`) + `StatsService` + `MinigameManager` (registry/config/stats) + per-controller `MinigameRunner`
9. `PartyManager`
10. `MinigameEventBus`, `BoundaryListener`, `DiceClickListener`, `PrepListener`, resource-pack listener, commands

After constructing `PartyManager`, startup removes stale ASP-managed clones matching the configured
McParty clone prefix. Any occupants are moved to `slime.fallback`; permanent Bukkit worlds and
slime templates are not targeted.

`onDisable`: stop parkour runs → close SQLite store → `partyManager.shutdown()` → unload slime worlds → stop resource-pack HTTP → save slots.

### Domain model

```text
PartyManager
  ├── InstanceStore (PartyInstance by UUID)
  ├── PlayerSessionService (player → instance)
  ├── BoardSlotRegistry (template slots; claim/release)
  ├── SlimeWorldService (per-instance world names)
  ├── BoardTurnController (per playing instance)
  └── MinigameManager

PartyInstance
  ├── PartySettings (min/max players, starting coins, dice range, max rounds)
  ├── PartyState
  ├── Map of PartyPlayer
  ├── BoardSlot (runtime; may be remapped to slime clone world)
  └── endRequestHandler → PartyManager.endInternal

BoardTurnController
  ├── BoardEconomy (payouts, placement bonus dice, shop accounts; snapshot EconomySettings)
  ├── PrepPhase (one round's shop/item phase, hotbar + ShopMenu)
  └── MinigameRunner (one mutable active minigame session per party)
```

### Party state machine

```text
WAITING → STARTING → PLAYING → ENDING → CLEANUP
              ↑ fail load / abort can return to WAITING (start path)
```

| State | Meaning |
|-------|---------|
| `WAITING` | Lobby in memory; no game world required |
| `STARTING` | Slot claimed; slime load + countdown |
| `PLAYING` | Turns + minigames |
| `ENDING` | Podium broadcast |
| `CLEANUP` | Sessions cleared, slot released, slime unloaded, store removed |

### Core flows

**Create / join / leave**

- `PartyManager.create` — host binds session, store puts instance.
- `join` — by short id (first 8 of UUID) or auto first open WAITING room.
- `leave` — unbind; if empty → `cleanup`; if in-game and &lt;2 players → `endInternal`.

**Start** (`PartyManager.start`)

1. Validate host, `canStart()`, state WAITING.
2. `slots.claimFree(instanceId)` — needs a **ready** free slot (spawn + path + boundary).
3. State → STARTING, then run the countdown.
4. After countdown, if `slime.isReady()`:
   - Resolve template from `slot.slimeTemplate()` (else config default)
   - Async: `prepareClone(instanceId, template)` (`readWorld` read-only + `clone`)
   - Sync: `loadClone` (`asp.loadWorld` — **main thread only**)
   - `templateSlot.forWorld(cloneWorld)` → runtime slot with same coords
5. Else: use permanent setup-world slot (no clone).
6. After the board is ready → `beginPlaying` (teleport spawn, attach `BoardTurnController`).

**Board turns** (`BoardTurnController` + `board/dice/*`)

1. **Prep phase** (`board/economy/PrepPhase`, `board.prep-seconds`): skipped when nobody can buy or use anything. Hotbar: Ready (slot 1), Shop chest menu (slot 2), held items (slots 4–9). One purchase and one item use per round; a bought item is usable from the next round and its price rises per purchase. Items: Double Coins, Chaos Die (−3…6), Xe Ôm (`WARP_PIPE`: a motorbike taxi to a random opponent's space), bronze/silver/gold die, Thief (takes `board.shop.thief-coins` from an opponent picked in `TargetMenu`). Hotbar slot 3 places a **bounty** (`board.bounty.price`, once per round, `TargetMenu`) into a pot on the target (`BountyBoard`); the next minigame that places the target pays it to everyone above them, or back to the target. `BoardEconomy` holds all state; hotbar items are PDC-tagged views removed when the phase ends (`PrepListener` blocks moving them). The roll starts one tick after the phase ends so the last Ready click cannot settle a new die.
2. **Everyone rolls at once**: each player gets private visual dice (`DicePresenter` ItemDisplay passengers; `setVisibleByDefault(false)` + `showEntity` only for the roller) — the standard die plus a placement bonus die and a used die item, side by side. Results are rolled up front; the total is the sum.
3. Spin until **that player clicks** (or `/party roll`) or **timeout** (`board.dice-interact-seconds`). One click settles every die. No settle from being hit by others.
4. On settle: land upright, set **public** dice hats (`DiceHatService`, one per die), hold **1 second**, then callback. When **all** rollers have settled → hop phase.
5. Hops in party order: `PathHopMover` upward velocity → at apex (`vy ≤ 0`) TP to target XZ at that Y → fall (fall damage cancelled). Negative totals move back; the index is clamped to the path; a total of 0 stays put.
   **Spotlight** (`board.spotlight.*`, `board/spotlight/`): `events` keeps concurrent hops but resolves the landings
   afterwards one at a time in party order, holding a camera beat on notable ones (special space, affordable Star,
   finish, moved back); `all` hops one at a time, films each hop and beats every landing. The camera is a packet-only
   `Interaction` rig per party sent with `ClientboundSetCameraPacket` (`SpotlightCamera`); the jumper keeps their own
   camera during the hop because a client looking through another entity stops sending its position. Always send
   `SetCamera(self)` before removing the rig (the client does not reset its camera when the entity is removed):
   `SpotlightDirector.wrap()` ends every sequence and runs in `stop()`. A client draws its hand unless it is in
   spectator mode and its own body only through its own camera, so each viewer's client alone is switched to
   spectator while on the rig (real mode + abilities sent back on release), and a filmed player sees a `Mannequin`
   look-alike shown only to them. Beat angles and hop sides skip poses whose line of sight is blocked.
   **Finale** (`board.finale.*`, `FinaleSettings`): the last rounds of a match with `party.max-rounds` multiply
   special-space coins, give the last player a free item when it opens, put a board-funded bounty on the leader
   before each minigame and can switch the spotlight to `all`.
   **Recap** (`board.recap.enabled`, `board/recap/`): once every hop has landed (not when someone reached the
   finish), each human watches the round replay as a pixel map before the reveal: every space on one road snaking
   up from the bottom left (`RecapLayout`, 16:9 canvas in art pixels), each player's head hopping from the space
   they started the round on to where they ended it, last place first (`RecapBounce`; faces are never scaled), with
   the route lit behind them and a `+N`/`-N` pill on landing. Packet-only displays above the build limit over the
   viewer, filmed straight down by their own `SpotlightCamera`; the board sidebar is hidden meanwhile
   (`PartyHudService.showSidebar`). Art: `recap_*` item models from `tools/ui_icons.py`.
   **Stars** (`board.stars.*`, `BoardStar`): one Star space on the path. A forward move (roll or Lucky boost, decided when the hop starts) that passes or lands on it buys a Star for `price` coins if the player has them; the Star then moves to a random normal space in `[last player + 2, leader + 8]` (`BoardSpaceDecorator.showStar` moves the marker). Reaching the last space adds `finish-bonus` stars once.
6. After hops (and the recap) → controller-local `MinigameRunner` reveals a game this match has not played yet (`MinigameRegistry.pickFresh`; once all are played a new cycle starts, never with the game that closed the last one), loads any isolated arena clone, then starts a fresh session → `BoardEconomy` pays coins (×2 for Double Coins) and gives 1st/2nd/3rd a gold/silver/bronze die for the next roll → next round.
7. The game ends when a player lands on the last space, or after `party.max-rounds` minigames (0 = off) → podium (`PartyPlayer.STANDING`: stars, then space, then coins; also used by the sidebar and standings menu) → podium titles (`MatchTitle`, from `PartyPlayer` match tallies) → career, titles and punishment saved through `StatsService` (humans only) → cleanup. The last human of a match of 3+ is punished: at the start of their next match `PunishmentHat` puts a PDC-tagged cauldron on their head (stripped at leave, cleanup, quit and join; `PrepListener` blocks moving it).
8. Custom look: resource pack `resourcepack/` models `mcparty:dice_1`…`dice_6` plus skins `dice_<bronze|silver|gold|chaos>_<face>` (`DiceSkin`, `DiceItems`; chaos negatives as `m3`…`m1`), prompted by `ResourcePackService`. Each face is a cube with the face on all six sides; in the GUI `items/<id>.json` (`select` on `display_context`) shows the skin's isometric icon with pips instead (`dice_icon`, `dice_<skin>_icon`). `tools/dice_art.py` writes all of them.

**Resource pack** (`resourcepack/ResourcePackService`)

- Config: `resource-pack.*` — `mode: local` (zip the JAR-bundled pack + JDK `HttpServer`) or `mode: external` (URL + SHA-1).
- Bundled pack ships in the jar under `resourcepack/`; local mode writes its ZIP to `plugins/McParty/output/` without a deployed source directory.
- Local: zip written to `plugins/McParty/output/<zip-name>`; SHA-1 of zip; serve `GET /mcparty.zip`; set `local.public-url` to a client-reachable URL (open firewall port).
- `/partyadmin reload` reloads `config.yml` + `messages.yml`, re-applies party/board/minigame settings, and restarts the resource pack (re-zip + HTTP). Slime loader and seamless PE hook stay as at enable (server restart to change those).
- Item model textures outside `textures/item/` (the `minigame/` icons) need a source in `assets/minecraft/atlases/items.json`, or the client draws the missing texture.
- Board `orc` draws its own textures on carrier blocks: vanilla blocks no other template uses (`infested_*`, waxed cut
  copper, purpur and end stone brick slabs and stairs, diorite, some walls), whose `blockstates/*.json` the pack
  replaces. `FAMILIES` in `tools/board_blocks.py` is the list. Do not build other maps with those blocks, and keep a
  new carrier free of every other template.
- Ship no core shader overrides: their uniform blocks change between client versions (a 26.1 `gui.vsh` fails to link
  on 26.2), and one failed shader makes the client drop the whole pack. Clients of several versions join through Via.
- Prompt via `Player#setResourcePack(UUID, url, sha1, prompt, required)`; prompt/kick text from `messages.yml`. Status via `PlayerResourcePackStatusEvent`.
- `send-on: party` (create/join) or `join` (login). Fail-open if disabled or setup fails.

**Cleanup**

- Lifecycle has guarded start tokens plus one-time end/cleanup markers. Players are first moved to
  configured `slime.fallback`; then sessions are cleared, exclusive fallback slot claims released,
  and `slime.unloadForInstance` unloads only empty worlds.

### Board slots vs slime worlds

- **Board slot** (in `slots.yml`): one path + spawn + bounds + optional **`slime-template`** (ASP file basename; empty → config default until generated). Setup world name is only where the path was built.
- **Runtime slot**: `BoardSlot.forWorld(World)` rebinds the **same coordinates** onto the party's slime clone of that template.
- With ASP ready, board definitions are reusable: each party clones the selected template without a
  registry claim. With slime disabled/fallback worlds, acquisition remains exclusive and is released
  at cleanup. `slots.yml` is unchanged and backward-compatible.

Admin setup:

```text
/partyadmin path create <board-id>
# Path Stick → spawn + pads → /partyadmin path end
# slime-template is filled later when the .slime is generated
```

### Containment

- `SlotBoundary` — axis-aligned box; `isInside` / `clampInside`.
- `BoundaryListener` — clamps moves/teleports outside boundary during STARTING/PLAYING/ENDING (unless `mcparty.admin.bypass`); hops keep X/Z contained while allowing their apex Y.
- `PartyProtectionListener` — players outside a match (hub = `slime.fallback.world`, lobby, board, an arena before and after its match) cannot be hurt, get hungry, change blocks, use doors or chests, drop, pick up or swap items. It asks `MinigameEventBus.inMatch`; inside a match `MatchRules` decide. Void and `/kill` still work; creative plus `mcparty.admin.bypass` is exempt. Lobby and board players are in ADVENTURE mode, and the `party` team of the `PartyHudService` scoreboard turns their collision off.

### Minigames

```java
public interface Minigame {
    String id();
    MinigameSession createSession();
}

public interface MinigameSession {
    void start(MinigameContext context, Consumer<MinigameResult> done);
    void cancel();
}
```

- `MinigameRegistry` holds immutable game definitions; `pickFresh(played, last)` selects a real game the
  runner's match has not played. The one `DummyMinigame` (`dummy`) is picked, and listed by `ids()`, only
  when no real game is registered. `/partyadmin minigame` and `/partyadmin bot game` both run through
  `MinigameManager.runSpecific` (into the arena at its spawn, bots removed and players sent home at the end).
- **Records**: a game that has a measurable best adds it to its result with
  `RankedResult.of(...).withRecords(RecordKind, values)` (races: finish ticks from `RaceTracker.finishTimes()`;
  Shooting Range: score; Warden Escape: metres). `MinigameRunner` shows the server record after the reveal and
  submits party runs (never admin test runs, never bots) to `StatsService`, which announces personal bests and
  new server records. Records are keyed by game id only.
- Arena-dependent games expose `MinigameArenaSpec` (template, spawn, mandatory AABB). The runner
  loads the arena clone, and during the reveal the chunks in view of its spawn, while `PartyManager` owns permit-protected board↔arena transitions; sessions
  receive an optional runtime `MinigameArena` and never manage worlds themselves. A cross-world teleport costs a few ms of
  chunk-loader and nearby-player bookkeeping, so those transitions go through `PartyTransitionService.transitionPaced`:
  two per tick across every party of the node. The session starts one tick after its last player is in, and the payout
  and arena unload follow the last player out. `BoundaryListener` neither clamps nor lets anything hurt a player waiting for a turn.
- Each `BoardTurnController` owns a `MinigameRunner`, which creates one fresh `MinigameSession` for its party and cancels only that session.

#### Shared match engines — use these, do not re-implement

| Type | Owns |
|------|------|
| `MatchRules` | What a match allows (damage, fall damage, inventory lock, breaking, placing, block use, drops, pickups, collision, knockback scale, regen, name tags); deny by default, built with `MatchRules.builder()`, passed to `MatchScope.open`. The bus applies it before the session hook; `minigame.<id>.rules` in `config.yml` overrides only the tuning (collision, knockback, fall damage, regen, name tags) |
| `MatchScope` | Player roster, `PlayerStateSnapshot` capture/restore, scheduled tasks, its `MatchRules` (ADVENTURE mode unless it breaks or places), spectator switch, `track(entity)` for match-spawned mobs/TNT (routed + removed on close), `freeze()`/`unfreeze()`, the END phase (`conclude`), **one-shot** completion |
| `IntroSequence` | INTRO phase: rules box in chat, frozen title countdown (`minigame.intro-seconds`), then the game's `onGo` |
| `MatchHud` | Per-player sidebar (rule, game and time pills, `clock` in words, own place, then up to six rows of metric column, head and name; past six the top five, or top four and the viewer, and a `↓ N` count), boss bar shared (`bar`) or per player (`bar(player, …)`), `clearBar`, collision and name tags from the rules, a tick sound for the last 10 seconds of `clock`; restored on detach/close |
| `ArenaSpawns` | Spawn layouts for arena games (`ring`: evenly spaced, facing the center; `spread`: indices spaced over a marker list; `safest`: respawn point out of sight of the rivals, else the one at the wanted distance) |
| `ScoreTracker` | Points per player; ties go to more scoring hits, then fewer times hit, then the earlier score |
| `RaceTracker` | Steps, remaining distance, resets and finish ticks of a race; finishers first, then progress |
| `RaceKit` / `CheckpointGate` / `TrackProgress` | Reset item + visibility switch (shown → faded → hidden; faded only with PacketEvents) + finish celebration / plane-crossing test / distance left along the checkpoints |
| `RacerSight` | Per-viewer look of the other racers: hidden through `hidePlayer`, faded by rewriting the invisible flag of their metadata packets (PacketEvents), forgotten when the viewer spectates, leaves or the match closes |
| `OwnFire` | `scope.hideOwnFire(player)`: a player set on visual fire burns for the others while `EntityFlagsListener` clears the on-fire bit from their own copy (PacketEvents) |
| `Shove` | `push(scope, victim, from, push, lift)`: scripted knockback scaled by the match's knockback rules, with the hurt tilt from the hit side |
| `CoinPickups` | Touchable coins from markers, credited as result bonus |
| `RankedResult` | Ranked list + coin table + capped bonus → `MinigameResult` |
| `EliminationTracker` | Alive set, elimination order → placements + coins (last alive = 1st); tied survivors rank by the game's comparator, else randomly — never roster order |
| `MinigameEventBus` | **The only** Bukkit listener for minigames; routes events by player (and `EntityExplodeEvent` by tracked entity) to the owning scope |
| `MatchListener` | Per-session gameplay hooks the bus dispatches to (`MatchListener.NONE` when a game needs none) |
| `PowerUpBox` | Shared pickup: spinning box + billboard `?` displays, AABB touch callback, optional respawn; dies with the scope (`scope.onClose`) |

Rules:

- **Never call `registerEvents` from a session.** One handler per event type serves every concurrent
  party; a listener per session multiplies handler calls by the number of running matches.
  Need an event the bus does not route yet? Add a hook to `MatchListener` **and** a handler to
  `MinigameEventBus` — do not register separately.
- Party leave and disconnect detach the player from `MatchScope` immediately: restore the snapshot, remove event ownership, then notify the session through `onQuit`. Delayed reveals recheck party membership.
- Every real game runs the same shell: `MatchHud.attach` → `IntroSequence.run(..., this::go, rulesKey)`
  → LIVE → `scope.conclude(result)`. Start timers and repeating tasks in `go()`, not in `start()`.
- While a scope is frozen (INTRO, END) the bus holds players on their X/Z, cancels interact, drop,
  block break, pickup, melee and tracked explosions, and dispatches no gameplay hook; `onQuit` still fires.
- `scope.conclude(result)` ends a match: it cancels the scope's tasks, freezes input, shows the
  placement title + top 3 for `minigame.end-seconds`, then finishes. Later calls are ignored.
- `scope.finish(result)` closes and reports exactly once with no end screen (empty/invalid runs);
  `scope.close()` closes without reporting (that is what `MinigameSession.cancel()` should call).
  All three restore every player.
- Schedule through `scope.repeating(...)` / `scope.later(...)` so tasks die with the match.
- `scope.hold(player, ticks[, title])` pins one player on their X/Z (respawn penalty) with a countdown subtitle and an
  emptying XP bar, so they see when they can move. `scope.eliminate(id)` / `scope.spectate(id)` turn a player into a
  ghost spectator (`Spectators`: the others shown translucent, compass to jump between them); `fadePlayers()` makes
  racers translucent and `hidePlayers()` lets everyone run alone until they spectate. `MatchRules.fallDamage()` opts a match
  out of `SlimeFallDamageListener`, which cancels fall damage in every slime world.
- Entities spawned away from the players vanish once their chunk unloads, because clones are never saved: call
  `scope.keepLoaded(location, spawn)` and spawn them in the callback (`CoinPickups` and the Elytra rings do). Plain
  `scope.keepLoaded(location)` blocks the tick until the chunk is there.
- Block-modifying games run on a disposable per-party arena clone, so their changes die with the
  world and nothing is restored. Spleef's snow layers are baked once into the template with
  `/partyadmin spleef generate [overwrite]` (`minigame.spleef.platform`), together with the scenery of
  `SpleefBowl`. Color Chaos repaints its floor every round; `/partyadmin colorchaos generate [overwrite]`
  bakes the ground below it and the `ColorChaosHall` around it, and the game is registered only once
  that template file exists.
- Hot Potato and Elytra ship greybox demo maps so the whole loop can be tested before hand-built ones
  exist. `/partyadmin hotpotato generate [overwrite]` bakes `HotPotatoPlaza` (61x61 lantern-festival field, a
  loop deck at +4, eight flights) around `minigame.hot_potato.arena.spawn`. `/partyadmin elytra generate [overwrite]`
  bakes the `elytra_demo` perch and the `ElytraGorge` scenery and saves course `demo` (`ElytraDemoCourse`:
  16 rings, 700 long, 105 drop; every match redraws the rings within their `shift` and lets some sway, `ElytraGate`); it is never activated for you, run `/partyadmin elytra activate demo`.
  `HotPotatoPlazaTest` walks the plaza and `ElytraDemoCourseTest` flies the rings under vanilla glide
  physics, so change those numbers with the tests open. Never run `generate overwrite` on a template you
  decorated by hand.
- Blueprints are painted without physics, so any flowing lava in one must already be at rest: place the
  sources and call `LavaFlow.settle` (vanilla overworld spread rules), and keep flammable blocks out of reach.
- The eight marker-driven games (`laser_tag`, `shooting_range`, `speed_race`, `hopper`, `king_of_the_hill`,
  `mini_skywars`, `warden_escape`, `antwar`) read their arena and every gameplay point from an `ArenaMap` in
  `minigame-maps.yml`, never from code. `XLayout.parse(ArenaMap)` turns the markers into typed data and returns
  empty when they do not fit; `McPartyPlugin.mapGameFactories()` registers the game only with a valid layout and
  an existing template. The marker kinds of each game are listed in `maps.md` §3 and in the layout Javadoc.
- Brawl (`brawl`, "Hỗn Chiến") is marker-driven too (`BrawlLayout`: `spawn` ×4+, optional `pit` and `fall`; demo map
  `BrawlPit`). `BrawlScoring` (kill, pit bonus, streak bounty) and `BrawlMode` are pure and unit-tested; the session
  decides every lethal blow itself in `onDamaged` (arrows skip `onDamageByEntity`), so nobody drops dead and a
  respawn is a teleport, heal and `scope.hold`. Arrows of the kit sit in the off hand.
- Each of them ships a demo map: `/partyadmin greybox generate <id> [overwrite]` (`GreyboxMaps`) bakes it into its
  own `*_arena` template, stores its markers and registers the game. `/partyadmin greybox markers <id>` only
  (re)stores the markers. A map is a Bukkit-free `GreyboxMap` (`Voxels` blocks, arena spec, `Marker` points), so it
  is unit tested without a server; `VoxelPainter` copies it into the world.
- A hand-built arena uses `/partyadmin map` (below): the same file, the same games, no code.
- Sumo (`sumo`, markers `center`, `edge`, `fall`, optional `spawn`) shoves with `Shove` and credits falls with
  `KillCredit`. Its floor is the columns with something solid in the `floor-depth` rows under the `center` marker's
  height that join the centre or a spawn edge to edge (`SumoFloor.island`, so pillars and scenery at that height are
  left alone). The shrink rule is the pure `SumoFloor`: a column goes when its middle is further than the radius
  (d² > r²), the red warning paints `beyond(next radius)` and the step cuts the same columns, so a hand-built floor
  that is not round shrinks correctly. The match starts at `min(edge radius, 4 + players)` and cuts the rest during INTRO.
  The demo floor's edge radius is 11.5 because it is `Voxels.cylinder(.., 11, ..)`.
- Red Light (`red_light`, "Đèn Đỏ Đèn Xanh") is not a session of its own: `mapGameFactories()` builds a
  `SpeedRaceMinigame` with a `LightRule` (settings plus the `light` marker blocks) from the same
  `SpeedRaceLayout`. With a rule the race keeps no records, shows every racer to the others (no fade, no toggle
  item) and runs `minigame.red_light.duration-seconds`; without it Speed Race is unchanged. A `LightRun` per match
  walks a seeded `LightSchedule` (green, amber, red; the first green is never a fake and a red always follows an
  amber), repaints the lamps (`LIME`/`YELLOW`/`RED_CONCRETE`), shows the phase on the boss bar and, once a racer's
  grace after a red has run out (`RedLightSettings.graceFor`, with ping), takes their spot and sends them back to the
  checkpoint through Speed Race's own `respawn` when they drift past `tolerance` (`rebase` takes the spot again after
  any teleport). `LightBot` wraps the `BotCourse`: it stops a random 3 to `amber + grace + 4` ticks after an amber
  begins, so only the slowest reactions are caught. The lamp chunks are kept loaded, since a clone saves no paint.
- Musical Chairs (`musical_chairs`, "Tranh Ghế", `ChairHall`; markers `seat` ≥2 with the sitter's yaw, optional `spawn`
  and one `fall`): each round the music plays for a random time, stops, and after `arm-ticks` chairs appear on
  `ChairsRules.seatCount` of the seats, drawn from the `2 × count` seats farthest from the crowd (`pickSeats`). A chair
  is a `BlockDisplay` stair plus an invisible marker `ArmorStand`; sitting is `stand.addPassenger(player)`, with the
  stand level with the stair's seat (the player's hips hang 0.6 above their feet, `Avatar.DEFAULT_VEHICLE_ATTACHMENT`).
  The claim runs in the tick loop (`ChairsRules.claims`: nearest player in 0.9 / 1.5 reach, one chair each). Vanilla
  throws a sneaking rider off (`Player.rideTick`); the loop notices the empty stand, frees the chair and bars that
  player from sitting again this round, so the rule needs no hook. Chairs are removed (riders first) before the
  next round and before `scope.conclude`.
- A game can have several maps. A map key is the game id for its first map and `<id>@<variant>` for each further
  one (Hot Potato and Spleef keep their first arena in `config.yml`, so they take only `@` maps: Hot Potato reads
  optional `spawn` markers, Spleef one `fall` and one `floor` per evenly spaced floor, `SpleefSettings.on`). Each
  playable map becomes a `MapVariant` and all of them one `MapRotation` entry in the registry, so `pickFresh`
  still never repeats a game; `MinigameRunner` plays a random one of `Minigame.maps()`, announces its name
  (`minigame.selected-map`) and keeps records per `mapKey()`. `registry.get("<id>@<variant>")` tests one map.
- Color Chaos floors come from `ColorChaosPattern.generate(seed, size, palette, colors, scale)`:
  pure, deterministic and fuzz-tested. Every design is ordered, not random: a few hues spread
  around the colour wheel repeat in a fixed order as bands, rings, spirals, waves or mirrored
  tiles. All colours are equals — the floor is never built around or recoloured for the colour
  that gets called. `call(...)` picks one afterwards, skipping only colours nobody could reach in
  the call time. A match uses `seed + round`, so a floor can be replayed in a test.
  Render a new design to PNG before keeping it: fairness tests cannot see ugly.
- Sounds go through `SoundService` with an `Sfx` key, never `player.playSound` with a raw sound: `scope.sounds()` in a
  match, the constructor's `SoundService` elsewhere. Add a key to `Sfx` and its cue to `sounds.yml` together
  (`SoundCueTest` fails on a key without a cue and on more than two layers at once). Jingles stay on the F# pentatonic
  (the pitch list at the top of `sounds.yml`); a cue the player must hear never uses a hostile, block or record source.
  A player watching through a `SpotlightCamera` hears from the rig (`SoundService.hearFrom`). Gameplay particles are
  sent with `force = true`, so a client on Minimal particles still sees them.
- Explosion damage cancelled by a match without `MatchRules.damage()` also skips vanilla knockback (Paper
  `lastDamageCancelled`); games that want blasts to push players apply their own velocity.

### Bots

A bot is a real `ServerPlayer` on a connection that drops every packet (`bot/BotConnection`), so it joins,
takes damage, is spectated and quits like anyone else. `BotService` ticks it and does what a client would:
it moves the bot through its input keys, raises `PlayerMoveEvent` and `PlayerJumpEvent`, confirms teleports
and world loads, and respawns it. `BotBody` acts through the server's own packet handlers, so events, ranges
and cooldowns apply. Stamp every hand-built click packet with `timestamp`, or Paper drops all after the ninth.

- A game gives its bots a brain in `go()` with `scope.drive(() -> new XBot(...))`; all sixteen games do. Brains
  never tick while the scope is frozen or the bot is a spectator, and end with the scope.
- Shared movement: `BotPath` (planned route), `BotCourse` (checkpoint races), `BotRoamer` (wander and flee),
  `BotBridge` (backwards crouch bridging over gaps, L-shaped legs, pillars up beside walls), `BotMelee` (aim,
  circle-strafe, swing on cooldown; the fight starts and holds up to 2 blocks past the reach, so a brain that walks
  or bridges up turns to the target before contact and does not flip back when it steps out, and gives a target
  that stays just out of reach up after 30 ticks), `BotBow` (draw, lead the target by arrow flight and drop, release; Shooting Range
  and Brawl). Routes come from a zombie that is never added to the world (`BotRouter`; it
  drops four blocks, a mob only three, and walks up to 96, a zombie only 35), at most four per tick across all bots; `BotPath` replans only when the goal
  moved, the bot strayed or the route ran out, and cuts a route at the world border, which the pathfinder ignores.
- Brains state intent only: `face`/`look`/`aim` set a look goal and `walkTo` a direction. `BotBody.tick()` (after
  the brain) turns the head with `BotAim` and then picks keys relative to where the head points, so glances and
  turns walk on with a strafe key. Act once `body.aimed(degrees)` holds, not right after `face`. `BotAim` and the
  per-bot `BotStyle` draw turn durations, misses, held-camera shifts, walking pitch, jump habit and place rhythm
  from `bot-motion.txt`, measured from OpenAI VPT recordings by `tools/bot_motion.py` (no model runs on the
  server). `place` does not turn the head and swings the arm itself, since the server only swings for its own.
- Anything that shows players a screen, pack or prompt must skip bots. When the last human leaves a
  party it is cleaned up, and its bots are removed rather than sent to the fallback world.
- Bots are non-persistent players, so their quit and every autosave write no playerdata, stats or advancements.
- The brains are deliberately simple: Block Jump and Warden Escape bots often fail their course, and no bot
  opens chests, buys, throws items or places TNT.

### Commands & permissions

| Command | Permission | Role |
|---------|------------|------|
| `/party create\|join\|leave\|start\|list\|roll` | `mcparty.party` (default true) | Players |
| `/party stats [player]` | `mcparty.party` | Career totals and personal minigame records (offline names via the stats file) |
| `/party addbot [count]\|removebot [name]` | `mcparty.bots` (default op) | Host fills a waiting room with bots |
| `/partyadmin bot spawn\|remove\|list\|walk\|match [count]\|game <id> [count]` | `mcparty.admin` | Test bots, an all-bot board match, or one minigame with bots |
| `/party end [id]` | `mcparty.admin` | Force end |
| `/partyadmin path\|slot\|minigame\|spleef\|colorchaos\|hotpotato\|greybox\|map\|recap\|reload` (alias `padmin`) | `mcparty.admin` | Board setup, minigame testing, Spleef / Color Chaos / Hot Potato / demo map template generation, minigame arena markers, round recap test (`recap test [board] [count]`, caller only) + config reload |
| `/hologram ...` (alias `holo`) | `mcparty.admin.hologram` | Create, edit, reload, and remove packet holograms |
| Bypass boundary (and, in creative, world protection) | `mcparty.admin.bypass` | Ops |

Admin board setup (path builder):

- `path create <name>` — start setup; gives **Path Stick** (no slime template yet)  
- **1st break** with Path Stick — set **spawn** only (no pad blocks). At game start players teleport randomly within 4 blocks of that point  
- **Later breaks** — place flat 3×3 pad (center `GOLD_BLOCK`, ring `YELLOW_WOOL`), append path space  
- `path undo` — drop last path pad (or clear spawn if no pads yet)  
- `path end` — needs spawn + ≥1 path space; boundary = AABB of pads + spawn + Y padding; save ready `BoardSlot` with empty `slime-template`  
- `path remove <name>` — delete board from `slots.yml`  
- `path slime <name> <template>` — set `slime-template` from a basename present in `slime_worlds/`  
- `slot list` / `slot delete <id>` — manage saved boards (list shows template; `*` = using config default)  
- Quit / disable / world change mid-setup cancels session, restores pads, removes Path Stick  

Admin minigame arenas (`ArenaMapCommand`), run inside the world that holds the build:

- `<id>` is a game id or `<game>@<variant>` (lower case, digits, `_`) for a further map of it  
- `map <id> create <template>` — start an empty map tied to this world; `map <id> delete` removes it and re-registers the game with its other maps  
- `map <id> spawn|pos1|pos2` — arena spawn and the two boundary corners at your position  
- `map <id> marker <kind> [block]` — add a marker at your feet with your yaw, or on the block you look at (chests, ores)  
- `map <id> undo [kind]` / `map <id> show` / `map list` — drop the last marker, print what is stored  
- `map <id> name <text>` — the map name players see after the game name  
- `map <id> apply` — register the game with all its stored maps; the template must exist in `slime_worlds/`  

Commands return `Optional<String>` errors from `PartyManager` / setup → red chat prefix `[McParty]`.

---

## 6. AdvancedSlimePaper integration

Docs reference: https://infernalsuite.com/docs/asp/api/using  
Javadocs: https://docs.infernalsuite.com/

### Rules

1. Get API: `AdvancedSlimePaperAPI.instance()`.
2. Own the `SlimeLoader` yourself — API does not manage loaders.
3. `FileLoader` constructor takes a **`File` directory** (creates dir if missing). Worlds are `<name>.slime` in that folder.
4. `readWorld` / clone / save may run **off main thread**.
5. `loadWorld(SlimeWorld, callWorldLoadEvent)` **must** run on the **main (server) thread**.
6. Temporary clones: `template.clone(uniqueName)` (read-only clone, not persisted). Do not save party instance worlds unless product requirements change.
7. Unload: evacuate players, then `Bukkit.unloadWorld(world, false)`. Track names in `SlimeWorldService.instanceWorlds`; remove tracking only after successful unloading. Failed/occupied unloads retry while the plugin is enabled.
8. Lobby, board, and arena loads use `loadCloneAsync` from the main thread. `WorldLoadQueue` admits up to 64 requests, prepares at most two concurrently, and registers at most one world per tick. Cancellation is checked before registration; shutdown discards pending work. Do not bypass this queue for gameplay loads.

### Service API (`SlimeWorldService`)

| Method | Thread | Purpose |
|--------|--------|---------|
| `prepareClone(instanceId, template)` | Async OK | read named template + clone |
| `loadClone(instanceId, clone)` | Main only | register world, map instance → name |
| `listTemplates()` | Any | scan `*.slime` basenames (tab-complete) |
| `generateTemplate(name, painter)` | Main (saves async) | empty world → paint → save `<name>.slime` → unload (`/partyadmin spleef generate`, `colorchaos generate`, `hotpotato generate`, `greybox generate`; `elytra generate` also saves its course) |
| `unloadForInstance` / `unloadAll` | Main | teleport out + unload |

Config keys under `slime:` — see `config.yml` and `PluginConfig`.

### When adding ASP features

- Prefer extending `SlimeWorldService` over scattering ASP calls in `PartyManager`.
- Keep `compileOnly` for `api`; only shade loader artifacts that are not on the server.
- Prefer InfernalSuite snapshots/releases repos already in `build.gradle.kts`.
- Do not invent a second world lifecycle; reuse `instanceWorlds` mapping.

### Board sky color

Datapacks are registry-wide, so a biome defined in `<level-name>/datapacks/`
resolves inside slime worlds too. `datapack/` holds `mcparty:mcparty_sky`
(`minecraft:visual/sky_color` = `#70dbff`) and `mcparty:mcparty_sky_orc` for board `orc`. A server
without the biome of its board logs about 3000 lines per party. Paint the template world with
`/fillbiome` **before** exporting the `.slime` — the biome is stored in the
slime file, so clones inherit it for free. Do not repaint at world load;
`World#setBiome` is per 4×4×4 cell and would cost tens of thousands of calls
per party.

---

## 7. Configuration

`PluginConfig` loads in `onEnable` and again on `/partyadmin reload`. `party.*`, the dice range and the board economy are snapshotted per party (`PartySettings`, `EconomySettings`), so a reload only affects new games. After changing `config.yml` defaults in resources, remember existing servers keep their own file until deleted or manually merged.

Important groups:

- `party.*` — sizes, max instances, countdown, starting coins, `max-rounds` (0 = off)  
- `board.*` — dice range and visuals, hops, `placement-bonus-dice`, `prep-seconds`, `shop.*` (prices, price increase, per-round limits), `spaces.*` (`paint-pads` recolours special pads in each party's clone)  
- `minigame.dummy-*` — `dummy-coin-rewards` is the shared placement coin table for every minigame  
- `minigame.intro-seconds` / `minigame.end-seconds` — frozen countdown before and placement screen after every real minigame (0 = skip)  
- `minigame.red_light.*` — Red Light: `duration-seconds`, `green-ticks`/`red-ticks` ranges, `fake-green-chance`, `amber-ticks`, `grace-ticks`, `tolerance` (`RedLightSettings`)  
- `seamless-world-change.enabled` — cancel RESPAWN on McParty same-env world teleports (needs PacketEvents)  
- `resource-pack.*` — local HTTP or external URL, send-on join/party, required/kick-on-decline (prompt/kick text in `messages.yml`)  
- `database.sqlite-file` — persistent SQLite file path relative to the plugin data folder  
- `database.stats-file` — SQLite file of careers and minigame records (default `stats.db`)  
- `board.stars.*` — `enabled`, `price` (coins per Star), `finish-bonus` (stars for reaching the last space)  
- `board.spotlight.*` — `mode` (off/events/all), `camera`, `beat-ticks`, `quick-ticks`; `board.recap.enabled`; `board.finale.*` — `rounds`, `space-multiplier`, `leader-bounty`, `spotlight-all`, `catch-up-item`; `board.bounty.price`  
- `lobby.parkour.course-id` — stable leaderboard key for the configured parkour course  
- `messages.yml` — all player chat/title/item strings (MiniMessage)
- `minigame.<id>.rules` — `collision`, `knockback-horizontal`/`knockback-vertical` (multipliers ≥ 0), `fall-damage`, `regen`, `name-tags` over the game's own `MatchRules`
- `sounds.yml` — every cue by `Sfx` key; a key missing from a server's file falls back to the bundled cue, a broken cue logs a warning and stays silent
- `slime.*` — ASP template and world naming; `view-distance` / `simulation-distance` for every party clone (an arena lowers its view to what crossing its boundary needs, `MinigameRunner.loadArena`). `SlimeWorldService` also turns off random ticks, time, weather and natural spawning on each clone at load and holds it at noon (a fresh clone stands at tick 0, dawn light)  

Add new config only through `PluginConfig` + default `config.yml` together. A key whose meaning changes gets a new
name, so a server's old file falls back to the new default instead of keeping a value meant for the old rule.
Add player-facing text only through `MessageService` + default `messages.yml` together (MiniMessage; placeholders as `<name>`).

### UI refresh and pack hosting

Tab-list text refreshes periodically but re-renders only when a viewer's inputs change (the online count is an input only if a template shows `<online>`), and sends a list name only when it differs (each one reaches every online player); visibility updates only for players whose membership changed. Hologram visibility scans use a world index, invalidated by definition/scope changes. Local resource-pack downloads use virtual threads, and shutdown closes their executor; external hosting remains available for network deployments.

### Seamless world change

`SeamlessWorldChangeService` is used only for lobby↔board transitions (`PartyManager.beginPlaying` and board-world leave/cleanup). Compatible transitions show the resource-pack background/logo title, wait for the fade-in, teleport, then let it fade out; PacketEvents cancels the next `RESPAWN` if environments and world heights match. Arena, parkour, and stale-world teleports use the normal path. No chunk-unload fan-out. Fail-open if PE missing or config off. Same-world board steps (`BoardTurnController`) do not need this.

---

## 8. Coding conventions

### Localization and visual style

- The accent color is `#fcca32`; use the MiniMessage `<#fcca32>` tag for McParty branding and accent text.
- Titles and short title-sized cues use `<font:mcparty:title>` (all-caps pixel font with every Vietnamese letter,
  generated by `tools/title_font.py`; other characters fall back to the default font). Its colours are baked like the
  coin icon (outline, inline, two bands): `title` gold, `title_red`, `title_green`, `title_blue`, `title_magenta`, all
  sharing one glyph table. The text colour multiplies the baked colours, so put no colour tag and no `<bold>` inside
  them; `title_white` is the greyscale cut that takes the colour of a tag (Color Chaos calls).
- A value built at run time that holds MiniMessage (item names from `messages.raw`, heads) goes through
  `MessageService.ph(key, Component)`; `ph(key, String)` is unparsed and would print the tags.
- Labels of a few words use `<font:mcparty:small>` (5 px caps, `tools/small_font.py`), never sentences. A label on a
  tinted pill is `%pill_<context|time|rank|wealth|gain|loss>:LABEL%` in `messages.yml`; `MessageService` expands it before the
  `%img_…%` aliases (`MessageService.pill(tone, label)` for labels built at run time). Tones and every other colour come from `tools/palette.py`.
- Font images (`%img_…%`, `MessageService.image`) are white and cast no shadow, whatever colour surrounds them.
  Register them at a scale that is a whole multiple (or divisor) of the PNG height, or the client smears them.
- The sidebar and the tab list hold only text, pills and player heads, as on the reference server. Put icons
  (`%img_hud_…%`) only where a line has no neighbour: action bar, boss bar, titles, chat, item names and lore. A
  sidebar row is 9 px, and anything taller than the text touches the line above or below.
- Lay out HUD text by measured advances, never by character counts: `MessageService.width(Component)` (fonts,
  sprites, bold, heads) and `width(Font, text)` read `glyph-widths.txt` and the sprite PNGs. `panel` centres content
  on the dark boss-bar tiles (action bar), `bossPanel` does the same in the `mcparty:bossbar` font, which draws the
  tiles and the vanilla text bitmaps (`font/bossbar_text.json`) `BOSSBAR_DROP` px lower so a boss bar panel keeps
  clear of the screen top; `rule(width)` draws the gold sidebar line. Rerun `tools/glyph_widths.py` after
  changing a font; `GlyphWidthsTest` fails until the table matches the PNGs.
- Deployed servers keep their own `messages.yml` and `font-images.yml`: when a change removes or renames an alias or
  key, tell the server owner to merge or delete both files.
- The native language for player-facing messages is Vietnamese. Keep message keys and placeholder names stable when rewriting `messages.yml`.
- Use white as the message base color, with red for errors, green for success, yellow for warnings/highlights, and aqua/blue for information. Keep `#fcca32` for branding and important values, but do not add a status label or color tag to every message. Use MiniMessage `<bold>` only when emphasis is genuinely needed.

Match existing style; do not reformat unrelated code.

| Topic | Convention |
|-------|------------|
| Classes | Prefer `public final class`; package-private only when intentional |
| Fields | `private final` where possible; accessors as short methods `name()` not `getName()` for domain types |
| Nullability | Prefer `Optional` for fallible lookups; command errors as `Optional<String>` (empty = success) |
| Concurrency | `ConcurrentHashMap` for shared maps; Bukkit entity/world work on main thread |
| Async | Disk/ASP `readWorld` async → hop to main for `loadWorld` / player teleport |
| Messages | Adventure `Component` + `NamedTextColor`; prefix `[McParty]` |
| Errors | Log with `plugin.getLogger()`; do not swallow ASP/IO exceptions without a log line |
| Comments | Only for non-obvious lifecycle / threading / ASP constraints |
| Dependencies | Avoid new libraries unless necessary; check Guava/Gson conflicts with Paper 26 |
| Scope | Minimal diffs; no drive-by refactors; no unsolicited markdown docs unless asked |
| `plugin.yml` | Update when adding commands, permissions, or depend/softdepend |
| Tests | JUnit 5 in `src/test` for pure logic only (no server); keep new rules testable without Bukkit |

### Do not

- Depend on Spigot-only APIs when Paper/ASP equivalents exist.
- Call `asp.loadWorld` off the main thread.
- Leave players in a world that is about to unload.
- Implement Redis/MySQL/Velocity multi-server pieces without an explicit request (design lives in `mcparty.md` only for now).
- Commit secrets or absolute machine-specific paths.

---

## 9. Extending the plugin (recipes)

### Add a real minigame

1. One class under `minigame/` implementing `Minigame` (definition: `id()`, `displayName()`,
   optional `arenaSpec()`, `createSession()`) plus `MinigameSession` and, if it needs events,
   `MatchListener`. `createSession()` must return a **fresh** instance — never `this`.
2. In `start(context, done)`: open a `MatchScope`, build an `EliminationTracker` (or a score map),
   place players and kits, attach a `MatchHud`, then hand over to `IntroSequence`. Schedule the
   game loop from `go()` through the scope. Do not capture snapshots or register listeners by hand.
3. `registry.register(...)` in `McPartyPlugin` bootstrap **and** in `reloadPluginConfig()` if the
   game reads config (unregister the old id first, as `hot_potato` does).
4. `cancel()` → `scope.close()`. End of match → `scope.conclude(tracker.result())`.
5. Arena-backed games declare `MinigameArenaSpec`; the runner loads/unloads the clone.
6. A game with gameplay points on its map is marker-driven: give it a package with `XLayout.parse(ArenaMap)`, an
   `XSettings` record read by `PluginConfig` and the session, then add one line to `mapGameFactories()` instead of
   step 3. Test the layout against its greybox map. `LaserTagMinigame` is the smallest example.

Skeleton — `HotPotatoMinigame` is the reference implementation:

```java
public final class ExampleMinigame implements Minigame, MinigameSession, MatchListener {
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;

    @Override public MinigameSession createSession() { return new ExampleMinigame(/* config */); }

    @Override public void start(MinigameContext context, Consumer<MinigameResult> done) {
        this.scope = MatchScope.open(context, this, MatchRules.builder().inventoryLocked().build(), done);
        this.elimination = new EliminationTracker(scope.playerIds(), coinRewards);
        this.hud = MatchHud.attach(scope, displayName());
        hud.rows(elimination);
        IntroSequence.run(scope, displayName(), this::go, "minigame.example-started");
    }

    private void go() {
        scope.repeating(1L, 1L, this::tick);   // tick calls hud.clock(ticksLeft)
    }

    @Override public void onQuit(Player player) {
        elimination.eliminate(player.getUniqueId());
        hud.rows(elimination);
        if (elimination.aliveCount() <= 1) scope.conclude(elimination.result());
    }

    @Override public void cancel() { if (scope != null) scope.close(); }
}
```

### Change world load timing

Today: load on **start**, unload on **cleanup**.  
Design doc also allows load on create — if changing, keep one clear owner (`PartyManager` + `SlimeWorldService`) and still unload on empty WAITING cleanup.

### Slot / board data

- Persistence only via `BoardSlotRegistry` ↔ `slots.yml`.
- Coordinate remapping for clones is via `forWorld`; do not bake clone world names into `slots.yml`.

### New commands

- Register in `plugin.yml` + set executor/tab completer in `McPartyPlugin`.
- Keep thin command classes; business logic in managers/services.

---

## 10. Implemented vs planned

| Feature | Status |
|---------|--------|
| Party create/join/leave/start/end/list/roll | Done |
| Board slots + Path Stick setup + path + spawn | Done |
| Turn controller + dice + dummy minigame | Done |
| Boundary clamp | Done |
| ASP template clone load/unload | Done |
| In-memory instance store | Done |
| Redis / MySQL / Velocity multi-server | **Not implemented** |
| Placement bonus dice + prep phase coin shop + items + `max-rounds` cap | Done |
| Bots (NMS fake players) for the board and all 16 minigames | Done; tested with bots only on a scratch server, never next to human players |
| Real minigames | All 12 of `minigamesv2.md` have code; differences from that spec are listed in its §0.4. The eight marker-driven ones are covered by unit tests of their pure logic only and were never played on a server |
| Greybox demo maps | All 16 minigames; checked by unit tests only, not played on a server yet |
| Sumo (`sumo`, marker-driven, greybox `SumoRing`) | Done; unit tests and a bot brain only, never played on a server |
| Red Light (`red_light`: Speed Race with a traffic light, greybox `RedLightLane`) | Done; unit tests only, never played on a server |
| Brawl (`brawl`, marker-driven, greybox `BrawlPit`) | Done; unit tests and a bot brain only, never played on a server |
| Musical Chairs (`musical_chairs`, marker-driven, greybox `ChairHall`) | Done; unit tests and a bot brain only, never played on a server |
| Stars (Star space, finish bonus, ranking by stars) | Done; unit tests only, never played on a server |
| Spotlight camera, bounties + Thief, podium titles + punishment hat, finale | Done; unit tests only, never played on a server |
| No repeated minigame within a match | Done (`MinigameRegistry.pickFresh`) |
| Career totals + minigame records (`/party stats`) | Done in SQLite (`stats.db`); MySQL adapter later |
| Matchmaking dynamic countdown by queue size | Done (`WaitingQueueTracker`, `party.auto-start.*`) |
| Lobby vs game server split | **Not implemented** |

Prefer incremental features that fit the current single-process, in-memory design unless the user explicitly starts Phase 2+ infrastructure.

---

## 11. Agent workflow checklist

1. Read this file and the packages you will touch.
2. Keep changes minimal and consistent with naming/accessors above.
3. If touching ASP: respect main-thread `loadWorld` and shade rules.
4. If adding commands/perms/deps: update `plugin.yml` and/or `build.gradle.kts`.
5. Compile with `./gradlew.bat compileJava` (or `jar`) before finishing.
6. Do not rewrite `mcparty.md` unless documenting a deliberate product decision the user asked for.
7. Prefer updating **this** `AGENTS.md` when architecture or bootstrap wiring changes in a lasting way.

---

## 12. Quick reference — important types

| Type | Role |
|------|------|
| `McPartyPlugin` | DI-by-hand bootstrap |
| `PartyManager` | Orchestration center |
| `WaitingQueueTracker` | Hostless waiting queue BossBars and player-scaled auto-start countdowns |
| `PartyHudService` | Per-player lobby and board sidebars (pills under a gold rule; rebuilt only when the shown data changes; paused during `MatchHud`) |
| `GlyphWidths` / `HudMarkup` | Client glyph advances from `glyph-widths.txt`; MiniMessage of pill, rule and panel tile runs |
| `LobbyHotbarService` / `LobbyHotbarListener` | 3-phase hotbars (Lobby, Board, Endgame) and menu click routing |
| `StandingsMenu` / `MinigamesInfoMenu` / `ParkourLeaderboardMenu` | Custom 36-slot `menu_bg` Chest GUIs (board standings, minigames info, parkour Top 5) |
| `PartyInstance` / `PartyPlayer` / `PartyState` | Match state |
| `BoardSlotRegistry` / `BoardSlot` / `BoardPath` | Board geometry |
| `BoardSpaceLayout` / `BoardSpaceDecorator` | Deterministic board special spaces (`COIN`, `LUCKY`, `EVENT`, `TRAP`); recoloured pads in the party's clone, `space_*` pins and the Star standing upright and turning together (spawned without the path point's pitch), the Star's price tag and white ring, chunk tickets on marked pads |
| `BoardTurnController` / `Dice` | Turn loop |
| `BoardStar` / `StarSettings` | Star space position, purchase test and relocation (Bukkit-free, unit-tested) |
| `SpotlightDirector` / `SpotlightCamera` / `ShotPath` | Landing spotlight sequencing, packet-only camera rig, camera poses (pure, unit-tested) |
| `RecapLayout` / `RecapBounce` / `RecapScene` | Round recap after the hops: snake road of every space in art pixels (pure), per-tick hop poses without face scaling (pure), packet-only pixel stage above the build limit over each viewer, filmed straight down by their own `SpotlightCamera`. `/partyadmin recap test` plays it for the caller alone |
| `FinaleSettings` / `BountyBoard` / `TargetMenu` | Finale rules, bounty pots and settlement (Bukkit-free, unit-tested), opponent picker for bounty and Thief |
| `MatchTitle` / `PunishmentHat` | Podium titles from match tallies, cauldron worn by last match's loser |
| `DicePresenter` / `DiceHatService` / `DiceSkin` / `DieSpec` | Private multi-die rolls, public hats, die skins and face assets |
| `BoardEconomy` / `EconomySettings` / `ShopItem` | Payouts, placement bonus dice, shop rules (Bukkit-free, unit-tested) |
| `PrepPhase` / `ShopMenu` / `PrepItems` / `PrepListener` | Per-round shop/item phase: hotbar, chest menu, tagged items, input routing |
| `PathSetupService` / `PathSetupListener` | Path Stick break-block path builder |
| `PathSetupWand` | Blaze rod stick (name + custom_data PDC) |
| `SlimeWorldService` | ASP worlds |
| `InstanceStore` | Party persistence (memory) |
| `PlayerSessionService` | Membership index |
| `Minigame` / `MinigameManager` | Minigame SPI |
| `MatchScope` / `EliminationTracker` | Shared match lifetime + survival ranking |
| `ScoreTracker` / `RaceTracker` / `RankedResult` | Shared point and race ranking, result building |
| `BrawlScoring` / `BrawlMode` / `BrawlLayout` / `BrawlSettings` | Brawl rules without a server: kill points with pit bonus and streak bounty, kit and arrow rules, parsed markers, parsed config |
| `ArenaMap` / `ArenaMapStore` / `ArenaMapCommand` | Stored arena, name + markers of one map of a minigame, its YAML file, its setup commands |
| `MapVariant` / `MapRotation` | A game built from one stored map (key + name) / all maps of a game as one registry entry |
| `IntroSequence` / `MatchHud` | Shared INTRO countdown, sidebar + boss-bar HUD |
| `ColorChaosPattern` / `ColorChaosSettings` | Color Chaos floor designs (Bukkit-free, fuzz-tested) and its parsed config |
| `HotPotatoPlaza` | Greybox Hot Potato arena blueprint (Bukkit-free cells, quarter-turn symmetric) and its painter |
| `ElytraDemoCourse` | Greybox Elytra perch painter + generated ring line saved as course `demo` |
| `GreyboxMaps` / `GreyboxMap` / `VoxelPainter` | Registry of the demo maps, blueprint type (blocks, arena, markers), world painter |
| `MinigameEventBus` / `MatchListener` | Single routed listener for all sessions |
| `RacerSight` | Shown / faded / hidden racers per viewer (PacketEvents metadata rewrite) |
| `MatchRules` / `OwnFire` | What a match allows, with config overrides of the tuning; fire others see but the burning player does not |
| `SoundService` / `Sfx` / `SoundCue` | Every sound of the plugin: keys, layered cues from `sounds.yml`, private / positional / camera-rig playback |
| `PluginConfig` | Typed settings |
| `MessageService` | `messages.yml` MiniMessage lookup + placeholders |
| `ResourcePackService` | Dice pack host + prompt |
| `HologramService` / `HologramCommand` | Packet text displays, YAML definitions, global/party/lobby scopes, and hologram administration |
| `LobbyParkourService` | Pressure-plate start/checkpoints, goal ArmorStand + touch hitbox, and goal launch |
| `ParkourLeaderboardStore` / `SqliteParkourLeaderboardStore` | Async persistent best times; replace the adapter for MySQL later |
| `StatsService` / `StatsStore` / `SqliteStatsStore` | Careers (games, wins, stars, coins, minigame wins) and minigame records; async store, main-thread replies |
| `RecordKind` | What a minigame record measures (`TIME` lower is better, `SCORE`, `DISTANCE`) |
| `SumoFloor` / `SumoLayout` | Sumo floor columns, scan of the floor island, shrink radius and warning rule (Bukkit-free, unit-tested); `center` / `edge` / `fall` / `spawn` markers |

When in doubt: **put orchestration in `PartyManager`, world IO in `SlimeWorldService`, board rules in `board/`, minigame rules in `minigame/`.**
