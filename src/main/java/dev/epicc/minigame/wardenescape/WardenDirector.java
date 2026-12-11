package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.MatchScope;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.wardenescape.WardenLayout.Lair;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Drives the match's Wardens: they patrol their lair, walk to what they hear and chase whoever is too loud. Their
 * own anger from vibrations and sniffing is refused ({@link #changingAnger()}), so only the noise meters count.
 */
final class WardenDirector {

    /** The session calls {@link #hear} and {@link #update} this often. */
    static final int PERIOD_TICKS = 5;
    private static final int ANGRY = 80;
    private static final int MAX_ANGER = 150;
    private static final double HEARING_RANGE = 32.0;
    /** Wardens forget a place after five seconds and stand still, so the goal is repeated. */
    private static final int GOAL_REPEAT_TICKS = 20;
    private static final int INVESTIGATE_TICKS = 60;
    private static final int LURE_TICKS = 120;
    private static final int STUCK_TICKS = 120;

    private static final class Hunter {
        private final Warden warden;
        private final Lair lair;
        private int waypoint;
        /** Where something was heard, or null while patrolling. */
        private Location goal;
        private long goalUntil;
        private Location anchor;
        private long anchoredAt;

        private Hunter(Warden warden, Lair lair, long tick) {
            this.warden = warden;
            this.lair = lair;
            this.anchor = warden.getLocation();
            this.anchoredAt = tick;
        }

        private void investigate(Location at, long until) {
            boolean patrolling = goal == null;
            goal = at;
            goalUntil = until;
            // Each call restarts its path, so a goal that only moves waits for the next repeat
            if (patrolling) {
                warden.setDisturbanceLocation(at);
            }
        }
    }

    private final MatchScope scope;
    private final World world;
    private final WardenSettings settings;
    private final WardenLayout layout;
    private final List<Hunter> hunters = new ArrayList<>();
    private final Map<UUID, Long> lockedUntil = new HashMap<>();
    private boolean changingAnger;

    WardenDirector(MatchScope scope, World world, WardenSettings settings, WardenLayout layout) {
        this.scope = scope;
        this.world = world;
        this.settings = settings;
        this.layout = layout;
    }

    void wake(int count, long tick) {
        for (Lair lair : layout.lairs().subList(0, Math.min(count, layout.lairs().size()))) {
            keepLoaded(lair);
            Warden warden = scope.track(world.spawn(location(lair.spawn()), Warden.class,
                    spawned -> spawned.setPersistent(false)));
            hunters.add(new Hunter(warden, lair, tick));
            world.playSound(warden.getLocation(), Sound.ENTITY_WARDEN_EMERGE, 2.0f, 1.0f);
        }
    }

    /** Every chunk between the patrol points, or a Warden nobody is near would be unloaded and lost. */
    private void keepLoaded(Lair lair) {
        double minX = lair.spawn().x();
        double maxX = minX;
        double minZ = lair.spawn().z();
        double maxZ = minZ;
        for (Marker point : lair.patrol()) {
            minX = Math.min(minX, point.x());
            maxX = Math.max(maxX, point.x());
            minZ = Math.min(minZ, point.z());
            maxZ = Math.max(maxZ, point.z());
        }
        for (double x = minX - 16; x <= maxX + 16; x += 16) {
            for (double z = minZ - 16; z <= maxZ + 16; z += 16) {
                scope.keepLoaded(new Location(world, x, lair.spawn().y(), z));
            }
        }
    }

    /** True while the plugin itself changes a Warden's anger; every other change is to be cancelled. */
    boolean changingAnger() {
        return changingAnger;
    }

    void hear(Player player, NoiseMeter noise, long tick) {
        UUID id = player.getUniqueId();
        NoiseMeter.Reaction reaction = noise.reaction();
        Hunter nearest = nearest(player.getLocation(), HEARING_RANGE);
        if (reaction == NoiseMeter.Reaction.LOCK) {
            if (nearest != null) {
                anger(nearest.warden, player, MAX_ANGER);
                lockedUntil.put(id, tick + settings.lockSeconds() * 20L);
            }
            return;
        }
        Long lock = lockedUntil.get(id);
        if (lock != null) {
            if (tick < lock) {
                return;
            }
            lockedUntil.remove(id);
            if (reaction != NoiseMeter.Reaction.CHASE) {
                cap(player, settings.lockReleaseAnger());
            }
        }
        switch (reaction) {
            case CHASE -> {
                if (nearest != null && nearest.warden.getAnger(player) < ANGRY) {
                    anger(nearest.warden, player, ANGRY);
                }
            }
            case INVESTIGATE -> {
                if (nearest != null) {
                    nearest.investigate(player.getLocation(), tick + INVESTIGATE_TICKS);
                }
            }
            case CALM -> {
                for (Hunter hunter : hunters) {
                    int anger = hunter.warden.getAnger(player);
                    if (anger > 0) {
                        anger(hunter.warden, player, anger - settings.calmPerSecond() * PERIOD_TICKS / 20);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Patrols, repeats goals and frees Wardens that are stuck or fell off their rock. */
    void update(long tick) {
        for (Hunter hunter : hunters) {
            Location at = hunter.warden.getLocation();
            if (at.getY() < layout.fallY()) {
                hunter.warden.teleport(location(hunter.lair.spawn()));
                continue;
            }
            if (at.distanceSquared(hunter.anchor) > 1.0) {
                hunter.anchor = at;
                hunter.anchoredAt = tick;
            } else if (tick - hunter.anchoredAt > STUCK_TICKS) {
                unstick(hunter, at);
                hunter.anchoredAt = tick;
            }
            if (tick >= hunter.goalUntil) {
                hunter.goal = null;
            }
            if (tick % GOAL_REPEAT_TICKS == 0) {
                hunter.warden.setDisturbanceLocation(hunter.goal != null ? hunter.goal : patrolPoint(hunter, at));
            }
        }
    }

    private Location patrolPoint(Hunter hunter, Location at) {
        List<Marker> patrol = hunter.lair.patrol();
        Location point = location(patrol.get(hunter.waypoint));
        if (point.distanceSquared(at) > 12.0) {
            return point;
        }
        hunter.waypoint = (hunter.waypoint + 1) % patrol.size();
        return location(patrol.get(hunter.waypoint));
    }

    /** To the nearest patrol point it is not already standing at. */
    private void unstick(Hunter hunter, Location at) {
        Location nearest = null;
        for (Marker point : hunter.lair.patrol()) {
            Location candidate = location(point);
            double distance = candidate.distanceSquared(at);
            if (distance > 4.0 && (nearest == null || distance < nearest.distanceSquared(at))) {
                nearest = candidate;
            }
        }
        if (nearest != null) {
            hunter.warden.teleport(nearest);
        }
    }

    /** A noise maker landed: every Warden in reach gives up its chase and goes to look. */
    void lure(Location at, long tick) {
        for (Hunter hunter : hunters) {
            if (hunter.warden.getLocation().distanceSquared(at) > settings.lureRadius() * settings.lureRadius()) {
                continue;
            }
            for (Player player : scope.onlinePlayers()) {
                cap(hunter.warden, player, settings.lureAngerCap());
            }
            // Ignored until the Warden has dropped its target, hence the repeats in update()
            hunter.investigate(at, tick + LURE_TICKS);
        }
    }

    /** Sends the nearest Warden, however far away, to a shrieker. */
    void alert(Location at, long tick) {
        Hunter nearest = nearest(at, Double.MAX_VALUE);
        if (nearest != null) {
            nearest.investigate(at, tick + LURE_TICKS);
        }
    }

    void forget(Player player) {
        lockedUntil.remove(player.getUniqueId());
        for (Hunter hunter : hunters) {
            hunter.warden.clearAnger(player);
        }
    }

    private void cap(Player player, int limit) {
        for (Hunter hunter : hunters) {
            cap(hunter.warden, player, limit);
        }
    }

    private void cap(Warden warden, Player player, int limit) {
        if (warden.getAnger(player) > limit) {
            anger(warden, player, limit);
        }
    }

    private void anger(Warden warden, Player player, int value) {
        changingAnger = true;
        warden.setAnger(player, Math.max(0, value));
        changingAnger = false;
    }

    private Hunter nearest(Location at, double range) {
        Hunter nearest = null;
        double best = range * range;
        for (Hunter hunter : hunters) {
            double distance = hunter.warden.getLocation().distanceSquared(at);
            if (distance <= best) {
                best = distance;
                nearest = hunter;
            }
        }
        return nearest;
    }

    private Location location(Marker marker) {
        return new Location(world, marker.x(), marker.y(), marker.z(), marker.yaw(), 0.0f);
    }
}
