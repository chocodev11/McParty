package dev.epicc.minigame.kingofthehill;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotBridge;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.kingofthehill.HillLayout.Checkpoint;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * Climbs along the route, or from checkpoint to checkpoint where the map has none, bridging every gap with its wool,
 * then holds the hill and punches whoever else is up.
 */
final class HillBot implements BotBrain {

    private static final int PUNCH_TICKS = 12;
    private static final double PUNCH_RANGE = 3.0;
    /** This close to a point there is nothing left to bridge, only a step or two up. */
    private static final double ARRIVING = 4.0;
    /** This close to a waypoint it counts as passed. */
    private static final double PASSED = 1.2;
    /** Further than a bot moves in a tick: it was sent back to a checkpoint. */
    private static final double LEAP = 4.0;
    /** A bot stays this far behind a player who is ahead of it. */
    private static final double ROOM = 2.5;

    private final HillLayout layout;
    private final ToIntFunction<UUID> stages;
    private final BotBridge bridge = new BotBridge(true);
    private int cooldown;
    private int waypoint;
    private Location last;

    HillBot(HillLayout layout, ToIntFunction<UUID> stages) {
        this.layout = layout;
        this.stages = stages;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (cooldown > 0) {
            cooldown--;
        }
        if (layout.onSummit(me.getX(), me.getY(), me.getZ()) && punch(body)) {
            return;
        }
        if (layout.onHill(me.getX(), me.getY(), me.getZ())) {
            body.stop();
            return;
        }
        Marker goal = layout.route().isEmpty() ? goal(me) : waypoint(me);
        if (layout.route().isEmpty() && distance(me, goal) < ARRIVING * ARRIVING) {
            body.walkTo(goal.x(), goal.z(), false);
            return;
        }
        if (!givesWay(body, goal)) {
            bridge.step(body, goal.x(), goal.y(), goal.z());
        }
    }

    /** The next point of the route; after a fall the climb goes on from the point closest to the bot. */
    private Marker waypoint(Player me) {
        List<Marker> route = layout.route();
        Location at = me.getLocation();
        if (last == null || last.distanceSquared(at) > LEAP * LEAP) {
            waypoint = 0;
            for (int i = 1; i < route.size(); i++) {
                if (away(at, route.get(i)) < away(at, route.get(waypoint))) {
                    waypoint = i;
                }
            }
        }
        last = at;
        while (waypoint < route.size() && away(at, route.get(waypoint)) < PASSED * PASSED) {
            waypoint++;
        }
        return waypoint < route.size() ? route.get(waypoint) : layout.hill();
    }

    private static double away(Location at, Marker point) {
        double dy = point.y() - at.getY();
        double dx = point.x() - at.getX();
        double dz = point.z() - at.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /** The next island of the climb, the nearer one where there are two, and the hill after the last. */
    private Marker goal(Player me) {
        int next = stages.applyAsInt(me.getUniqueId()) + 1;
        return layout.checkpoints().stream()
                .filter(checkpoint -> checkpoint.stage() == next)
                .min(Comparator.comparingDouble(checkpoint -> distance(me, checkpoint.pose())))
                .map(Checkpoint::pose)
                .orElse(layout.hill());
    }

    private static double distance(Player me, Marker point) {
        double dx = point.x() - me.getX();
        double dz = point.z() - me.getZ();
        return dx * dx + dz * dz;
    }

    /** Nobody may build beside another player, so two bots in one lane would hold each other up for good. */
    private static boolean givesWay(BotBody body, Marker goal) {
        Player me = body.player();
        double mine = distance(me, goal);
        for (Entity entity : me.getNearbyEntities(ROOM, 2.0, ROOM)) {
            if (entity instanceof Player other && other.getGameMode() != GameMode.SPECTATOR) {
                double theirs = distance(other, goal);
                if (theirs < mine || theirs == mine && other.getEntityId() < me.getEntityId()) {
                    body.walkTo(2 * me.getX() - other.getX(), 2 * me.getZ() - other.getZ(), false, true);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean punch(BotBody body) {
        Player me = body.player();
        for (Entity entity : me.getNearbyEntities(PUNCH_RANGE, 1.5, PUNCH_RANGE)) {
            if (!(entity instanceof Player other) || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            body.stop();
            body.aim(other);
            if (cooldown == 0) {
                body.attack(other);
                cooldown = PUNCH_TICKS;
            }
            return true;
        }
        return false;
    }
}
