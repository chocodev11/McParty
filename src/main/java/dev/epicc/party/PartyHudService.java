package dev.epicc.party;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.lobby.parkour.ParkourLeaderboardEntry;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Owns per-player sidebars in waiting lobbies and on the party board: small-font pills over values, under a
 * gold rule as wide as the box. A viewer's sidebar is rebuilt only when the data it shows changed. Pauses
 * updates for parties currently in a minigame so {@code MatchHud} can temporarily take over and seamlessly
 * restore the board sidebar afterward.
 */
public final class PartyHudService {

    private static final int TOP_SCORE = 15;
    private static final int MIN_RULE = 20;
    private static final Component SPACER = Component.empty();

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final BotService bots;
    private final LobbyParkourService lobbyParkour;
    private final Function<UUID, Optional<PartyInstance>> partyLookup;
    private final Supplier<String> defaultMapLookup;

    private final Map<UUID, ViewerSidebar> viewers = new HashMap<>();
    private final Set<UUID> minigameActiveParties = new HashSet<>();
    private BukkitTask tickTask;
    private int titleWidth;

    public PartyHudService(
            JavaPlugin plugin,
            MessageService messages,
            BotService bots,
            LobbyParkourService lobbyParkour,
            Function<UUID, Optional<PartyInstance>> partyLookup,
            Supplier<String> defaultMapLookup
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.bots = bots;
        this.lobbyParkour = lobbyParkour;
        this.partyLookup = partyLookup;
        this.defaultMapLookup = defaultMapLookup == null ? () -> "Party Board" : defaultMapLookup;
        this.titleWidth = messages.width(messages.get("hud.title"));
        this.tickTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickAll, 10L, 10L);
    }

    public void setMinigameActive(UUID partyId, boolean active) {
        if (active) {
            minigameActiveParties.add(partyId);
        } else {
            minigameActiveParties.remove(partyId);
        }
    }

    public void clearParty(UUID partyId) {
        minigameActiveParties.remove(partyId);
    }

    /** Hides or shows the board sidebar of every member, keeping its lines (the round recap fills the screen). */
    public void showSidebar(PartyInstance instance, boolean shown) {
        for (PartyPlayer member : instance.players()) {
            ViewerSidebar sidebar = viewers.get(member.uuid());
            if (sidebar != null) {
                sidebar.objective.setDisplaySlot(shown ? DisplaySlot.SIDEBAR : null);
            }
        }
    }

    public void refresh(PartyInstance instance) {
        if (instance == null || instance.state() == PartyState.CLEANUP) {
            return;
        }
        if (minigameActiveParties.contains(instance.id())) {
            return;
        }
        for (PartyPlayer member : instance.players()) {
            UUID id = member.uuid();
            if (bots.isBot(id)) {
                continue;
            }
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || !player.isOnline()) {
                continue;
            }
            render(player, instance);
        }
    }

    public void detach(Player player) {
        if (player == null) {
            return;
        }
        ViewerSidebar sidebar = viewers.remove(player.getUniqueId());
        if (sidebar == null) {
            return;
        }
        if (player.isOnline() && player.getScoreboard() == sidebar.board) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        try {
            sidebar.objective.unregister();
        } catch (IllegalStateException ignored) {
            // Objective already unregistered when scoreboard was discarded
        }
    }

    public void reload() {
        Component title = messages.get("hud.title");
        titleWidth = messages.width(title);
        for (ViewerSidebar sidebar : viewers.values()) {
            sidebar.objective.displayName(title);
            sidebar.shown.clear();
            sidebar.lastView = null;
        }
        tickAll();
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        for (UUID id : new ArrayList<>(viewers.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                detach(player);
            } else {
                ViewerSidebar sidebar = viewers.remove(id);
                if (sidebar != null) {
                    try {
                        sidebar.objective.unregister();
                    } catch (IllegalStateException ignored) {
                    }
                }
            }
        }
        minigameActiveParties.clear();
    }

    private void tickAll() {
        for (UUID id : new ArrayList<>(viewers.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || !player.isOnline()) {
                viewers.remove(id);
                continue;
            }
            Optional<PartyInstance> opt = partyLookup.apply(id);
            if (opt.isEmpty() || opt.get().state() == PartyState.CLEANUP) {
                detach(player);
                continue;
            }
            PartyInstance instance = opt.get();
            if (minigameActiveParties.contains(instance.id())) {
                continue;
            }
            render(player, instance);
        }
    }

    private void render(Player player, PartyInstance instance) {
        ViewerSidebar sidebar = viewers.computeIfAbsent(player.getUniqueId(), unused -> createSidebar());
        if (player.getScoreboard() != sidebar.board) {
            player.setScoreboard(sidebar.board);
        }
        View view = switch (instance.state()) {
            case WAITING, STARTING -> lobbyView(player.getUniqueId(), instance);
            case PLAYING, ENDING -> boardView(player.getUniqueId(), instance);
            case CLEANUP -> null;
        };
        if (view == null || view.equals(sidebar.lastView)) {
            return;
        }
        sidebar.lastView = view;
        // Everyone, not just the viewer: the client sorts the tab list by team
        for (PartyPlayer member : instance.players()) {
            if (!sidebar.team.hasEntry(member.name())) {
                sidebar.team.addEntry(member.name());
            }
        }
        List<Component> lines = switch (view) {
            case LobbyView lobby -> lobbyLines(lobby);
            case BoardView board -> boardLines(board);
        };
        applyLines(sidebar, withRule(lines));
    }

    private ViewerSidebar createSidebar() {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("mcparty_hud", Criteria.DUMMY, messages.get("hud.title"));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        // The client predicts pushing from its own scoreboard: nobody shoves a runner off the parkour or the board
        Team team = board.registerNewTeam("party");
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        team.setCanSeeFriendlyInvisibles(false);
        return new ViewerSidebar(board, objective, team);
    }

    /** Puts a rule as wide as the widest line (or the title) on top. */
    private List<Component> withRule(List<Component> lines) {
        int widest = titleWidth;
        for (Component line : lines) {
            widest = Math.max(widest, messages.width(line));
        }
        List<Component> withRule = new ArrayList<>(lines.size() + 1);
        withRule.add(messages.rule(Math.max(MIN_RULE, widest - 1)));
        withRule.addAll(lines);
        return withRule;
    }

    private LobbyView lobbyView(UUID viewerId, PartyInstance instance) {
        String parkourKey;
        long parkourMs = 0L;
        OptionalLong elapsed = lobbyParkour.elapsedMs(viewerId);
        OptionalLong best = lobbyParkour.cachedBestMs(viewerId);
        List<ParkourLeaderboardEntry> top = lobbyParkour.cachedTop();
        if (elapsed.isPresent()) {
            parkourKey = "hud.lobby-parkour-running";
            parkourMs = elapsed.getAsLong();
        } else if (best.isPresent()) {
            parkourKey = "hud.lobby-parkour-best";
            parkourMs = best.getAsLong();
        } else if (!top.isEmpty()) {
            parkourKey = "hud.lobby-top1-value";
            parkourMs = top.getFirst().bestTimeMs();
        } else {
            parkourKey = "hud.lobby-parkour-none";
        }
        return new LobbyView(formatMapName(resolveMapId(instance)), instance.playerCount(),
                instance.settings().maxPlayers(), instance.shortId(), parkourKey,
                LobbyParkourService.formatTime(parkourMs));
    }

    private List<Component> lobbyLines(LobbyView view) {
        List<Component> lines = new ArrayList<>();
        lines.add(messages.get("hud.pill-map"));
        lines.add(messages.get("hud.lobby-map-value", "map", view.map()));
        lines.add(SPACER);
        lines.add(Component.textOfChildren(messages.get("hud.pill-players"), Component.space(),
                messages.get("hud.lobby-players-value",
                        "count", Integer.toString(view.count()), "max", Integer.toString(view.max()))));
        lines.add(SPACER);
        lines.add(messages.get("hud.pill-parkour"));
        lines.add(messages.get(view.parkourKey(), "time", view.parkourTime()));
        lines.add(SPACER);
        lines.add(messages.get("hud.lobby-room-line", "id", view.room()));
        return lines;
    }

    private BoardView boardView(UUID viewerId, PartyInstance instance) {
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        ranked.sort(PartyPlayer.STANDING);
        int rank = 1;
        PartyPlayer self = null;
        for (int i = 0; i < ranked.size(); i++) {
            if (ranked.get(i).uuid().equals(viewerId)) {
                rank = i + 1;
                self = ranked.get(i);
                break;
            }
        }
        int maxRounds = instance.settings().maxRounds();
        int round = instance.round() + 1;
        if (maxRounds > 0) {
            round = Math.min(round, maxRounds);
        }
        int lastSpace = instance.slot() != null && !instance.slot().path().isEmpty()
                ? instance.slot().path().size() - 1
                : 0;
        return new BoardView(self == null ? 0 : self.boardIndex(), lastSpace, rank,
                self == null ? 0 : self.stars(), self == null ? 0 : self.coins(),
                round, maxRounds, instance.starSpace(), instance.starPrice());
    }

    private List<Component> boardLines(BoardView view) {
        List<Component> lines = new ArrayList<>();
        lines.add(messages.get("hud.pill-space"));
        lines.add(messages.get("hud.board-space-value",
                "space", Integer.toString(view.space()), "total", Integer.toString(view.total())));
        lines.add(SPACER);
        lines.add(Component.textOfChildren(messages.get("hud.pill-rank"), Component.space(),
                messages.get("hud.board-rank-value", "place", Integer.toString(view.rank()))));
        lines.add(SPACER);
        lines.add(messages.get("hud.pill-coins"));
        lines.add(messages.get("hud.board-wealth-value",
                "stars", Integer.toString(view.stars()), "coins", Integer.toString(view.coins())));
        if (view.starSpace() < 0 && view.maxRounds() <= 0) {
            return lines;
        }
        lines.add(SPACER);
        if (view.starSpace() >= 0) {
            lines.add(messages.get("hud.board-star-line",
                    "space", Integer.toString(view.starSpace()), "price", Integer.toString(view.starPrice())));
        }
        if (view.maxRounds() > 0) {
            lines.add(messages.get("hud.board-round", "round", view.round() + "/" + view.maxRounds()));
        }
        return lines;
    }

    private String resolveMapId(PartyInstance instance) {
        if (instance.slot() != null) {
            String tpl = instance.slot().slimeTemplate();
            if (tpl != null && !tpl.isBlank()) {
                return tpl;
            }
            return instance.slot().id();
        }
        String def = defaultMapLookup.get();
        return def == null || def.isBlank() ? "party_board" : def;
    }

    private static String formatMapName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Party Board";
        }
        String[] parts = raw.trim().replace('-', '_').split("_+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.isEmpty() ? raw : sb.toString();
    }

    private static void applyLines(ViewerSidebar sidebar, List<Component> lines) {
        int limit = Math.min(lines.size(), TOP_SCORE);
        List<Component> shown = sidebar.shown;
        for (int i = 0; i < limit; i++) {
            Component line = lines.get(i);
            if (i < shown.size() && line.equals(shown.get(i))) {
                continue;
            }
            Score score = sidebar.objective.getScore(entry(i));
            score.setScore(TOP_SCORE - i);
            score.customName(line);
            score.numberFormat(NumberFormat.blank());
        }
        for (int i = limit; i < shown.size(); i++) {
            sidebar.board.resetScores(entry(i));
        }
        shown.clear();
        shown.addAll(lines.subList(0, limit));
    }

    private static String entry(int index) {
        return "mcparty_h_" + index;
    }

    /** Everything a sidebar shows; equal views draw equal lines. */
    private sealed interface View permits LobbyView, BoardView {}

    private record LobbyView(String map, int count, int max, String room, String parkourKey, String parkourTime)
            implements View {}

    private record BoardView(int space, int total, int rank, int stars, int coins, int round, int maxRounds,
                             int starSpace, int starPrice) implements View {}

    private static final class ViewerSidebar {
        private final Scoreboard board;
        private final Objective objective;
        private final Team team;
        private final List<Component> shown = new ArrayList<>();
        private View lastView;

        private ViewerSidebar(Scoreboard board, Objective objective, Team team) {
            this.board = board;
            this.objective = objective;
            this.team = team;
        }
    }
}
