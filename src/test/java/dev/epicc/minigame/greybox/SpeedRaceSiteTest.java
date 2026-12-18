package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.speedrace.SpeedRaceLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedRaceSiteTest {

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
    /** A sprinting player's pace in blocks per second, and the seconds a fan takes to lift one storey. */
    private static final double SPRINT = 5.6;
    private static final double FAN_SECONDS = 1.0;
    /** Flights stop below this; the lowest fall height is 61. */
    private static final int LOWEST = 58;
    private static final int PLANES = 13;
    /** Index of the checkpoint at the foot of each lift; the one after it lies beyond the exit. */
    private static final int[] FOOT = {0, 2, 4};

    /**
     * Where racers can legitimately stand, as {x0, y0, z0, x1, y1, z1} in cells and feet levels: the yard, tunnel and
     * hall, the three shafts with their doors, both bands, the girders and scaffolds, the crane, the stairs and the
     * annex roof. Anything a racer can reach outside these is a perch.
     */
    private static final int[][] TRACK = {
            {-23, 64, 22, -7, 64, 52}, {-19, 64, -6, -11, 65, 21},
            {-16, 64, -10, -14, 76, -7},
            {-21, 74, -21, 12, 74, -11},
            {13, 74, -17, 16, 86, -15},
            {11, 84, -14, 19, 84, 14},
            {14, 84, 15, 16, 96, 18},
            {-24, 94, 16, 13, 94, 18},
            {-27, 94, -27, -25, 94, 18},
            {-27, 94, -27, 26, 94, -25},
            {31, 94, -27, 32, 94, -25}, {33, 95, -27, 56, 95, -25},
            {57, 95, -31, 65, 95, -21},
            {66, 95, -27, 76, 95, -25},
            {77, 95, -30, 85, 95, -22},
            {79, 88, -21, 83, 95, -14},
            {77, 88, -13, 85, 88, -5},
            {69, 81, -11, 76, 88, -7},
            {60, 80, -10, 68, 80, -8},
            {33, 72, -17, 56, 72, 1}};

    private final GreyboxMap map = SpeedRaceSite.build();
    private final Voxels v = map.voxels();
    private final List<Marker> corners = map.markers("plane");
    private final List<Marker> kill = map.markers("kill");
    private final List<Marker> fans = map.markers("fan");
    private final List<Marker> tops = map.markers("fan_top");
    private final List<Marker> pads = map.markers("trampoline");
    private final List<Crossing> routeCrossings = crossings(SpeedRaceSite.ROUTE);
    private Map<Long, Integer> visited;
    private final Map<Long, Long> parent = new HashMap<>();
    private List<long[]> falls;

    @Test
    void theMarkersParseAsASpeedRaceLayout() {
        ArenaMap arena = ArenaMap.of(map);
        assertTrue(SpeedRaceLayout.parse(arena).isPresent(), "layout does not parse");
        assertEquals("speed_race@site", arena.id());
    }

    @Test
    void twelveRacersWaitInTwoRowsOfSixBehindTheGate() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        Set<Double> rows = new HashSet<>();
        Set<Double> columns = new HashSet<>();
        for (Marker spawn : spawns) {
            rows.add(spawn.z());
            columns.add(spawn.x());
            assertEquals(180.0f, spawn.yaw(), "faces down the track");
            assertTrue(spawn.z() > SpeedRaceSite.GATE_Z + 1, "behind the gate");
            assertTrue(standable(spawn), "spawn on floor");
        }
        assertEquals(2, rows.size());
        assertEquals(6, columns.size());
        double[] x = columns.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        for (int i = 1; i < x.length; i++) {
            assertEquals(2.0, x[i] - x[i - 1], "columns two apart");
        }
    }

    @Test
    void theMeshGateHoldsTheGridAndOpensTheTrack() {
        List<Marker> gate = map.markers("gate");
        assertEquals(27, gate.size(), "9 wide, 3 high");
        for (Marker block : gate) {
            assertEquals("minecraft:iron_bars", v.get(cell(block.x()), cell(block.y()), cell(block.z())));
        }
        MinigameArenaSpec arena = map.arena();
        int sx = cell(arena.spawnX());
        int sy = cell(arena.spawnY());
        int sz = cell(arena.spawnZ());
        for (long key : Walk.reach(v, sx, sy, sz, 3)) {
            assertTrue((short) key > SpeedRaceSite.GATE_Z, "escaped the closed gate to z " + (short) key);
        }
        assertTrue(Walk.reach(opened(), sx, sy, sz, 3).contains(Walk.key(-15, 64, -9)), "gate open");
    }

    @Test
    void theRouteIsWalkableBetweenTheLiftsPadsAndFinish() {
        Voxels open = opened();
        List<Marker> poses = map.markers("checkpoint");
        Set<Long> ground = Walk.reach(open, -15, 64, 47, 3);
        assertTrue(ground.contains(Walk.key(-15, 64, -9)), "first lift foot");
        assertTrue(ground.contains(key(poses.get(0))), "first checkpoint, in the first shaft");
        assertTrue(below(ground, 68), "the ground floor must not climb without the lift");

        Set<Long> first = Walk.reach(open, -15, 74, -12, 3);
        assertTrue(first.contains(Walk.key(15, 74, -16)), "second lift foot");
        assertTrue(first.contains(key(poses.get(1))), "second checkpoint");
        assertTrue(first.contains(key(poses.get(2))), "third checkpoint, in the second shaft");
        assertTrue(below(first, 80), "the north band must not climb without the lift");

        Set<Long> second = Walk.reach(open, 15, 84, -13, 3);
        assertTrue(second.contains(Walk.key(15, 84, 17)), "third lift foot");
        assertTrue(second.contains(key(poses.get(3))), "fourth checkpoint");
        assertTrue(second.contains(key(poses.get(4))), "fifth checkpoint, in the third shaft");
        assertTrue(below(second, 90), "the east band must not climb without the lift");

        Set<Long> steel = Walk.reach(open, 12, 94, 17, 3);
        for (int i = 5; i <= 8; i++) {
            assertTrue(steel.contains(key(poses.get(i))), "checkpoint " + (i + 1));
        }
        assertTrue(steel.contains(Walk.key(22, 94, -26)), "pad cap reached on foot");
        assertFalse(steel.contains(Walk.key(33, 95, -26)), "the jib needs the pad");

        Set<Long> crane = Walk.reach(open, 33, 95, -26, 3);
        assertTrue(crane.contains(key(poses.get(9))), "checkpoint 10");
        assertTrue(crane.contains(key(poses.get(10))), "checkpoint 11");
        assertTrue(crane.contains(Walk.key(64, 80, -9)), "second pad cap reached on foot");
        assertTrue(crane.contains(key(poses.get(11))), "checkpoint 12");
        assertFalse(crane.contains(Walk.key(45, 72, -9)), "the roof needs the pad");

        Set<Long> roof = Walk.reach(open, 50, 72, -9, 3);
        assertTrue(roof.contains(key(map.markers("finish").get(0))), "finish on the roof");
    }

    private static boolean below(Set<Long> cells, int ceiling) {
        for (long key : cells) {
            if ((short) (key >>> 16) >= ceiling) {
                return false;
            }
        }
        return true;
    }

    @Test
    void eachLiftShaftIsClearAndCarriesARacerOntoItsDeck() {
        assertEquals(3, fans.size());
        assertEquals(3, tops.size());
        int[][] exits = {{0, -1}, {0, 1}, {-1, 0}};
        int[][] decks = {{74}, {84}, {94}};
        for (int i = 0; i < 3; i++) {
            Marker fan = fans.get(i);
            Marker top = tops.get(i);
            double rise = top.y() - fan.y();
            assertEquals(decks[i][0] + 1, top.y(), 0.0, "top is one over the deck");
            assertTrue(rise >= 8 && rise <= 12, "lift " + rise);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = cell(fan.y()); y <= cell(top.y()) + 4; y++) {
                        assertTrue(v.isAir(cell(fan.x()) + dx, y, cell(fan.z()) + dz),
                                "shaft " + i + " blocked at y " + y);
                    }
                }
            }
            // running in from the door side, or standing in the shaft until high enough to push on, whether the
            // game keeps the racer's sideways velocity or overwrites it with zero
            for (boolean running : new boolean[]{true, false}) {
                for (boolean zeroed : new boolean[]{false, true}) {
                    double[] run = running ? doorRun(i) : new double[]{0, 0};
                    double[] landing = blow(v, fan, top, fan.x() - run[0], fan.z() - run[1],
                            run[0] * 0.28, run[1] * 0.28, exits[i][0], exits[i][1],
                            running ? fan.y() : top.y() - 1, zeroed, null);
                    String how = "shaft " + i + " running " + running + " zeroed " + zeroed;
                    assertNotNull(landing, "fell, " + how);
                    double along = (landing[0] - fan.x()) * exits[i][0] + (landing[2] - fan.z()) * exits[i][1];
                    assertEquals((double) decks[i][0], landing[1], 0.0, how + " ended at y " + landing[1]);
                    assertTrue(along > 1.5, how + " ended " + along + " from the middle");
                }
            }
        }
    }

    /**
     * A bot has no fan logic: it walks at the next checkpoint and, where the way is not walkable, presses straight at
     * it. The checkpoint at each lift's foot sits inside its updraft, so the straight line from the checkpoint
     * before it, over open floor, must end in the fan box.
     */
    @Test
    void aBotWalkingStraightAtEachLiftFootEntersItsUpdraftWithNothingInBetween() {
        Voxels open = opened();
        List<Marker> poses = map.markers("checkpoint");
        for (int lift = 0; lift < 3; lift++) {
            Marker foot = poses.get(FOOT[lift]);
            Marker fan = fans.get(lift);
            // before the first lift there is no checkpoint; the line starts where the hall's two lanes have joined
            double fromX = lift == 0 ? foot.x() : poses.get(FOOT[lift] - 1).x();
            double fromZ = lift == 0 ? 1.5 : poses.get(FOOT[lift] - 1).z();
            if (lift > 0) {
                assertEquals(foot.y(), poses.get(FOOT[lift] - 1).y(), "the line stays on one storey");
            }
            double length = Math.hypot(foot.x() - fromX, foot.z() - fromZ);
            boolean entered = false;
            for (double along = 0; along <= length; along += 0.05) {
                double x = fromX + (foot.x() - fromX) * along / length;
                double z = fromZ + (foot.z() - fromZ) * along / length;
                assertTrue(free(open, x, foot.y(), z), "lift " + lift + ": the line is blocked at " + x + " " + z);
                assertFalse(Walk.passable(open, cell(x), cell(foot.y()) - 1, cell(z)),
                        "lift " + lift + ": no floor under the line at " + x + " " + z);
                entered |= inFan(fan, tops.get(lift), x, foot.y(), z);
            }
            assertTrue(entered, "lift " + lift + ": the line never enters the updraft");
            assertTrue(inFan(fan, tops.get(lift), foot.x(), foot.y(), foot.z()), "lift " + lift + ": the foot pose is in the fan");
        }
        Set<Long> ground = Walk.reach(open, -15, 64, 47, 3);
        for (Marker spawn : map.markers("spawn")) {
            assertTrue(ground.contains(key(spawn)), "every spawn walks to the hall");
        }
    }

    /**
     * Where the way is not walkable the route of a bot ends at the cell on foot nearest to its goal, by straight
     * distance, so with the next checkpoint right beyond each lift's exit that cell has to lie in the shaft.
     */
    @Test
    void theNearestCellOnFootToTheCheckpointBeyondEachLiftIsInsideItsShaft() {
        Voxels open = opened();
        List<Marker> poses = map.markers("checkpoint");
        for (int lift = 0; lift < 3; lift++) {
            Marker foot = poses.get(FOOT[lift]);
            Marker next = poses.get(FOOT[lift] + 1);
            Marker fan = fans.get(lift);
            int tx = cell(next.x());
            int ty = cell(next.y());
            int tz = cell(next.z());
            double inside = Double.MAX_VALUE;
            double outside = Double.MAX_VALUE;
            for (long cell : Walk.reach(open, cell(foot.x()), cell(foot.y()), cell(foot.z()), 0)) {
                int x = (short) (cell >>> 32);
                int y = (short) (cell >>> 16);
                int z = (short) cell;
                double distance = (x - tx) * (x - tx) + (y - ty) * (y - ty) + (z - tz) * (z - tz);
                if (Math.abs(x + 0.5 - fan.x()) <= 1.5 && Math.abs(z + 0.5 - fan.z()) <= 1.5) {
                    inside = Math.min(inside, distance);
                } else {
                    outside = Math.min(outside, distance);
                }
            }
            assertTrue(outside - inside >= 3, "lift " + lift + ": a shaft cell is " + inside + ", the nearest outside "
                    + outside + " (squared distances to the next checkpoint)");
        }
    }

    /**
     * The bot of {@link #botRide}: after the plane of the lift's foot it presses at the checkpoint beyond the exit,
     * and when it gets nowhere it backs off. Whatever it does it must be carried onto the deck, within six seconds.
     */
    @Test
    void aBotPressingAtTheNextCheckpointRidesOutOfEveryShaftOnItsOwn() {
        List<Marker> poses = map.markers("checkpoint");
        int[][] exits = {{0, -1}, {0, 1}, {-1, 0}};
        int[] decks = {74, 84, 94};
        for (int lift = 0; lift < 3; lift++) {
            Marker fan = fans.get(lift);
            Marker foot = poses.get(FOOT[lift]);
            Marker next = poses.get(FOOT[lift] + 1);
            double[] run = doorRun(lift);
            for (boolean running : new boolean[]{true, false}) {
                for (boolean zeroed : new boolean[]{false, true}) {
                    for (boolean left : new boolean[]{false, true}) {
                        // running: across the plane on the back edge of the foot cell at a Speed II sprint;
                        // otherwise put back on the checkpoint after a fall and standing still
                        double[] landing = botRide(fan, tops.get(lift), running ? foot.x() - run[0] * 0.49 : foot.x(),
                                running ? foot.z() - run[1] * 0.49 : foot.z(), running ? run[0] * 0.28 : 0.0,
                                running ? run[1] * 0.28 : 0.0, next.x(), next.z(), zeroed, left);
                        String how = "lift " + lift + (running ? " running" : " respawned") + " zeroed " + zeroed
                                + " backing off to the " + (left ? "left" : "right");
                        assertNotNull(landing, how + ": never got out");
                        double along = (landing[0] - fan.x()) * exits[lift][0] + (landing[2] - fan.z()) * exits[lift][1];
                        assertEquals((double) decks[lift], landing[1], 0.0, how + " ended at y " + landing[1]);
                        assertTrue(along > 1.5, how + " ended " + along + " from the middle");
                        assertTrue(landing[3] <= 120, how + " took " + landing[3] + " ticks");
                    }
                }
            }
        }
    }

    private static boolean inFan(Marker fan, Marker top, double x, double y, double z) {
        return Math.abs(x - fan.x()) <= 1.5 && Math.abs(z - fan.z()) <= 1.5 && y >= fan.y() - 0.1 && y < top.y();
    }

    /** Direction of travel of a racer going in through the door of a shaft. */
    private static double[] doorRun(int shaft) {
        return new double[][]{{0, -1}, {1, 0}, {0, 1}}[shaft];
    }

    @Test
    void bothTrampolinesThrowARacerOntoTheFarDeckFromAnywhereOnTheCap() {
        assertEquals(2, pads.size());
        Marker first = pads.get(0);
        Marker second = pads.get(1);
        for (Marker pad : pads) {
            double dirX = -Math.sin(Math.toRadians(pad.yaw()));
            double dirZ = Math.cos(Math.toRadians(pad.yaw()));
            for (int along = -2; along <= 2; along++) {
                for (int side = -1; side <= 1; side++) {
                    int cx = cell(pad.x() + dirX * along - dirZ * side);
                    int cz = cell(pad.z() + dirZ * along + dirX * side);
                    assertTrue(cap(v, cx, cell(pad.y()) - 1, cz), "cap missing at " + cx + " " + cz);
                }
            }
            for (double along = -2.8; along <= 2.8; along += 0.7) {
                for (double side = -1.2; side <= 1.2; side += 0.6) {
                    for (double push : new double[]{0.0, SPRINT_AIR}) {
                        for (double strafe : new double[]{-AIR, 0.0, AIR}) {
                            double x = pad.x() + dirX * along - dirZ * side;
                            double z = pad.z() + dirZ * along + dirX * side;
                            assertLands(pad, launch(x, pad.y(), z, dirX, dirZ, push, strafe, true), "cap " + along + " " + side + " push " + push + " strafe " + strafe);
                        }
                    }
                }
            }
            // a late velocity packet launches a racer who has already run off the end of the cap
            for (double[] late : new double[][]{{3.1, 0.2}, {3.4, 0.4}, {3.7, 0.65}}) {
                for (double push : new double[]{0.0, SPRINT_AIR}) {
                    double x = pad.x() + dirX * late[0];
                    double z = pad.z() + dirZ * late[0];
                    assertLands(pad, launch(x, pad.y() - late[1], z, dirX, dirZ, push, 0.0, false), "late " + late[0] + " push " + push);
                }
            }
        }
        assertTrue(first.x() < second.x(), "the first pad is the one nearer the start of the crane");
    }

    private double[] launch(double x, double y, double z, double dirX, double dirZ, double push, double strafe,
                            boolean fromGround) {
        return fly(v, x, y, z, dirX * PAD_FORWARD, PAD_UP, dirZ * PAD_FORWARD, dirX * push - dirZ * strafe,
                dirZ * push + dirX * strafe, fromGround ? SPEED_TWO_PUSH : 0.0, null);
    }

    private void assertLands(Marker pad, double[] landing, String how) {
        String shot = "from pad at " + pad.x() + " " + pad.z() + " " + how;
        assertNotNull(landing, "fell short " + shot);
        if (pad == pads.get(0)) {
            assertEquals(landing[0] < 33 ? 94.0 : 95.0, landing[1], "landed off the jib " + shot);
            assertTrue(landing[0] >= 31 && landing[0] <= 56, "landed at x " + landing[0] + " " + shot);
            assertTrue(landing[2] > -26.71 && landing[2] < -24.29, "landed at z " + landing[2] + " " + shot);
        } else {
            assertEquals(72.0, landing[1], "landed off the roof " + shot + " at " + landing[0] + "," + landing[2]);
            assertTrue(landing[0] >= 33 && landing[0] <= 55.7, "landed at x " + landing[0] + " " + shot);
            assertTrue(landing[2] > -17 && landing[2] < 1, "landed at z " + landing[2] + " " + shot);
        }
    }

    @Test
    void noSprintJumpFromTheRunInClearsThePadCaps() {
        for (Marker pad : pads) {
            double dirX = -Math.sin(Math.toRadians(pad.yaw()));
            double dirZ = Math.cos(Math.toRadians(pad.yaw()));
            // a Speed III sprint plus the boost of a sprint jump, from anywhere on the 8 blocks before the cap
            double takeOff = 0.245 + 0.2;
            for (double behind = -3.5; behind >= -11; behind -= 0.4) {
                for (double side = -1.2; side <= 1.2; side += 0.6) {
                    double x = pad.x() + dirX * behind - dirZ * side;
                    double z = pad.z() + dirZ * behind + dirX * side;
                    double[] landing = fly(v, x, pad.y(), z, dirX * takeOff, 0.42, dirZ * takeOff, dirX * SPRINT_AIR,
                            dirZ * SPRINT_AIR, SPEED_THREE_PUSH, null);
                    if (landing == null) {
                        continue;
                    }
                    double along = (landing[0] - pad.x()) * dirX + (landing[2] - pad.z()) * dirZ;
                    assertTrue(along < 2.5 || landing[1] < pad.y() - 1,
                            "cleared the cap from " + behind + " to " + along);
                }
            }
        }
    }

    @Test
    void twelveCheckpointsRunInOrderAndEachPlaneSpansTheWholeWay() {
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        assertEquals(12, poses.size());
        assertEquals(1, map.markers("finish").size());
        poses.addAll(map.markers("finish"));
        assertEquals(26, map.markers("plane").size(), "two corners per checkpoint and finish");

        assertEquals(PLANES, routeCrossings.size(), "each plane exactly once");
        double last = 0;
        for (int i = 0; i < routeCrossings.size(); i++) {
            assertEquals(i, routeCrossings.get(i).plane(), "out of order");
            double spacing = routeCrossings.get(i).along() - last;
            assertTrue(spacing >= 3 && spacing <= 65, "spacing " + spacing + " before checkpoint " + (i + 1));
            last = routeCrossings.get(i).along();
        }
        for (int i = 0; i < poses.size(); i++) {
            Marker pose = poses.get(i);
            int x = cell(pose.x());
            int y = cell(pose.y());
            int z = cell(pose.z());
            assertTrue(Walk.standable(v, x, y, z), "checkpoint " + (i + 1) + " not on floor");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean edge = Walk.passable(v, x + dx, y, z + dz) && Walk.passable(v, x + dx, y + 1, z + dz)
                            && !Walk.standable(v, x + dx, y, z + dz) && !Walk.standable(v, x + dx, y - 1, z + dz);
                    assertFalse(edge, "checkpoint " + (i + 1) + " beside a drop");
                }
            }
            // looking the way the route runs through it (a pose at a bend has only its approach to go by)
            double yaw = Math.toRadians(pose.yaw());
            double ran = progress(pose.x(), pose.z()) - progress(pose.x() + Math.sin(yaw), pose.z() - Math.cos(yaw));
            assertTrue(ran > 0.9, "checkpoint " + (i + 1) + " faces the wrong way: " + ran);
            Marker low = corners.get(i * 2);
            Marker high = corners.get(i * 2 + 1);
            boolean alongZ = low.z() == high.z();
            // the unbroken floor across the way at the pose, with one-block steps, lies inside the plane
            int from = alongZ ? x : z;
            int to = from;
            while (floor(from - 1, alongZ, x, y, z)) {
                from--;
            }
            while (floor(to + 1, alongZ, x, y, z)) {
                to++;
            }
            double planeFrom = Math.min(alongZ ? low.x() : low.z(), alongZ ? high.x() : high.z());
            double planeTo = Math.max(alongZ ? low.x() : low.z(), alongZ ? high.x() : high.z());
            assertTrue(from >= planeFrom && to + 1 <= planeTo, "plane " + (i + 1) + " " + planeFrom + ".." + planeTo
                    + " does not cover the floor " + from + ".." + (to + 1));
            assertTrue(low.y() <= y - 2 && high.y() >= y + 10, "plane " + (i + 1) + " too short");
        }
    }

    /** Whether the cell along the plane's span still has floor at the level of the pose. */
    private boolean floor(int at, boolean alongZ, int x, int y, int z) {
        int cx = alongZ ? at : x;
        int cz = alongZ ? z : at;
        return Walk.standable(v, cx, y, cz) || Walk.standable(v, cx, y + 1, cz) && Walk.passable(v, x, y + 2, z);
    }

    @Test
    void theCentrelineGivesAboutAMinuteAndAHalfAtSprintPace() {
        double length = length(SpeedRaceSite.ROUTE);
        double seconds = length / SPRINT + fans.size() * FAN_SECONDS;
        assertTrue(seconds >= 60 && seconds <= 90, "route " + length + " blocks, " + seconds + " s");
        for (int[] point : SpeedRaceSite.ROUTE) {
            assertTrue(point[1] >= 64 && point[1] <= 100);
        }
        // every point of the centreline stands on the map, but where it joins the storeys of a lift
        Set<Integer> joins = Set.of(2, 5, 7);
        for (int i = 0; i < SpeedRaceSite.ROUTE.length; i++) {
            int[] point = SpeedRaceSite.ROUTE[i];
            if (!joins.contains(i)) {
                assertTrue(Walk.standable(v, point[0], point[1], point[2]),
                        "route point " + i + " at " + point[0] + " " + point[1] + " " + point[2] + " is not on floor");
            }
        }
    }

    @Test
    void killHeightsSitUnderEverySectionsFloorsAndOverTheStoreysBelow() {
        assertEquals(13, kill.size());
        runMoves();
        for (Map.Entry<Long, Integer> entry : visited.entrySet()) {
            long state = entry.getKey();
            int step = (int) (state >>> 48);
            if (step == PLANES) {
                continue;
            }
            int y = (short) (state >>> 16);
            assertTrue(y - kill.get(step).y() >= 3, "kill " + kill.get(step).y() + " too close to floor " + y
                    + " at " + (short) (state >>> 32) + " " + (short) state + " after " + step);
        }
        // any fall of five blocks or more that is not a pad flight must end at the fall height
        for (long[] fall : falls) {
            int x = (short) (fall[1] >>> 32);
            int z = (short) fall[1];
            // a step off a deck beside a lift drops back down its shaft, which is only a way back
            int y = (short) (fall[1] >>> 16);
            boolean shaft = false;
            for (Marker fan : fans) {
                shaft |= Math.abs(x + 0.5 - fan.x()) <= 1 && Math.abs(z + 0.5 - fan.z()) <= 1 && y == cell(fan.y());
            }
            if (shaft) {
                continue;
            }
            // down the stairs and landings of the descent a drop ahead saves a few seconds of walking at most
            double gain = progress(x + 0.5, z + 0.5) - progress((short) (fall[0] >>> 32) + 0.5, (short) fall[0] + 0.5);
            if (fall[2] >= 8 && gain >= 0 && gain <= 20) {
                continue;
            }
            fail("survivable fall: " + (short) (fall[0] >>> 32) + " " + (short) (fall[0] >>> 16) + " " + (short) fall[0]
                    + " to " + (short) (fall[1] >>> 32) + " " + (short) (fall[1] >>> 16) + " " + (short) fall[1]
                    + " after " + fall[2] + " gain " + gain);
        }
    }

    private static void fail(String message) {
        throw new AssertionError(message);
    }

    @Test
    void noMoveReachesALaterSectionWithoutCrossingEveryPlaneBeforeIt() {
        runMoves();
        int[][] checks = {
                // x, feet, z, planes crossed before a racer can be here
                {-15, 64, -7, 0}, {-15, 64, -8, 1}, {-15, 64, -9, 1}, {-15, 74, -12, 1}, {-15, 74, -13, 2}, {-10, 74, -16, 2},
                {-2, 74, -16, 2}, {13, 74, -16, 2}, {14, 74, -16, 3}, {15, 74, -16, 3}, {15, 84, -14, 3},
                {15, 84, -13, 4}, {15, 84, 8, 4}, {15, 84, 15, 4}, {15, 84, 16, 5}, {15, 84, 17, 5}, {13, 94, 17, 5}, {11, 94, 17, 6}, {-10, 94, 17, 6},
                {-26, 94, 5, 6}, {-26, 94, -10, 7}, {-20, 94, -26, 7}, {-2, 94, -26, 8}, {21, 94, -26, 9},
                {24, 94, -26, 9}, {32, 94, -26, 9}, {34, 95, -26, 9}, {50, 95, -26, 10}, {60, 95, -26, 10},
                {81, 95, -26, 10}, {81, 91, -17, 11}, {81, 88, -9, 11}, {72, 84, -9, 11}, {68, 80, -9, 11},
                {64, 80, -9, 12}, {50, 72, -9, 12}, {45, 72, -9, 12}};
        for (int[] at : checks) {
            long cell = Walk.key(at[0], at[1], at[2]);
            Integer first = firstStep(cell);
            assertNotNull(first, "never reached " + at[0] + " " + at[1] + " " + at[2]);
            assertEquals(at[3], (int) first, "reached " + at[0] + " " + at[1] + " " + at[2] + " after planes "
                    + first + trail(cell));
        }
        assertNotNull(firstStep(Walk.key(SpeedRaceSite.FINISH_X + 1, 72, -9)), "the finish must be possible");
        assertTrue(visited.keySet().stream().anyMatch(state -> (state >>> 48) == PLANES), "no racer finishes");
    }

    @Test
    void everyPlaceARacerCanGetToIsTrackInsideTheArena() {
        runMoves();
        MinigameArenaSpec arena = map.arena();
        Set<Long> cells = new HashSet<>();
        for (long state : visited.keySet()) {
            cells.add(state & 0xFFFFFFFFFFFFL);
        }
        for (long key : cells) {
            int x = (short) (key >>> 32);
            int y = (short) (key >>> 16);
            int z = (short) key;
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ()
                    && y >= arena.minY() && y <= arena.maxY(), "outside the arena at " + x + " " + y + " " + z);
            boolean inside = false;
            for (int[] box : TRACK) {
                inside |= x >= box[0] && x <= box[3] && y >= box[1] && y <= box[4] && z >= box[2] && z <= box[5];
            }
            assertTrue(inside, "perch on " + v.get(x, y - 1, z) + " at " + x + " " + y + " " + z + " via " + trail(key));
        }
    }

    @Test
    void coinsSitOnFloorInClustersOfThreeToFive() {
        List<Marker> coins = map.markers("coin");
        assertTrue(coins.size() >= 25 && coins.size() <= 50, coins.size() + " coins");
        int cluster = 1;
        for (int i = 0; i < coins.size(); i++) {
            Marker coin = coins.get(i);
            assertTrue(standable(coin), "floating coin " + i + " at " + coin);
            boolean ends = i == coins.size() - 1
                    || Math.hypot(coins.get(i + 1).x() - coin.x(), coins.get(i + 1).z() - coin.z()) > 8
                    || Math.abs(coins.get(i + 1).y() - coin.y()) > 4;
            if (ends) {
                assertTrue(cluster >= 2 && cluster <= 5, "cluster of " + cluster + " ending at coin " + i);
                cluster = 1;
            } else {
                cluster++;
            }
        }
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
        assertTrue(v.count() < 200_000, v.count() + " blocks");
    }

    @Test
    void nothingBuiltHangsInTheAir() {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> held = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (y <= SpeedRaceSite.GROUND - 1) {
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
        List<String> floating = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (!held.contains(Walk.key(x, y, z)) && floating.size() < 12) {
                floating.add(state + " at " + x + " " + y + " " + z);
            }
        });
        assertTrue(floating.isEmpty(), "floating: " + floating);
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
        GreyboxMap fresh = SpeedRaceSite.build();
        for (Marker block : fresh.markers("gate")) {
            fresh.voxels().set(cell(block.x()), cell(block.y()), cell(block.z()), Voxels.AIR);
        }
        return fresh.voxels();
    }

    private static double length(int[][] line) {
        double sum = 0;
        for (int i = 1; i < line.length; i++) {
            sum += Math.hypot(line[i][0] - line[i - 1][0], line[i][2] - line[i - 1][2]);
        }
        return sum;
    }

    /** Which checkpoint planes a line of cell centres passes through, and how far along it. */
    private List<Crossing> crossings(int[][] line) {
        List<Crossing> found = new ArrayList<>();
        double along = 0;
        for (int i = 0; i + 1 < line.length; i++) {
            double ax = line[i][0] + 0.5;
            double az = line[i][2] + 0.5;
            double bx = line[i + 1][0] + 0.5;
            double bz = line[i + 1][2] + 0.5;
            double span = Math.hypot(bx - ax, bz - az);
            for (int plane = 0; plane < PLANES; plane++) {
                double t = crosses(plane, ax, line[i][1], az, bx, line[i + 1][1], bz);
                if (t >= 0) {
                    found.add(new Crossing(plane, along + t * span));
                }
            }
            along += span;
        }
        found.sort(java.util.Comparator.comparingDouble(Crossing::along));
        return found;
    }

    /** Progress along the main route of the point on it nearest to (x, z). */
    private static double progress(double x, double z) {
        int[][] route = SpeedRaceSite.ROUTE;
        double best = Double.MAX_VALUE;
        double at = 0;
        double along = 0;
        for (int i = 0; i + 1 < route.length; i++) {
            double ax = route[i][0] + 0.5;
            double az = route[i][2] + 0.5;
            double dx = route[i + 1][0] - route[i][0];
            double dz = route[i + 1][2] - route[i][2];
            double span = Math.hypot(dx, dz);
            if (span == 0) {
                continue;
            }
            double t = Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / (span * span)));
            double d = Math.hypot(ax + dx * t - x, az + dz * t - z);
            if (d < best - 1e-9) {
                best = d;
                at = along + t * span;
            }
            along += span;
        }
        return at;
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
        double lo = alongZ ? Math.min(low.x(), high.x()) : Math.min(low.z(), high.z());
        double hi = alongZ ? Math.max(low.x(), high.x()) : Math.max(low.z(), high.z());
        boolean inside = y >= low.y() && y <= high.y() && side >= lo && side <= hi;
        return inside ? t : -1;
    }

    /** Bit mask of the checkpoint rectangles a straight move of the feet goes through. */
    private int crossed(double ax, double ay, double az, double bx, double by, double bz) {
        int mask = 0;
        for (int plane = 0; plane < PLANES; plane++) {
            if (crosses(plane, ax, ay, az, bx, by, bz) >= 0) {
                mask |= 1 << plane;
            }
        }
        return mask;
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

    /** A block of a trampoline mat. */
    private static boolean cap(Voxels voxels, int x, int y, int z) {
        String state = voxels.get(x, y, z);
        return state.equals("minecraft:black_concrete") || state.equals("minecraft:yellow_concrete");
    }

    /**
     * In flight until the feet find a floor: input pushes, the player moves axis by axis, then gravity and drag.
     * With {@code groundPush > 0} the body leaves the ground, so the first tick has ground drag and that much
     * stronger input, as vanilla does even when a plugin has just set the velocity. Returns the landing point, or
     * null for a fall below the lowest floor; {@code passed[0]} collects crossed planes.
     */
    private double[] fly(Voxels voxels, double x, double y, double z, double vx, double vy, double vz, double ax,
                         double az, double groundPush, int[] passed) {
        for (int tick = 0; tick < 160 && y > LOWEST; tick++) {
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
     * A ride on a fan: while in the column its upward speed is set every other tick, and the racer holds one
     * direction once above {@code pushFrom}. {@code zeroed} models a game that overwrites the whole velocity.
     */
    private double[] blow(Voxels voxels, Marker fan, Marker top, double x, double z, double vx, double vz,
                          double dirX, double dirZ, double pushFrom, boolean zeroed, int[] passed) {
        double y = fan.y();
        double vy = 0.0;
        for (int tick = 0; tick < 160 && y > LOWEST; tick++) {
            double fromX = x;
            double fromY = y;
            double fromZ = z;
            if (tick % 2 == 0 && Math.abs(x - fan.x()) <= 1.5 && Math.abs(z - fan.z()) <= 1.5 && y < top.y()) {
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
     * A bot with no fan logic in a shaft, driven the way BotCourse drives it: it presses straight at the goal; when
     * its position has not changed by 0.02 for twelve ticks it backs off for ten (back and to one side, no sprint)
     * and then presses on again. Returns the landing and the ticks it took, or null if it never got out.
     */
    private double[] botRide(Marker fan, Marker top, double x, double z, double vx, double vz, double goalX,
                             double goalZ, boolean zeroed, boolean strafeLeft) {
        double y = fan.y();
        double vy = 0.0;
        double lastX = Double.NaN;
        double lastZ = 0.0;
        int stuck = 0;
        int backOff = 0;
        for (int tick = 0; tick < 600 && y > LOWEST; tick++) {
            double dx = goalX - x;
            double dz = goalZ - z;
            double distance = Math.hypot(dx, dz);
            double ax = 0.0;
            double az = 0.0;
            if (backOff > 0) {
                backOff--;
                double fx = dx / distance;
                double fz = dz / distance;
                double side = strafeLeft ? 1.0 : -1.0;
                ax = (-fx + side * fz) * AIR / Math.sqrt(2.0);
                az = (-fz - side * fx) * AIR / Math.sqrt(2.0);
            } else {
                if (distance >= 0.3) {
                    ax = dx / distance * SPRINT_AIR;
                    az = dz / distance * SPRINT_AIR;
                }
                if (Math.hypot(x - lastX, z - lastZ) < 0.02) {
                    if (++stuck >= 12) {
                        stuck = 0;
                        backOff = 10;
                    }
                } else {
                    stuck = 0;
                }
                lastX = x;
                lastZ = z;
            }
            if (tick % 2 == 0 && inFan(fan, top, x, y, z)) {
                vy = FAN_LIFT;
                vx = zeroed ? 0.0 : vx;
                vz = zeroed ? 0.0 : vz;
            }
            vx += ax;
            vz += az;
            if (free(v, x + vx, y, z)) {
                x += vx;
            } else {
                vx = 0.0;
            }
            if (free(v, x, y, z + vz)) {
                z += vz;
            } else {
                vz = 0.0;
            }
            boolean landed = false;
            if (free(v, x, y + vy, z)) {
                y += vy;
            } else {
                landed = vy < 0.0;
                y = landed ? Math.floor(y + vy) + 1 : y;
                vy = 0.0;
            }
            if (landed && tick > 2 && y > fan.y() + 1) {
                return new double[]{x, y, z, tick};
            }
            vx *= DRAG;
            vz *= DRAG;
            vy = (vy - GRAVITY) * 0.98;
        }
        return null;
    }

    private String trail(long cell) {
        long state = cell;
        for (int step = 0; step <= PLANES; step++) {
            if (visited.containsKey(cell | (long) step << 48)) {
                state = cell | (long) step << 48;
                break;
            }
        }
        List<Long> chain = new ArrayList<>();
        chain.add(state);
        for (int i = 0; i < 400 && parent.containsKey(state); i++) {
            state = parent.get(state);
            chain.add(state);
        }
        java.util.Collections.reverse(chain);
        int cut = chain.size() - 1;
        for (int i = 0; i < chain.size(); i++) {
            long at = chain.get(i);
            int x = (short) (at >>> 32);
            int y = (short) (at >>> 16);
            int z = (short) at;
            boolean inside = false;
            for (int[] box : TRACK) {
                inside |= x >= box[0] && x <= box[3] && y >= box[1] && y <= box[4] && z >= box[2] && z <= box[5];
            }
            if (!inside) {
                cut = i;
                break;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = Math.max(0, cut - 4); i <= cut; i++) {
            long at = chain.get(i);
            out.append(" -> ").append((short) (at >>> 32)).append(',').append((short) (at >>> 16)).append(',')
                    .append((short) at).append('#').append(at >>> 48);
        }
        return out.toString();
    }

    private Integer firstStep(long cell) {
        Integer best = null;
        for (int step = 0; step <= PLANES; step++) {
            if (visited.containsKey(cell | (long) step << 48)) {
                best = step;
                break;
            }
        }
        return best;
    }

    private final Map<Long, List<long[]>> moves = new HashMap<>();

    /** Every state (standing cell, planes crossed in order so far) that a racer can come to, once. */
    private void runMoves() {
        if (visited != null) {
            return;
        }
        visited = new HashMap<>();
        falls = new ArrayList<>();
        Voxels open = opened();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = Walk.key(-15, 64, 47);
        visited.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            long state = queue.poll();
            long cellKey = state & 0xFFFFFFFFFFFFL;
            int step = (int) (state >>> 48);
            int x = (short) (cellKey >>> 32);
            int y = (short) (cellKey >>> 16);
            int z = (short) cellKey;
            boolean pad = padAt(x, y, z) != null;
            for (long[] move : moves.computeIfAbsent(cellKey, k -> movesFrom(open, x, y, z))) {
                int next = step;
                while (next < PLANES && (move[1] >> next & 1) != 0) {
                    next++;
                }
                int landing = (short) (move[0] >>> 16);
                if (next < PLANES && landing < kill.get(next).y()) {
                    continue;
                }
                if (!pad && y - landing >= 5) {
                    falls.add(new long[]{cellKey, move[0], step});
                }
                long target = move[0] | (long) next << 48;
                if (visited.putIfAbsent(target, 0) == null) {
                    parent.put(target, state);
                    if (next < PLANES) {
                        queue.add(target);
                    }
                }
            }
        }
    }

    private Marker padAt(int x, int y, int z) {
        for (Marker pad : pads) {
            double dirX = -Math.sin(Math.toRadians(pad.yaw()));
            double dirZ = Math.cos(Math.toRadians(pad.yaw()));
            double along = (x + 0.5 - pad.x()) * dirX + (z + 0.5 - pad.z()) * dirZ;
            double side = (x + 0.5 - pad.x()) * -dirZ + (z + 0.5 - pad.z()) * dirX;
            if (y == cell(pad.y()) && Math.abs(along) <= 2.5 && Math.abs(side) <= 1.5) {
                return pad;
            }
        }
        return null;
    }

    /**
     * Every way from one standing cell to another: steps, walking off any height, jumps up to a Speed III sprint
     * jump, the pads and the fans. Each move is {target key, planes it goes through}.
     */
    private List<long[]> movesFrom(Voxels voxels, int cx, int cy, int cz) {
        List<long[]> found = new ArrayList<>();
        double x = cx + 0.5;
        double z = cz + 0.5;
        Marker pad = padAt(cx, cy, cz);
        if (pad != null) {
            double dirX = -Math.sin(Math.toRadians(pad.yaw()));
            double dirZ = Math.cos(Math.toRadians(pad.yaw()));
            // a pad throws at once, so only the steering is left to the racer
            for (double[] input : new double[][]{{0, 0}, {SPRINT_AIR, 0}, {0, AIR}, {0, -AIR}}) {
                int[] passed = {0};
                add(voxels, found, fly(voxels, x, cy, z, dirX * PAD_FORWARD, PAD_UP, dirZ * PAD_FORWARD,
                        dirX * input[0] - dirZ * input[1], dirZ * input[0] + dirX * input[1], SPEED_TWO_PUSH,
                        passed), passed[0]);
            }
            return found;
        }
        for (int i = 0; i < fans.size(); i++) {
            Marker fan = fans.get(i);
            if (Math.abs(x - fan.x()) <= 1 && Math.abs(z - fan.z()) <= 1 && cy == cell(fan.y())) {
                for (int turn = 0; turn < 16; turn++) {
                    for (boolean zeroed : new boolean[]{false, true}) {
                        int[] passed = {0};
                        add(voxels, found, blow(voxels, fan, tops.get(i), x, z, 0.0, 0.0, Math.cos(Math.PI * turn / 8),
                                Math.sin(Math.PI * turn / 8), fan.y(), zeroed, passed), passed[0]);
                    }
                }
            }
        }
        for (Facing side : Facing.values()) {
            for (int up = 0; up <= 1; up++) {
                double[] to = {x + side.dx(), cy + up, z + side.dz()};
                if (Walk.standable(voxels, cell(to[0]), cell(to[1]), cell(to[2]))
                        && (up == 0 || Walk.passable(voxels, cx, cy + 2, cz))) {
                    found.add(new long[]{Walk.key(cell(to[0]), cell(to[1]), cell(to[2])),
                            crossed(x, cy, z, to[0], to[1], to[2])});
                }
            }
        }
        for (int turn = 0; turn < 16; turn++) {
            double angle = Math.PI * turn / 8;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (double[] leap : new double[][]{{0.2, 0}, {0.4, 0}, {0.25, 0.42}, {0.45, 0.42}, {0.68, 0.42}}) {
                int[] passed = {0};
                add(voxels, found, fly(voxels, x, cy, z, cos * leap[0], leap[1], sin * leap[0],
                        cos * SPRINT_AIR, sin * SPRINT_AIR, 0.0, passed), passed[0]);
            }
        }
        return found;
    }

    /** Records a move if the point has floor under some corner of the player's feet. */
    private void add(Voxels voxels, List<long[]> found, double[] to, int passed) {
        if (to == null) {
            return;
        }
        int y = cell(to[1]);
        for (double[] corner : new double[][]{{0, 0}, {-0.3, -0.3}, {-0.3, 0.3}, {0.3, -0.3}, {0.3, 0.3}}) {
            int x = cell(to[0] + corner[0]);
            int z = cell(to[2] + corner[1]);
            if (Walk.standable(voxels, x, y, z)) {
                found.add(new long[]{Walk.key(x, y, z), passed | crossed(to[0], to[1], to[2], x + 0.5, to[1], z + 0.5)});
                return;
            }
        }
    }
}
