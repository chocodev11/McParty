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
 * Owns per-player sidebars in waiting lobbies and on the party board using Cytooxien-style
 * pixel pill headers. Pauses updates for parties currently in a minigame so {@code MatchHud}
 * can temporarily take over and seamlessly restore the board sidebar afterward.
 */
public final class PartyHudService {

    private static final int TOP_SCORE = 15;
    private static final Line SPACER = new Line(Component.empty(), Component.empty());

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final BotService bots;
    private final LobbyParkourService lobbyParkour;
    private final Function<UUID, Optional<PartyInstance>> partyLookup;
    private final Supplier<String> defaultMapLookup;

    private final Map<UUID, ViewerSidebar> viewers = new HashMap<>();
    private final Set<UUID> minigameActiveParties = new HashSet<>();
    private BukkitTask tickTask;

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
        if (player.isOnline() && player.getScoreboard() == sidebar.board()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        try {
            sidebar.objective().unregister();
        } catch (IllegalStateException ignored) {
            // Objective already unregistered when scoreboard was discarded
        }
    }

    public void reload() {
        Component title = messages.get("hud.title");
        for (ViewerSidebar sidebar : viewers.values()) {
            sidebar.objective().displayName(title);
            sidebar.shown().clear();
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
                        sidebar.objective().unregister();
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
        if (player.getScoreboard() != sidebar.board()) {
            player.setScoreboard(sidebar.board());
        }
        List<Line> lines = switch (instance.state()) {
            case WAITING, STARTING -> buildLobbyLines(player.getUniqueId(), instance);
            case PLAYING, ENDING -> buildBoardLines(player.getUniqueId(), instance);
            case CLEANUP -> List.of();
        };
        applyLines(sidebar, lines);
    }

    private ViewerSidebar createSidebar() {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("mcparty_hud", Criteria.DUMMY, messages.get("hud.title"));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        return new ViewerSidebar(board, objective, new ArrayList<>());
    }

    private List<Line> buildLobbyLines(UUID viewerId, PartyInstance instance) {
        List<Line> lines = new ArrayList<>();
        lines.add(SPACER);
        lines.add(plain(messages.get("hud.pill-map")));
        lines.add(plain(messages.get("hud.lobby-map-value", "map", formatMapName(resolveMapId(instance)))));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-players")));
        lines.add(plain(messages.get(
                "hud.lobby-players-value",
                "count", Integer.toString(instance.playerCount()),
                "max", Integer.toString(instance.settings().maxPlayers())
        )));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-room")));
        lines.add(plain(messages.get("hud.lobby-room-value", "id", instance.shortId())));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-parkour")));
        Component parkourVal;
        OptionalLong elapsed = lobbyParkour.elapsedMs(viewerId);
        if (elapsed.isPresent()) {
            parkourVal = messages.get(
                    "hud.lobby-parkour-running",
                    "time", LobbyParkourService.formatTime(elapsed.getAsLong())
            );
        } else {
            OptionalLong best = lobbyParkour.cachedBestMs(viewerId);
            if (best.isPresent()) {
                parkourVal = messages.get(
                        "hud.lobby-parkour-best",
                        "time", LobbyParkourService.formatTime(best.getAsLong())
                );
            } else {
                List<ParkourLeaderboardEntry> top = lobbyParkour.cachedTop();
                parkourVal = top.isEmpty()
                        ? messages.get("hud.lobby-parkour-none")
                        : messages.get("hud.lobby-top1-value",
                                "time", LobbyParkourService.formatTime(top.getFirst().bestTimeMs()));
            }
        }
        lines.add(plain(parkourVal));
        return lines;
    }

    private List<Line> buildBoardLines(UUID viewerId, PartyInstance instance) {
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        ranked.sort(PartyPlayer.STANDING);

        int viewerRank = 1;
        PartyPlayer self = null;
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer candidate = ranked.get(i);
            if (candidate.uuid().equals(viewerId)) {
                viewerRank = i + 1;
                self = candidate;
                break;
            }
        }

        int maxRounds = instance.settings().maxRounds();
        int activeRound = instance.round() + 1;
        if (maxRounds > 0) {
            activeRound = Math.min(activeRound, maxRounds);
        }
        String roundText = maxRounds > 0 ? activeRound + "/" + maxRounds : Integer.toString(activeRound);
        int lastSpaceIndex = instance.slot() != null && !instance.slot().path().isEmpty()
                ? instance.slot().path().size() - 1
                : 0;

        List<Line> lines = new ArrayList<>();
        lines.add(SPACER);
        lines.add(plain(messages.get("hud.pill-space")));
        lines.add(plain(self == null
                ? messages.get("hud.board-space-value", "space", "0", "total", Integer.toString(lastSpaceIndex))
                : messages.get(
                        "hud.board-space-value",
                        "space", Integer.toString(self.boardIndex()),
                        "total", Integer.toString(lastSpaceIndex)
                )));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-rank")));
        lines.add(plain(messages.get("hud.board-rank-value", "place", Integer.toString(viewerRank))));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-stars")));
        lines.add(plain(messages.get(
                "hud.board-stars-value",
                "stars", Integer.toString(self != null ? self.stars() : 0)
        )));
        lines.add(SPACER);

        lines.add(plain(messages.get("hud.pill-coins")));
        lines.add(plain(messages.get(
                "hud.board-coins-value",
                "coins", Integer.toString(self != null ? self.coins() : 0)
        )));

        if (maxRounds > 0) {
            lines.add(SPACER);
            lines.add(plain(messages.get("hud.pill-round")));
            lines.add(plain(messages.get("hud.board-round", "round", roundText)));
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

    private static Line plain(Component text) {
        return new Line(text, Component.empty());
    }

    private static void applyLines(ViewerSidebar sidebar, List<Line> lines) {
        int limit = Math.min(lines.size(), TOP_SCORE);
        List<Line> shown = sidebar.shown();
        for (int i = 0; i < limit; i++) {
            Line line = lines.get(i);
            if (i < shown.size() && line.equals(shown.get(i))) {
                continue;
            }
            Score score = sidebar.objective().getScore(entry(i));
            score.setScore(TOP_SCORE - i);
            score.customName(line.text());
            if (Component.empty().equals(line.number())) {
                score.numberFormat(NumberFormat.blank());
            } else {
                score.numberFormat(NumberFormat.fixed(line.number()));
            }
        }
        for (int i = limit; i < shown.size(); i++) {
            sidebar.board().resetScores(entry(i));
        }
        shown.clear();
        for (int i = 0; i < limit; i++) {
            shown.add(lines.get(i));
        }
    }

    private static String entry(int index) {
        return "mcparty_h_" + index;
    }

    private record Line(Component text, Component number) {}

    private record ViewerSidebar(Scoreboard board, Objective objective, List<Line> shown) {}
}
