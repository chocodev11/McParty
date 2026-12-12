package dev.epicc.bot;

import dev.epicc.containment.SlotBoundary;

import java.util.concurrent.ThreadLocalRandom;

/** Walks between random points of an area; a new point is picked on arrival or when the way stays blocked. */
public final class BotRoamer {

    private static final int GIVE_UP_TICKS = 80;
    private static final int FLEE_CANDIDATES = 5;

    private final double minX;
    private final double minZ;
    private final double maxX;
    private final double maxZ;
    private double targetX;
    private double targetZ;
    private int ticksLeft;

    public BotRoamer(double minX, double minZ, double maxX, double maxZ) {
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
    }

    /** The whole floor of a boundary, kept one block away from its walls. */
    public static BotRoamer within(SlotBoundary boundary) {
        return new BotRoamer(boundary.minX() + 1, boundary.minZ() + 1, boundary.maxX() - 1, boundary.maxZ() - 1);
    }

    public void roam(BotBody body, boolean sprint) {
        if (ticksLeft-- <= 0) {
            pick(random());
        }
        if (body.walkTo(targetX, targetZ, sprint) < 1.0) {
            ticksLeft = 0;
        }
    }

    /** Runs for the point of the area farthest from a threat. */
    public void flee(BotBody body, double fromX, double fromZ, boolean sprint) {
        if (ticksLeft-- <= 0) {
            double[] best = random();
            for (int i = 1; i < FLEE_CANDIDATES; i++) {
                double[] candidate = random();
                if (Math.hypot(candidate[0] - fromX, candidate[1] - fromZ)
                        > Math.hypot(best[0] - fromX, best[1] - fromZ)) {
                    best = candidate;
                }
            }
            pick(best);
        }
        if (body.walkTo(targetX, targetZ, sprint) < 1.0) {
            ticksLeft = 0;
        }
    }

    private double[] random() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return new double[] {random.nextDouble(minX, maxX), random.nextDouble(minZ, maxZ)};
    }

    private void pick(double[] point) {
        targetX = point[0];
        targetZ = point[1];
        ticksLeft = GIVE_UP_TICKS;
    }
}
