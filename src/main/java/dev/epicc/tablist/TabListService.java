package dev.epicc.tablist;

import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.party.PartyInstance;
import dev.epicc.party.PartyManager;
import dev.epicc.party.PartyPlayer;
import dev.epicc.party.PartyState;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Renders the configurable component-based tab list for each viewer. */
public final class TabListService implements Listener {

    private final JavaPlugin plugin;
    private final PluginConfig config;
    private final MessageService messages;
    private final PartyManager parties;
    private BukkitTask refreshTask;
    /** Whether a template shows the online count; if not, joins and quits must not re-render every viewer. */
    private boolean showsOnline;
    private final Map<UUID, UUID> knownParties = new HashMap<>();
    private final Map<UUID, TabState> lastStates = new HashMap<>();
    private final Map<UUID, Component> listNames = new HashMap<>();

    public TabListService(
            JavaPlugin plugin,
            PluginConfig config,
            MessageService messages,
            PartyManager parties
    ) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.parties = parties;
    }

    public void start() {
        stopTask();
        if (!config.tabListEnabled()) {
            return;
        }
        showsOnline = Stream.of(config.tabListHeader(), config.tabListFooter(),
                config.tabListPlayerName(), config.tabListHostPlayerName()).anyMatch(raw -> raw.contains("<online>"));
        refreshTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin,
                this::refreshAll,
                1L,
                config.tabListRefreshTicks()
        );
        refreshMembership();
    }

    public void reload() {
        clearAll();
        start();
    }

    public void refreshAll() {
        if (!config.tabListEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    public void refresh(Player player) {
        if (!config.tabListEnabled() || player == null || !player.isOnline()) {
            return;
        }
        TabState state = state(player);
        // Same inputs render the same text: skip the MiniMessage parse and every packet
        if (state.equals(lastStates.put(player.getUniqueId(), state))) {
            return;
        }
        updatePlayerListName(player, state);
        Component header = component(player, state, config.tabListHeader());
        Component footer = component(player, state, config.tabListFooter());
        player.sendPlayerListHeaderAndFooter(header, footer);
    }

    public void shutdown() {
        stopTask();
        clearAll();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!config.tabListEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, this::refreshMembership);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        knownParties.remove(id);
        lastStates.remove(id);
        listNames.remove(id);
    }

    /** Membership changes affect only edges to the players whose party changed. */
    public void refreshMembership() {
        if (!config.tabListEnabled()) return;
        var online = new ArrayList<>(Bukkit.getOnlinePlayers());
        Set<UUID> present = new HashSet<>();
        for (Player player : online) {
            UUID id = player.getUniqueId();
            UUID party = parties.instanceOf(id).map(PartyInstance::id).orElse(null);
            present.add(id);
            if (!knownParties.containsKey(id) || !Objects.equals(knownParties.get(id), party)) {
                for (Player other : online) {
                    updateVisibility(player, other);
                    if (!player.equals(other)) updateVisibility(other, player);
                }
            }
            knownParties.put(id, party);
        }
        knownParties.keySet().retainAll(present);
        refreshAll();
    }

    /** Every value the tab-list templates can show for one viewer, besides name and UUID. */
    private record TabState(String world, int online, String party, boolean host, boolean playing, int coins, int space,
                            int stars) {
    }

    private TabState state(Player player) {
        UUID id = player.getUniqueId();
        Optional<PartyInstance> party = parties.instanceOf(id);
        Optional<PartyPlayer> member = party.flatMap(instance -> instance.player(id));
        return new TabState(
                player.getWorld().getName(),
                showsOnline ? Bukkit.getOnlinePlayers().size() : 0,
                party.map(PartyInstance::shortId).orElse(""),
                party.filter(instance -> instance.isHost(id)).isPresent(),
                party.filter(instance -> instance.state() == PartyState.PLAYING).isPresent(),
                member.map(PartyPlayer::coins).orElse(0),
                member.map(PartyPlayer::boardIndex).orElse(0),
                member.map(PartyPlayer::stars).orElse(0)
        );
    }

    private Component component(Player viewer, TabState state, String raw) {
        if (raw.isBlank()) {
            return Component.empty();
        }
        // Stars, coins and board space only mean something once the board game runs
        Component board = state.playing()
                ? messages.get("board.tab-status", MessageService.ph("coins", state.coins()),
                        MessageService.ph("space", state.space()), MessageService.ph("stars", state.stars()))
                : Component.empty();
        return messages.render(
                raw,
                MessageService.ph("player", viewer.getName()),
                MessageService.ph("uuid", viewer.getUniqueId().toString()),
                MessageService.ph("world", state.world()),
                MessageService.ph("online", state.online()),
                MessageService.ph("party", state.party()),
                MessageService.ph("coins", state.coins()),
                MessageService.ph("space", state.space()),
                MessageService.ph("stars", state.stars()),
                MessageService.ph("board", board)
        );
    }

    private void updatePlayerListName(Player player, TabState state) {
        String raw = state.host() && !config.tabListHostPlayerName().isBlank()
                ? config.tabListHostPlayerName()
                : config.tabListPlayerName();
        Component name = raw.isBlank() ? null : component(player, state, raw);
        UUID id = player.getUniqueId();
        // A list-name update is sent to every online player, so only real changes go out
        if (listNames.containsKey(id) && Objects.equals(listNames.get(id), name)) {
            return;
        }
        listNames.put(id, name);
        player.playerListName(name);
    }

    private void updateVisibility(Player viewer, Player target) {
        // Minigames hide players from each other, and the server refuses to list a hidden one
        if (!viewer.canSee(target)) {
            return;
        }
        boolean shouldList = target.equals(viewer)
                || !config.tabListPartyOnly()
                || parties.instanceOf(viewer.getUniqueId())
                        .map(instance -> instance.player(target.getUniqueId()).isPresent()).orElse(false);
        if (shouldList) viewer.listPlayer(target);
        else viewer.unlistPlayer(target);
    }

    private void stopTask() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    private void clearAll() {
        knownParties.clear();
        lastStates.clear();
        listNames.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
            player.playerListName(null);
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (player.canSee(target)) {
                    player.listPlayer(target);
                }
            }
        }
    }
}
