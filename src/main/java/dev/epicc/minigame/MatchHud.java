package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import dev.epicc.sound.Sfx;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Sidebar and boss bar for one match. Every player gets a private scoreboard so the sidebar can
 * highlight their own row; the previous scoreboard returns when they leave or the scope closes.
 * <p>
 * The sidebar carries the clock and the ranking: pills over the game and the time, then one row per player
 * with the metric in a left column, the head and the name. Past six players it shows the top five (or the top
 * four and the viewer) and counts the rest. The boss bar is only for what the sidebar cannot say: a fuse, a
 * phase or the state of the hill.
 */
public final class MatchHud {

    /**
     * One ranking line. {@code metric} is text only, as is everything in the sidebar: an icon glyph would touch the
     * line next to it. {@code place} 0 means still tied with the other unplaced players.
     */
    public record Row(UUID playerId, Component metric, int place, boolean out) {
    }

    /** A ranking row as every viewer sees it, and as its own player sees it, with their advances. */
    private record RowLine(Component normal, int normalWidth, Component own, int ownWidth) {
    }

    private record Sidebar(Scoreboard previous, Scoreboard board, Objective objective, List<Component> shown) {
    }

    /** Rankings up to this size are shown whole; longer ones show this many minus one rows and a count. */
    private static final int MAX_ROWS = 6;
    /** Sidebar lines sort by score, so line 0 gets the highest. */
    private static final int TOP_SCORE = 15;
    private static final int LOW_SECONDS = 10;
    private static final int METRIC_GAP = 3;
    private static final int HEAD_GAP = 3;
    private static final int MIN_RULE = 20;
    private static final int CACHE_LIMIT = 512;
    private static final Component SPACER = Component.empty();

    /** Compressed view entry of the sidebar ranking. */
    public sealed interface RankEntry permits RankEntry.PlayerRow, RankEntry.Hidden {
        record PlayerRow(int index, Row row) implements RankEntry {}
        record Hidden(int count) implements RankEntry {}
    }

    private final MatchScope scope;
    private final MessageService messages;
    private final String displayName;
    private final Map<UUID, Sidebar> sidebars = new HashMap<>();
    /** Parsed lines by message key and placeholders: most of them repeat for every viewer and second. */
    private final Map<List<String>, Component> parsed = new HashMap<>();
    private List<Row> rows = List.of();
    private List<RowLine> rowLines = List.of();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private int shownSeconds = -1;
    private int titleWidth;

    private MatchHud(MatchScope scope, String displayName) {
        this.scope = scope;
        this.messages = scope.messages();
        this.displayName = displayName;
    }

    /** Sidebar, boss bar and teams; collision and name tags follow the scope's {@link MatchRules}. */
    public static MatchHud attach(MatchScope scope, String displayName) {
        MatchRules rules = scope.rules();
        MatchHud hud = new MatchHud(scope, displayName);
        Component title = hud.messages.get("minigame.side-title");
        hud.titleWidth = hud.messages.width(title);
        List<Player> players = scope.onlinePlayers();
        for (Player player : players) {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = board.registerNewObjective("mcparty", Criteria.DUMMY, title);
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            objective.numberFormat(NumberFormat.blank());
            // One team: its members see each other translucent when invisible, as ghosts and faded racers are.
            // The client also predicts pushing from the teams on its own scoreboard
            Team team = board.registerNewTeam("match");
            team.setCanSeeFriendlyInvisibles(true);
            for (Player member : players) {
                team.addEntry(member.getName());
            }
            Team marked = board.registerNewTeam("marked");
            marked.color(NamedTextColor.RED);
            // A marked player moves teams, so both carry the match's options
            for (Team each : List.of(team, marked)) {
                if (!rules.collision()) {
                    each.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
                }
                if (!rules.nameTags()) {
                    each.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
                }
            }
            hud.sidebars.put(
                    player.getUniqueId(),
                    new Sidebar(player.getScoreboard(), board, objective, new ArrayList<>())
            );
            player.setScoreboard(board);
        }
        scope.onDetach(hud::remove);
        scope.onClose(hud::removeAll);
        hud.render();
        return hud;
    }

    /** A red name and a red outline for a glowing player, on every scoreboard. */
    public void mark(Player player, boolean marked) {
        for (Sidebar sidebar : sidebars.values()) {
            sidebar.board().getTeam(marked ? "marked" : "match").addEntry(player.getName());
        }
    }

    /** Sidebar clock. Cheap to call every tick: only a new second is sent. */
    public void clock(int ticksLeft) {
        int seconds = Math.max(0, (ticksLeft + 19) / 20);
        if (seconds != shownSeconds) {
            shownSeconds = seconds;
            render();
            if (seconds > 0 && seconds <= LOW_SECONDS) {
                scope.sounds().play(scope.onlinePlayers(), seconds <= 3 ? Sfx.MINIGAME_CLOCK_LAST : Sfx.MINIGAME_CLOCK);
            }
        }
    }

