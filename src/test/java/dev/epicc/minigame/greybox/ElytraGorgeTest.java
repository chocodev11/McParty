package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ElytraCourse;
import dev.epicc.minigame.ElytraDemoCourse;
import dev.epicc.minigame.ElytraRing;
import dev.epicc.minigame.MinigameArenaSpec;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElytraGorgeTest {

    private static final ElytraCourse COURSE = ElytraDemoCourse.course();
    private static final List<ElytraRing> RINGS = COURSE.rings();
    private static final MinigameArenaSpec ARENA = COURSE.arenaSpec();
    private static final Voxels GORGE = build();

    private static final String WATER = "minecraft:water";
    /**
     * Rock keeps this far from the ring line and from a clean glide off every launch spot. The tunnel roof
     * comes closest, over a glide that crosses ring 10 near its top.
     */
    private static final double CLEARANCE = 3.0;
    /** The deck is under the racers' feet at the start, so the clearance counts from a little past its front. */
    private static final double PAST_THE_DECK = 10.0;
    /** Signal smoke climbs about this high above its campfire, and has to stay this far off the flight. */
    private static final int SMOKE_HEIGHT = 24;
    private static final int SMOKE_CLEARANCE = 10;
    /** ElytraMinigame lines players up 1.5 apart across the spawn, so twelve reach this far to each side. */
    private static final double LAUNCH_HALF_LINE = 8.25;
    /** Aim noise of the sloppy pilot in ElytraDemoCourseTest, in degrees. */
    private static final double SLOPPY_AIM = 1.5;
    /** Half the width and the height of a gliding player's box. */
    private static final double GLIDER_HALF_WIDTH = 0.3;
    private static final double GLIDER_HEIGHT = 0.6;
    /** Block light a racer needs to read the cave without Night Vision. */
    private static final int CAVE_LIGHT = 7;

    @Test
    void theRingLineAndCleanGlidesKeepClearOfTheRock() {
        Map<Integer, List<double[]>> byRow = new HashMap<>();
        for (double[] point : flightPath()) {
            if (point[2] >= ARENA.spawnZ() + PAST_THE_DECK) {
                byRow.computeIfAbsent((int) Math.floor(point[2]), row -> new ArrayList<>()).add(point);
            }
        }
        int reach = (int) Math.ceil(CLEARANCE);
        double[] closest = {Double.MAX_VALUE};
        String[] where = new String[1];
        GORGE.forEach((x, y, z, state) -> {
            for (int row = z - reach; row <= z + reach; row++) {
                for (double[] point : byRow.getOrDefault(row, List.of())) {
                    double squared = sq(gap(point[0], x)) + sq(gap(point[1], y)) + sq(gap(point[2], z));
                    if (squared < closest[0]) {
                        closest[0] = squared;
                        where[0] = state + " at " + x + " " + y + " " + z;
                    }
                }
            }
        });
        assertTrue(closest[0] >= sq(CLEARANCE), where[0] + " is " + Math.sqrt(closest[0]) + " from the flight");
    }

    /**
     * Pilots with the aim noise of the sloppy runs in {@code ElytraDemoCourseTest}, from every launch spot. A
     * missed ring is given up once its plane is behind, as a racer would. Their glide box never meets a block.
     */
    @Test
    void sloppyPilotsFromEveryLaunchSpotNeverTouchTheRock() {
        for (long seed = 0; seed < 8; seed++) {
            for (int spot = 0; spot < 12; spot++) {
                double offset = -LAUNCH_HALF_LINE + 1.5 * spot;
                assertNull(crash(offset, new Random(seed * 12 + spot)),
                        "the sloppy pilot from launch spot " + spot + " (seed " + seed + ") hits");
            }
        }
    }

    /** Smoke is not a block, so the clearance above misses it: a column by the line hides the next ring. */
    @Test
    void noSmokeColumnRisesBesideTheRacingLine() {
        List<double[]> flight = flightPath();
        GORGE.forEach((x, y, z, state) -> {
            if (!state.contains("campfire")) {
                return;
            }
            for (double[] point : flight) {
                double rise = Math.max(0, Math.max(y - point[1], point[1] - y - SMOKE_HEIGHT));
                double squared = sq(point[0] - x - 0.5) + sq(rise) + sq(point[2] - z - 0.5);
                assertTrue(squared >= sq(SMOKE_CLEARANCE),
                        "the smoke at " + x + " " + y + " " + z + " is " + Math.sqrt(squared) + " from the flight");
            }
        });
    }

    @Test
    void twelveRacersStandOnTheDeckFacingAnOpenDrop() {
        int deck = (int) ARENA.spawnY() - 1;
        int front = (int) Math.floor(ARENA.spawnZ());
        for (int spot = 0; spot < 12; spot++) {
            int x = (int) Math.floor(ARENA.spawnX() - LAUNCH_HALF_LINE + 1.5 * spot);
            assertTrue(!GORGE.isAir(x, deck, front), "no deck under launch spot " + spot);
            for (int z = front; z <= front + 30; z++) {
                for (int y = deck + 1; y <= deck + 3; y++) {
                    assertTrue(GORGE.isAir(x, y, z), "launch spot " + spot + " is blocked at " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void theLaunchAreaIsTheSameOnBothSidesOfTheSpawn() {
        int ahead = (int) RINGS.getFirst().z() - 5;
        GORGE.forEach((x, y, z, state) -> {
            if (z <= ahead) {
                // the spawn is at x 0.5, so cell x mirrors to cell -x; get leaves fence links out
                assertEquals(GORGE.get(x, y, z), GORGE.get(-x, y, z), "not mirrored at " + x + " " + y + " " + z);
            }
        });
    }

    @Test
    void canyonWallsStandOnBothSidesFromTheSecondRingToTheCrater() {
        for (ElytraRing ring : RINGS.subList(1, RINGS.size() - 1)) {
            for (int side : new int[]{-1, 1}) {
                assertTrue(wallDistance(ring.x(), ring.y(), ring.z(), side) <= 40,
                        "no wall on side " + side + " of the ring at z " + ring.z());
            }
        }
    }

    /** Halfway between rings 4-5, 5-6 and 6-7 one wall swings in close while the other stands back. */
    @Test
    void theSlalomWallsSwingInFromAlternateSides() {
        int close = 1;
        for (int ring = 3; ring <= 5; ring++) {
            double[] middle = between(ring);
            double near = wallDistance(middle[0], middle[1], middle[2], close);
            double far = wallDistance(middle[0], middle[1], middle[2], -close);
            assertTrue(near <= 11 && far - near >= 5,
                    "after ring " + (ring + 1) + " the walls are " + near + " and " + far + " off the line");
            close = -close;
        }
    }

    /** The landmark of each slalom bend: a lava fall runs down the wall that stands back, past the racers' height. */
    @Test
    void aLavaFallPoursDownTheFarWallOfEachSlalomBend() {
        int far = -1;
        for (int ring = 3; ring <= 5; ring++) {
            double[] middle = between(ring);
            int x = (int) Math.floor(middle[0]) + far * wallDistance(middle[0], middle[1], middle[2], far);
            String seen = GORGE.get(x, (int) Math.floor(middle[1]), (int) Math.floor(middle[2]));
            assertTrue(LavaFlow.isLava(seen), "the far wall after ring " + (ring + 1) + " shows " + seen);
            far = -far;
        }
    }

    /** Rings 8-10 fly through a tunnel: rock over the line and walls on both sides, a little wider in the hall. */
    @Test
    void aTunnelCoversRingsEightToTen() {
        for (ElytraRing ring : RINGS.subList(7, 10)) {
            assertTrue(roofed(ring.x(), ring.y(), ring.z()), "no roof over the ring at z " + ring.z());
            for (int side : new int[]{-1, 1}) {
                assertTrue(wallDistance(ring.x(), ring.y(), ring.z(), side) <= 18,
                        "the tunnel is open on side " + side + " at z " + ring.z());
            }
        }
    }

    /** Block light only, from the glowing blocks and the lava: the sky does not reach into the tunnel. */
    @Test
    void theTunnelIsLitWithoutNightVision() {
        List<double[]> roofed = new ArrayList<>();
        for (double[] point : ringLine()) {
            if (point[2] > RINGS.get(6).z() && point[2] < RINGS.get(10).z() && roofed(point[0], point[1], point[2])) {
                roofed.add(point);
            }
        }
        assertTrue(roofed.size() > 400, "the tunnel is only " + roofed.size() / 4 + " blocks long");
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
                Integer.MIN_VALUE};
        for (double[] point : roofed) {
            for (int axis = 0; axis < 3; axis++) {
                box[axis] = Math.min(box[axis], (int) Math.floor(point[axis]) - 20);
                box[axis + 3] = Math.max(box[axis + 3], (int) Math.floor(point[axis]) + 20);
            }
        }
        Light light = new Light(box);
        for (double[] point : roofed) {
            int level = light.at((int) Math.floor(point[0]), (int) Math.floor(point[1]), (int) Math.floor(point[2]));
            assertTrue(level >= CAVE_LIGHT, "light " + level + " on the line at z " + point[2]);
        }
    }

    /** Three low arches span the technical run, halfway between rings 12-13, 13-14 and 14-15. */
    @Test
    void lowArchesSpanTheTechnicalRun() {
        for (int ring = 11; ring <= 13; ring++) {
            double[] middle = between(ring);
            int x = (int) Math.floor(middle[0]);
            int y = (int) Math.floor(middle[1]);
            int z = (int) Math.floor(middle[2]);
            int under = y + 1;
            while (under <= y + 12 && GORGE.isAir(x, under, z)) {
                under++;
            }
            assertTrue(under > y + 5 && under <= y + 9, "the arch after ring " + (ring + 1) + " is " + (under - y) + " up");
        }
    }

    @Test
    void theLavaRiverRunsFromBehindThePerchToTheCrater() {
        Set<Integer> rows = new HashSet<>();
        GORGE.forEach((x, y, z, state) -> {
            if (LavaFlow.isLava(state)) {
                rows.add(z);
            }
        });
        for (int z = -12; z <= (int) RINGS.getLast().z() - 40; z++) {
            assertTrue(rows.contains(z), "the river breaks at z " + z);
        }
    }

    @Test
    void theFinishRingHangsOverTheCraterLake() {
        ElytraRing finish = RINGS.getLast();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                int x = (int) Math.floor(finish.x()) + dx;
                int z = (int) Math.floor(finish.z()) + dz;
                int y = (int) finish.y();
                while (y > ARENA.minY() && GORGE.isAir(x, y, z)) {
                    y--;
                }
                assertEquals(WATER, GORGE.get(x, y, z), "below the finish at " + x + " " + z);
            }
        }
    }

    /** The flows are real lava: painted at rest, so none of it moves, spreads or drains once the map is loaded. */
    @Test
    void theLavaIsAtRest() {
        assertEquals(0, LavaFlow.settle(build()));
    }

    /** Lava would wash away anything thin beside it, and turn to stone where it meets water. */
    @Test
    void theLavaTouchesOnlyAirAndWholeBlocks() {
        int[][] sides = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0}};
        GORGE.forEach((x, y, z, state) -> {
            if (!LavaFlow.isLava(state)) {
                return;
            }
            for (int[] side : sides) {
                String next = GORGE.get(x + side[0], y + side[1], z + side[2]);
                assertFalse(next.equals(WATER) || next.contains("campfire") || next.contains("carpet")
                        || next.contains("fence") || next.contains("lantern") || next.contains("banner"),
                        next + " beside the lava at " + x + " " + y + " " + z);
            }
        });
    }

    @Test
    void theLakeCannotDrain() {
        int[][] open = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, -1, 0}};
        GORGE.forEach((x, y, z, state) -> {
            if (!state.equals(WATER)) {
                return;
            }
            for (int[] side : open) {
                String next = GORGE.get(x + side[0], y + side[1], z + side[2]);
                assertFalse(next.equals(Voxels.AIR) || next.contains("campfire"),
                        "water leaks at " + x + " " + y + " " + z);
            }
        });
    }

    /**
     * The tall smoke needs hay under the campfire, and lava can set hay alight up to three blocks above it
     * and three to the side (LavaFluid#randomTick, 26.1.2).
     */
    @Test
    void everySmokeFireStandsOnHayOutOfReachOfTheLava() {
        int[] fires = {0};
        GORGE.forEach((x, y, z, state) -> {
            if (!state.contains("campfire")) {
                return;
            }
            fires[0]++;
            assertEquals("minecraft:hay_block", GORGE.get(x, y - 1, z), "under the fire at " + x + " " + y + " " + z);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -3; dy <= 0; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        assertFalse(LavaFlow.isLava(GORGE.get(x + dx, y - 1 + dy, z + dz)),
                                "lava near " + x + " " + y + " " + z);
                    }
                }
            }
        });
        assertTrue(fires[0] > 0, "no thermal vent smokes");
    }

    /** The wood and leaves in the walls and on the ledges stay out of the lava's reach, as the hay does. */
    @Test
    void noWoodOrShrubCanCatchFireFromTheLava() {
        GORGE.forEach((x, y, z, state) -> {
            if (!LavaFlow.isLava(state)) {
                return;
            }
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -1; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        String near = GORGE.get(x + dx, y + dy, z + dz);
                        assertTrue(!near.contains("_wood") && !near.contains("leaves") && !near.contains("carpet"),
                                near + " within reach of the lava at " + x + " " + y + " " + z);
                    }
                }
            }
        });
    }

    @Test
    void staysSmallEnoughToCloneForEveryParty() {
        assertTrue(GORGE.count() <= 155_000, GORGE.count() + " blocks");
    }

    private static Voxels build() {
        return ElytraGorge.build(ARENA, RINGS.stream()
                .map(ring -> new double[]{ring.x(), ring.y(), ring.z()})
                .toArray(double[][]::new));
    }

    /** Blocks from a point on the line to the first block at its height towards {@code side} (-1 is -X). */
    private static int wallDistance(double x, double y, double z, int side) {
        int distance = 0;
        while (distance <= 60 && GORGE.isAir((int) Math.floor(x) + side * distance, (int) Math.floor(y),
                (int) Math.floor(z))) {
            distance++;
        }
        return distance;
    }

    /** Rock within ten blocks over a point. */
    private static boolean roofed(double x, double y, double z) {
        for (int up = 1; up <= 10; up++) {
            if (!GORGE.isAir((int) Math.floor(x), (int) Math.floor(y) + up, (int) Math.floor(z))) {
                return true;
            }
        }
        return false;
    }

    /** The point on the ring line halfway between ring {@code index} and the next one. */
    private static double[] between(int index) {
        ElytraRing a = RINGS.get(index);
        ElytraRing b = RINGS.get(index + 1);
        return new double[]{(a.x() + b.x()) / 2, (a.y() + b.y()) / 2, (a.z() + b.z()) / 2};
    }

    /**
     * The first block the glide box of a sloppy pilot started {@code offset} across the launch line meets, or
     * null when the pilot reaches the finish plane clean.
     */
    private static String crash(double offset, Random random) {
        double[] pos = {ARENA.spawnX() + offset, ARENA.spawnY(), ARENA.spawnZ()};
        double[] vel = {0.0, 0.75, 0.65};
        double yawError = 0.0;
        double pitchError = 0.0;
        int next = 0;
        for (int tick = 0; tick < 20 * 90 && next < RINGS.size(); tick++) {
            ElytraRing target = RINGS.get(next);
            double dx = target.x() - pos[0];
            double dy = target.y() - pos[1];
            double dz = target.z() - pos[2];
            yawError = 0.9 * yawError + random.nextGaussian() * SLOPPY_AIM;
            pitchError = 0.9 * pitchError + random.nextGaussian() * SLOPPY_AIM;
            double pitch = Math.clamp(Math.atan2(-dy, Math.hypot(dx, dz)) + Math.toRadians(pitchError),
                    Math.toRadians(-45.0), Math.toRadians(65.0));
            double[] from = pos.clone();
            glide(vel, Math.atan2(-dx, dz) + Math.toRadians(yawError), pitch);
            for (int axis = 0; axis < 3; axis++) {
                pos[axis] += vel[axis];
            }
            String hit = touches(from, pos);
            if (hit != null) {
                return hit;
            }
            if (pos[2] >= target.z()) {
                next++;
            }
        }
        return next == RINGS.size() ? null : "nothing, but never reaches the finish";
    }

    /** The first block the glide box meets moving from {@code from} to {@code to}, in quarter steps. */
    private static String touches(double[] from, double[] to) {
        for (int step = 1; step <= 4; step++) {
            double x = from[0] + (to[0] - from[0]) * step / 4;
            double y = from[1] + (to[1] - from[1]) * step / 4;
            double z = from[2] + (to[2] - from[2]) * step / 4;
            for (int bx = (int) Math.floor(x - GLIDER_HALF_WIDTH); bx <= (int) Math.floor(x + GLIDER_HALF_WIDTH); bx++) {
                for (int by = (int) Math.floor(y); by <= (int) Math.floor(y + GLIDER_HEIGHT); by++) {
                    for (int bz = (int) Math.floor(z - GLIDER_HALF_WIDTH); bz <= (int) Math.floor(z + GLIDER_HALF_WIDTH); bz++) {
                        if (!GORGE.isAir(bx, by, bz)) {
                            return GORGE.get(bx, by, bz) + " at " + bx + " " + by + " " + bz;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Points every quarter block along the straight ring line and along a clean glide from each launch spot. */
    private static List<double[]> flightPath() {
        List<double[]> points = ringLine();
        for (double offset = -LAUNCH_HALF_LINE; offset <= LAUNCH_HALF_LINE; offset += 1.5) {
            sample(fly(offset), points);
        }
        return points;
    }

    /** Points every quarter block along the straight line from the spawn through every ring. */
    private static List<double[]> ringLine() {
        List<double[]> line = new ArrayList<>();
        line.add(new double[]{ARENA.spawnX(), ARENA.spawnY(), ARENA.spawnZ()});
        for (ElytraRing ring : RINGS) {
            line.add(new double[]{ring.x(), ring.y(), ring.z()});
        }
        List<double[]> points = new ArrayList<>();
        sample(line, points);
        return points;
    }

    private static void sample(List<double[]> line, List<double[]> into) {
        for (int i = 1; i < line.size(); i++) {
            double[] a = line.get(i - 1);
            double[] b = line.get(i);
            int steps = (int) Math.ceil(4 * Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2])));
            for (int step = 0; step <= steps; step++) {
                double t = (double) step / steps;
                into.add(new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t});
            }
        }
    }

    /**
     * The pilot of {@code ElytraDemoCourseTest} without aim noise, started {@code offset} across the launch
     * line: one position per tick until the finish. A ring counts within 2 blocks of its edge here, because
     * this only needs to know where the glide goes; scoring the rings is that other test's job.
     */
    private static List<double[]> fly(double offset) {
        double[] pos = {ARENA.spawnX() + offset, ARENA.spawnY(), ARENA.spawnZ()};
        double[] vel = {0.0, 0.75, 0.65};
        List<double[]> flown = new ArrayList<>();
        flown.add(pos.clone());
        int next = 0;
        for (int tick = 0; tick < 20 * 90 && next < RINGS.size(); tick++) {
            ElytraRing target = RINGS.get(next);
            double dx = target.x() - pos[0];
            double dy = target.y() - pos[1];
            double dz = target.z() - pos[2];
            double pitch = Math.clamp(Math.atan2(-dy, Math.hypot(dx, dz)), Math.toRadians(-45.0), Math.toRadians(65.0));

            Location from = new Location(null, pos[0], pos[1], pos[2]);
            glide(vel, Math.atan2(-dx, dz), pitch);
            pos[0] += vel[0];
            pos[1] += vel[1];
            pos[2] += vel[2];
            flown.add(pos.clone());
            Location to = new Location(null, pos[0], pos[1], pos[2]);
            while (next < RINGS.size() && RINGS.get(next).collision(from, to, 2.0).isPresent()) {
                next++;
            }
        }
        assertEquals(RINGS.size(), next, "the pilot starting at " + offset + " misses a ring");
        return flown;
    }

    /** Same step as {@code ElytraDemoCourseTest}; pitch is positive looking down. */
    private static void glide(double[] vel, double yaw, double pitch) {
        double lookX = -Math.sin(yaw) * Math.cos(pitch);
        double lookZ = Math.cos(yaw) * Math.cos(pitch);
        double lookHorizontal = Math.hypot(lookX, lookZ);
        double speedHorizontal = Math.hypot(vel[0], vel[2]);
        double lift = sq(Math.cos(pitch));
        vel[1] += 0.08 * (-1.0 + lift * 0.75);
        if (vel[1] < 0.0) {
            double convert = vel[1] * -0.1 * lift;
            vel[0] += lookX * convert / lookHorizontal;
            vel[1] += convert;
            vel[2] += lookZ * convert / lookHorizontal;
        }
        if (pitch < 0.0) {
            double convert = speedHorizontal * -Math.sin(pitch) * 0.04;
            vel[0] -= lookX * convert / lookHorizontal;
            vel[1] += convert * 3.2;
            vel[2] -= lookZ * convert / lookHorizontal;
        }
        vel[0] += (lookX / lookHorizontal * speedHorizontal - vel[0]) * 0.1;
        vel[2] += (lookZ / lookHorizontal * speedHorizontal - vel[2]) * 0.1;
        vel[0] *= 0.99;
        vel[1] *= 0.98;
        vel[2] *= 0.99;
    }

    /** Distance along one axis from a coordinate to the block cell that starts at {@code cell}. */
    private static double gap(double value, int cell) {
        return Math.max(0, Math.max(cell - value, value - cell - 1));
    }

    private static double sq(double value) {
        return value * value;
    }

    /**
     * Block light in a box: every source spreads through air, one level less per block, the way vanilla
     * lights a cave. Lava and the glowing blocks give 15, magma 3.
     */
    private static final class Light {
        private final int[] min;
        private final int[] size;
        private final int[] levels;

        Light(int[] box) {
            min = new int[]{box[0], box[1], box[2]};
            size = new int[]{box[3] - box[0] + 1, box[4] - box[1] + 1, box[5] - box[2] + 1};
            levels = new int[size[0] * size[1] * size[2]];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            for (int x = box[0]; x <= box[3]; x++) {
                for (int y = box[1]; y <= box[4]; y++) {
                    for (int z = box[2]; z <= box[5]; z++) {
                        int emitted = emission(GORGE.get(x, y, z));
                        if (emitted > 0) {
                            levels[index(x, y, z)] = emitted;
                            queue.add(new int[]{x, y, z});
                        }
                    }
                }
            }
            int[][] sides = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
            while (!queue.isEmpty()) {
                int[] cell = queue.poll();
                int spread = levels[index(cell[0], cell[1], cell[2])] - 1;
                for (int[] side : sides) {
                    int x = cell[0] + side[0];
                    int y = cell[1] + side[1];
                    int z = cell[2] + side[2];
                    if (inside(x, y, z) && GORGE.isAir(x, y, z) && levels[index(x, y, z)] < spread) {
                        levels[index(x, y, z)] = spread;
                        queue.add(new int[]{x, y, z});
                    }
                }
            }
        }

        int at(int x, int y, int z) {
            return levels[index(x, y, z)];
        }

        private static int emission(String state) {
            if (LavaFlow.isLava(state) || state.contains("shroomlight") || state.contains("lantern")
                    || state.contains("campfire") && state.contains("lit=true")) {
                return 15;
            }
            return state.contains("magma_block") ? 3 : 0;
        }

        private boolean inside(int x, int y, int z) {
            return x >= min[0] && y >= min[1] && z >= min[2]
                    && x < min[0] + size[0] && y < min[1] + size[1] && z < min[2] + size[2];
        }

        private int index(int x, int y, int z) {
            return ((x - min[0]) * size[1] + (y - min[1])) * size[2] + (z - min[2]);
        }
    }
}
