package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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
 * The sidebar carries the clock and the ranking, so the boss bar is only for what they cannot say: a fuse, a phase
 * or the state of the hill.
 */
public final class MatchHud {

    /** One ranking line. {@code place} 0 means still tied with the other unplaced players. */
    public record Row(UUID playerId, String metric, int place, boolean out) {
    }

    /** {@code number} is the right-aligned column, empty on every line but the ranking. */
    private record Line(Component text, Component number) {
    }

    private record Sidebar(Scoreboard previous, Scoreboard board, Objective objective, List<Line> shown) {
    }

    private static final int MAX_ROWS = 5;
    /** Sidebar lines sort by score, so line 0 gets the highest. */
    private static final int TOP_SCORE = 15;
    private static final int LOW_SECONDS = 10;
    private static final Line SPACER = new Line(Component.empty(), Component.empty());

    private final MatchScope scope;
    private final MessageService messages;
    private final String displayName;
    private final Map<UUID, Sidebar> sidebars = new HashMap<>();
    /** Lines of the last render by message key and placeholders: most of them repeat for every viewer and second. */
    private Map<List<String>, Component> parsed = Map.of();
    private List<Row> rows = List.of();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private int shownSeconds = -1;

    private MatchHud(MatchScope scope, String displayName) {
        this.scope = scope;
        this.messages = scope.messages();
        this.displayName = displayName;
    }

    /**
     * @param playerCollision false lets players walk through each other (races)
     */
    public static MatchHud attach(MatchScope scope, String displayName, boolean playerCollision) {
        MatchHud hud = new MatchHud(scope, displayName);
        List<Player> players = scope.onlinePlayers();
        for (Player player : players) {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = board.registerNewObjective(
                    "mcparty", Criteria.DUMMY, hud.messages.get("minigame.side-title")
            );
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            // One team: its members see each other translucent when invisible, as ghosts and faded racers are.
            // The client also predicts pushing from the teams on its own scoreboard
            Team team = board.registerNewTeam("match");
            team.setCanSeeFriendlyInvisibles(true);
            if (!playerCollision) {
                team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
            }
            for (Player member : players) {
                team.addEntry(member.getName());
            }
            board.registerNewTeam("marked").color(NamedTextColor.RED);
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
        render();
    }

    /** Alive list for elimination games: no metric, eliminated players struck through. */
    public void rows(EliminationTracker tracker) {
        List<UUID> standing = tracker.standing();
        int alive = tracker.aliveCount();
        List<Row> ranked = new ArrayList<>(standing.size());
        for (int i = 0; i < standing.size(); i++) {
            boolean out = i >= alive;
            ranked.add(new Row(standing.get(i), "", out ? i + 1 : 0, out));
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
            ranked.add(new Row(id, metric.apply(id), i + 1, out.test(id)));
        }
        rows(ranked);
    }

    private void render() {
        Map<List<String>, Component> used = new HashMap<>();
        for (Player player : scope.onlinePlayers()) {
            Sidebar sidebar = sidebars.get(player.getUniqueId());
            if (sidebar != null) {
                show(sidebar, lines(player.getUniqueId(), used));
            }
        }
        parsed = used;
    }

    /** {@code message} is a message key followed by placeholder names and values. */
    private Component line(Map<List<String>, Component> used, String... message) {
        return used.computeIfAbsent(List.of(message), key -> {
            Component last = parsed.get(key);
            if (last != null) {
                return last;
            }
            TagResolver[] placeholders = new TagResolver[message.length / 2];
            for (int i = 0; i < placeholders.length; i++) {
                placeholders[i] = MessageService.ph(message[i * 2 + 1], message[i * 2 + 2]);
            }
            return messages.get(message[0], placeholders);
        });
    }

    private List<Line> lines(UUID viewer, Map<List<String>, Component> used) {
        List<Line> lines = new ArrayList<>();
        lines.add(SPACER);
        lines.add(text(line(used, "minigame.side-game", "name", displayName)));
        if (shownSeconds >= 0) {
            lines.add(text(line(used, shownSeconds <= LOW_SECONDS ? "minigame.side-time-low" : "minigame.side-time",
                    "time", clockText(shownSeconds))));
        }
        if (rows.isEmpty()) {
            return lines;
        }

        int own = -1;
        int alive = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).playerId().equals(viewer)) {
                own = i;
            }
            if (!rows.get(i).out()) {
                alive++;
            }
        }
        String total = Integer.toString(rows.size());
        lines.add(text(own >= 0 && rows.get(own).place() > 0
                ? line(used, "minigame.side-place", "place", Integer.toString(rows.get(own).place()), "total", total)
                : line(used, "minigame.side-alive", "alive", Integer.toString(alive), "total", total)));
        lines.add(SPACER);

        int shown = Math.min(MAX_ROWS, rows.size());
        for (int i = 0; i < shown; i++) {
            // The viewer's own row is always visible: it takes the last slot when ranked lower
            int index = i == shown - 1 && own >= shown ? own : i;
            lines.add(rowLine(rows.get(index), index == own, used));
        }
        if (rows.size() > shown) {
            lines.add(text(line(used, "minigame.side-more", "count", Integer.toString(rows.size() - shown))));
        }
        return lines;
    }

    private static Line text(Component text) {
        return new Line(text, Component.empty());
    }

    private Line rowLine(Row row, boolean own, Map<List<String>, Component> used) {
        String player = scope.name(row.playerId());
        if (row.out()) {
            return new Line(line(used, "minigame.side-row-out", "player", player),
                    line(used, "minigame.side-metric-out"));
        }
        Component metric = row.metric().isEmpty() ? Component.empty()
                : line(used, own ? "minigame.side-metric-self" : "minigame.side-metric", "metric", row.metric());
        Component name = line(used, own ? "minigame.side-row-self" : "minigame.side-row", "player", player);
        if (row.place() == 0) {
            return new Line(name, metric);
        }
        Component rank = row.place() <= 3 ? line(used, "minigame.side-rank-" + row.place())
                : line(used, "minigame.side-rank", "place", Integer.toString(row.place()));
        return new Line(Component.textOfChildren(rank, Component.space(), name), metric);
    }

    /** Only lines that changed are sent again. */
    private static void show(Sidebar sidebar, List<Line> lines) {
        List<Line> shown = sidebar.shown();
        for (int i = 0; i < lines.size(); i++) {
            if (i < shown.size() && shown.get(i).equals(lines.get(i))) {
                continue;
            }
            Score score = sidebar.objective().getScore(entry(i));
            score.setScore(TOP_SCORE - i);
            score.customName(lines.get(i).text());
            score.numberFormat(NumberFormat.fixed(lines.get(i).number()));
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

    private static String clockText(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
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
