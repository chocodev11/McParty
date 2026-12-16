package dev.epicc.bot;

import com.mojang.authlib.GameProfile;
import io.papermc.paper.util.KeepAlive;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.LevelResource;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Fake players. A bot is a real {@link ServerPlayer} on a {@link BotConnection}, so every game treats it exactly like
 * a person: inventory, events, damage, game modes and spectating all work unchanged. It has no client, hence
 * nothing moves it but {@link BotBody}, and nothing ticks its player logic but this service.
 */
public final class BotService implements Listener {

    private static final List<String> NAMES = List.of("Pixel", "Turbo", "Mochi", "Blaze", "Comet", "Nimbus", "Pepper",
            "Zigzag", "Biscuit", "Orbit", "Gizmo", "Waffle");
    private static final long RESPAWN_DELAY_TICKS = 20L;

    private final JavaPlugin plugin;
    private final MinecraftServer server;
    /** Bot id to name. */
    private final Map<UUID, String> bots = new ConcurrentHashMap<>();
    private final Map<UUID, BotBrain> brains = new ConcurrentHashMap<>();
    private final Map<UUID, BotConnection> links = new ConcurrentHashMap<>();
    private final Map<UUID, BotBody> bodies = new ConcurrentHashMap<>();
    /** Where each bot stood after its last tick: the start of its next move event. */
    private final Map<UUID, Location> lastSeen = new ConcurrentHashMap<>();
    private final BotRouter router = new BotRouter();
    private final BotMotion motion;

