package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedRaceCanyonTest {

    /** Spec defaults for the plugin-driven pads, and the vanilla motion they act on. */
    private static final double PAD_FORWARD = 1.6;
    private static final double PAD_UP = 0.9;
    private static final double FAN_LIFT = 0.6;
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.91;
    private static final double SPRINT_AIR = 0.026;
    private static final double AIR = 0.02;
    /** Standing on a normal block: drag on the first tick of a launch, and input against {@link #SPRINT_AIR}. */
    private static final double GROUND_DRAG = 0.6 * 0.91;
    private static final double SPEED_TWO_PUSH = 7.0;
    private static final double SPEED_THREE_PUSH = 8.0;
    /** Roughly the pace of a Speed II sprint, in blocks per second. */
    private static final double SPEED_TWO = 7.8;
    /** Standing level of the finish, the lowest the track gets; anything below is a fall. */
    private static final int LOWEST_FLOOR = 66;
    /** What the track is paved with; anything else under a racer's feet is scenery to keep them off. */
    private static final Set<String> PAVING = Set.of("polished_andesite", "andesite", "polished_andesite_stairs",
            "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "crimson_nylium", "shroomlight",
            "polished_deepslate", "polished_basalt", "red_mushroom_block", "mushroom_stem", "packed_ice", "soul_sand",
            "honey_block", "white_concrete", "black_concrete");
    /** The natural rock every built thing stands on, from the lava up to the peaks. */
    private static final Set<String> ROCK = Set.of("blackstone", "basalt", "smooth_basalt", "deepslate",
            "cobbled_deepslate", "tuff");

    private final GreyboxMap map = SpeedRaceCanyon.build();
    private final Voxels v = map.voxels();
    private final List<Marker> corners = map.markers("plane");
    private final List<Marker> kill = map.markers("kill");
    /** Where the main route goes through the planes, in order. */
    private final List<Crossing> routeCrossings = crossings(SpeedRaceCanyon.ROUTE);

    @Test
    void twelveRacersWaitInTwoRowsOfSixOnAThirteenWidePlaza() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        Set<Double> rows = new HashSet<>();
        Set<Double> columns = new HashSet<>();
        for (Marker spawn : spawns) {
            rows.add(spawn.z());
            columns.add(spawn.x());
            assertEquals(0.0f, spawn.yaw(), "faces down the track");
            assertTrue(spawn.z() < SpeedRaceCanyon.GATE_Z, "behind the gate");
            assertTrue(standable(spawn), "spawn on floor");
        }
        assertEquals(2, rows.size());
        assertEquals(6, columns.size());
        double[] x = columns.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        for (int i = 1; i < x.length; i++) {
            assertEquals(2.0, x[i] - x[i - 1], "columns two apart");
        }
        double[] z = rows.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        assertEquals(2.0, z[1] - z[0], "rows two apart");
        assertEquals(13, width(-44, 86, (int) Math.floor(z[0]), 1, 0), "plaza width");
    }

    @Test
    void theBarrierGateHoldsTheGridAndOpensTheTrack() {
        List<Marker> gate = map.markers("gate");
        assertEquals(27, gate.size(), "9 wide, 3 high");
        for (Marker block : gate) {
            assertEquals("minecraft:barrier", v.get(cell(block.x()), cell(block.y()), cell(block.z())));
        }
        MinigameArenaSpec arena = map.arena();
        int sx = cell(arena.spawnX());
        int sy = cell(arena.spawnY());
        int sz = cell(arena.spawnZ());
        for (long key : Walk.reach(v, sx, sy, sz, 3)) {
            assertTrue((short) key < SpeedRaceCanyon.GATE_Z, "escaped the closed gate to z " + (short) key);
        }
        Voxels open = opened();
        assertTrue(Walk.reach(open, sx, sy, sz, 3).contains(Walk.key(-44, 84, -27)), "gate open");
    }

    @Test
    void theCentrelineIsWithinSpecOnEveryLine() {
        double main = length(SpeedRaceCanyon.ROUTE);
        double fastest = main;
        for (int[][] shortcut : SpeedRaceCanyon.SHORTCUTS) {
            fastest -= length(replacedBy(shortcut)) - length(shortcut);
        }
        assertTrue(main >= 350 && main <= 450, "main route " + main);
        assertTrue(fastest >= 350 && fastest <= 450, "with both shortcuts " + fastest);
    }

    @Test
    void theMainRouteRunsFromStartToFinishOnFootExceptOverThePadGap() {
        Voxels open = opened();
        Set<Long> first = Walk.reach(open, -44, 86, -72, 3);
        for (Marker pad : map.markers("trampoline")) {
            assertTrue(first.contains(key(pad)), "pad out of reach");
        }
        assertFalse(first.contains(Walk.key(-44, 82, -10)), "the gap needs the pads");
        assertTrue(first.contains(key(map.markers("checkpoint").get(0))), "first checkpoint");

        Set<Long> rest = Walk.reach(open, -44, 82, -10, 3);
        List<Marker> checkpoints = map.markers("checkpoint");
        for (int i = 1; i < checkpoints.size(); i++) {
            assertTrue(rest.contains(key(checkpoints.get(i))), "checkpoint " + (i + 1) + " out of reach");
        }
        assertTrue(rest.contains(key(map.markers("finish").get(0))), "finish out of reach");
    }

    @Test
    void everyTrampolineThrowsARacerOntoTheFarDeckFromAnywhereOnTheCap() {
        List<Marker> pads = map.markers("trampoline");
        assertEquals(3, pads.size());
        for (Marker pad : pads) {
            for (int x = cell(pad.x()) - 1; x <= cell(pad.x()) + 1; x++) {
                for (int z = cell(pad.z()) - 2; z <= cell(pad.z()) + 2; z++) {
                    assertTrue(cap(v, x, cell(pad.y()) - 1, z), "cap missing at " + x + " " + z);
                }
            }
            // front edge to back edge: the launch takes whatever speed the ground leaves it
            for (double x = pad.x() - 1.2; x <= pad.x() + 1.2; x += 0.6) {
                for (double z = pad.z() - 2.5; z <= pad.z() + 2.5; z += 0.5) {
                    for (double push : new double[]{0.0, SPRINT_AIR}) {
                        for (double strafe : new double[]{-AIR, 0.0, AIR}) {
                            assertLandsAcross(x, pad.y(), z, push, strafe, true);
                        }
                    }
                }
                // a late velocity packet launches a racer who has already run off the end of the cap
                for (double[] late : new double[][]{{84, -22.5}, {83.3, -22}, {82.5, -21.5}}) {
                    for (double push : new double[]{0.0, SPRINT_AIR}) {
                        assertLandsAcross(x, late[0], late[1], push, 0.0, false);
                    }
                }
            }
        }
    }

    @Test
    void noSprintJumpFromTheRunInClearsTheCaps() {
        double front = map.markers("trampoline").get(0).z() - 2.5;
        double back = front + 5;
        // steady Speed III sprint, plus the boost a sprint jump adds
        double takeOff = 0.245 + 0.2;
        for (double x = -47.6; x <= -39.4; x += 0.4) {
            for (double z = front - 7; z < front; z += 0.1) {
                double[] landing = fly(v, x, 84, z, 0, 0.42, takeOff, 0, SPRINT_AIR, SPEED_THREE_PUSH, null);
                assertNotNull(landing, "jumped into the gap from " + x + " " + z);
                assertTrue(landing[2] < back, "cleared the cap from " + x + " " + z + " to " + landing[2]);
            }
        }
    }

    @Test
    void theFanLiftsARacerOntoTheHighRoute() {
        Marker fan = map.markers("fan").get(0);
        Marker top = map.markers("fan_top").get(0);
        double rise = top.y() - fan.y();
        assertTrue(rise >= 6 && rise <= 10, "lift " + rise);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = cell(fan.y()); y <= cell(top.y()) + 4; y++) {
                    assertTrue(v.isAir(cell(fan.x()) + dx, y, cell(fan.z()) + dz), "column blocked at y " + y);
                }
            }
        }
        // running in with speed and standing still until high enough to push on, whether the game keeps the
        // racer's sideways velocity or overwrites it with zero
        for (boolean running : new boolean[]{true, false}) {
            for (boolean zeroed : new boolean[]{false, true}) {
                double[] landing = blow(v, running ? fan.x() - 1.0 : fan.x(), fan.z(), running ? 0.28 : 0.0,
                        1, 0, running ? fan.y() : top.y() - 1, zeroed, null);
                String run = "running " + running + " zeroed " + zeroed;
                assertNotNull(landing, "fell, " + run);
                assertTrue(landing[1] == 80.0 && landing[0] > fan.x() + 1.5,
                        run + " ended at " + landing[0] + " " + landing[1]);
            }
        }
        assertTrue(Walk.reach(v, -31, 80, 40, 3).contains(Walk.key(-12, 72, 40)), "high route to the rejoin");
        assertEquals(3, width(-25, 80, 40, 0, 1), "high route is narrow");
    }

    @Test
    void tenCheckpointsRunInOrderAndRespawnAwayFromEdges() {
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        assertEquals(10, poses.size());
        assertEquals(1, map.markers("finish").size());
        poses.addAll(map.markers("finish"));
        assertEquals(22, map.markers("plane").size(), "two corners per checkpoint and finish");

        List<Crossing> crossings = crossings(SpeedRaceCanyon.ROUTE);
        assertEquals(11, crossings.size(), "each plane exactly once");
        double last = 0;
        for (int i = 0; i < crossings.size(); i++) {
            assertEquals(i, crossings.get(i).plane(), "out of order");
            double spacing = crossings.get(i).along() - last;
            assertTrue(spacing >= 30 && spacing <= 46, "spacing " + spacing + " before checkpoint " + (i + 1));
            last = crossings.get(i).along();
        }
        for (int i = 0; i < poses.size(); i++) {
            Marker pose = poses.get(i);
            int x = cell(pose.x());
            int y = cell(pose.y());
            int z = cell(pose.z());
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    assertTrue(Walk.standable(v, x + dx, y, z + dz), "checkpoint " + (i + 1) + " near an edge");
                }
            }
            // looking the way the route runs through it
            double yaw = Math.toRadians(pose.yaw());
            double ran = progress(pose.x() - Math.sin(yaw), pose.z() + Math.cos(yaw)) - progress(pose.x(), pose.z());
            assertEquals(1.0, ran, 0.01, "checkpoint " + (i + 1) + " faces the wrong way");
        }
    }

    @Test
    void shortcutsCrossTheSameCheckpointsAndSaveTwoToFourSeconds() {
        assertTrue(SpeedRaceCanyon.SHORTCUTS.length >= 2 && SpeedRaceCanyon.SHORTCUTS.length <= 3);
        for (int[][] shortcut : SpeedRaceCanyon.SHORTCUTS) {
            int[][] replaced = replacedBy(shortcut);
            List<Integer> straight = crossings(shortcut).stream().map(Crossing::plane).toList();
            List<Integer> around = crossings(replaced).stream().map(Crossing::plane).toList();
            assertFalse(around.isEmpty(), "this check needs a plane beside the shortcut");
            assertEquals(around, straight, "shortcut skips a checkpoint");
            double seconds = (length(replaced) - length(shortcut)) / SPEED_TWO;
            assertTrue(seconds >= 2 && seconds <= 4, "saves " + seconds + " s");
        }
    }

    @Test
    void noWalkJumpDropOrPadReachesTheFinishAroundACheckpoint() {
        Map<Long, List<long[]>> moves = moveGraph(opened());
        assertTrue(finishes(moves, 0), "the move model must be able to finish at all");
        for (int plane = 0; plane < 11; plane++) {
            assertFalse(finishes(moves, 1 << plane), "the finish is reachable around checkpoint " + (plane + 1));
        }
    }

    @Test
    void everyPlaceARacerCanGetToIsTrackInsideTheArena() {
        Voxels open = opened();
        MinigameArenaSpec arena = map.arena();
        Set<Long> pads = new HashSet<>();
        for (Marker pad : map.markers("boost")) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    pads.add(Walk.key(cell(pad.x()) + dx, cell(pad.y()), cell(pad.z()) + dz));
                }
            }
        }
        for (long key : moveGraph(open).keySet()) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            String floor = id(open.get(x, y - 1, z));
            // rock, slag, posts and buildings are scenery: a racer up there is off the route and may be stuck
            boolean paved = PAVING.contains(floor) || floor.equals("spruce_planks") && y == 72
                    || floor.equals("magma_block") && pads.contains(key);
            assertTrue(paved, "perch on " + floor + " at " + x + " " + y + " " + z);
            // the boundary clamps a racer back inside, so a stretch of track outside it could not be raced
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ()
                    && y >= arena.minY() && y <= arena.maxY(), "outside the arena at " + x + " " + y + " " + z);
        }
    }

    @Test
    void eachSetOfSlowLanesLeavesOneCleanLaneThatNeedsATwoBlockJump() {
        int floor = 71;
        List<Integer> clean = new ArrayList<>();
        for (int[] set : new int[][]{{-7, 5}, {14, 25}}) {
            int before = clean.size();
            for (int lane = 36; lane <= 42; lane += 3) {
                boolean sticky = true;
                int webbed = 0;
                List<Integer> gaps = new ArrayList<>();
                for (int x = set[0]; x <= set[1]; x++) {
                    boolean open = true;
                    boolean web = false;
                    for (int z = lane; z < lane + 3; z++) {
                        String id = id(v.get(x, floor, z));
                        open &= id.equals("air");
                        sticky &= id.equals("honey_block") || id.equals("soul_sand");
                        web |= v.get(x, floor + 1, z).equals("minecraft:cobweb");
                    }
                    webbed += web ? 1 : 0;
                    if (open) {
                        gaps.add(x);
                    }
                }
                // cobwebs in every other row of the lane, or honey or soul sand all the way
                boolean slow = sticky || webbed * 2 >= set[1] - set[0];
                if (slow) {
                    assertTrue(gaps.isEmpty(), "slow lane z " + lane + " has a hole at x " + gaps);
                    continue;
                }
                assertEquals(2, gaps.size(), "clean lane z " + lane + " jump " + gaps);
                assertEquals(1, gaps.get(1) - gaps.get(0), "one gap two blocks long, not two holes");
                clean.add(lane);
            }
            assertEquals(before + 1, clean.size(), "exactly one clean lane in the set from x " + set[0]);
        }
        assertNotEquals(clean.get(0), clean.get(1), "the clean lane must move to another lane");
    }

    @Test
    void nothingBuiltHangsInTheAir() {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> held = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (rock(state) || y <= SpeedRaceCanyon.LAVA) {
                held.add(Walk.key(x, y, z));
                queue.add(new int[]{x, y, z});
            }
        });
        int[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] face : faces) {
                int x = at[0] + face[0];
                int y = at[1] + face[1];
                int z = at[2] + face[2];
                if (!v.isAir(x, y, z) && held.add(Walk.key(x, y, z))) {
                    queue.add(new int[]{x, y, z});
                }
            }
        }
        v.forEach((x, y, z, state) ->
                assertTrue(held.contains(Walk.key(x, y, z)), state + " floats at " + x + " " + y + " " + z));
    }

    @Test
    void theParkourShortcutIsFourRealJumps() {
        Voxels blocked = opened();
        // close the way round the rock spur
        blocked.fill(40, 71, 27, 44, 90, 27, "barrier");
        assertTrue(Walk.reach(blocked, 30, 72, 38, 3).contains(Walk.key(30, 72, 14)), "stakes not jumpable");
        assertFalse(Walk.reach(blocked, 30, 72, 38, 0).contains(Walk.key(30, 72, 14)), "no jump needed");
        assertFalse(Walk.reach(blocked, 30, 72, 38, 1).contains(Walk.key(30, 72, 14)), "gaps too small");
    }

    @Test
    void coinsSitOnFloorInClustersOfThreeToFive() {
        List<Marker> coins = map.markers("coin");
        assertTrue(coins.size() >= 25 && coins.size() <= 40, coins.size() + " coins");
        int cluster = 1;
        for (int i = 0; i < coins.size(); i++) {
            Marker coin = coins.get(i);
            assertTrue(standable(coin), "floating coin " + i);
            boolean ends = i == coins.size() - 1
                    || Math.hypot(coins.get(i + 1).x() - coin.x(), coins.get(i + 1).z() - coin.z()) > 8;
            if (ends) {
                assertTrue(cluster >= 3 && cluster <= 5, "cluster of " + cluster + " ending at coin " + i);
                cluster = 1;
            } else {
                cluster++;
            }
        }
    }

    @Test
    void theTrackIsFiveToNineWideExceptWhereTheSpecAllowsThree() {
        Voxels open = opened();
        int[][] route = SpeedRaceCanyon.ROUTE;
        int sampled = 0;
        for (int i = 0; i + 1 < route.length; i++) {
            int dx = Integer.signum(route[i + 1][0] - route[i][0]);
            int dz = Integer.signum(route[i + 1][1] - route[i][1]);
            int length = Math.abs(route[i + 1][0] - route[i][0]) + Math.abs(route[i + 1][1] - route[i][1]);
            for (int step = 5; step <= length - 5; step++) {
                int x = route[i][0] + dx * step;
                int z = route[i][1] + dz * step;
                int feet = level(open, x, z);
                // the plaza and its funnel, the trampoline gap, and the jump in the first clean lane
                boolean skip = x == -44 && z <= -64 || x == -44 && z >= -23 && z <= -19 || z == 40 && (x == -2 || x == -1);
                if (skip) {
                    continue;
                }
                assertTrue(feet > 0, "no floor at " + x + " " + z);
                int wide = width(x, feet, z, Math.abs(dz), Math.abs(dx));
                boolean bridge = x == 30 && z >= -35 && z <= 9 && (z < -2 || z > 4);
                if (bridge) {
                    assertEquals(3, wide, "boost bridge at z " + z);
                } else {
                    assertTrue(wide >= 5 && wide <= 9, "width " + wide + " at " + x + " " + z);
                }
                sampled++;
            }
        }
        assertTrue(sampled > 200, "only " + sampled + " samples");
    }

    @Test
    void boostPadsSitInARowOnTheNarrowBridge() {
        List<Marker> pads = map.markers("boost");
        assertEquals(3, pads.size());
        for (Marker pad : pads) {
            assertEquals(pads.get(0).x(), pad.x(), "in a row");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    assertEquals("minecraft:magma_block",
                            v.get(cell(pad.x()) + dx, cell(pad.y()) - 1, cell(pad.z()) + dz));
                }
            }
        }
    }

    @Test
    void aFallOffAnyEdgeEndsInLavaOnTheTrackOrUnderTheFallHeight() {
        assertEquals(11, kill.size());
        List<int[][]> lines = new ArrayList<>(List.of(SpeedRaceCanyon.SHORTCUTS));
        lines.add(SpeedRaceCanyon.ROUTE);
        Voxels open = opened();
        for (int[][] line : lines) {
            for (int i = 0; i + 1 < line.length; i++) {
                int steps = Math.abs(line[i + 1][0] - line[i][0]) + Math.abs(line[i + 1][1] - line[i][1]);
                for (int step = 0; step <= steps; step++) {
                    int x = line[i][0] + (line[i + 1][0] - line[i][0]) * step / steps;
                    int z = line[i][1] + (line[i + 1][1] - line[i][1]) * step / steps;
                    int feet = level(open, x, z);
                    if (feet < 0) {
                        continue;
                    }
                    double height = killHeight(x + 0.5, z + 0.5);
                    assertTrue(height <= feet - 3, "kill " + height + " too close to floor " + feet + " at " + x + " " + z);
                }
            }
        }
        // stepping off any edge: the racer must touch lava, come back down on the track or pass the fall height
        Set<Long> track = moveGraph(open).keySet();
        for (long key : track) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            for (Facing side : Facing.values()) {
                int nx = x + side.dx();
                int nz = z + side.dz();
                if (!Walk.passable(open, nx, y, nz) || !Walk.passable(open, nx, y + 1, nz)) {
                    continue;
                }
                int below = y - 1;
                while (below > open.minY() && Walk.passable(open, nx, below, nz)) {
                    below--;
                }
                String block = open.get(nx, below, nz);
                boolean caught = block.equals("minecraft:lava") || below + 1 < killHeight(nx + 0.5, nz + 0.5)
                        || track.contains(Walk.key(nx, below + 1, nz));
                assertTrue(caught, "off " + x + " " + y + " " + z + " a racer stops on " + block + " at " + (below + 1));
            }
        }
    }

    @Test
    void fluidsAreWalledInAndTheLavaCannotSetAnythingAlight() {
        int lava = 0;
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int y = v.minY(); y <= v.maxY(); y++) {
                    String state = v.get(x, y, z);
                    boolean molten = state.equals("minecraft:lava");
                    if (!molten && !state.equals("minecraft:water")) {
                        continue;
                    }
                    assertFalse(v.isAir(x, y - 1, z), state + " floats at " + x + " " + y + " " + z);
                    for (Facing side : Facing.values()) {
                        assertFalse(v.isAir(x + side.dx(), y, z + side.dz()), state + " leaks at " + x + " " + z);
                    }
                    if (!molten) {
                        continue;
                    }
                    lava++;
                    // a random tick of lava lights the air up to two blocks over and out, beside anything that burns
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            for (int dy = 0; dy <= 4; dy++) {
                                String near = v.get(x + dx, y + dy, z + dz);
                                assertFalse(burns(near),
                                        near + " can burn at " + (x + dx) + " " + (y + dy) + " " + (z + dz));
                            }
                        }
                    }
                }
            }
        }
        assertTrue(lava > 2000, "the lake is missing: " + lava);
    }

    @Test
    void everyMarkerIsInsideTheArenaAndTheTemplateStaysSmall() {
        MinigameArenaSpec arena = map.arena();
        for (Marker m : map.markers()) {
            assertTrue(m.x() >= arena.minX() && m.x() <= arena.maxX() + 1
                    && m.y() >= arena.minY() && m.y() <= arena.maxY() + 1
                    && m.z() >= arena.minZ() && m.z() <= arena.maxZ() + 1, m.kind() + " outside " + m);
        }
        assertTrue(Walk.standable(v, cell(arena.spawnX()), cell(arena.spawnY()), cell(arena.spawnZ())));
        assertTrue(v.count() < 150_000, v.count() + " blocks");
    }

    private record Crossing(int plane, double along) {
    }

    private static int cell(double value) {
        return (int) Math.floor(value);
    }

    private static long key(Marker m) {
        return Walk.key(cell(m.x()), cell(m.y()), cell(m.z()));
    }

    private boolean standable(Marker m) {
        return Walk.standable(v, cell(m.x()), cell(m.y()), cell(m.z()));
    }

    /** A fresh copy of the course with the gate removed, as it is after GO. */
    private static Voxels opened() {
        GreyboxMap fresh = SpeedRaceCanyon.build();
        for (Marker block : fresh.markers("gate")) {
            fresh.voxels().set(cell(block.x()), cell(block.y()), cell(block.z()), Voxels.AIR);
        }
        return fresh.voxels();
    }

    private static double length(int[][] line) {
        double sum = 0;
        for (int i = 1; i < line.length; i++) {
            sum += Math.hypot(line[i][0] - line[i - 1][0], line[i][1] - line[i - 1][1]);
        }
        return sum;
    }

    /** The stretch of the main route a shortcut leaves out. */
    private static int[][] replacedBy(int[][] shortcut) {
        int from = -1;
        int[][] route = SpeedRaceCanyon.ROUTE;
        for (int i = 0; i < route.length; i++) {
            if (route[i][0] == shortcut[0][0] && route[i][1] == shortcut[0][1]) {
                from = i;
            }
            int[] end = shortcut[shortcut.length - 1];
            if (from >= 0 && route[i][0] == end[0] && route[i][1] == end[1]) {
                return Arrays.copyOfRange(route, from, i + 1);
            }
        }
        throw new AssertionError("shortcut does not start and end on the route");
    }

    /** Which checkpoint planes a line of cell centres passes through, and how far along it. */
    private List<Crossing> crossings(int[][] line) {
        List<Crossing> found = new ArrayList<>();
        double along = 0;
        for (int i = 0; i + 1 < line.length; i++) {
            double ax = line[i][0] + 0.5;
            double az = line[i][1] + 0.5;
            double bx = line[i + 1][0] + 0.5;
            double bz = line[i + 1][1] + 0.5;
            double span = Math.hypot(bx - ax, bz - az);
            for (int plane = 0; plane < 11; plane++) {
                double t = crosses(plane, ax, 90, az, bx, 90, bz);
                if (t >= 0) {
                    found.add(new Crossing(plane, along + t * span));
                }
            }
            along += span;
        }
        found.sort(Comparator.comparingDouble(Crossing::along));
        return found;
    }

    /** Progress along the main route of the point on it nearest to (x, z). */
    private static double progress(double x, double z) {
        int[][] route = SpeedRaceCanyon.ROUTE;
        double best = Double.MAX_VALUE;
        double at = 0;
        double along = 0;
        for (int i = 0; i + 1 < route.length; i++) {
            double ax = route[i][0] + 0.5;
            double az = route[i][1] + 0.5;
            double dx = route[i + 1][0] - route[i][0];
            double dz = route[i + 1][1] - route[i][1];
            double span = Math.hypot(dx, dz);
            double t = Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / (span * span)));
            double d = Math.hypot(ax + dx * t - x, az + dz * t - z);
            if (d < best) {
                best = d;
                at = along + t * span;
            }
            along += span;
        }
        return at;
    }

    /** Fall height for a racer who has come as far as the point of the route nearest to (x, z). */
    private double killHeight(double x, double z) {
        double along = progress(x, z);
        int passed = (int) routeCrossings.stream().filter(crossing -> crossing.along() < along).count();
        return kill.get(Math.min(passed, 10)).y();
    }

    /** Segment progress where a move of the feet goes through a checkpoint rectangle, or -1. */
    private double crosses(int plane, double ax, double ay, double az, double bx, double by, double bz) {
        Marker low = corners.get(plane * 2);
        Marker high = corners.get(plane * 2 + 1);
        boolean alongZ = low.z() == high.z();
        double from = (alongZ ? az - low.z() : ax - low.x());
        double to = (alongZ ? bz - low.z() : bx - low.x());
        if (from >= 0 == to >= 0) {
            return -1;
        }
        double t = from / (from - to);
        double y = ay + (by - ay) * t;
        double side = alongZ ? ax + (bx - ax) * t : az + (bz - az) * t;
        boolean inside = y >= low.y() && y <= high.y()
                && side >= (alongZ ? low.x() : low.z()) && side <= (alongZ ? high.x() : high.z());
        return inside ? t : -1;
    }

    /** Bit mask of the checkpoint rectangles a straight move of the feet goes through. */
    private int crossed(double ax, double ay, double az, double bx, double by, double bz) {
        int mask = 0;
        for (int plane = 0; plane < 11; plane++) {
            if (crosses(plane, ax, ay, az, bx, by, bz) >= 0) {
                mask |= 1 << plane;
            }
        }
        return mask;
    }

    /** Standing level of a column's track, or -1; a cobweb still counts as floor to walk on. */
    private static int level(Voxels voxels, int x, int z) {
        for (int y = LOWEST_FLOOR; y <= 90; y++) {
            if (track(voxels, x, y, z)) {
                return y;
            }
        }
        return -1;
    }

    private static boolean track(Voxels voxels, int x, int y, int z) {
        return Walk.standable(voxels, x, y, z) || voxels.get(x, y, z).equals("minecraft:cobweb");
    }

    /** Unbroken floor across the track through a cell, allowing for a one-block step. */
    private int width(int x, int feet, int z, int sideX, int sideZ) {
        int wide = 1;
        for (int direction : new int[]{-1, 1}) {
            for (int i = 1; i <= 8; i++) {
                int cx = x + sideX * i * direction;
                int cz = z + sideZ * i * direction;
                if (!track(v, cx, feet, cz) && !track(v, cx, feet - 1, cz) && !track(v, cx, feet + 1, cz)) {
                    break;
                }
                wide++;
            }
        }
        return wide;
    }

    /** Room for a 0.6 x 1.8 player with their feet here; touching a block face is not a collision. */
    private static boolean free(Voxels voxels, double x, double y, double z) {
        double side = 0.3 - 1e-7;
        for (int cx = cell(x - side); cx <= cell(x + side); cx++) {
            for (int cy = cell(y); cy <= cell(y + 1.8 - 1e-7); cy++) {
                for (int cz = cell(z - side); cz <= cell(z + side); cz++) {
                    if (!Walk.passable(voxels, cx, cy, cz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean rock(String state) {
        return ROCK.contains(id(state));
    }

    /** Wood, mushroom blocks and the like: what lava can set alight. */
    private static boolean burns(String state) {
        String id = id(state);
        return id.contains("planks") || id.contains("log") || id.contains("wood") || id.contains("mushroom")
                || id.contains("barrel") || id.contains("hay") || id.contains("wool") || id.contains("leaves");
    }

    /** Block id without namespace or state. */
    private static String id(String state) {
        int bracket = state.indexOf('[');
        return state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
    }

    /** A block of a trampoline cap: red, or the pale spot in the middle. */
    private static boolean cap(Voxels voxels, int x, int y, int z) {
        String state = voxels.get(x, y, z);
        return state.equals("minecraft:red_mushroom_block") || state.equals("minecraft:mushroom_stem");
    }

    private void assertLandsAcross(double x, double y, double z, double push, double strafe, boolean fromGround) {
        double[] landing = fly(v, x, y, z, 0.0, PAD_UP, PAD_FORWARD, strafe, push,
                fromGround ? SPEED_TWO_PUSH : 0.0, null);
        String shot = "from " + x + "," + z + " push " + push + " strafe " + strafe + " grounded " + fromGround;
        assertNotNull(landing, "fell into the gap " + shot);
        assertEquals(82.0, landing[1], "landed off the far deck " + shot);
        assertTrue(landing[2] > -18.3 && landing[2] < 1.0, "landed at z " + landing[2] + " " + shot);
    }

    /**
     * In flight until the feet find a floor: input pushes, the player moves axis by axis, then gravity and drag.
     * With {@code groundPush > 0} the body leaves the ground, so the first tick has ground drag and that much
     * stronger input, as vanilla does even when a plugin has just set the velocity. Returns the landing point, or
     * null for a fall into the lava; {@code passed[0]} collects crossed planes.
     */
    private double[] fly(Voxels voxels, double x, double y, double z, double vx, double vy, double vz, double ax,
                         double az, double groundPush, int[] passed) {
        for (int tick = 0; tick < 120 && y > LOWEST_FLOOR - 2; tick++) {
            double fromX = x;
            double fromY = y;
            double fromZ = z;
            boolean grounded = tick == 0 && groundPush > 0;
            vx += grounded ? ax * groundPush : ax;
            vz += grounded ? az * groundPush : az;
            if (free(voxels, x + vx, y, z)) {
                x += vx;
            } else {
                vx = 0;
            }
            if (free(voxels, x, y, z + vz)) {
                z += vz;
            } else {
                vz = 0;
            }
            boolean landed = false;
            if (free(voxels, x, y + vy, z)) {
                y += vy;
            } else if (vy < 0) {
                y = Math.floor(y + vy) + 1;
                landed = true;
            } else {
                vy = 0;
            }
            if (passed != null) {
                passed[0] |= crossed(fromX, fromY, fromZ, x, y, z);
            }
            if (landed) {
                return new double[]{x, y, z};
            }
            vx *= grounded ? GROUND_DRAG : DRAG;
            vz *= grounded ? GROUND_DRAG : DRAG;
            vy = (vy - GRAVITY) * 0.98;
        }
        return null;
    }

    /**
     * A ride on the fan: while in the column its upward speed is set every other tick, and the racer holds one
     * direction once above {@code pushFrom}. {@code zeroed} models a game that overwrites the whole velocity.
     */
    private double[] blow(Voxels voxels, double x, double z, double run, double dirX, double dirZ, double pushFrom,
                          boolean zeroed, int[] passed) {
        Marker fan = map.markers("fan").get(0);
        double top = map.markers("fan_top").get(0).y();
        double y = fan.y();
        double vx = run * dirX;
        double vz = run * dirZ;
        double vy = 0.0;
        for (int tick = 0; tick < 120 && y > LOWEST_FLOOR - 2; tick++) {
            double fromX = x;
            double fromY = y;
            double fromZ = z;
            if (tick % 2 == 0 && Math.abs(x - fan.x()) <= 1.5 && Math.abs(z - fan.z()) <= 1.5 && y < top) {
                vy = FAN_LIFT;
                vx = zeroed ? 0.0 : vx;
                vz = zeroed ? 0.0 : vz;
            }
            if (y >= pushFrom) {
                vx += dirX * SPRINT_AIR;
                vz += dirZ * SPRINT_AIR;
            }
            if (free(voxels, x + vx, y, z)) {
                x += vx;
            } else {
                vx = 0.0;
            }
            if (free(voxels, x, y, z + vz)) {
                z += vz;
            } else {
                vz = 0.0;
            }
            boolean landed = false;
            if (free(voxels, x, y + vy, z)) {
                y += vy;
            } else {
                // down onto a floor, or up against something
                landed = vy < 0.0;
                y = landed ? Math.floor(y + vy) + 1 : y;
                vy = 0.0;
            }
            if (passed != null) {
                passed[0] |= crossed(fromX, fromY, fromZ, x, y, z);
            }
            if (landed && tick > 2) {
                return new double[]{x, y, z};
            }
            vx *= DRAG;
            vz *= DRAG;
            vy = (vy - GRAVITY) * 0.98;
        }
        return null;
    }

    /**
     * Every way from one standing cell to another: steps, walking off any height, jumps up to a Speed III sprint
     * jump, the trampolines and the fan. Each move is {target key, planes it goes through}.
     */
    private Map<Long, List<long[]>> moveGraph(Voxels voxels) {
        Map<Long, List<long[]>> graph = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(new int[]{-44, 86, -72});
        seen.add(Walk.key(-44, 86, -72));
        Marker fan = map.markers("fan").get(0);
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            List<long[]> moves = new ArrayList<>();
            graph.put(Walk.key(at[0], at[1], at[2]), moves);
            double x = at[0] + 0.5;
            double z = at[2] + 0.5;
            if (cap(voxels, at[0], at[1] - 1, at[2])) {
                // a pad throws at once, so only the steering is left to the racer
                for (double[] input : new double[][]{{0, 0}, {0, SPRINT_AIR}, {AIR, 0}, {-AIR, 0}}) {
                    int[] passed = {0};
                    add(voxels, moves, seen, queue, fly(voxels, x, at[1], z, 0, PAD_UP, PAD_FORWARD, input[0], input[1],
                            SPEED_TWO_PUSH, passed), passed[0]);
                }
                continue;
            }
            if (Math.abs(x - fan.x()) <= 1 && Math.abs(z - fan.z()) <= 1 && at[1] == cell(fan.y())) {
                for (int turn = 0; turn < 16; turn++) {
                    for (boolean zeroed : new boolean[]{false, true}) {
                        int[] passed = {0};
                        add(voxels, moves, seen, queue, blow(voxels, x, z, 0.0, Math.cos(Math.PI * turn / 8),
                                Math.sin(Math.PI * turn / 8), fan.y(), zeroed, passed), passed[0]);
                    }
                }
            }
            for (Facing side : Facing.values()) {
                for (int up = 0; up <= 1; up++) {
                    double[] to = {x + side.dx(), at[1] + up, z + side.dz()};
                    if (Walk.standable(voxels, cell(to[0]), cell(to[1]), cell(to[2]))) {
                        add(voxels, moves, seen, queue, to, crossed(x, at[1], z, to[0], to[1], to[2]));
                    }
                }
            }
            for (int turn = 0; turn < 16; turn++) {
                double angle = Math.PI * turn / 8;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                for (double[] leap : new double[][]{{0.2, 0}, {0.4, 0}, {0.25, 0.42}, {0.45, 0.42}, {0.68, 0.42}}) {
                    int[] passed = {0};
                    double[] to = fly(voxels, x, at[1], z, cos * leap[0], leap[1], sin * leap[0],
                            cos * SPRINT_AIR, sin * SPRINT_AIR, 0.0, passed);
                    add(voxels, moves, seen, queue, to, passed[0]);
                }
            }
        }
        return graph;
    }

    /**
     * Records a move if the point has floor under some corner of the player's feet. The next move starts from that
     * cell's centre, so a plane between the landing point and the centre counts as passed too.
     */
    private void add(Voxels voxels, List<long[]> moves, Set<Long> seen, ArrayDeque<int[]> queue, double[] to,
                     int passed) {
        // under the fall height the game puts the racer back, so getting down there is not a move
        if (to == null || to[1] < killHeight(to[0], to[2])) {
            return;
        }
        int y = cell(to[1]);
        for (double[] corner : new double[][]{{0, 0}, {-0.3, -0.3}, {-0.3, 0.3}, {0.3, -0.3}, {0.3, 0.3}}) {
            int x = cell(to[0] + corner[0]);
            int z = cell(to[2] + corner[1]);
            if (Walk.standable(voxels, x, y, z)) {
                long key = Walk.key(x, y, z);
                moves.add(new long[]{key, passed | crossed(to[0], to[1], to[2], x + 0.5, to[1], z + 0.5)});
                if (seen.add(key)) {
                    queue.add(new int[]{x, y, z});
                }
                return;
            }
        }
    }

    /** Whether the run-out past the finish can be reached without any move through the banned planes. */
    private static boolean finishes(Map<Long, List<long[]>> graph, int banned) {
        ArrayDeque<Long> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(Walk.key(-44, 86, -72));
        long goal = Walk.key(30, 66, -120);
        while (!queue.isEmpty()) {
            for (long[] move : graph.getOrDefault(queue.poll(), List.of())) {
                if ((move[1] & banned) == 0 && seen.add(move[0])) {
                    if (move[0] == goal) {
                        return true;
                    }
                    queue.add(move[0]);
                }
            }
        }
        return false;
    }
}
