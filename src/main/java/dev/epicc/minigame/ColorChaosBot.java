package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import org.bukkit.Location;

import java.util.function.BooleanSupplier;

/** Steps downhill on the distance to the called colour and waits on it. */
final class ColorChaosBot implements BotBrain {

    /** Steps from a block column to the called colour; large outside the floor. */
    interface Distances {
        int at(int blockX, int blockZ);
    }

    private final Distances distances;
    private final BooleanSupplier called;

    ColorChaosBot(Distances distances, BooleanSupplier called) {
        this.distances = distances;
        this.called = called;
    }

    @Override
    public void tick(BotBody body) {
        if (!called.getAsBoolean()) {
            body.stop();
            return;
        }
        Location at = body.player().getLocation();
        int x = at.getBlockX();
        int z = at.getBlockZ();
        int best = distances.at(x, z);
        int bestX = x;
        int bestZ = z;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int steps = distances.at(x + dx, z + dz);
                if (steps < best) {
                    best = steps;
                    bestX = x + dx;
                    bestZ = z + dz;
                }
            }
        }
        if (best == 0 && bestX == x && bestZ == z) {
            body.stop();
            return;
        }
        body.walkTo(bestX + 0.5, bestZ + 0.5, true);
    }
}
