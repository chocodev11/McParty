package dev.epicc.party;

import dev.epicc.seamless.SeamlessWorldChangeService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Issues short-lived permits for plugin-owned cross-world teleports and paces them across the node. */
public final class PartyTransitionService {
    private static final long PERMIT_MILLIS = 5_000L;
    // A cross-world teleport rebuilds the player's chunk loader and nearby-player maps, a few milliseconds each
    private static final int PACED_TELEPORTS_PER_TICK = 2;

    private final JavaPlugin plugin;
    private final SeamlessWorldChangeService seamless;
    private final Map<UUID, Permit> permits = new ConcurrentHashMap<>();
    private final Set<UUID> queued = new HashSet<>();
    private int bookedTick;
    private int booked;

    public PartyTransitionService(JavaPlugin plugin, SeamlessWorldChangeService seamless) {
        this.plugin = plugin;
        this.seamless = seamless;
    }

    public void transitionSeamlessly(Collection<Player> players, PartyPlayArea destination) {
        transition(players, destination, true);
    }

    public void transitionSeamlessly(
            Collection<Player> players,
            PartyPlayArea destination,
            Consumer<Player> afterTeleport
    ) {
        transition(players, destination, true, afterTeleport);
    }

    public void teleport(Player player, Location destination) {
        teleport(player, destination, false);
    }

    public void teleport(Player player, Location destination, Consumer<Player> afterTeleport) {
        teleport(player, destination, false, afterTeleport);
    }

    public void teleportSeamlessly(Player player, Location destination) {
        teleport(player, destination, true);
    }

    public void teleportSeamlessly(Player player, Location destination, Consumer<Player> afterTeleport) {
        teleport(player, destination, true, afterTeleport);
    }

    /**
     * Teleports players a few per tick, booked across every party of the node, so transitions that meet never
     * stack in one tick. A player {@code still} rejects when their turn comes stays; {@code done} runs one tick
     * after the last turn.
     */
    public void transitionPaced(
            Collection<Player> players,
            Function<Player, Location> destination,
            Predicate<Player> still,
            Consumer<Player> afterTeleport,
            Runnable done
    ) {
        long last = 0L;
        for (Player player : players) {
            long delay = bookTurn();
            last = delay;
            UUID id = player.getUniqueId();
            queued.add(id);
            Runnable turn = () -> {
                queued.remove(id);
                if (player.isOnline() && still.test(player)) {
                    teleport(player, destination.apply(player), false, afterTeleport);
                }
            };
            if (delay == 0L) {
                turn.run();
            } else {
                plugin.getServer().getScheduler().runTaskLater(plugin, turn, delay);
            }
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, done, last + 1L);
    }

    /** True while the player waits for a paced turn, so the active play area is not yet their world. */
    public boolean isQueued(UUID playerId) { return queued.contains(playerId); }

    private long bookTurn() {
        int now = plugin.getServer().getCurrentTick();
        if (bookedTick < now) {
            bookedTick = now;
            booked = 0;
        } else if (booked == PACED_TELEPORTS_PER_TICK) {
            bookedTick++;
            booked = 0;
        }
        booked++;
        return bookedTick - now;
    }

    public void flushPendingTeleports() {
        seamless.flushPendingTeleports();
    }

    private void transition(Collection<Player> players, PartyPlayArea destination, boolean seamlessTransition) {
        transition(players, destination, seamlessTransition, null);
    }

    private void transition(
            Collection<Player> players,
            PartyPlayArea destination,
            boolean seamlessTransition,
            Consumer<Player> afterTeleport
    ) {
        for (Player player : players) {
            teleport(player, destination.spawn(), seamlessTransition, afterTeleport);
        }
    }

    private void teleport(Player player, Location destination, boolean seamlessTransition) {
        teleport(player, destination, seamlessTransition, null);
    }

    private void teleport(
            Player player,
            Location destination,
            boolean seamlessTransition,
            Consumer<Player> afterTeleport
    ) {
        permit(player, destination);
        Runnable onArrive = () -> {
            clear(player.getUniqueId());
            if (afterTeleport != null && player.isOnline()) {
                afterTeleport.accept(player);
            }
        };
        if (seamlessTransition) {
            seamless.teleport(player, destination, onArrive);
        } else {
            player.teleport(destination);
            onArrive.run();
        }
    }

    public void permit(Player player, Location destination) {
        permits.put(player.getUniqueId(), new Permit(destination.clone(), System.currentTimeMillis() + PERMIT_MILLIS));
    }

    public boolean consumeIfAllowed(Player player, Location destination) {
        Permit permit = permits.get(player.getUniqueId());
        if (permit == null || permit.expiresAt < System.currentTimeMillis()) {
            permits.remove(player.getUniqueId());
            return false;
        }
        if (destination.getWorld() != permit.destination.getWorld()
                || destination.distanceSquared(permit.destination) > 1.0D) return false;
        permits.remove(player.getUniqueId());
        return true;
    }

    public void clear(UUID playerId) { permits.remove(playerId); }

    private record Permit(Location destination, long expiresAt) {}
}
