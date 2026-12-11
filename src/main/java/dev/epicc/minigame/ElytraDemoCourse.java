package dev.epicc.minigame;

import dev.epicc.minigame.greybox.ElytraGorge;
import dev.epicc.minigame.greybox.VoxelPainter;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Greybox Elytra course for {@code /partyadmin elytra generate}: a line of rings that bends in a gentle S
 * while it descends through {@link ElytraGorge}, which also builds the launch perch. A player who stops
 * gliding is out. The numbers were checked by flying the ring line under vanilla glide physics
 * ({@code ElytraDemoCourseTest}); change them there first.
 */
public final class ElytraDemoCourse {

    public static final String ID = "demo";
    public static final String TEMPLATE = "elytra_demo";

    static final double SPAWN_X = 0.5;
    static final double SPAWN_Y = 250.0;
    static final double SPAWN_Z = 0.5;
    static final int RING_COUNT = 16;

    private static final float SPAWN_PITCH = 12.0f;
    /** Straight ahead of the spawn and below it, so the launch hop lands in the first ring. */
    private static final double FIRST_DISTANCE = 40.0;
    private static final double FIRST_DROP = 10.0;
    private static final double SPACING = 44.0;
    /** Drop from the first ring to the finish: about 1 in 7, a glide most players hold at 25-30 blocks/s. */
    private static final double DROP = 92.0;
    private static final double BEND_AMPLITUDE = 28.0;
    private static final double BEND_PERIOD = 460.0;
    private static final double START_RADIUS = 4.0;
    private static final double RING_RADIUS = 3.0;
    private static final double FINISH_RADIUS = 5.0;
    private static final int START_RINGS = 3;

    private static final int MIN_X = -100;
    private static final int MAX_X = 100;
    private static final int MIN_Y = 120;
    private static final int MAX_Y = 300;
    private static final int MIN_Z = -40;
    private static final int MAX_Z = 780;

    private ElytraDemoCourse() {
    }

    public static ElytraCourse course() {
        MinigameArenaSpec arena = new MinigameArenaSpec(
                TEMPLATE, SPAWN_X, SPAWN_Y, SPAWN_Z, 0.0f, SPAWN_PITCH,
                MIN_X, MIN_Y, MIN_Z, MAX_X, MAX_Y, MAX_Z
        );
        List<ElytraRing> rings = new ArrayList<>(RING_COUNT);
        for (int index = 0; index < RING_COUNT; index++) {
            double[] center = center(index);
            double[] before = center(Math.max(index - 1, 0));
            double[] after = center(Math.min(index + 1, RING_COUNT - 1));
            double dx = after[0] - before[0];
            double dy = after[1] - before[1];
            double dz = after[2] - before[2];
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            rings.add(new ElytraRing(
                    center[0], center[1], center[2], radius(index), dx / length, dy / length, dz / length
            ));
        }
        return new ElytraCourse(ID, TEMPLATE, arena, rings);
    }

    /** Main thread. Writes the perch and the gorge without physics; the template is saved right after. */
    public static void paint(World world) {
        ElytraCourse course = course();
        double[][] rings = course.rings().stream()
                .map(ring -> new double[]{ring.x(), ring.y(), ring.z()})
                .toArray(double[][]::new);
        VoxelPainter.paint(world, ElytraGorge.build(course.arenaSpec(), rings));
    }

    private static double[] center(int index) {
        double along = index * SPACING;
        return new double[]{
                SPAWN_X + BEND_AMPLITUDE * Math.sin(2.0 * Math.PI * along / BEND_PERIOD),
                SPAWN_Y - FIRST_DROP - DROP * index / (RING_COUNT - 1),
                SPAWN_Z + FIRST_DISTANCE + along
        };
    }

    private static double radius(int index) {
        if (index == RING_COUNT - 1) {
            return FINISH_RADIUS;
        }
        return index < START_RINGS ? START_RADIUS : RING_RADIUS;
    }
}
