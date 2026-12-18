package dev.epicc.minigame;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/** Spawn layouts shared by arena minigames. */
public final class ArenaSpawns {

    private ArenaSpawns() {
    }

    /** Evenly spaced on a ring around {@code center}, everyone facing it; a lone player stands on it. */
    public static void ring(List<Player> players, Location center, double radius) {
        double ringRadius = players.size() == 1 ? 0.0 : radius;
        for (int i = 0; i < players.size(); i++) {
            double angle = 2.0 * Math.PI * i / players.size();
            Location spawn = center.clone().add(Math.cos(angle) * ringRadius, 0.0, Math.sin(angle) * ringRadius);
            spawn.setDirection(center.toVector().subtract(spawn.toVector()));
            players.get(i).teleport(spawn);
        }
    }

    /**
     * Which of {@code available} evenly laid out spawns {@code players} take, spread as far apart as the count
     * allows: 8 of 12 skips every third. More players than spawns share them in turn.
     */
    public static int[] spread(int available, int players) {
        int[] picked = new int[players];
        for (int i = 0; i < players; i++) {
            picked[i] = players <= available ? i * available / players : i % available;
        }
        return picked;
    }

    /**
     * The spawn to put a respawning player on: out of every rival's sight within {@code losBlocks} if there is one,
     * else the one whose nearest rival is closest to {@code distance} blocks away.
     */
    public static Location safest(List<Location> spawns, List<Player> rivals, double losBlocks, double distance) {
        Location best = null;
        double bestOff = Double.MAX_VALUE;
        boolean bestHidden = false;
        for (Location spawn : spawns) {
            double nearest = Double.MAX_VALUE;
            boolean hidden = true;
            for (Player rival : rivals) {
                nearest = Math.min(nearest, rival.getLocation().distance(spawn));
                hidden &= !sees(rival, spawn, losBlocks);
            }
            double off = Math.abs(nearest - distance);
            if (best == null || (hidden && !bestHidden) || (hidden == bestHidden && off < bestOff)) {
                best = spawn;
                bestOff = off;
                bestHidden = hidden;
            }
        }
        return best;
    }

    private static boolean sees(Player rival, Location spawn, double losBlocks) {
        Location eye = rival.getEyeLocation();
        Vector target = spawn.toVector().add(new Vector(0.0, 1.62, 0.0));
        Vector line = target.subtract(eye.toVector());
        double distance = line.length();
        if (distance > losBlocks) {
            return false;
        }
        if (distance < 0.01) {
            return true;
        }
        return spawn.getWorld().rayTraceBlocks(eye, line.multiply(1.0 / distance), distance, FluidCollisionMode.NEVER, true) == null;
    }
}
