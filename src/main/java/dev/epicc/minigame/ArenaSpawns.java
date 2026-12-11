package dev.epicc.minigame;

import org.bukkit.Location;
import org.bukkit.entity.Player;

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
}
