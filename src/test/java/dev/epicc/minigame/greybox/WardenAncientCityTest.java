package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WardenAncientCityTest {

    private static final int FEET = WardenAncientCity.GROUND + 1;
    private static final double EYE = 1.62;

    private final GreyboxMap map = WardenAncientCity.build();
    private final Voxels v = map.voxels();

    @Test
    void twelveSpawnsAreTheSameRunFromTheOnlyWayOut() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        for (int i = 0; i < spawns.size(); i++) {
            Marker spawn = spawns.get(i);
            assertTrue(Walk.standable(v, floor(spawn.x()), FEET, floor(spawn.z())), "spawn " + i);
            assertEquals(WardenAncientCity.SPAWN_RUN, WardenAncientCity.toGate(spawn.x(), spawn.z()), 1.0e-6,
                    "spawn " + i);
            double gateX = Math.clamp(spawn.x(), WardenAncientCity.GATE_WEST, WardenAncientCity.GATE_EAST);
            for (double t = 0; t < 1; t += 0.02) {
                int x = floor(spawn.x() + (gateX - spawn.x()) * t);
                int z = floor(spawn.z() + (WardenAncientCity.GATE_Z - spawn.z()) * t);
                assertTrue(Walk.standable(v, x, FEET, z), "spawn " + i + " is blocked at " + x + " " + z);
            }
            for (int j = i + 1; j < spawns.size(); j++) {
                assertTrue(distance(spawn, spawns.get(j)) >= 2.5, "spawns " + i + " and " + j);
            }
        }
        int gateRow = floor(WardenAncientCity.GATE_Z);
        List<Integer> mouth = reach(v, 3).stream().filter(cell -> z(cell) == gateRow).map(cell -> x(cell))
                .distinct().sorted().toList();
        assertEquals(List.of(-2, -1, 0, 1, 2), mouth);
    }

    /**
     * Gaps a Warden cannot jump keep each one on its own rock: A on the gallery, C (from seven players on) in the
     * ice vault, B at the gate. Each walks its loop of four points there and never reaches the start.
     */
    @Test
    void eachWardenPatrolsItsOwnRock() {
        List<Marker> wardens = map.markers("warden");
        assertEquals(3, wardens.size());
        String[] names = {"a", "b", "c"};
        List<Set<Long>> districts = new ArrayList<>();
        for (int i = 0; i < wardens.size(); i++) {
            Set<Long> district = district(wardens.get(i));
            List<Marker> loop = map.markers("patrol_" + names[i]);
            assertEquals(4, loop.size(), names[i]);
            double length = 0;
            for (int p = 0; p < loop.size(); p++) {
                assertTrue(district.contains(key(loop.get(p))), "Warden " + names[i] + " cannot walk to " + loop.get(p));
                length += distance(loop.get(p), loop.get((p + 1) % loop.size()));
            }
            assertTrue(length >= 40, "Warden " + names[i] + " only walks " + length);
            for (Marker spawn : map.markers("spawn")) {
                assertFalse(district.contains(key(spawn)), "Warden " + names[i] + " walks to the start");
            }
            for (Set<Long> other : districts) {
                assertTrue(Collections.disjoint(other, district), "Warden " + names[i] + " shares its rock");
            }
            districts.add(district);
        }
        assertTrue(wardens.get(0).z() < wardens.get(2).z() && wardens.get(2).z() < wardens.get(1).z(),
                "the Wardens wake out of course order");
        assertTrue(districts.get(1).contains(key(one("finish"))), "Warden B does not guard the gate");
    }

    @Test
    void theRunIsBetween280And340Blocks() {
        MinigameArenaSpec arena = map.arena();
        Marker last = Marker.at("spawn", arena.spawnX(), arena.spawnY(), arena.spawnZ());
        double length = 0;
        for (Marker point : map.markers("route")) {
            if (point.z() > last.z()) {
                length += distance(last, point);
                last = point;
            }
        }
        length += distance(last, one("finish"));
        assertTrue(length >= 280 && length <= 340, "the course is " + length);
    }

    @Test
    void checkpointsAndFinishAreReachedWithoutAGapOverTwo() {
        Set<Long> reach = reach(v, 2);
        List<Marker> checkpoints = map.markers("checkpoint");
        assertEquals(5, checkpoints.size());
        for (int i = 0; i < checkpoints.size(); i++) {
            assertTrue(reach.contains(key(checkpoints.get(i))), "checkpoint " + i);
        }
        assertTrue(reach.contains(key(one("finish"))), "finish");
        for (Marker point : map.markers("route")) {
            assertTrue(reach.contains(key(point)), "the racing line leaves the course at " + point);
        }
    }

    /** Closing only the arch must close the course, even to a runner who can jump a gap of 4. */
    @Test
    void nothingWalkableSkipsACheckpoint() {
        List<Marker> checkpoints = map.markers("checkpoint");
        for (int i = 0; i < checkpoints.size(); i++) {
            Marker gate = checkpoints.get(i);
            assertTrue(i == 0 || gate.z() > checkpoints.get(i - 1).z(), "checkpoints out of order");
            Voxels walled = walled(floor(gate.x()) - 4, floor(gate.x()) + 4, floor(gate.z()));
            Set<Long> reach = reach(walled, 4);
            assertFalse(reach.contains(key(one("finish"))), "checkpoint " + i + " can be walked around");
            for (Marker later : checkpoints.subList(i + 1, checkpoints.size())) {
                assertFalse(reach.contains(key(later)), "checkpoint " + i + " can be walked around");
            }
        }
    }

    /** The wool runner follows the racing line, so the line may leave the street only to cross a gap. */
    @Test
    void theRacingLineStaysOverTheStreet() {
        List<Marker> line = map.markers("route");
        double adrift = 0;
        for (int i = 1; i < line.size(); i++) {
            Marker from = line.get(i - 1);
            Marker to = line.get(i);
            int steps = (int) Math.ceil(distance(from, to) * 5);
            for (int s = 1; s <= steps; s++) {
                double t = (double) s / steps;
                int x = floor(from.x() + (to.x() - from.x()) * t);
                int y = floor(from.y() + (to.y() - from.y()) * t);
                int z = floor(from.z() + (to.z() - from.z()) * t);
                adrift = empty(x, z, y - 3, y - 1) ? adrift + distance(from, to) / steps : 0;
                assertTrue(adrift <= 3.5, "route " + i + " runs over the void at " + x + " " + y + " " + z);
            }
        }
    }

    /**
     * Wool dampens steps, so the racing line is also the quiet one: every block underfoot along it is wool, carpet
     * or a step, and no sensor or shrieker sits on it.
     */
    @Test
    void theRacingLineIsTheQuietLine() {
        List<Marker> line = map.markers("route");
        int samples = 0;
        for (int i = 1; i < line.size(); i++) {
            Marker from = line.get(i - 1);
            Marker to = line.get(i);
            int steps = (int) Math.ceil(distance(from, to) * 3);
            for (int s = 0; s < steps; s++) {
                double t = (double) s / steps;
                int x = floor(from.x() + (to.x() - from.x()) * t);
                int z = floor(from.z() + (to.z() - from.z()) * t);
                int feet = floor(from.y() + (to.y() - from.y()) * t);
                for (int y = feet + 1; y >= feet - 2; y--) {
                    if (Walk.standable(v, x, y, z)) {
                        String under = v.get(x, y - 1, z);
                        String at = v.get(x, y, z);
                        samples++;
                        assertTrue(under.endsWith("_wool") || at.endsWith("_carpet") || under.contains("_stairs["),
                                "loud " + under + " on the racing line at " + x + " " + y + " " + z);
                        break;
                    }
                }
            }
        }
        assertTrue(samples > 600, samples + " samples");
    }

    /**
     * The low half of a step has to meet the floor below it and the high half the floor above; where a flight
     * bends, a step may also run into a parapet.
     */
    @Test
    void everyFlightOfStairsJoinsItsTwoFloors() {
        Set<Long> reach = reach(v, 3);
        List<String> steps = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (!state.contains("_stairs[facing=") || !state.endsWith("half=bottom]")
                    || !reach.contains(Walk.key(x, y + 1, z))) {
                return;
            }
            steps.add(state);
            String facing = state.substring(state.indexOf('=') + 1, state.indexOf(','));
            Facing up = Facing.valueOf(facing.toUpperCase(Locale.ROOT));
            int highX = x + up.dx();
            int highZ = z + up.dz();
            assertTrue(v.get(highX, y + 1, highZ).contains("_stairs[facing=" + facing) || meets(highX, y, highZ),
                    "the top of the step at " + x + " " + y + " " + z + " meets no floor");
            assertTrue(meets(x - up.dx(), y - 1, z - up.dz()),
                    "the foot of the step at " + x + " " + y + " " + z + " meets no floor");
        });
        assertTrue(steps.size() >= 60, steps.size() + " steps");
    }

    /** A floor whose top is at {@code y + 1}, or a wall. */
    private boolean meets(int x, int y, int z) {
        boolean floor = !v.isAir(x, y, z) && Walk.passable(v, x, y + 1, z);
        return floor || !Walk.passable(v, x, y + 1, z) && !Walk.passable(v, x, y + 2, z);
    }

    @Test
    void bothShortcutsGetThereButOnlyOverGapsOfThree() {
        // {west x, east x, z}: a row of the long way that each shortcut leaves out
        for (int[] longWay : new int[][]{{-24, -12, 160}, {3, 12, 245}}) {
            Voxels walled = walled(longWay[0], longWay[1], longWay[2]);
            assertTrue(reach(walled, 3).contains(key(one("finish"))), "no shortcut at z " + longWay[2]);
            assertFalse(reach(walled, 2).contains(key(one("finish"))), "the shortcut at z " + longWay[2] + " is easy");
        }
    }

    @Test
    void echoShardsAreReachableAndMostlyOnNarrowFooting() {
        List<Marker> coins = map.markers("coin");
        assertTrue(coins.size() >= 12 && coins.size() <= 16, coins.size() + " shards");
        Set<Long> reach = reach(v, 3);
        int narrow = 0;
        for (Marker coin : coins) {
            assertTrue(reach.contains(key(coin)), "shard at " + coin);
            int around = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx != 0 || dz != 0) && Walk.standable(v, floor(coin.x()) + dx, floor(coin.y()),
                            floor(coin.z()) + dz)) {
                        around++;
                    }
                }
            }
            if (around <= 3) {
                narrow++;
            }
        }
        assertTrue(narrow * 3 >= coins.size() * 2, narrow + " of " + coins.size() + " shards are risky");
    }

    /** Shriekers are plugin-driven, so each one needs its marker, and a careless runner must be able to step on it. */
    @Test
    void everyShriekerIsMarkedAndCanBeSteppedOn() {
        Set<Long> blocks = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (id(state).equals("minecraft:sculk_shrieker")) {
                blocks.add(Walk.key(x, y, z));
            }
        });
        Set<Long> marked = map.markers("shrieker").stream().map(WardenAncientCityTest::key).collect(Collectors.toSet());
        assertEquals(blocks, marked);
        assertTrue(blocks.size() >= 8, blocks.size() + " shriekers");
        Set<Long> reach = reach(v, 2);
        for (long shrieker : blocks) {
            assertTrue(reach.contains(Walk.key(x(shrieker), y(shrieker) + 1, z(shrieker))),
                    "nobody can step on the shrieker at " + x(shrieker) + " " + y(shrieker) + " " + z(shrieker));
        }
    }

    /** No crawl space for a runner to sit in where a Warden cannot follow, and plenty of roof over the course. */
    @Test
    void everyRoofLeavesFourBlocksForTheWarden() {
        int roofed = 0;
        for (long cell : reach(v, 3)) {
            int x = x(cell);
            int y = y(cell);
            int z = z(cell);
            assertTrue(Walk.passable(v, x, y + 2, z) && Walk.passable(v, x, y + 3, z),
                    "low roof over " + x + " " + y + " " + z);
            if (!v.isAir(x, y + 4, z) || !v.isAir(x, y + 5, z)) {
                roofed++;
            }
        }
        assertTrue(roofed >= 250, "only " + roofed + " cells are under a roof or arch");
    }

    @Test
    void aMissedJumpFallsAllTheWayIntoTheVoid() {
        MinigameArenaSpec arena = map.arena();
        for (int x = arena.minX(); x <= arena.maxX(); x++) {
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                assertTrue(empty(x, z, v.minY(), WardenAncientCity.FALL_Y), "a block below the fall line at "
                        + x + " " + z);
            }
        }
        for (long cell : reach(v, 3)) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = x(cell) + dx;
                    int y = y(cell);
                    int z = z(cell) + dz;
                    // a drop too deep to climb out of must not end on anything
                    if (empty(x, z, y - 4, y - 1)) {
                        assertTrue(empty(x, z, v.minY(), y - 5), "a ledge catches runners under " + x + " " + y + " "
                                + z);
                    }
                }
            }
        }
    }

    @Test
    void soulFireSitsOnSoulSoilWhereNobodyCanWalkIn() {
        Set<Long> reach = reach(v, 3);
        List<String> fires = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (state.equals("minecraft:soul_fire")) {
                fires.add(state);
                assertEquals("minecraft:soul_soil", v.get(x, y - 1, z), "fire at " + x + " " + y + " " + z);
                assertFalse(reach.contains(Walk.key(x, y, z)), "fire in the way at " + x + " " + y + " " + z);
            }
        });
        assertFalse(fires.isEmpty());
    }

    /** The painter writes without physics, so a floating lantern would stay until the first block update. */
    @Test
    void everyAttachedBlockHasSomethingToHoldOn() {
        v.forEach((x, y, z, state) -> {
            String id = id(state);
            String where = id + " floats at " + x + " " + y + " " + z;
            if (id.endsWith("_carpet")) {
                assertFalse(v.isAir(x, y - 1, z), where);
            } else if (state.contains("hanging=true")) {
                assertTrue(full(x, y + 1, z), where);
            } else if (id.endsWith("wall_skull")) {
                assertTrue(full(state.contains("facing=east") ? x - 1 : x + 1, y, z), where);
            } else if (id.endsWith("lantern") || id.endsWith("candle")) {
                assertTrue(full(x, y - 1, z) || id(v.get(x, y - 1, z)).endsWith("_wall"), where);
            } else if (id.endsWith("_skull")) {
                assertTrue(full(x, y - 1, z), where);
            } else if (id.endsWith("sculk_vein")) {
                assertTrue(state.contains("=true"), where);
                for (Facing side : Facing.values()) {
                    assertTrue(!state.contains(side.id() + "=true") || full(x + side.dx(), y, z + side.dz()), where);
                }
                assertTrue(!state.contains("up=true") || full(x, y + 1, z), where);
                assertTrue(!state.contains("down=true") || full(x, y - 1, z), where);
            }
        });
    }

    @Test
    void wallsCarryAnArmTowardsEveryWholeBlockBesideThem() {
        v.forEach((x, y, z, state) -> {
            if (id(state).endsWith("_wall")) {
                for (Facing side : Facing.values()) {
                    assertEquals(full(x + side.dx(), y, z + side.dz()), state.contains(side.id() + "=low"),
                            side + " arm of the wall at " + x + " " + y + " " + z);
                }
            }
        });
    }

    /**
     * Dark mood, readable route: from the gate on there is always lamp light on the footing near the racing line,
     * and more of it where a roof shuts the sky out.
     */
    @Test
    void lightsLineTheWholeRoute() {
        Map<Long, Integer> light = blockLight();
        List<Marker> path = map.markers("route");
        for (int i = 1; i < path.size(); i++) {
            Marker from = path.get(i - 1);
            Marker to = path.get(i);
            for (int z = floor(from.z()) + 1; z <= floor(to.z()); z++) {
                if (z < WardenAncientCity.GATE_Z) {
                    continue;
                }
                double t = (z + 0.5 - from.z()) / (to.z() - from.z());
                int x = floor(from.x() + (to.x() - from.x()) * t);
                int y = floor(from.y() + (to.y() - from.y()) * t);
                int brightest = -1;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (Walk.standable(v, x + dx, y + dy, z)) {
                            brightest = Math.max(brightest, light.getOrDefault(Walk.key(x + dx, y + dy, z), 0));
                        }
                    }
                }
                // no footing at all is a gap to jump
                if (brightest >= 0) {
                    int wanted = empty(x, z, y + 4, y + 8) ? 1 : 4;
                    assertTrue(brightest >= wanted, "light " + brightest + " at " + x + " " + y + " " + z);
                }
            }
        }
    }

    /** The frame is in view from the last checkpoint, and the exit beacon's beam over the rocks from the start. */
    @Test
    void theGateAndItsBeaconShowTheWayOut() {
        Marker finish = one("finish");
        assertEquals("minecraft:reinforced_deepslate", v.get(6, floor(finish.y()), floor(finish.z())));
        Marker last = map.markers("checkpoint").getLast();
        double[] lastEye = {last.x(), last.y() + EYE, last.z()};
        boolean frame = false;
        for (int x = -8; x <= 8 && !frame; x++) {
            for (int y = floor(finish.y()); y <= floor(finish.y()) + 14 && !frame; y++) {
                frame = v.get(x, y, floor(finish.z()) - 1).endsWith("reinforced_deepslate")
                        && sees(lastEye, x, y, floor(finish.z()) - 1);
            }
        }
        assertTrue(frame, "the gate is hidden from the last checkpoint");

        List<int[]> beacons = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (state.equals("minecraft:beacon")) {
                beacons.add(new int[]{x, y, z});
            }
        });
        assertEquals(1, beacons.size());
        int[] beacon = beacons.getFirst();
        assertTrue(beacon[2] > finish.z(), "the beacon stands in front of the gate");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertEquals("minecraft:iron_block", v.get(beacon[0] + dx, beacon[1] - 1, beacon[2] + dz));
            }
        }
        for (int y = beacon[1] + 1; y <= v.maxY(); y++) {
            String above = v.get(beacon[0], y, beacon[2]);
            assertTrue(above.equals(Voxels.AIR) || above.endsWith("_stained_glass"), "the beam is blocked by " + above);
        }
        MinigameArenaSpec arena = map.arena();
        double[] eye = {arena.spawnX(), arena.spawnY() + EYE, arena.spawnZ()};
        boolean beam = false;
        for (int y = beacon[1] + 1; y <= beacon[1] + 120 && !beam; y++) {
            beam = sees(eye, beacon[0], y, beacon[2]);
        }
        assertTrue(beam, "the beam is hidden from the start");
    }

    @Test
    void everythingARunnerUsesIsInsideTheArena() {
        MinigameArenaSpec arena = map.arena();
        assertTrue(Walk.standable(v, floor(arena.spawnX()), floor(arena.spawnY()), floor(arena.spawnZ())));
        assertTrue(arena.minY() < WardenAncientCity.FALL_Y, "runners are stopped before they count as fallen");
        for (Marker marker : map.markers()) {
            assertTrue(inside(floor(marker.x()), floor(marker.y()), floor(marker.z())), marker.toString());
        }
        for (long cell : reach(v, 3)) {
            assertTrue(inside(x(cell), y(cell), z(cell)),
                    "the boundary cuts the course at " + x(cell) + " " + y(cell) + " " + z(cell));
        }
        assertTrue(v.count() < 150_000, v.count() + " blocks");
    }

    private boolean inside(int x, int y, int z) {
        MinigameArenaSpec arena = map.arena();
        return x >= arena.minX() && x <= arena.maxX() && y >= arena.minY() && y <= arena.maxY()
                && z >= arena.minZ() && z <= arena.maxZ();
    }

    /** Where a Warden walks from {@code start}: three blocks of head room, one block up, three down, no jumps. */
    private Set<Long> district(Marker start) {
        int sx = floor(start.x());
        int sy = floor(start.y());
        int sz = floor(start.z());
        assertTrue(wardenFits(sx, sy, sz), "no room for the Warden at " + start);
        Set<Long> seen = new HashSet<>(Set.of(Walk.key(sx, sy, sz)));
        ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{sx, sy, sz}));
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (Facing side : Facing.values()) {
                int x = at[0] + side.dx();
                int z = at[2] + side.dz();
                int y = at[1];
                int next = Integer.MIN_VALUE;
                if (Walk.passable(v, x, y, z) && Walk.passable(v, x, y + 1, z) && Walk.passable(v, x, y + 2, z)) {
                    for (int ny = y; ny >= y - 3 && Walk.passable(v, x, ny, z); ny--) {
                        if (wardenFits(x, ny, z)) {
                            next = ny;
                            break;
                        }
                    }
                } else if (Walk.passable(v, at[0], y + 3, at[2]) && wardenFits(x, y + 1, z)) {
                    next = y + 1;
                }
                if (next != Integer.MIN_VALUE && seen.add(Walk.key(x, next, z))) {
                    queue.add(new int[]{x, next, z});
                }
            }
        }
        return seen;
    }

    /** The Warden is 0.9 wide and 2.9 tall. */
    private boolean wardenFits(int x, int y, int z) {
        return Walk.standable(v, x, y, z) && Walk.passable(v, x, y + 2, z);
    }

    private boolean sees(double[] eye, int tx, int ty, int tz) {
        double dx = tx + 0.5 - eye[0];
        double dy = ty + 0.5 - eye[1];
        double dz = tz + 0.5 - eye[2];
        int steps = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 5);
        for (int i = 1; i <= steps; i++) {
            int x = floor(eye[0] + dx * i / steps);
            int y = floor(eye[1] + dy * i / steps);
            int z = floor(eye[2] + dz * i / steps);
            if (x == tx && y == ty && z == tz) {
                return true;
            }
            if (!Walk.passable(v, x, y, z) && !v.get(x, y, z).contains("lantern")) {
                return false;
            }
        }
        return true;
    }

    private boolean empty(int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            if (!v.isAir(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    /** The block id without its state. */
    private static String id(String state) {
        return state.contains("[") ? state.substring(0, state.indexOf('[')) : state;
    }

    /** A whole block face to stand on or hang from. */
    private boolean full(int x, int y, int z) {
        return !v.isAir(x, y, z) && !thin(v.get(x, y, z));
    }

    private static boolean thin(String state) {
        return state.contains("stairs") || state.contains("slab") || state.contains("_wall")
                || state.contains("carpet") || state.contains("candle") || state.contains("lantern")
                || state.contains("skull") || state.contains("vein") || state.contains("fire")
                || state.contains("sensor") || state.contains("shrieker");
    }

    /** Block light as the game spreads it: one level lost per block, nothing passing through a full block. */
    private Map<Long, Integer> blockLight() {
        Map<Long, Integer> light = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        v.forEach((x, y, z, state) -> {
            int level = state.startsWith("minecraft:soul_lantern") || state.equals("minecraft:soul_fire") ? 10
                    : state.equals("minecraft:sculk_catalyst") ? 6 : 0;
            if (state.contains("candle[candles=") && state.contains("lit=true")) {
                level = 3 * (state.charAt(state.indexOf('=') + 1) - '0');
            }
            if (level > 0) {
                light.put(Walk.key(x, y, z), level);
                queue.add(new int[]{x, y, z, level});
            }
        });
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] side : sides) {
                int x = at[0] + side[0];
                int y = at[1] + side[1];
                int z = at[2] + side[2];
                int level = at[3] - 1;
                if (level > light.getOrDefault(Walk.key(x, y, z), 0) && !full(x, y, z)) {
                    light.put(Walk.key(x, y, z), level);
                    queue.add(new int[]{x, y, z, level});
                }
            }
        }
        return light;
    }

    /** A fresh copy with a 3-thick sheet of water across: nobody can stand in it or jump through it. */
    private static Voxels walled(int x0, int x1, int z) {
        Voxels walled = WardenAncientCity.build().voxels();
        walled.fill(x0, walled.minY(), z - 1, x1, walled.maxY(), z + 1, "water");
        return walled;
    }

    private Set<Long> reach(Voxels voxels, int maxGap) {
        MinigameArenaSpec arena = map.arena();
        return Walk.reach(voxels, floor(arena.spawnX()), floor(arena.spawnY()), floor(arena.spawnZ()), maxGap);
    }

    private Marker one(String kind) {
        List<Marker> found = map.markers(kind);
        assertEquals(1, found.size(), kind);
        return found.getFirst();
    }

    private static double distance(Marker a, Marker b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        double dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static long key(Marker m) {
        return Walk.key(floor(m.x()), floor(m.y()), floor(m.z()));
    }

    private static int floor(double c) {
        return (int) Math.floor(c);
    }

    private static int x(long cell) {
        return (short) (cell >> 32);
    }

    private static int y(long cell) {
        return (short) (cell >> 16);
    }

    private static int z(long cell) {
        return (short) cell;
    }
}
