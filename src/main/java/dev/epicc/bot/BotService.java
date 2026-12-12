package dev.epicc.bot;

import com.mojang.authlib.GameProfile;
import io.papermc.paper.util.KeepAlive;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.storage.LevelResource;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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

    public BotService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.server = ((CraftServer) plugin.getServer()).getServer();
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
        server.getPlayerList().placeNewPlayer(new BotConnection(), bot, cookie);
        Player player = bot.getBukkitEntity();
        player.teleport(at);
        return Optional.of(player);
    }

    /** Leaves like a quitting player, so every quit listener cleans up after it. */
    public void remove(UUID id) {
        if (bots.remove(id) == null) {
            return;
        }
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

    /** Everything a client tick would drive for a real player, which a connection-less bot never gets. */
    private void tick() {
        for (UUID id : bots.keySet()) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null) {
                bots.remove(id);
                continue;
            }
            ((CraftPlayer) player).getHandle().doTick();
        }
    }

    /** A bot has no respawn screen to click. */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        if (!isBot(player)) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isDead() && player.isOnline()) {
                player.spigot().respawn();
            }
        }, RESPAWN_DELAY_TICKS);
    }
}
