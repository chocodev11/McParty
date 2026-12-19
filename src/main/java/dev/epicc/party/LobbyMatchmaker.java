package dev.epicc.party;

import dev.epicc.config.MessageService;
import dev.epicc.bot.BotService;
import dev.epicc.config.PluginConfig;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.hologram.HologramService;
import dev.epicc.player.PlayerSessionService;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.slime.SlimeWorldService;
import org.bukkit.Location;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class LobbyMatchmaker implements Listener {

    private static final double LOBBY_FALL_Y = 30.0;

    private final JavaPlugin plugin;
    private final PartyManager partyManager;
    private final PluginConfig config;
    private final MessageService messages;
    private final SlimeWorldService slime;
    private final PlayerSessionService sessions;
    private final LobbyParkourService lobbyParkour;
    private final HologramService holograms;
    private final BotService bots;
    private final ConcurrentHashMap<UUID, String> lobbyWorlds = new ConcurrentHashMap<>();

    public LobbyMatchmaker(
            JavaPlugin plugin,
            PartyManager partyManager,
            PluginConfig config,
            MessageService messages,
            SlimeWorldService slime,
            PlayerSessionService sessions,
            LobbyParkourService lobbyParkour,
            HologramService holograms,
            BotService bots
    ) {
        this.plugin = plugin;
        this.partyManager = partyManager;
        this.config = config;
        this.messages = messages;
        this.slime = slime;
        this.sessions = sessions;
        this.lobbyParkour = lobbyParkour;
        this.holograms = holograms;
        this.bots = bots;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (bots.isBot(player)) {
            return;
        }
        preparePlayer(player);
        lobbyParkour.loadPersonalBest(player.getUniqueId());

        if (sessions.isInParty(player.getUniqueId())) {
            // Player is already in a party (e.g. rejoining after disconnect)
            Optional<PartyInstance> opt = partyManager.instanceOf(player.getUniqueId());
            if (opt.isPresent()) {
                PartyInstance instance = opt.get();
                if (instance.state() == PartyState.WAITING) {
                    teleportToLobby(player, instance.id());
                    partyManager.refreshLobbyQueue(instance);
                }
            }
            return;
        }

        joinOrCreateMatchmade(player);
    }

    private void joinOrCreateMatchmade(Player player) {
        // 1. Try to find an open WAITING party
        for (PartyInstance instance : partyManager.all()) {
            if (instance.state() == PartyState.WAITING && instance.playerCount() < instance.settings().maxPlayers()) {
                Optional<net.kyori.adventure.text.Component> error = partyManager.join(player, instance.shortId());
                if (error.isEmpty()) {
                    teleportToLobby(player, instance.id());
                    partyManager.refreshLobbyQueue(instance);
                } else {
                    messages.send(player, "party.join-failed");
                }
                return;
            }
        }

        // 2. No open party found, create a new one
        Optional<net.kyori.adventure.text.Component> createError = partyManager.createMatchmade(player);
        if (createError.isPresent()) {
            messages.send(player, "party.limit-reached");
            return;
        }

        Optional<PartyInstance> newInstanceOpt = partyManager.instanceOf(player.getUniqueId());
        if (newInstanceOpt.isEmpty()) {
            return; // Should not happen
        }
        PartyInstance newInstance = newInstanceOpt.get();
        partyManager.refreshLobbyQueue(newInstance);
        loadLobby(newInstance);
    }

    /** Moves the online players from a finished game into one fresh party (or joins an open queue if solo). */
    public void requeue(Collection<UUID> playerIds) {
        if (playerIds == null || playerIds.isEmpty()) {
            return;
        }

        List<Player> onlinePlayers = new ArrayList<>();
        for (UUID playerId : playerIds) {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player != null && player.isOnline() && !bots.isBot(playerId) && partyManager.instanceOf(playerId).isEmpty()) {
                onlinePlayers.add(player);
            }
        }
        if (onlinePlayers.isEmpty()) {
            return;
        }

        if (onlinePlayers.size() == 1) {
            joinOrCreateMatchmade(onlinePlayers.getFirst());
            return;
        }

        Player firstPlayer = onlinePlayers.getFirst();
        if (partyManager.createMatchmade(firstPlayer).isPresent()) {
            messages.send(firstPlayer, "party.limit-reached");
            return;
        }

        PartyInstance instance = partyManager.instanceOf(firstPlayer.getUniqueId()).orElse(null);
        if (instance == null) {
            return;
        }
        for (int i = 1; i < onlinePlayers.size(); i++) {
            Player player = onlinePlayers.get(i);
            partyManager.join(player, instance.shortId());
        }
        instance.broadcast(messages.get("party.requeued", "id", instance.shortId()));
        partyManager.refreshLobbyQueue(instance);
        loadLobby(instance);
    }

    private void loadLobby(PartyInstance instance) {
        if (!slime.isReady() || instance.state() != PartyState.WAITING) {
            // With slime disabled, the waiting party remains in the configured fallback world.
            return;
        }

        final UUID instanceId = instance.id();
        final String template = config.lobbySlimeTemplate();
        slime.loadCloneAsync(instanceId, template).thenAccept(lobbyWorld -> {
            if (instance.state() != PartyState.WAITING) {
                lobbyWorld.ifPresent(world -> slime.unloadWorldForInstance(instanceId, world));
                return;
            }
            if (lobbyWorld.isEmpty()) {
                instance.broadcast(messages.get("party.slime-load-failed"));
                partyManager.cleanup(instance);
                return;
            }
            World world = lobbyWorld.get();
            lobbyWorlds.put(instanceId, world.getName());
            configureLobbyWorld(world);
            holograms.openLobbyScope(instanceId, world);
            for (PartyPlayer pp : instance.players()) {
                Player player = plugin.getServer().getPlayer(pp.uuid());
                if (player != null && player.isOnline()) teleportToLobby(player, world);
            }
            bindLobbyArea(instance, world);
            partyManager.refreshLobbyQueue(instance);
        }).exceptionally(error -> {
            // This stage runs inside the load queue's completion, where an exception would vanish without a trace
            if (error.getCause() instanceof CancellationException) return null;
            plugin.getLogger().log(Level.SEVERE, "Party " + instance.shortId() + " could not open its lobby", error);
            if (instance.state() == PartyState.WAITING) {
                instance.broadcast(messages.get("party.slime-load-failed"));
                partyManager.cleanup(instance);
            }
            return null;
        });
    }

    private void teleportToLobby(Player player, UUID instanceId) {
        Optional<World> worldOpt = slime.getLoadedWorld(instanceId, config.lobbySlimeTemplate());
        worldOpt.ifPresent(world -> teleportToLobby(player, world));
    }

    private void teleportToLobby(Player player, World world) {
        configureLobbyWorld(world);
        preparePlayer(player);
        Location destination = lobbySpawn(world);
        // ASP clone registration can send a respawn packet immediately after load. Suppressing
        // that packet leaves the client at the clone's world spawn, so lobby teleports must use
        // the normal Bukkit path and complete the dimension transition reliably.
        player.teleport(destination);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || player.getWorld() != world) {
                return;
            }
            if (player.getLocation().distanceSquared(destination) <= 4.0) {
                return;
            }
            partyManager.instanceOf(player.getUniqueId())
                    .filter(instance -> instance.state() == PartyState.WAITING)
                    .ifPresent(instance -> player.teleport(destination));
        });
    }

    public void configureFallbackWorld() {
        String worldName = config.lobbyParkour().fallbackWorld();
        if (!worldName.isBlank()) {
            World world = plugin.getServer().getWorld(worldName);
            if (world != null) {
                configureLobbyWorld(world);
            }
        }
    }

    public void clearLobbyWorld(UUID instanceId) {
        lobbyWorlds.remove(instanceId);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLobbyFall(PlayerMoveEvent event) {
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (to == null || to.getY() > LOBBY_FALL_Y || !isLobbyWorld(player.getWorld())) {
            return;
        }

        event.setTo(lobbySpawn(player.getWorld()));
        player.setFallDistance(0.0f);
        player.setVelocity(new Vector());
    }

    /** Contain waiting players inside the configured {@code lobby.boundary} of their own clone. */
    private void bindLobbyArea(PartyInstance instance, World world) {
        configureLobbyWorld(world);
        SlotBoundary boundary = new SlotBoundary(
                world,
                config.lobbyBoundMinX(), config.lobbyBoundMinY(), config.lobbyBoundMinZ(),
                config.lobbyBoundMaxX(), config.lobbyBoundMaxY(), config.lobbyBoundMaxZ()
        );
        instance.setActivePlayArea(new PartyPlayArea(world, lobbySpawn(world), boundary));
        lobbyParkour.refresh(world);
    }

    private void preparePlayer(Player player) {
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setExhaustion(0.0f);
        // No cracks on blocks that cannot be broken; an admin in creative keeps their mode
        if (player.getGameMode() == GameMode.SURVIVAL) {
            player.setGameMode(GameMode.ADVENTURE);
        }
    }

    private void configureLobbyWorld(World world) {
        world.setTime(6000L);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
    }

    public boolean isLobbyWorld(World world) {
        if (world == null) {
            return false;
        }
        if (world.getName().equals(config.lobbyParkour().fallbackWorld())) {
            return true;
        }
        if (lobbyWorlds.containsValue(world.getName())) {
            return true;
        }
        for (PartyInstance instance : partyManager.all()) {
            if (instance.state() != PartyState.WAITING || instance.activePlayArea() == null) {
                continue;
            }
            if (instance.activePlayArea().world().equals(world)) {
                return true;
            }
        }
        return false;
    }

    private Location lobbySpawn(World world) {
        return new Location(
                world,
                config.lobbySpawnX(),
                config.lobbySpawnY(),
                config.lobbySpawnZ(),
                config.lobbySpawnYaw(),
                config.lobbySpawnPitch()
        );
    }
}
