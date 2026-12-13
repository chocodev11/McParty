package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTreeTest {

    private static final int LAUNCHES = 16;
    /** Wool a careful player may need for one stage, out of the 32 they carry. */
    private static final int SAFE_WOOL = 24;
    /** Longest gap, in blocks, that a sprint jump is trusted to clear. */
    private static final int SPRINT_JUMP = 4;

    private static final GreyboxMap MAP = WorldTree.build();
    private static final Voxels V = MAP.voxels();
    /** The map without the plants {@link Walk} would take for something solid. */
    private static final Voxels BARE = bare();
    private static final List<Marker> SPAWNS = MAP.markers("spawn");
    private static final List<Marker> CHECKPOINTS = MAP.markers("checkpoint");
    private static final List<Marker> ROUTE = MAP.markers("route");
    private static final Marker HILL = MAP.markers("hill").getFirst();
    /** Every pose of the climb in order, the hill last. */
    private static final List<Marker> STAGES = new ArrayList<>(CHECKPOINTS);

    static {
        STAGES.add(HILL);
    }

    @Test
    void everyLaunchHasItsOwnColourAndTheSameWayToTheStump() {
        assertEquals(LAUNCHES, SPAWNS.size());
        Set<String> colors = new HashSet<>();
        for (int i = 0; i < LAUNCHES; i++) {
            Marker spawn = SPAWNS.get(i);
            int[] at = cell(spawn);
            assertTrue(Walk.standable(V, at[0], at[1], at[2]), "spawn " + spawn);
            String floor = V.get(at[0], at[1] - 1, at[2]);
            assertTrue(floor.endsWith("_wool") && colors.add(floor), "colour of spawn " + i + ": " + floor);

            int dx = (int) Math.round(-Math.sin(Math.toRadians(spawn.yaw())));
            int dz = (int) Math.round(Math.cos(Math.toRadians(spawn.yaw())));
            int run = 0;
            while (!V.isAir(at[0] + dx * (run + 1), at[1] - 1, at[2] + dz * (run + 1))) {
                run++;
            }
            assertEquals(4, run, "run-up of " + spawn);
            assertEquals(5, wool(i, spawn, CHECKPOINTS.getFirst()), "wool from " + spawn);
        }
    }

    @Test
    void everyStageIsPassableForAPlayerWhoNeverJumpsAGap() {
        int[] expected = {0, 11, 0, 7, 8, 0, 12, 0};
        assertEquals(expected.length, CHECKPOINTS.size());
        for (int i = 0; i < expected.length; i++) {
            assertTrue(STAGES.get(i + 1).y() > STAGES.get(i).y(), "stage " + (i + 2) + " is not higher");
            assertTrue(expected[i] <= SAFE_WOOL);
            assertEquals(expected[i], wool(0, STAGES.get(i), STAGES.get(i + 1)), "wool for stage " + (i + 2));
        }
    }

    /** The bridges have to be built: no run of sprint jumps gets over them, and no jump skips a checkpoint. */
    @Test
    void noStageIsSkippedByJumping() {
        for (Marker spawn : SPAWNS) {
            assertReach(spawn, CHECKPOINTS, SPRINT_JUMP, false);
        }
        for (int i = 0; i + 2 < STAGES.size(); i++) {
            assertReach(STAGES.get(i), STAGES.subList(i + 2, STAGES.size()), SPRINT_JUMP, false);
        }
        for (int bridge : new int[]{1, 6}) {
            assertReach(STAGES.get(bridge), List.of(STAGES.get(bridge + 1)), SPRINT_JUMP, false);
        }
    }

    /** The quick ways: toadstools at most three apart, then a vine. */
    @Test
    void everyShortCutWorksWithoutWool() {
        Marker underTheKnee = Marker.at("toadstool", -20.5, 68, 18.5);
        assertReach(CHECKPOINTS.get(0), List.of(underTheKnee), 3, true);
        assertEquals(0, wool(0, underTheKnee, CHECKPOINTS.get(1)));
        assertReach(CHECKPOINTS.get(4), List.of(CHECKPOINTS.get(5)), 3, true);
        Marker sideStem = Marker.at("ledge", -15.5, 111, 0.5);
        assertReach(CHECKPOINTS.get(7), List.of(sideStem), 3, true);
        assertEquals(0, wool(0, sideStem, HILL));
    }

    /** Vanilla fall and bounce off the cap six below the break: gravity 0.08, drag 0.98, slime turns the speed round. */
    @Test
    void theSlimeCapCarriesARunnerOverTheBreak() {
        double cap = WorldTree.NEST - 5;
        for (double jump : new double[]{0.0, 0.42}) {
            double x = 0;
            double y = WorldTree.NEST + 1;
            double speed = jump;
            while (y + speed > cap) {
                x += 0.28;
                y += speed;
                speed = (speed - 0.08) * 0.98;
            }
            assertTrue(x > 1.7 && x < 7, "misses the cap at " + x);
            y = cap;
            double top = cap;
            for (speed = -speed; speed > 0 || y >= WorldTree.NEST - 1; speed = (speed - 0.08) * 0.98) {
                // the wall of the far side, seven out, holds a runner until the feet are over its edge
                x = Math.min(x + 0.28, y < WorldTree.NEST - 1 ? 6.7 : 99);
                y += speed;
                top = Math.max(top, y);
            }
            assertTrue(top > WorldTree.NEST - 0.6 && x > 7, "bounces to " + top + " at " + x);
        }
    }

    @Test
    void checkpointsAreBroadAndTheWaysThreeWide() {
        for (Marker pose : CHECKPOINTS) {
            int floor = floor(pose, 6);
            assertTrue(floor >= 49, "only " + floor + " blocks to stand on at " + pose);
        }
        for (Marker at : ROUTE) {
            int[] c = cell(at);
            int free = 0;
            for (int d = 0; d < 9; d++) {
                free += footing(c[0] + d % 3 - 1, c[1], c[2] + d / 3 - 1) ? 1 : 0;
            }
            assertTrue(free >= 6, "too narrow at " + at + ": " + free);
        }
    }

    @Test
    void theRouteLeadsFromTheStumpToTheHillInStraightHops() {
        assertTrue(ROUTE.stream().map(at -> at.x() + " " + at.y() + " " + at.z()).toList().containsAll(
                STAGES.stream().map(at -> at.x() + " " + at.y() + " " + at.z()).toList()), "the route misses a stage");
        for (int i = 0; i + 1 < ROUTE.size(); i++) {
            Marker a = ROUTE.get(i);
            Marker b = ROUTE.get(i + 1);
            double length = Math.hypot(b.x() - a.x(), b.z() - a.z());
            assertTrue(length <= 10, "long hop from " + a + " to " + b);
            for (double t = 0; t <= length; t += 0.5) {
                int x = (int) Math.floor(a.x() + (b.x() - a.x()) * t / length);
                int z = (int) Math.floor(a.z() + (b.z() - a.z()) * t / length);
                int y = (int) Math.floor(a.y() + (b.y() - a.y()) * t / length + 0.5);
                assertTrue(footing(x, y, z) || climbs(x, y, z) || buildable(0, x, y - 1, z),
                        "no footing at " + x + " " + y + " " + z + " between " + a + " and " + b);
            }
        }
    }

    @Test
    void theGladeIsOpenAndTheHillIsReachedFromEverySide() {
        int[] top = cell(HILL);
        int floor = floor(HILL, 9);
        assertTrue(floor >= 17 * 17, "glade of " + floor);
        for (int d = 0; d < 25; d++) {
            assertTrue(Walk.standable(V, top[0] + d % 5 - 2, top[1], top[2] + d / 5 - 2), "hill cell " + d);
        }
        Set<Long> reach = Walk.reach(BARE, top[0], top[1], top[2], SPRINT_JUMP);
        for (Facing side : Facing.values()) {
            for (int out = 3; out <= 8; out++) {
                assertTrue(footing(top[0] + side.dx() * out, top[1], top[2] + side.dz() * out),
                        side + " is blocked " + out + " out");
            }
        }
        // nobody sits out the fight in the leaves
        for (long key : reach) {
            assertTrue((key >> 16 & 0xFFFF) <= top[1] + 2, "a way up to " + (key >> 16 & 0xFFFF));
        }
    }

    @Test
    void theArenaHoldsTheWholeCourse() {
        MinigameArenaSpec arena = MAP.arena();
        for (Marker at : MAP.markers()) {
            assertTrue(at.x() > arena.minX() + 10 && at.x() < arena.maxX() - 10 && at.z() > arena.minZ() + 10
                    && at.z() < arena.maxZ() - 10, "too close to the wall: " + at);
        }
        assertTrue(arena.maxY() >= HILL.y() + 12);
        assertTrue(Walk.standable(V, (int) arena.spawnX(), (int) arena.spawnY(), (int) arena.spawnZ()));
        double fall = MAP.markers("fall").getFirst().y();
        assertTrue(fall > arena.minY() + 1 && fall < WorldTree.START - 6);
    }

    // ---- a player who walks, climbs vines and lays wool, but never jumps over a gap ----

    /** Least wool from one pose to the other, for the player who launched from {@code launch}. */
    private static int wool(int launch, Marker from, Marker to) {
        int[] goal = cell(to);
        int[] start = cell(from);
        Set<Long> seen = new HashSet<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>(Comparator.comparingInt(at -> at[3]));
        queue.add(new int[]{start[0], start[1], start[2], 0});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            int x = at[0];
            int y = at[1];
            int z = at[2];
            if (!seen.add(Walk.key(x, y, z))) {
                continue;
            }
            if (x == goal[0] && y == goal[1] && z == goal[2]) {
                return at[3];
            }
            boolean climbing = climbs(x, y, z);
            if (climbing && free(x, y + 1, z) && free(x, y + 2, z)) {
                queue.add(new int[]{x, y + 1, z, at[3]});
            }
            for (Facing side : Facing.values()) {
                int nx = x + side.dx();
                int nz = z + side.dz();
                if (free(x, y + 2, z) && stands(nx, y + 1, nz)) {
                    queue.add(new int[]{nx, y + 1, nz, at[3]});
                }
                if (!free(nx, y, nz) || !free(nx, y + 1, nz)) {
                    continue;
                }
                int drop = 0;
                while (drop < 4 && !stands(nx, y - drop, nz) && !climbs(nx, y - drop, nz)) {
                    drop++;
                }
                if (drop < 4) {
                    queue.add(new int[]{nx, y - drop, nz, at[3]});
                }
                if (!climbing && buildable(launch, nx, y - 1, nz)) {
                    queue.add(new int[]{nx, y, nz, at[3] + 1});
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    private static boolean climbs(int x, int y, int z) {
        return V.get(x, y, z).startsWith("minecraft:vine");
    }

    private static boolean free(int x, int y, int z) {
        return Walk.passable(V, x, y, z) || climbs(x, y, z);
    }

    private static boolean stands(int x, int y, int z) {
        return free(x, y, z) && free(x, y + 1, z) && !free(x, y - 1, z);
    }

    /** Ground at this level or a step off it. */
    private static boolean footing(int x, int y, int z) {
        return stands(x, y, z) || stands(x, y + 1, z) || stands(x, y - 1, z);
    }

    private static boolean buildable(int launch, int x, int y, int z) {
        List<Marker> low = MAP.markers("corridor_min");
        List<Marker> high = MAP.markers("corridor_max");
        for (int i = 0; V.isAir(x, y, z) && i < low.size(); i++) {
            Marker a = low.get(i);
            Marker b = high.get(i);
            if ((i == launch || i >= LAUNCHES) && x >= a.x() && x <= b.x() && y >= a.y() && y <= b.y() && z >= a.z()
                    && z <= b.z()) {
                return true;
            }
        }
        return false;
    }

    /** Columns around a pose that can be walked to from it, at most a step off its level. */
    private static int floor(Marker pose, int radius) {
        int[] at = cell(pose);
        Set<Long> reach = Walk.reach(BARE, at[0], at[1], at[2]);
        int floor = 0;
        for (int x = at[0] - radius; x <= at[0] + radius; x++) {
            for (int z = at[2] - radius; z <= at[2] + radius; z++) {
                floor += reach.contains(Walk.key(x, at[1], z)) || reach.contains(Walk.key(x, at[1] - 1, z))
                        || reach.contains(Walk.key(x, at[1] + 1, z)) ? 1 : 0;
            }
        }
        return floor;
    }

    private static Voxels bare() {
        Voxels bare = WorldTree.build().voxels();
        for (String plant : List.of("vine[north=true]", "vine[east=true]", "firefly_bush", "azalea")) {
            bare.retexture(plant, (x, y, z) -> Voxels.AIR);
        }
        return bare;
    }

    private static void assertReach(Marker from, List<Marker> targets, int jump, boolean expected) {
        int[] at = cell(from);
        Set<Long> reach = Walk.reach(BARE, at[0], at[1], at[2], jump);
        for (Marker target : targets) {
            int[] to = cell(target);
            assertEquals(expected, reach.contains(Walk.key(to[0], to[1], to[2])), "from " + from + " to " + target);
        }
    }

    private static int[] cell(Marker marker) {
        return new int[]{(int) Math.floor(marker.x()), (int) Math.floor(marker.y()), (int) Math.floor(marker.z())};
    }
}