    /** The same boss bar for everyone. Unchanged values send nothing. */
    public void bar(Component label, float progress, BossBar.Color color) {
        for (Player player : scope.onlinePlayers()) {
            bar(player, label, progress, color);
        }
    }

    public void bar(Player player, Component label, float progress, BossBar.Color color) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(label, progress, color, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            player.showBossBar(bar);
            return;
        }
        bar.name(label);
        bar.progress(progress);
        bar.color(color);
    }

    /** Takes the boss bar away until the next {@link #bar}. */
    public void clearBar() {
        for (Player player : scope.onlinePlayers()) {
            clearBar(player);
        }
    }

    public void clearBar(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
    }

    /** Ranking rows, best first. */
    public void rows(List<Row> ranked) {
        rows = List.copyOf(ranked);
        int column = 0;
        for (Row row : rows) {
            if (!row.out()) {
                column = Math.max(column, messages.width(row.metric()));
            }
        }
        if (column > 0) {
            column += METRIC_GAP;
        }
        List<RowLine> lines = new ArrayList<>(rows.size());
        for (Row row : rows) {
            lines.add(rowLine(row, column));
        }
        rowLines = lines;
        render();
    }

    /** Alive list for elimination games: no metric, eliminated players struck through. */
    public void rows(EliminationTracker tracker) {
        List<UUID> standing = tracker.standing();
        int alive = tracker.aliveCount();
        List<Row> ranked = new ArrayList<>(standing.size());
        for (int i = 0; i < standing.size(); i++) {
            boolean out = i >= alive;
            ranked.add(new Row(standing.get(i), Component.empty(), out ? i + 1 : 0, out));
        }
        rows(ranked);
    }

    /** Points games: score as the metric, players who left struck through. */
    public void rows(ScoreTracker scores) {
        rows(scores.ranked(), id -> Integer.toString(scores.score(id)), id -> !scores.isActive(id));
    }

    /** A full ranking, best first, with each player's metric and whether they are out. */
    public void rows(List<UUID> standing, Function<UUID, String> metric, Predicate<UUID> out) {
        List<Row> ranked = new ArrayList<>(standing.size());
        for (int i = 0; i < standing.size(); i++) {
            UUID id = standing.get(i);
            ranked.add(new Row(id, Component.text(metric.apply(id)), i + 1, out.test(id)));
        }
        rows(ranked);
    }

    private void render() {
        List<Component> top = new ArrayList<>();
        top.add(line("minigame.side-pill-game"));
        top.add(line("minigame.side-game", "name", displayName));
        if (shownSeconds >= 0) {
            top.add(SPACER);
            top.add(line("minigame.side-pill-time"));
            top.add(line(shownSeconds <= LOW_SECONDS ? "minigame.side-time-low" : "minigame.side-time",
                    "time", clockText(shownSeconds)));
        }
        int topWidth = titleWidth;
        for (Component line : top) {
            topWidth = Math.max(topWidth, messages.width(line));
        }
        int alive = 0;
        for (Row row : rows) {
            if (!row.out()) {
                alive++;
            }
        }
        for (Player player : scope.onlinePlayers()) {
            Sidebar sidebar = sidebars.get(player.getUniqueId());
            if (sidebar != null) {
                show(sidebar, lines(player.getUniqueId(), top, topWidth, alive));
            }
        }
    }

    /** {@code message} is a message key followed by placeholder names and values. */
    private Component line(String... message) {
        List<String> key = List.of(message);
        Component cached = parsed.get(key);
        if (cached != null) {
            return cached;
        }
        if (parsed.size() >= CACHE_LIMIT) {
            parsed.clear();
        }
        TagResolver[] placeholders = new TagResolver[message.length / 2];
        for (int i = 0; i < placeholders.length; i++) {
            placeholders[i] = MessageService.ph(message[i * 2 + 1], message[i * 2 + 2]);
        }
        Component line = messages.get(message[0], placeholders);
        parsed.put(key, line);
        return line;
    }

    private List<Component> lines(UUID viewer, List<Component> top, int topWidth, int alive) {
        List<Component> lines = new ArrayList<>(TOP_SCORE);
        lines.add(SPACER);
        lines.addAll(top);
        int widest = topWidth;
        if (!rows.isEmpty()) {
            int own = -1;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).playerId().equals(viewer)) {
                    own = i;
                    break;
                }
            }
            String total = Integer.toString(rows.size());
            Component standing = own >= 0 && rows.get(own).place() > 0
                    ? line("minigame.side-place", "place", Integer.toString(rows.get(own).place()), "total", total)
                    : line("minigame.side-alive", "alive", Integer.toString(alive), "total", total);
            lines.add(SPACER);
            lines.add(standing);
            widest = Math.max(widest, messages.width(standing));
            for (RankEntry entry : compressRanking(rows, viewer)) {
                switch (entry) {
                    case RankEntry.PlayerRow shown -> {
                        RowLine row = rowLines.get(shown.index());
                        boolean self = shown.index() == own;
                        lines.add(self ? row.own() : row.normal());
                        widest = Math.max(widest, self ? row.ownWidth() : row.normalWidth());
                    }
                    case RankEntry.Hidden hidden -> {
                        Component more = line("minigame.side-more", "count", Integer.toString(hidden.count()));
                        lines.add(more);
                        widest = Math.max(widest, messages.width(more));
                    }
                }
            }
        }
        lines.set(0, messages.rule(Math.max(MIN_RULE, widest - 1)));
        return lines;
    }

    /**
     * Rows to show of a ranking, best first: all of up to six; past that the top five, or the top four and the
     * viewer when they are lower, then the count of the others.
     */
    public static List<RankEntry> compressRanking(List<Row> rows, UUID viewer) {
        int size = rows.size();
        List<RankEntry> entries = new ArrayList<>(Math.min(size, MAX_ROWS));
        if (size <= MAX_ROWS) {
            for (int i = 0; i < size; i++) {
                entries.add(new RankEntry.PlayerRow(i, rows.get(i)));
            }
            return entries;
        }
        int own = -1;
        for (int i = 0; i < size; i++) {
            if (rows.get(i).playerId().equals(viewer)) {
                own = i;
                break;
            }
        }
        int shown = MAX_ROWS - 1;
        int top = own >= shown ? shown - 1 : shown;
        for (int i = 0; i < top; i++) {
            entries.add(new RankEntry.PlayerRow(i, rows.get(i)));
        }
        if (top < shown) {
            entries.add(new RankEntry.PlayerRow(own, rows.get(own)));
        }
        entries.add(new RankEntry.Hidden(size - shown));
        return entries;
    }

    /** Metric (left column of {@code column} px), head, name; eliminated players keep an empty column. */
    private RowLine rowLine(Row row, int column) {
        String player = scope.name(row.playerId());
        Component metric = row.out() ? Component.empty() : row.metric();
        int metricWidth = messages.width(metric);
        Component pad = column == 0 ? Component.empty() : messages.space(column - metricWidth);
        Component head = Component.textOfChildren(
                Component.object(ObjectContents.playerHead(row.playerId())).color(NamedTextColor.WHITE),
                messages.space(HEAD_GAP));
        Component normal;
        Component own;
        if (row.out()) {
            normal = Component.textOfChildren(pad, head, line("minigame.side-row-out", "player", player));
            own = normal;
        } else {
            normal = Component.textOfChildren(metricWidth == 0 ? Component.empty()
                    : messages.get("minigame.side-metric", MessageService.ph("metric", metric)), pad, head,
                    line("minigame.side-row", "player", player));
            own = Component.textOfChildren(metricWidth == 0 ? Component.empty()
                    : messages.get("minigame.side-metric-self", MessageService.ph("metric", metric)), pad, head,
                    line("minigame.side-row-self", "player", player));
        }
        int normalWidth = messages.width(normal);
        return new RowLine(normal, normalWidth, own, own == normal ? normalWidth : messages.width(own));
    }

    /** Only lines that changed are sent again. */
    private static void show(Sidebar sidebar, List<Component> lines) {
        List<Component> shown = sidebar.shown();
        for (int i = 0; i < lines.size(); i++) {
            if (i < shown.size() && shown.get(i).equals(lines.get(i))) {
                continue;
            }
            Score score = sidebar.objective().getScore(entry(i));
            score.setScore(TOP_SCORE - i);
            score.customName(lines.get(i));
        }
        for (int i = lines.size(); i < shown.size(); i++) {
            sidebar.board().resetScores(entry(i));
        }
        shown.clear();
        shown.addAll(lines);
    }

    private static String entry(int line) {
        return "line" + line;
    }

    /** "1 phút 31 giây" / "49 giây", from {@code minigame.clock-long} and {@code minigame.clock-short}. */
    private String clockText(int seconds) {
        String text = seconds >= 60
                ? messages.raw("minigame.clock-long", "<minutes> phút <seconds> giây")
                        .replace("<minutes>", Integer.toString(seconds / 60))
                : messages.raw("minigame.clock-short", "<seconds> giây");
        return text.replace("<seconds>", Integer.toString(seconds % 60));
    }

    private void remove(Player player) {
        Sidebar sidebar = sidebars.remove(player.getUniqueId());
        if (sidebar == null) {
            return;
        }
        player.setScoreboard(sidebar.previous());
        clearBar(player);
    }

    private void removeAll() {
        for (Player player : scope.onlinePlayers()) {
            remove(player);
        }
    }
}
