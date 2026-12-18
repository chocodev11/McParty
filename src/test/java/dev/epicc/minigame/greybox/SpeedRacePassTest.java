package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.speedrace.SpeedRaceLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class SpeedRacePassTest {

    /** Spec defaults for the plugin-driven pads, and the vanilla motion they act on. */
    private static final double PAD_FORWARD = 1.6;
    private static final double PAD_UP = 0.9;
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
    /** A plain sprint: the pace the 60 to 90 second target is measured at. */
    private static final double SPRINT = 5.6;
    /** Under every floor a racer can reach and over the crevasse bed; a flight that falls past it is a fall. */
    private static final int LOWEST_FLOOR = 70;
    private static final int TOP = 112;
    private static final int[] PLANE_Y = {105};
    /** What the track is paved with; anything else under a racer's feet is scenery to keep them off. */
    private static final Set<String> PAVING = Set.of("andesite", "polished_andesite", "stone", "tuff", "calcite",
            "snow_block", "packed_ice", "blue_ice", "polished_diorite", "spruce_planks", "dark_oak_planks",
            "stripped_spruce_log", "red_wool", "white_wool", "sea_lantern", "white_concrete", "black_concrete",
            "andesite_stairs", "smooth_quartz_stairs", "spruce_stairs");

    private static final GreyboxMap MAP = SpeedRacePass.build();
    private static final Voxels OPEN = opened();
    private static final List<Marker> CORNERS = MAP.markers("plane");
    private static final List<Marker> KILL = MAP.markers("kill");
    private static final List<Crossing> ROUTE_CROSSINGS = crossings(SpeedRacePass.ROUTE);
    private static final Map<Long, List<long[]>> MOVES = moveGraph(OPEN);

    private final GreyboxMap map = MAP;
    private final Voxels v = MAP.voxels();

    @Test
    void theLayoutParsesAndCountsAgree() {
        SpeedRaceLayout layout = SpeedRaceLayout.parse(ArenaMap.of(map)).orElseThrow();
        assertEquals(8, layout.poses().size(), "seven checkpoints and the finish");
        assertEquals(8, layout.gates().size());
        assertEquals(8, layout.kill().size());
        assertEquals(2, layout.trampolines().size());
        assertEquals(4, layout.boosts().size());
        assertTrue(layout.fans().isEmpty());
        assertTrue(layout.spawns().size() >= 12);
        assertEquals(21, layout.barrier().size());
    }

    @Test
    void fourteenRacersWaitOnTheTerraceBehindTheGate() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(14, spawns.size());
        MinigameArenaSpec arena = map.arena();
        for (Marker spawn : spawns) {
            assertEquals(0.0f, spawn.yaw(), "faces down the track");
            assertTrue(spawn.z() < SpeedRacePass.GATE_Z, "behind the gate");
            assertTrue(standable(spawn), "spawn on floor");
            assertTrue(spawn.x() >= arena.minX() && spawn.x() <= arena.maxX() && spawn.z() >= arena.minZ(),
                    "inside the arena");
        }
        assertEquals(15, width(v, -21, SpeedRacePass.START, (int) Math.floor(spawns.getFirst().z()), 1, 0, 9),
                "terrace width");
    }

    @Test
    void theBarrierGateHoldsTheGridAndOpensTheTrack() {
        List<Marker> gate = map.markers("gate");
        assertEquals(21, gate.size(), "7 wide, 3 high");
        for (Marker block : gate) {
            assertEquals("minecraft:barrier", v.get(cell(block.x()), cell(block.y()), cell(block.z())));
        }
        MinigameArenaSpec arena = map.arena();
        int sx = cell(arena.spawnX());
        int sy = cell(arena.spawnY());
        int sz = cell(arena.spawnZ());
        for (long key : Walk.reach(v, sx, sy, sz, 3)) {
            assertTrue((short) key < SpeedRacePass.GATE_Z, "escaped the closed gate to z " + (short) key);
        }
        assertTrue(Walk.reach(OPEN, sx, sy, sz, 3).contains(key(map.markers("checkpoint").getFirst())), "gate open");
    }

    @Test
    void theCentrelineIsWithinSpecOnEveryLine() {
        double main = length(SpeedRacePass.ROUTE);
        double fastest = main - (replacedLength() - length(SpeedRacePass.RIDGE));
        assertTrue(main >= 336 && main <= 504, "main route " + main + " blocks, " + main / SPRINT + " s");
        assertTrue(fastest >= 336 && fastest <= 504, "ridge route " + fastest + " blocks, " + fastest / SPRINT + " s");
    }

    @Test
    void theRouteRunsFromStartToFinishOnFootExceptOverTheCapGap() {
        int sx = cell(map.arena().spawnX());
        int sy = cell(map.arena().spawnY());
        int sz = cell(map.arena().spawnZ());
        Set<Long> first = Walk.reach(OPEN, sx, sy, sz, 3);
        for (Marker pad : map.markers("trampoline")) {
            assertTrue(first.contains(key(pad)), "pad out of reach");
        }
        List<Marker> checkpoints = map.markers("checkpoint");
        for (int i = 0; i < 5; i++) {
            assertTrue(first.contains(key(checkpoints.get(i))), "checkpoint " + (i + 1) + " out of reach");
        }
        assertFalse(first.contains(Walk.key(63, 84, -7)), "the gap needs the pads");
        assertFalse(first.contains(key(checkpoints.get(5))), "past the gap");

        Set<Long> rest = Walk.reach(OPEN, 63, 84, -7, 3);
        for (int i = 5; i < checkpoints.size(); i++) {
            assertTrue(rest.contains(key(checkpoints.get(i))), "checkpoint " + (i + 1) + " out of reach");
        }
        assertTrue(rest.contains(key(map.markers("finish").getFirst())), "finish out of reach");
    }

    @Test
    void theForkHasTwoWaysToTheFinish() {
        Voxels noRidge = opened();
        noRidge.fill(61, 78, 28, 62, 92, 28, "barrier");
        Voxels noRoad = opened();
        noRoad.fill(79, 78, 30, 87, 92, 30, "barrier");
        long finish = key(map.markers("finish").getFirst());
        assertTrue(Walk.reach(noRidge, 63, 84, -7, 3).contains(finish), "long road alone");
        assertTrue(Walk.reach(noRoad, 63, 84, -7, 3).contains(finish), "ridge alone");
        assertFalse(Walk.reach(noRidge, 63, 84, -7, 3).contains(Walk.key(61, 83, 40)), "ridge cut");
    }

    @Test
    void everyTrampolineThrowsARacerOntoTheFarDeckFromAnywhereOnTheCap() {
        List<Marker> pads = map.markers("trampoline");
        assertEquals(2, pads.size());
        for (Marker pad : pads) {
            for (int x = cell(pad.x()) - 1; x <= cell(pad.x()) + 1; x++) {
                for (int z = cell(pad.z()) - 2; z <= cell(pad.z()) + 2; z++) {
                    assertTrue(cap(v, x, cell(pad.y()) - 1, z), "cap missing at " + x + " " + z);
                }
            }
            double edge = pad.z() + 2.5;
            for (double x = pad.x() - 1.2; x <= pad.x() + 1.2; x += 0.6) {
                for (double z = pad.z() - 2.5; z <= pad.z() + 2.5; z += 0.5) {
                    for (double push : new double[]{0.0, SPRINT_AIR}) {
                        for (double strafe : new double[]{-AIR, 0.0, AIR}) {
                            assertLandsAcross(x, pad.y(), z, push, strafe, true, edge);
                        }
                    }
                }
                // a late velocity packet launches a racer who has already run off the end of the cap
                for (double[] late : new double[][]{{pad.y(), edge + 0.5}, {pad.y() - 0.7, edge + 1.0},
                        {pad.y() - 1.5, edge + 1.5}}) {
                    for (double push : new double[]{0.0, SPRINT_AIR}) {
                        assertLandsAcross(x, late[0], late[1], push, 0.0, false, edge);
                    }
                }
            }
        }
    }

    @Test
    void noSprintJumpFromTheRunInClearsTheCaps() {
        double front = map.markers("trampoline").getFirst().z() - 2.5;
        double back = front + 5;
        double takeOff = 0.245 + 0.2;
        int tried = 0;
        for (double x = 61.4; x <= 66.6; x += 0.4) {
            for (double z = front - 7; z < front; z += 0.1) {
                if (!Walk.standable(v, cell(x), 86, cell(z))) {
                    continue;
                }
                tried++;
                double[] landing = fly(v, x, 86, z, 0, 0.42, takeOff, 0, SPRINT_AIR, SPEED_THREE_PUSH, null);
                assertNotNull(landing, "jumped into the gap from " + x + " " + z);
                assertTrue(landing[2] < back, "cleared the cap from " + x + " " + z + " to " + landing[2]);
            }
        }
        assertTrue(tried > 100, "only " + tried + " run-ups");
    }

    @Test
    void sevenCheckpointsAndTheFinishRunInOrderAndRespawnAwayFromEdges() {
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        assertEquals(7, poses.size());
        assertEquals(1, map.markers("finish").size());
        poses.addAll(map.markers("finish"));
        assertEquals(16, CORNERS.size(), "two corners per checkpoint and finish");

        assertEquals(8, ROUTE_CROSSINGS.size(), "each plane exactly once");
        double last = 0;
        for (int i = 0; i < ROUTE_CROSSINGS.size(); i++) {
            assertEquals(i, ROUTE_CROSSINGS.get(i).plane(), "out of order");
            double spacing = ROUTE_CROSSINGS.get(i).along() - last;
            assertTrue(spacing >= 20 && spacing <= 110, "spacing " + spacing + " before checkpoint " + (i + 1));
            last = ROUTE_CROSSINGS.get(i).along();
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
            double yaw = Math.toRadians(pose.yaw());
            double ran = progress(pose.x() - Math.sin(yaw), pose.z() + Math.cos(yaw)) - progress(pose.x(), pose.z());
            assertEquals(1.0, ran, 0.01, "checkpoint " + (i + 1) + " faces the wrong way");
        }
    }

    @Test
    void everyPlaneSpansItsWholeRoad() {
        for (int plane = 0; plane < 8; plane++) {
            Marker low = CORNERS.get(plane * 2);
            Marker high = CORNERS.get(plane * 2 + 1);
            boolean alongZ = low.z() == high.z();
            int fixed = alongZ ? cell(low.z()) : cell(low.x());
            double from = alongZ ? low.x() : low.z();
            double to = alongZ ? high.x() : high.z();
            assertTrue(from < to, "corners out of order");
            // from the pose outward each way the road ends inside the plane, against bank or cliff
            int px = cell(map.markers(plane < 7 ? "checkpoint" : "finish").get(plane < 7 ? plane : 0).x());
            int pz = cell(map.markers(plane < 7 ? "checkpoint" : "finish").get(plane < 7 ? plane : 0).z());
            for (int direction : new int[]{-1, 1}) {
                int side = alongZ ? px : pz;
                while (trackLevel(alongZ ? side : fixed, alongZ ? fixed : side) > 0) {
                    side += direction;
                }
                int last = side - direction;
                assertTrue(last >= from && last <= to, "plane " + (plane + 1) + " ends short of the road at " + last
                        + " (" + from + " to " + to + ")");
            }
        }
    }

    @Test
    void theRidgeCrossesTheSameCheckpointAndSavesTwoToFourSeconds() {
        List<Integer> ridge = crossings(SpeedRacePass.RIDGE).stream().map(Crossing::plane).toList();
        double start = progress(SpeedRacePass.RIDGE[0][0], SpeedRacePass.RIDGE[0][1]);
        double[] end = SpeedRacePass.RIDGE[SpeedRacePass.RIDGE.length - 1];
        double stop = progress(end[0], end[1]);
        List<Integer> around = ROUTE_CROSSINGS.stream()
                .filter(c -> c.along() > start && c.along() < stop).map(Crossing::plane).toList();
        assertFalse(around.isEmpty(), "this check needs a plane beside the ridge");
        assertEquals(around, ridge, "the ridge skips a checkpoint");
        double seconds = (replacedLength() - length(SpeedRacePass.RIDGE)) / SPEED_TWO;
        assertTrue(seconds >= 2 && seconds <= 4, "saves " + seconds + " s");
    }

    @Test
    void noWalkJumpDropOrPadReachesTheFinishAroundACheckpoint() {
        assertTrue(finishes(MOVES, 0), "the move model must be able to finish at all");
        for (int plane = 0; plane < 8; plane++) {
            assertFalse(finishes(MOVES, 1 << plane), "the finish is reachable around checkpoint " + (plane + 1));
        }
    }

    @Test
    void everyPlaceARacerCanGetToIsTrackInsideTheArenaWithRoomOverhead() {
        MinigameArenaSpec arena = map.arena();
        for (long key : MOVES.keySet()) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            String floor = id(OPEN.get(x, y - 1, z));
            assertTrue(PAVING.contains(floor), "perch on " + floor + " at " + x + " " + y + " " + z);
            int level = trackLevel(x, z);
            assertTrue(level > 0 && (y == level || y == level + 1 && floor.endsWith("_stairs")),
                    "off the track at " + x + " " + y + " " + z + " (track " + level + ")");
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ()
                    && y >= arena.minY() && y <= arena.maxY(), "outside the arena at " + x + " " + y + " " + z);
            for (int up = 0; up < 4; up++) {
                assertTrue(Walk.passable(OPEN, x, y + up, z), "headroom at " + x + " " + y + " " + z + " +" + up);
            }
        }
    }

    @Test
    void nothingBuiltHangsInTheAir() {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> held = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (y <= 73) {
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
        int[] floating = {0};
        v.forEach((x, y, z, state) -> {
            if (!held.contains(Walk.key(x, y, z)) && floating[0]++ < 5) {
                System.out.println("floats: " + state + " at " + x + " " + y + " " + z);
            }
        });
        assertEquals(0, floating[0], "blocks float");
    }

    @Test
    void coinsSitOnFloorInClustersOfThreeToFive() {
        List<Marker> coins = map.markers("coin");
        assertTrue(coins.size() >= 25 && coins.size() <= 40, coins.size() + " coins");
        int cluster = 1;
        for (int i = 0; i < coins.size(); i++) {
            Marker coin = coins.get(i);
            assertTrue(standable(coin), "floating coin " + i + " at " + coin);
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
    void theRoadIsSixToSevenWideAndTheRidgeTwo() {
        int[][] route = new int[SpeedRacePass.ROUTE.length][];
        for (int i = 0; i < route.length; i++) {
            route[i] = new int[]{(int) Math.floor(SpeedRacePass.ROUTE[i][0]), (int) Math.floor(SpeedRacePass.ROUTE[i][1])};
        }
        int sampled = 0;
        for (int i = 0; i + 1 < route.length; i++) {
            int dx = Integer.signum(route[i + 1][0] - route[i][0]);
            int dz = Integer.signum(route[i + 1][1] - route[i][1]);
            if (dx != 0 && dz != 0) {
                continue;
            }
            int length = Math.abs(route[i + 1][0] - route[i][0]) + Math.abs(route[i + 1][1] - route[i][1]);
            for (int step = 3; step <= length - 3; step++) {
                int x = route[i][0] + dx * step;
                int z = route[i][1] + dz * step;
                int feet = trackLevel(x, z);
                assertTrue(feet > 0, "no floor at " + x + " " + z);
                if (x >= SpeedRacePass.HALL_X0 && x <= SpeedRacePass.HALL_X1 + 1) {
                    continue;
                }
                int wide = width(OPEN, x, feet, z, Math.abs(dz), Math.abs(dx), 8);
                assertTrue(wide >= 6 && wide <= 7, "width " + wide + " at " + x + " " + z);
                sampled++;
            }
        }
        assertTrue(sampled > 100, "only " + sampled + " samples");
        for (int z = 27; z <= 46; z++) {
            assertEquals(2, width(OPEN, 61, SpeedRacePass.floorAt(61, z), z, 1, 0, 8), "ridge width at z " + z);
        }
    }

    @Test
    void boostPadsSitInAWeaveOnTheCauseway() {
        List<Marker> pads = map.markers("boost");
        assertEquals(4, pads.size());
        for (Marker pad : pads) {
            assertEquals(270.0f, pad.yaw(), "pushes down the causeway");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = cell(pad.x()) + dx;
                    int z = cell(pad.z()) + dz;
                    String block = id(v.get(x, cell(pad.y()) - 1, z));
                    assertEquals(dx == 0 && dz == 0 ? "sea_lantern" : "blue_ice", block);
                    assertEquals(cell(pad.y()), SpeedRacePass.floorAt(x, z), "pad on one level");
                    assertEquals(4, SpeedRacePass.styleAt(x, z), "pad inside the causeway deck");
                }
            }
        }
        for (int i = 1; i < pads.size(); i++) {
            assertTrue(pads.get(i).x() - pads.get(i - 1).x() >= 8, "pads spread along the causeway");
            assertTrue(Math.abs(pads.get(i).z() - pads.get(i - 1).z()) <= 4, "pads weave inside the deck");
        }
    }

    @Test
    void theOutsideOfEveryHairpinIsPackedIce() {
        int hairpins = 0;
        List<int[]> arcs = new ArrayList<>();
        for (Marker coin : map.markers("coin")) {
            int x = cell(coin.x());
            int z = cell(coin.z());
            if (SpeedRacePass.styleAt(x, z) == 1) {
                String floor = id(v.get(x, cell(coin.y()) - 1, z));
                assertTrue(floor.equals("packed_ice") || floor.equals("blue_ice"), "ice under the coin at " + x + " " + z);
                arcs.add(new int[]{x, z});
            }
        }
        for (int i = 0; i + 4 < arcs.size(); i += 5) {
            hairpins++;
        }
        assertEquals(3, hairpins, "three hairpins with ice coins");
        for (int x = SpeedRacePass.X0; x <= SpeedRacePass.X1; x++) {
            for (int z = SpeedRacePass.Z0; z <= SpeedRacePass.Z1; z++) {
                if (SpeedRacePass.styleAt(x, z) == 1) {
                    String floor = id(v.get(x, SpeedRacePass.floorAt(x, z) - 1, z));
                    assertTrue(floor.equals("packed_ice") || floor.equals("blue_ice"), "ice at " + x + " " + z);
                }
            }
        }
    }

    @Test
    void killHeightsSitUnderEveryFloorOfTheirStretch() {
        assertEquals(8, KILL.size());
        List<double[][]> lines = List.of(SpeedRacePass.ROUTE, SpeedRacePass.RIDGE);
        for (double[][] line : lines) {
            for (int i = 0; i + 1 < line.length; i++) {
                double span = Math.hypot(line[i + 1][0] - line[i][0], line[i + 1][1] - line[i][1]);
                int steps = (int) Math.ceil(span * 2);
                for (int step = 0; step <= steps; step++) {
                    double x = line[i][0] + (line[i + 1][0] - line[i][0]) * step / steps;
                    double z = line[i][1] + (line[i + 1][1] - line[i][1]) * step / steps;
                    int feet = SpeedRacePass.floorAt(cell(x), cell(z));
                    if (feet <= 0) {
                        continue;
                    }
                    double height = killHeight(x, z);
                    assertTrue(height <= feet - 3, "kill " + height + " too close to floor " + feet + " at " + x + " " + z);
                }
            }
        }
        for (int i = 0; i < KILL.size(); i++) {
            assertTrue(KILL.get(i).y() > map.arena().minY() + 8, "kill " + i + " too low");
            assertTrue(i == 0 || KILL.get(i).y() <= KILL.get(i - 1).y(), "kill heights climb at " + i);
        }
        // the road never crosses over itself, so no stretch has another stretch's floor under its kill height
        Map<Long, Integer> sections = new HashMap<>();
        for (int x = SpeedRacePass.X0; x <= SpeedRacePass.X1; x++) {
            for (int z = SpeedRacePass.Z0; z <= SpeedRacePass.Z1; z++) {
                int floor = SpeedRacePass.floorAt(x, z);
                if (floor > 0) {
                    assertTrue(sections.put(Walk.key(x, 0, z), floor) == null, "two floors in one column");
                    assertTrue(floor - 3 >= KILL.getLast().y(), "floor under the lowest kill height at " + x + " " + z);
                }
            }
        }
        // stepping off any edge: the racer must come back down on the track or pass the fall height
        for (long key : MOVES.keySet()) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            for (Facing side : Facing.values()) {
                int nx = x + side.dx();
                int nz = z + side.dz();
                if (!Walk.passable(OPEN, nx, y, nz) || !Walk.passable(OPEN, nx, y + 1, nz)) {
                    continue;
                }
                int below = y - 1;
                while (below > OPEN.minY() && Walk.passable(OPEN, nx, below, nz)) {
                    below--;
                }
                boolean caught = below + 1 < killHeight(nx + 0.5, nz + 0.5) || MOVES.containsKey(Walk.key(nx, below + 1, nz));
                assertTrue(caught, "off " + x + " " + y + " " + z + " a racer stops on " + OPEN.get(nx, below, nz)
                        + " at " + (below + 1) + " (kill " + killHeight(nx + 0.5, nz + 0.5) + ")");
            }
        }
    }

    /**
     * The section of a racer is the number of planes they have passed, not where the ground under them lies, so a
     * fall is judged by the section it starts in: it ends under that section's kill height (the game sends the racer
     * back), or on the track of the same section, or it goes through every plane it skips.
     */
    @Test
    void aFallFromAnySectionEndsUnderItsKillHeightOrCrossesItsPlanes() {
        int checked = 0;
        for (long key : MOVES.keySet()) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            int from = section(x + 0.5, z + 0.5);
            for (Facing side : Facing.values()) {
                int nx = x + side.dx();
                int nz = z + side.dz();
                if (!Walk.passable(OPEN, nx, y, nz) || !Walk.passable(OPEN, nx, y + 1, nz)) {
                    continue;
                }
                int landing = y - 1;
                while (landing > OPEN.minY() && Walk.passable(OPEN, nx, landing, nz)) {
                    landing--;
                }
                landing++;
                if (landing < KILL.get(from).y()) {
                    continue;
                }
                String where = "from " + x + " " + y + " " + z + " (passed " + from + ") onto " + nx + " " + landing + " " + nz;
                assertTrue(MOVES.containsKey(Walk.key(nx, landing, nz)), "stops on scenery " + where);
                int to = section(nx + 0.5, nz + 0.5);
                int skipped = (1 << to) - (1 << from);
                if (to > from) {
                    int through = crossed(x + 0.5, y, z + 0.5, nx + 0.5, landing, nz + 0.5);
                    assertEquals(skipped, through & skipped, "a fall skips a checkpoint " + where);
                }
                checked++;
            }
        }
        assertTrue(checked > 100, "only " + checked + " falls");
    }

    @Test
    void theSnowIsSnowBlockAndTheRoadIsDarkerThanTheBanks() {
        Map<String, Integer> blocks = new HashMap<>();
        v.forEach((x, y, z, state) -> blocks.merge(id(state), 1, Integer::sum));
        assertTrue(blocks.getOrDefault("snow_block", 0) > 20_000, "snowfields are snow blocks");
        assertTrue(blocks.getOrDefault("snow_block", 0) > blocks.getOrDefault("calcite", 0), "calcite only patches the snow");
        assertEquals(0, blocks.getOrDefault("diorite", 0), "no speckled diorite");
        assertTrue(blocks.getOrDefault("snow", 0) > 500, "snow layers on the gentle rock");
        for (int x = SpeedRacePass.X0; x <= SpeedRacePass.X1; x++) {
            for (int z = SpeedRacePass.Z0; z <= SpeedRacePass.Z1; z++) {
                int floor = SpeedRacePass.floorAt(x, z);
                if (floor > 0 && SpeedRacePass.styleAt(x, z) == 0) {
                    String deck = id(v.get(x, floor - 1, z));
                    assertTrue(!deck.equals("calcite") && !deck.equals("snow_block"), "pale deck " + deck + " at " + x + " " + z);
                }
            }
        }
    }

    @Test
    void aLogKerbRunsAlongTheFootOfEveryBank() {
        int kerbs = 0;
        for (int x = SpeedRacePass.X0 + 1; x < SpeedRacePass.X1; x++) {
            for (int z = SpeedRacePass.Z0 + 1; z < SpeedRacePass.Z1; z++) {
                int floor = SpeedRacePass.floorAt(x, z);
                boolean lodge = x >= SpeedRacePass.HALL_X0 && x <= SpeedRacePass.HALL_X1 + 1;
                if (floor <= 0 || lodge || SpeedRacePass.styleAt(x, z) != 0 || id(v.get(x, floor, z)).endsWith("_stairs")) {
                    continue;
                }
                boolean bank = false;
                for (Facing side : Facing.values()) {
                    int nx = x + side.dx();
                    int nz = z + side.dz();
                    bank |= SpeedRacePass.floorAt(nx, nz) == 0 && highest(nx, nz) >= floor + 2;
                }
                if (bank) {
                    assertEquals("stripped_spruce_log", id(v.get(x, floor - 1, z)), "kerb at " + x + " " + z);
                    kerbs++;
                }
            }
        }
        assertTrue(kerbs > 300, "only " + kerbs + " kerb blocks");
    }

    @Test
    void theIceTowersLeanAndTheirOutlineWanders() {
        List<Marker> pads = map.markers("trampoline");
        int capFloor = cell(pads.getFirst().y());
        int west = cell(pads.getFirst().x()) - 1;
        int east = cell(pads.getLast().x()) + 1;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int side : new int[]{-1, 1}) {
            int narrow = Integer.MAX_VALUE;
            int wide = 0;
            for (int z = cell(pads.getFirst().z()) - 2; z <= cell(pads.getFirst().z()) + 18; z++) {
                int extent = 0;
                for (int o = 1; o <= 9 && highest((side < 0 ? west : east) + side * o, z) >= capFloor + 5; o++) {
                    extent++;
                    int top = highest((side < 0 ? west : east) + side * o, z);
                    low = Math.min(low, top);
                    high = Math.max(high, top);
                }
                narrow = Math.min(narrow, extent);
                wide = Math.max(wide, extent);
            }
            assertTrue(wide - narrow >= 2, "outline of the tower on side " + side + " runs " + narrow + " to " + wide);
        }
        assertTrue(high - low >= 6, "tower tops only differ by " + (high - low));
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
        assertTrue(v.maxX() - v.minX() < 250 && v.maxY() - v.minY() < 160 && v.maxZ() - v.minZ() < 250, "voxel box");
        assertTrue(v.count() < 200_000, v.count() + " blocks");
    }

    @Test
    void noPhysicsBlocksAndNoFluids() {
        int[] bad = {0};
        v.forEach((x, y, z, state) -> {
            String id = id(state);
            if (id.contains("gravel") || id.contains("sand") || id.contains("powder") || id.equals("water")
                    || id.equals("lava") || id.endsWith("torch")) {
                bad[0]++;
            }
        });
        assertEquals(0, bad[0]);
    }

    @Test
    void everyCheckpointAndTheFinishFlyRedPennantsFromMastsBesideTheRoad() {
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        poses.addAll(map.markers("finish"));
        assertEquals(8, poses.size());
        for (int i = 0; i < poses.size(); i++) {
            Marker pose = poses.get(i);
            int feet = cell(pose.y());
            int pennants = 0;
            int masts = 0;
            for (int x = cell(pose.x()) - 9; x <= cell(pose.x()) + 9; x++) {
                for (int z = cell(pose.z()) - 9; z <= cell(pose.z()) + 9; z++) {
                    boolean mast = id(v.get(x, feet + 7, z)).equals("spruce_log") && highest(x, z) < feet + 7
                            && id(v.get(x, feet + 8, z)).matches("spruce_log|lantern");
                    for (int y = feet + 5; y <= feet + 24; y++) {
                        if (id(v.get(x, y, z)).equals("red_wool")) {
                            pennants++;
                            assertEquals(0, SpeedRacePass.floorAt(x, z), "a pennant over the road at " + x + " " + z);
                        }
                    }
                    masts += mast ? 1 : 0;
                }
            }
            assertTrue(pennants >= 18, "checkpoint " + (i + 1) + " flies only " + pennants + " pennant blocks");
            assertTrue(masts >= 2, "checkpoint " + (i + 1) + " has " + masts + " masts");
        }
    }

    @Test
    void theNorthEastShelfHasReliefRockAndSpruces() {
        int columns = 0;
        int rock = 0;
        int trunks = 0;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        Map<Integer, Integer> levels = new HashMap<>();
        for (int x = 62; x <= 104; x++) {
            for (int z = -158; z <= -70; z++) {
                int top = highest(x, z);
                columns++;
                low = Math.min(low, top);
                high = Math.max(high, top);
                levels.merge(top, 1, Integer::sum);
                String block = id(v.get(x, top, z));
                rock += block.matches("stone|andesite|tuff") ? 1 : 0;
                trunks += id(v.get(x, top + 1, z)).equals("spruce_log") ? 1 : 0;
            }
        }
        int flattest = levels.values().stream().max(Integer::compare).orElse(0);
        assertTrue(high - low >= 20, "shelf only spans " + (high - low) + " blocks of height");
        assertTrue(flattest * 100 < columns * 12, "a table: " + flattest + " of " + columns + " columns on one level");
        assertTrue(rock >= 250, "only " + rock + " rock columns on the shelf");
        assertTrue(trunks >= 15, "only " + trunks + " spruces on the shelf");
    }

    @Test
    void theWatchtowerAndTheIceGateStandApartFromTheRacingLine() {
        int bricks = 0;
        int topBrick = 0;
        for (int x = SpeedRacePass.TOWER_X - 7; x <= SpeedRacePass.TOWER_X + 7; x++) {
            for (int z = SpeedRacePass.TOWER_Z - 7; z <= SpeedRacePass.TOWER_Z + 7; z++) {
                for (int y = 80; y <= 130; y++) {
                    if (!id(v.get(x, y, z)).matches("stone_bricks|cracked_stone_bricks")) {
                        continue;
                    }
                    bricks++;
                    topBrick = Math.max(topBrick, y);
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            assertEquals(0, SpeedRacePass.floorAt(x + dx, z + dz), "tower stone within 3 of the road at " + x + " " + z);
                        }
                    }
                }
            }
        }
        assertTrue(bricks > 250, "only " + bricks + " tower bricks");
        assertTrue(topBrick >= SpeedRacePass.floorAt(62, SpeedRacePass.TOWER_Z) + 20, "tower only reaches " + topBrick);

        List<Marker> pads = map.markers("trampoline");
        int capFloor = cell(pads.getFirst().y());
        int arch = 0;
        int crown = 0;
        for (int x = cell(pads.getFirst().x()) - 14; x <= cell(pads.getLast().x()) + 14; x++) {
            for (int z = cell(pads.getFirst().z()) - 6; z <= cell(pads.getFirst().z()) + 8; z++) {
                for (int y = capFloor + 14; y <= capFloor + 40; y++) {
                    if (id(v.get(x, y, z)).matches("blue_ice|packed_ice|ice")) {
                        arch++;
                        crown = Math.max(crown, y);
                    }
                }
            }
        }
        assertTrue(arch > 300, "only " + arch + " ice blocks in the gate");
        assertTrue(crown >= capFloor + 22, "the gate only reaches " + (crown - capFloor));
        // nothing hangs where a racer thrown from the caps can fly
        for (int x = cell(pads.getFirst().x()) - 1; x <= cell(pads.getLast().x()) + 1; x++) {
            for (int z = cell(pads.getFirst().z()) - 2; z <= cell(pads.getFirst().z()) + 8; z++) {
                for (int y = capFloor + 2; y <= capFloor + 13; y++) {
                    if (SpeedRacePass.floorAt(x, z) == 0 || y > capFloor + 2) {
                        assertTrue(Walk.passable(v, x, y, z) || SpeedRacePass.floorAt(x, z) == 0 && y <= capFloor + 11
                                && highest(x, z) >= y, "gate blocks the flight at " + x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    @Test
    void snowLayersOnTheRockChangeHeightInPatchesNotByColumn() {
        int layered = 0;
        int pairs = 0;
        int differing = 0;
        int alternating = 0;
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int x = v.minX() + 1; x < v.maxX(); x++) {
            for (int z = v.minZ() + 1; z < v.maxZ(); z++) {
                int mine = layers(x, z);
                if (mine == 0) {
                    continue;
                }
                layered++;
                int unlike = 0;
                int next = 0;
                for (int[] side : around) {
                    int other = layers(x + side[0], z + side[1]);
                    if (other == 0) {
                        continue;
                    }
                    next++;
                    unlike += other != mine ? 1 : 0;
                    if (side[0] >= 0 && side[1] >= 0) {
                        pairs++;
                        differing += other != mine ? 1 : 0;
                    }
                }
                alternating += next >= 2 && unlike == next ? 1 : 0;
            }
        }
        assertTrue(layered > 1500, "only " + layered + " layered columns");
        assertTrue(differing * 100 < pairs * 8, differing + " of " + pairs + " neighbours differ in depth");
        assertTrue(alternating * 100 < layered * 2, alternating + " of " + layered + " columns alternate with their neighbours");
    }

    /** Depth of the snow layer on top of a column, 0 where the top is anything else. */
    private int layers(int x, int z) {
        int y = v.maxY();
        while (y > v.minY() && (v.isAir(x, y, z) || id(v.get(x, y, z)).matches("spruce_leaves"))) {
            y--;
        }
        String block = v.get(x, y, z);
        int at = block.indexOf("layers=");
        return at < 0 || !id(block).equals("snow") ? 0 : block.charAt(at + 7) - '0';
    }

    private record Crossing(int plane, double along) {
    }

    /** Top of the terrain in a column, canopies and posts left out. */
    private int highest(int x, int z) {
        int y = v.maxY();
        while (y > v.minY() && (v.isAir(x, y, z) || id(v.get(x, y, z)).matches("spruce_leaves|spruce_log|spruce_fence|lantern|light|snow"))) {
            y--;
        }
        return y;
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

    /** Standing level of the track at a column: the road, or the lodge floor; 0 elsewhere. */
    private static int trackLevel(int x, int z) {
        int floor = SpeedRacePass.floorAt(x, z);
        if (floor > 0) {
            return floor;
        }
        boolean hall = x >= SpeedRacePass.HALL_X0 && x <= SpeedRacePass.HALL_X1
                && Math.abs(z - SpeedRacePass.HALL_Z) <= 6;
        return hall ? SpeedRacePass.floorAt(x, SpeedRacePass.HALL_Z) : 0;
    }

    /** A fresh copy of the course with the gate removed, as it is after GO. */
    private static Voxels opened() {
        GreyboxMap fresh = SpeedRacePass.build();
        for (Marker block : fresh.markers("gate")) {
            fresh.voxels().set(cell(block.x()), cell(block.y()), cell(block.z()), Voxels.AIR);
        }
        return fresh.voxels();
    }

    private static double length(double[][] line) {
        double sum = 0;
        for (int i = 1; i < line.length; i++) {
            sum += Math.hypot(line[i][0] - line[i - 1][0], line[i][1] - line[i - 1][1]);
        }
        return sum;
    }

    /** Length of the stretch of the long road that the ridge leaves out. */
    private static double replacedLength() {
        double[] end = SpeedRacePass.RIDGE[SpeedRacePass.RIDGE.length - 1];
        return progress(end[0], end[1]) - progress(SpeedRacePass.RIDGE[0][0], SpeedRacePass.RIDGE[0][1]);
    }

    /** Which checkpoint planes a line of points passes through, and how far along it. */
    private static List<Crossing> crossings(double[][] line) {
        List<Crossing> found = new ArrayList<>();
        double along = 0;
        for (int i = 0; i + 1 < line.length; i++) {
            double ax = line[i][0];
            double az = line[i][1];
            double bx = line[i + 1][0];
            double bz = line[i + 1][1];
            double span = Math.hypot(bx - ax, bz - az);
            for (int plane = 0; plane < 8; plane++) {
                double t = crosses(plane, ax, PLANE_Y[0], az, bx, PLANE_Y[0], bz);
                if (t >= 0) {
                    found.add(new Crossing(plane, along + t * span));
                }
            }
            along += span;
        }
        found.sort(Comparator.comparingDouble(Crossing::along));
        return found;
    }

    /** Progress along the long road of the point on it nearest to (x, z). */
    private static double progress(double x, double z) {
        double[][] route = SpeedRacePass.ROUTE;
        double best = Double.MAX_VALUE;
        double at = 0;
        double along = 0;
        for (int i = 0; i + 1 < route.length; i++) {
            double ax = route[i][0];
            double az = route[i][1];
            double dx = route[i + 1][0] - ax;
            double dz = route[i + 1][1] - az;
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

    /**
     * How many checkpoints a racer standing at (x, z) has passed: along the road by the nearest point of the route,
     * beside the ridge by which side of the seventh plane they stand.
     */
    private static int section(double x, double z) {
        boolean ridgeCorridor = x >= 44 && x <= 63.9 && z >= 19 && z <= 54;
        if (ridgeCorridor) {
            return 6 + (z >= SpeedRacePass.PLANES.get(6).z() ? 1 : 0);
        }
        double along = progress(x, z);
        return Math.min(7, (int) ROUTE_CROSSINGS.stream().filter(crossing -> passed(crossing, along)).count());
    }

    /** On the plane itself, {@link #crosses} counts the positive side as the one a racer goes through to. */
    private static boolean passed(Crossing crossing, double along) {
        Facing forward = SpeedRacePass.PLANES.get(crossing.plane()).forward();
        boolean positive = forward.dx() + forward.dz() > 0;
        return crossing.along() < along - 1e-6 || positive && crossing.along() <= along + 1e-6;
    }

    /** Fall height for a racer at (x, z), by the section the position belongs to. */
    private static double killHeight(double x, double z) {
        return KILL.get(section(x, z)).y();
    }

    /** Segment progress where a move of the feet goes through a checkpoint rectangle, or -1. */
    private static double crosses(int plane, double ax, double ay, double az, double bx, double by, double bz) {
        Marker low = CORNERS.get(plane * 2);
        Marker high = CORNERS.get(plane * 2 + 1);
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
    private static int crossed(double ax, double ay, double az, double bx, double by, double bz) {
        int mask = 0;
        for (int plane = 0; plane < 8; plane++) {
            if (crosses(plane, ax, ay, az, bx, by, bz) >= 0) {
                mask |= 1 << plane;
            }
        }
        return mask;
    }

    private static boolean track(Voxels voxels, int x, int y, int z) {
        return Walk.standable(voxels, x, y, z);
    }

    /** Unbroken floor across the track through a cell, allowing for a one-block step. */
    private static int width(Voxels voxels, int x, int feet, int z, int sideX, int sideZ, int limit) {
        int wide = 1;
        for (int direction : new int[]{-1, 1}) {
            for (int i = 1; i <= limit; i++) {
                int cx = x + sideX * i * direction;
                int cz = z + sideZ * i * direction;
                if (!track(voxels, cx, feet, cz) && !track(voxels, cx, feet - 1, cz) && !track(voxels, cx, feet + 1, cz)) {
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

    /** Block id without namespace or state. */
    private static String id(String state) {
        int bracket = state.indexOf('[');
        return state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
    }

    /** A block of a trampoline cap: red, or white at its ends. */
    private static boolean cap(Voxels voxels, int x, int y, int z) {
        String state = voxels.get(x, y, z);
        return state.equals("minecraft:red_wool") || state.equals("minecraft:white_wool");
    }

    private void assertLandsAcross(double x, double y, double z, double push, double strafe, boolean fromGround,
                                   double edge) {
        double[] landing = fly(v, x, y, z, 0.0, PAD_UP, PAD_FORWARD, strafe, push,
                fromGround ? SPEED_TWO_PUSH : 0.0, null);
        String shot = "from " + x + "," + z + " push " + push + " strafe " + strafe + " grounded " + fromGround;
        assertNotNull(landing, "fell into the gap " + shot);
        assertEquals(84.0, landing[1], "landed off the far deck " + shot);
        assertTrue(landing[2] > edge + 4.7 && landing[2] < edge + 24.0, "landed at z " + landing[2] + " " + shot);
    }

    /**
     * In flight until the feet find a floor: input pushes, the player moves axis by axis, then gravity and drag.
     * With {@code groundPush > 0} the body leaves the ground, so the first tick has ground drag and that much
     * stronger input, as vanilla does even when a plugin has just set the velocity. Returns the landing point, or
     * null for a fall; {@code passed[0]} collects crossed planes.
     */
    private static double[] fly(Voxels voxels, double x, double y, double z, double vx, double vy, double vz,
                                double ax, double az, double groundPush, int[] passed) {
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

    /** Whether the cell has flat road all round at its level, so no leap from it can end anywhere new. */
    private static boolean interior(Voxels voxels, int x, int y, int z) {
        int[][] ring = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
        for (int[] around : ring) {
            if (!Walk.standable(voxels, x + around[0], y, z + around[1])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Every way from one standing cell to another: steps, walking off any height, jumps up to a Speed III sprint
     * jump and the trampolines. Each move is {target key, planes it goes through}.
     */
    private static Map<Long, List<long[]>> moveGraph(Voxels voxels) {
        Map<Long, List<long[]>> graph = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        int[] start = {-21, SpeedRacePass.START, -145};
        queue.add(start);
        seen.add(Walk.key(start[0], start[1], start[2]));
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
            for (Facing side : Facing.values()) {
                for (int up = 0; up <= 1; up++) {
                    double[] to = {x + side.dx(), at[1] + up, z + side.dz()};
                    if (Walk.standable(voxels, cell(to[0]), cell(to[1]), cell(to[2]))) {
                        add(voxels, moves, seen, queue, to, crossed(x, at[1], z, to[0], to[1], to[2]));
                    }
                }
            }
            if (interior(voxels, at[0], at[1], at[2])) {
                continue;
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
    private static void add(Voxels voxels, List<long[]> moves, Set<Long> seen, ArrayDeque<int[]> queue, double[] to,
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

    /** Whether the back of the lodge can be reached without any move through the banned planes. */
    private static boolean finishes(Map<Long, List<long[]>> graph, int banned) {
        ArrayDeque<Long> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(Walk.key(-21, SpeedRacePass.START, -145));
        long goal = Walk.key(SpeedRacePass.HALL_X0 + 1, SpeedRacePass.floorAt(SpeedRacePass.HALL_X0 + 1, SpeedRacePass.HALL_Z),
                SpeedRacePass.HALL_Z);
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
