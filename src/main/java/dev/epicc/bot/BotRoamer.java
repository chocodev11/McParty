package dev.epicc.bot;

import dev.epicc.containment.SlotBoundary;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Walks between random points of an area; a new point is picked on arrival or when the way stays blocked. On the
 * way it sprint jumps now and then and glances aside, walking on with a strafe key while it looks away.
 */
public final class BotRoamer {

    private static final int GIVE_UP_TICKS = 80;
    private static final int FLEE_CANDIDATES = 5;
    /** Chance per tick of starting a glance. */
    private static final double GLANCE_CHANCE = 0.01;
    private static final double HOP_ROOM = 4.0;

    private final double minX;
    private final double minZ;
    private final double maxX;
    private final double maxZ;
    private double targetX;
    private double targetZ;
    private int ticksLeft;
    private int glanceTicks;
    private float glance;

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
        walk(body, sprint);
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
        walk(body, sprint);
    }

    private void walk(BotBody body, boolean sprint) {
        double distance = body.walkTo(targetX, targetZ, sprint);
        if (distance < 1.0) {
            ticksLeft = 0;
            return;
        }
        if (distance > HOP_ROOM) {
            body.hop();
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (glanceTicks <= 0 && random.nextDouble() < GLANCE_CHANCE) {
            glanceTicks = random.nextInt(10, 30);
            glance = (float) (random.nextBoolean() ? 1 : -1) * random.nextFloat(20F, 60F);
        }
        if (glanceTicks > 0) {
            glanceTicks--;
            body.glance(glance);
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