    public BotService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.server = ((CraftServer) plugin.getServer()).getServer();
        try (InputStream in = plugin.getResource("bot-motion.txt")) {
            if (in == null) {
                throw new IllegalStateException("bot-motion.txt is missing from the plugin jar");
            }
            this.motion = BotMotion.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read bot-motion.txt", e);
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public boolean isBot(UUID id) {
        return bots.containsKey(id);
    }

    public boolean isBot(Player player) {
        return bots.containsKey(player.getUniqueId());
    }

    /** First pool name that no online player carries; the same name always maps to the same id. */
    public String freeName() {
        for (String name : NAMES) {
            if (plugin.getServer().getPlayerExact(name) == null) {
                return name;
            }
        }
        int n = 1;
        while (plugin.getServer().getPlayerExact("Bot" + n) != null) {
            n++;
        }
        return "Bot" + n;
    }

    /**
     * Joins a bot at {@code at}. Join listeners run inside this call, which is why the id is registered first: they
     * must see a bot, not a person to matchmake.
     */
    public Optional<Player> spawn(String name, Location at) {
        if (plugin.getServer().getPlayerExact(name) != null) {
            return Optional.empty();
        }
        UUID id = UUID.nameUUIDFromBytes(("McPartyBot:" + name).getBytes(StandardCharsets.UTF_8));
        if (bots.putIfAbsent(id, name) != null) {
            return Optional.empty();
        }
        ServerLevel level = ((CraftWorld) at.getWorld()).getHandle();
        GameProfile profile = new GameProfile(id, name);
        ServerPlayer bot = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        CommonListenerCookie cookie = new CommonListenerCookie(profile, 0, bot.clientInformation(), false, "vanilla",
                Set.of(), new KeepAlive());
        BotConnection link = new BotConnection();
        links.put(id, link);
        server.getPlayerList().placeNewPlayer(link, bot, cookie);
        bot.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        Player player = bot.getBukkitEntity();
        bodies.put(id, new BotBody(player, router, motion, BotStyle.roll(motion, ThreadLocalRandom.current())));
        player.teleport(at);
        return Optional.of(player);
    }

    /** Leaves like a quitting player, so every quit listener cleans up after it. */
    public void remove(UUID id) {
        if (bots.remove(id) == null) {
            return;
        }
        brains.remove(id);
        links.remove(id);
        bodies.remove(id);
        lastSeen.remove(id);
        Player player = plugin.getServer().getPlayer(id);
        if (player != null) {
            server.getPlayerList().remove(((CraftPlayer) player).getHandle());
        }
        deleteSavedData(id);
    }

    public void removeAll() {
        for (UUID id : List.copyOf(bots.keySet())) {
            remove(id);
        }
    }

    public List<UUID> all() {
        return List.copyOf(bots.keySet());
    }

    public List<String> names() {
        return List.copyOf(bots.values());
    }

    public Optional<UUID> idOf(String name) {
        return bots.entrySet().stream().filter(entry -> entry.getValue().equalsIgnoreCase(name))
                .map(Map.Entry::getKey).findFirst();
    }

    /** Leaving saves player, stats and advancement files; a bot must not leave any behind. */
    private void deleteSavedData(UUID id) {
        for (LevelResource dir : List.of(LevelResource.PLAYER_DATA_DIR, LevelResource.PLAYER_STATS_DIR,
                LevelResource.PLAYER_ADVANCEMENTS_DIR)) {
            Path folder = server.getWorldPath(dir);
            for (String file : List.of(id + ".dat", id + ".dat_old", id + ".json")) {
                try {
                    Files.deleteIfExists(folder.resolve(file));
                } catch (IOException e) {
                    plugin.getLogger().warning("Could not delete " + file + " of a bot: " + e.getMessage());
                }
            }
        }
    }

    /** Gives a bot its orders; a bot without a brain stands still. */
    public void think(UUID id, BotBrain brain) {
        if (bots.containsKey(id)) {
            brains.put(id, brain);
        }
    }

    /** Takes the orders away and lets go of every key. */
    public void stopThinking(UUID id) {
        brains.remove(id);
    }

    /**
     * Everything a client tick would drive for a real player, which a connection-less bot never gets: the brain
     * presses keys, the player logic runs, and the events a client's movement packets would raise are raised here.
     */
    private void tick() {
        router.newTick();
        for (UUID id : bots.keySet()) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null) {
                remove(id);
                continue;
            }
            try {
                tick(player, ((CraftPlayer) player).getHandle());
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Bot " + player.getName() + " failed and lost its brain", e);
                brains.remove(player.getUniqueId());
            }
        }
    }

    private void tick(Player player, ServerPlayer handle) {
        UUID id = player.getUniqueId();
        // A client answers these by itself, and the server refuses block use until it has
        BotConnection link = links.get(id);
        if (link.teleportId >= 0) {
            handle.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(link.teleportId));
            link.teleportId = -1;
        }
        if (!handle.connection.hasClientLoaded()) {
            handle.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        }
        BotBrain brain = brains.get(id);
        BotBody body = bodies.get(id);
        if (brain != null && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR) {
            brain.tick(body);
        } else {
            body.stop();
        }
        body.tick();
        boolean grounded = handle.onGround();
        handle.doTick();
        raiseMovement(player, handle, grounded);
    }

    /** Paper raises these from move packets, which a bot never sends. */
    private void raiseMovement(Player player, ServerPlayer handle, boolean wasGrounded) {
        UUID id = player.getUniqueId();
        Location from = lastSeen.get(id);
        Location to = player.getLocation();
        lastSeen.put(id, to);
        if (from == null || from.getWorld() != to.getWorld()) {
            return;
        }
        boolean turned = from.getYaw() != to.getYaw() || from.getPitch() != to.getPitch();
        if (!turned && from.distanceSquared(to) < 1.0E-4) {
            return;
        }
        PlayerMoveEvent move = new PlayerMoveEvent(player, from, to);
        plugin.getServer().getPluginManager().callEvent(move);
        if (move.isCancelled()) {
            handle.absSnapTo(from.getX(), from.getY(), from.getZ(), from.getYaw(), from.getPitch());
            handle.setDeltaMovement(Vec3.ZERO);
            lastSeen.put(id, from);
            return;
        }
        if (wasGrounded && !handle.onGround() && handle.getDeltaMovement().y > 0.2) {
            plugin.getServer().getPluginManager().callEvent(new PlayerJumpEvent(player, from, to));
        }
    }

    /** A teleport is not a move: the next move event starts from where the bot arrived. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (isBot(event.getPlayer())) {
            lastSeen.put(event.getPlayer().getUniqueId(), event.getTo());
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        router.forget(((CraftWorld) event.getWorld()).getHandle());
    }

    /** A bot has no respawn screen to click; the packet also lets the server know the client is back. */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        if (!isBot(player)) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isDead() && player.isOnline()) {
                ((CraftPlayer) player).getHandle().connection.handleClientCommand(
                        new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            }
        }, RESPAWN_DELAY_TICKS);
    }
}
