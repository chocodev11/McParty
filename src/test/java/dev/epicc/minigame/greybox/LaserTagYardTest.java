package dev.epicc.minigame.greybox;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class LaserTagYardTest {

    private static final int GROUND = LaserTagYard.GROUND;
    private static final int EYE_ROW = GROUND + 1;
    private static final int ROOF_STAND = GROUND + 3;
    private static final int CATWALK_STAND = GROUND + 6;
    private static final int[] LEVELS = {GROUND, ROOF_STAND, CATWALK_STAND};
    private static final double EYE = 1.62;
    private static final double RANGE = 30.0;
    /** Sideways offsets from a player that still hit: half the 0.6 wide hitbox plus the 0.2 ray size of the laser. */
    private static final double[] ACROSS_BODY = {-0.5, -0.4, -0.25, 0, 0.25, 0.4, 0.5};
    private static final double[] MIDDLE = {0.5, 0.5};
    private static final double[][] STANCES = {MIDDLE, {0.3, 0.3}, {0.7, 0.3}, {0.3, 0.7}, {0.7, 0.7}};

    private final GreyboxMap map = LaserTagYard.build();
    private final Voxels v = map.voxels();

    @Test
    void sixteenSpawnsStandOnFreeFloorAtLeastEightApart() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(16, spawns.size());
        double closest = Double.MAX_VALUE;
        for (int i = 0; i < spawns.size(); i++) {
            Marker a = spawns.get(i);
            assertTrue(Walk.standable(v, (int) Math.floor(a.x()), (int) a.y(), (int) Math.floor(a.z())), "spawn " + i);
            for (int j = i + 1; j < spawns.size(); j++) {
                Marker b = spawns.get(j);
                closest = Math.min(closest, Math.hypot(a.x() - b.x(), a.z() - b.z()));
            }
        }
        assertTrue(closest >= 8.0, "closest spawns are " + closest + " apart");
        // spread round the perimeter and through the middle
        long outer = spawns.stream().filter(m -> fromWall(m) <= 3).count();
        long inner = spawns.stream().filter(m -> fromWall(m) >= 7).count();
        assertTrue(outer >= 4 && inner >= 4, outer + " by the wall, " + inner + " mid-yard");
    }

    /** Nobody can be tagged from where somebody else stands when the match starts: not even a shoulder shows. */
    @Test
    void noSpawnSeesAnother() {
        List<Marker> spawns = map.markers("spawn");
        for (Marker from : spawns) {
            double[] eye = {from.x(), from.y() + EYE, from.z()};
            for (Marker to : spawns) {
                if (from == to || Math.hypot(from.x() - to.x(), from.z() - to.z()) > RANGE + 1) {
                    continue;
                }
                for (double dx : ACROSS_BODY) {
                    for (double dz : ACROSS_BODY) {
                        for (double dy : new double[]{0.1, 0.4, 0.8, 1.1, 1.4, EYE, 1.95}) {
                            assertFalse(sees(eye, new double[]{to.x() + dx, to.y() + dy, to.z() + dz}),
                                    from + " sees " + to);
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyLevelIsReachableFromTheArenaSpawn() {
        Set<Long> reach = reach(v, 0);
        for (int y : LEVELS) {
            List<int[]> floor = floor(y);
            assertTrue(floor.size() >= 100, "level " + y + " has only " + floor.size() + " cells");
            for (int[] cell : floor) {
                assertTrue(reach.contains(key(cell)), "cut off: " + at(cell));
            }
        }
        // every crane arm ends on top of a double stack
        int[][] armEnds = {{11, 7}, {-8, 11}, {-12, -8}, {7, -12}};
        for (int[] end : armEnds) {
            assertTrue(reach.contains(Walk.key(end[0], CATWALK_STAND, end[1])), "catwalk end " + end[0] + " " + end[1]);
        }
        for (Marker pickup : map.markers("pickup")) {
            assertTrue(reach.contains(Walk.key((int) Math.floor(pickup.x()), (int) pickup.y(), (int) Math.floor(pickup.z()))));
        }
    }

    @Test
    void atLeastSixStairsOrLaddersEachLeadALevelUp() {
        Set<Long> reach = reach(v, 0);
        int ladders = 0;
        for (int x = LaserTagYard.LOW; x <= LaserTagYard.HIGH; x++) {
            for (int z = LaserTagYard.LOW; z <= LaserTagYard.HIGH; z++) {
                if (v.get(x, GROUND, z).startsWith("minecraft:ladder")) {
                    assertLadderClimbsToTheCatwalks(x, z, reach);
                    ladders++;
                }
            }
        }
        List<List<int[]>> flights = stairFlights();
        for (int bottom : new int[]{GROUND, ROOF_STAND}) {
            List<List<int[]>> tier = flights.stream()
                    .filter(flight -> flight.stream().mapToInt(cell -> cell[1]).min().orElseThrow() == bottom)
                    .toList();
            // with every flight of the tier shut nobody gets up on foot, so each one below does the lifting
            assertFalse(reachesLevelAbove(bottom, tier, null), "level above " + bottom + " needs no stair");
            for (List<int[]> flight : tier) {
                assertTrue(reachesLevelAbove(bottom, tier, flight), "stair leads nowhere: " + at(flight.get(0)));
            }
        }
        assertTrue(flights.size() + ladders >= 6, flights.size() + " stairs and " + ladders + " ladders");
    }

    @Test
    void jumpPadsThrowFromTheGroundOntoARoofAhead() {
        List<Marker> pads = map.markers("jump_pad");
        assertTrue(pads.size() >= 2, pads.size() + " jump pads");
        Set<Long> reach = reach(v, 0);
        for (Marker pad : pads) {
            int dx = (int) Math.round(-Math.sin(Math.toRadians(pad.yaw())));
            int dz = (int) Math.round(Math.cos(Math.toRadians(pad.yaw())));
            // the marker is the middle of a 2x2 pad
            for (int x = (int) pad.x() - 1; x <= (int) pad.x(); x++) {
                for (int z = (int) pad.z() - 1; z <= (int) pad.z(); z++) {
                    assertEquals("minecraft:lime_concrete", v.get(x, GROUND - 1, z), "pad floor at " + x + " " + z);
                    for (int y = GROUND; y <= ROOF_STAND + 2; y++) {
                        assertTrue(v.isAir(x, y, z), "no head room over the pad at " + x + " " + y + " " + z);
                    }
                }
            }
            for (double side : new double[]{-0.5, 0.5}) {
                int x = (int) Math.floor(pad.x() + 2.5 * dx + side * dz);
                int z = (int) Math.floor(pad.z() + 2.5 * dz + side * dx);
                assertTrue(reach.contains(Walk.key(x, ROOF_STAND, z)), "no roof ahead of " + pad);
                assertTrue(v.isAir(x - dx, ROOF_STAND, z - dz) && v.isAir(x - dx, ROOF_STAND + 1, z - dz),
                        "flight blocked ahead of " + pad);
            }
        }
    }

    @Test
    void noSightlineAtEyeHeightIsLongerThanThirty() {
        List<int[]> spots = groundCells(2);
        double longest = 0;
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                double d = Math.hypot(spots.get(i)[0] - spots.get(j)[0], spots.get(i)[1] - spots.get(j)[1]);
                if (d > longest && clear(spots.get(i), spots.get(j))) {
                    longest = d;
                }
            }
        }
        assertTrue(longest <= 30.0, "longest clear sightline is " + longest);
    }

    /**
     * The same rule in three dimensions, eye to eye between any two places a player can get to, roofs and catwalks
     * included, standing in the middle of the block or pushed into any of its corners.
     */
    @Test
    void nobodyCanSeeFurtherThanTheLaserReaches() {
        List<int[]> spots = new ArrayList<>();
        for (long k : reach(v, 3)) {
            spots.add(cell(k));
        }
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                int[] a = spots.get(i);
                int[] b = spots.get(j);
                if (distance(a, b) > RANGE && seesFromAnyStance(a, b)) {
                    fail("clear view over " + distance(a, b) + " blocks from " + at(a) + " to " + at(b));
                }
            }
        }
    }

    @Test
    void mostOfTheFloorHasCoverWithinThreeBlocks() {
        List<int[]> cells = groundCells(1);
        int covered = 0;
        for (int[] cell : cells) {
            if (hasCover(cell[0], cell[1])) {
                covered++;
            }
        }
        assertTrue(covered >= 0.6 * cells.size(), covered + " of " + cells.size() + " cells have cover");
    }

    @Test
    void everyLevelHasCoverThatIsNotTheOuterWall() {
        for (int level : LEVELS) {
            List<int[]> cells = floor(level);
            long covered = cells.stream().filter(this::hasCargoNearby).count();
            assertTrue(covered >= 0.6 * cells.size(), covered + " of " + cells.size() + " cells at " + level);
        }
    }

    /**
     * The chest must show from two sides, and from two sides at least ten places must be able to hit some part of
     * the player, so that one slit between the crates does not pass for being exposed.
     */
    @Test
    void theCatwalksCanBeShotFromBelowFromAtLeastTwoSides() {
        List<int[]> below = new ArrayList<>(floor(GROUND));
        below.addAll(floor(ROOF_STAND));
        for (int[] high : floor(CATWALK_STAND)) {
            Set<Facing> chest = new HashSet<>();
            Map<Facing, Integer> shooters = new EnumMap<>(Facing.class);
            for (int[] low : below) {
                if (distance(low, high) > RANGE) {
                    continue;
                }
                double[] eye = point(low, MIDDLE, EYE);
                Facing side = side(low[0] - high[0], low[2] - high[2]);
                boolean seesChest = sees(eye, point(high, MIDDLE, 0.9));
                if (seesChest) {
                    chest.add(side);
                }
                if (seesChest || sees(eye, point(high, MIDDLE, 0.4)) || sees(eye, point(high, MIDDLE, EYE))) {
                    shooters.merge(side, 1, Integer::sum);
                }
            }
            assertTrue(chest.size() >= 2, "camping spot at " + at(high) + ", open only to " + chest);
            assertTrue(shooters.values().stream().filter(count -> count >= 10).count() >= 2,
                    "camping spot at " + at(high) + ", shot at from " + shooters);
        }
    }

    /** Shuts a three block wide doorway anywhere: every other floor cell must still have a way to it. */
    @Test
    void nowhereHasOnlyOneEntrance() {
        List<int[]> cells = new ArrayList<>();
        for (int y : LEVELS) {
            cells.addAll(floor(y));
        }
        int sx = (int) Math.floor(map.arena().spawnX());
        int sz = (int) Math.floor(map.arena().spawnZ());
        for (int[] door : cells) {
            // the other three quarters are turned copies
            if (door[0] < 0 || door[2] < 0) {
                continue;
            }
            List<int[]> shut = new ArrayList<>();
            for (int x = door[0] - 1; x <= door[0] + 1; x++) {
                for (int z = door[2] - 1; z <= door[2] + 1; z++) {
                    for (int y = door[1]; y <= door[1] + 1; y++) {
                        if (v.isAir(x, y, z)) {
                            v.set(x, y, z, "cobweb");
                            shut.add(new int[]{x, y, z});
                        }
                    }
                }
            }
            // start from the arena spawn, or from its half turn twin when the doorway sits on it
            Set<Long> reach = Walk.standable(v, sx, GROUND, sz)
                    ? Walk.reach(v, sx, GROUND, sz)
                    : Walk.reach(v, -1 - sx, GROUND, -1 - sz);
            for (int[] cell : cells) {
                boolean inDoor = Math.abs(cell[0] - door[0]) <= 1 && Math.abs(cell[1] - door[1]) <= 1
                        && Math.abs(cell[2] - door[2]) <= 1;
                assertTrue(inDoor || reach.contains(key(cell)), "only way to " + at(cell) + " is past " + at(door));
            }
            shut.forEach(cell -> v.set(cell[0], cell[1], cell[2], Voxels.AIR));
        }
    }

    /** In a slot one block wide that ends in cargo nobody can strafe, and the only way out is where the shots come in. */
    @Test
    void noLaneEndsInAOneWideSlot() {
        for (int y : LEVELS) {
            for (int[] cell : floor(y)) {
                int open = 0;
                for (Facing facing : Facing.values()) {
                    int x = cell[0] + facing.dx();
                    int z = cell[2] + facing.dz();
                    if (Walk.passable(v, x, y, z) && Walk.passable(v, x, y + 1, z)) {
                        open++;
                    }
                }
                assertTrue(open >= 2, "dead end at " + at(cell));
            }
        }
    }

    @Test
    void theYardLooksTheSameFromEveryQuarterTurn() {
        for (int y = GROUND - 1; y <= v.maxY(); y++) {
            for (int x = LaserTagYard.LOW; x <= LaserTagYard.HIGH; x++) {
                for (int z = LaserTagYard.LOW; z <= LaserTagYard.HIGH; z++) {
                    assertEquals(turned(v.get(x, y, z)), v.get(-1 - z, y, x), "at " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void theMarkersTurnWithTheYard() {
        for (Marker m : map.markers()) {
            // the yard turns about the grid point (0, 0): (x, z) goes to (-z, x)
            assertTrue(map.markers(m.kind()).stream().anyMatch(twin -> Math.abs(twin.x() + m.z()) < 1e-6
                    && Math.abs(twin.z() - m.x()) < 1e-6 && twin.y() == m.y()
                    && Math.floorMod(Math.round(twin.yaw() - m.yaw()) - 90, 360) == 0), "no quarter-turn twin of " + m);
        }
    }

    @Test
    void nobodyAppearsFacingAWall() {
        List<Marker> places = new ArrayList<>(map.markers("spawn"));
        places.add(new Marker("arena spawn", map.arena().spawnX(), map.arena().spawnY(), map.arena().spawnZ(),
                map.arena().spawnYaw()));
        for (Marker m : places) {
            double dx = -Math.sin(Math.toRadians(m.yaw()));
            double dz = Math.cos(Math.toRadians(m.yaw()));
            for (double ahead = 0; ahead <= 5.0; ahead += 0.25) {
                int x = (int) Math.floor(m.x() + dx * ahead);
                int z = (int) Math.floor(m.z() + dz * ahead);
                assertTrue(v.isAir(x, (int) m.y() + 1, z), "wall " + ahead + " blocks in front of " + m);
            }
        }
    }

    @Test
    void thePickupsSitOnTheirLitPads() {
        for (Marker pickup : map.markers("pickup")) {
            assertEquals("minecraft:sea_lantern", v.get((int) Math.floor(pickup.x()), (int) pickup.y() - 1,
                    (int) Math.floor(pickup.z())), "pickup beside its pad: " + pickup);
        }
    }

    /** The scenery runs past the boundary on purpose; the boundary has to hold every place a player can get to. */
    @Test
    void theArenaIsFortyFourWideAndNobodyCanLeaveIt() {
        MinigameArenaSpecAccess box = new MinigameArenaSpecAccess(map);
        assertEquals(44, LaserTagYard.HIGH - LaserTagYard.LOW + 1);
        assertEquals(LaserTagYard.LOW - 1, map.arena().minX());
        assertEquals(LaserTagYard.LOW - 1, map.arena().minZ());
        assertEquals(LaserTagYard.HIGH + 1, map.arena().maxX());
        assertEquals(LaserTagYard.HIGH + 1, map.arena().maxZ());
        for (long k : reach(v, 3)) {
            int[] at = cell(k);
            assertTrue(at[0] >= LaserTagYard.LOW && at[0] <= LaserTagYard.HIGH && at[2] >= LaserTagYard.LOW
                    && at[2] <= LaserTagYard.HIGH && at[1] < map.arena().maxY(), "a player can get to " + at(at));
        }
        for (Marker m : map.markers()) {
            assertTrue(box.contains(m.x(), m.z()), m.kind());
        }
    }

    /** Walk takes any boundary block for a whole one, so a sill under a thinner block would pass every other test. */
    @Test
    void theBoundaryHasNoLedgeToHopOnto() {
        for (long k : reach(v, 3)) {
            int[] at = cell(k);
            for (Facing facing : Facing.values()) {
                int x = at[0] + facing.dx();
                int z = at[2] + facing.dz();
                boolean wall = x < LaserTagYard.LOW || x > LaserTagYard.HIGH || z < LaserTagYard.LOW
                        || z > LaserTagYard.HIGH;
                // a whole block beside the feet with something thinner over it is a step up
                assertFalse(wall && stopsTheLaser(x, at[1], z) && !stopsTheLaser(x, at[1] + 1, z),
                        "ledge on the boundary at " + x + " " + at[1] + " " + z);
            }
        }
    }

    /** Blocks are written without physics: the first block update must not move or break anything. */
    @Test
    void nothingFlowsOrDrops() {
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int y = v.minY(); y <= v.maxY(); y++) {
                for (int z = v.minZ(); z <= v.maxZ(); z++) {
                    String state = v.get(x, y, z);
                    if (state.equals("minecraft:water")) {
                        assertFalse(v.isAir(x - 1, y, z) || v.isAir(x + 1, y, z) || v.isAir(x, y, z - 1)
                                || v.isAir(x, y, z + 1) || v.isAir(x, y - 1, z), "loose water at " + x + " " + y + " " + z);
                    } else if (state.equals("minecraft:lantern")) {
                        assertFalse(v.isAir(x, y - 1, z), "lantern on nothing at " + x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    /**
     * The facades round the block stand unbroken up to the top of the lobbies, counting a window set one block back:
     * no gap to see or step out through.
     */
    @Test
    void theFacadesCloseTheBlock() {
        int out = LaserTagYard.HIGH + 1;
        int in = LaserTagYard.LOW - 1;
        for (int i = LaserTagYard.LOW; i <= LaserTagYard.HIGH; i++) {
            for (int y = GROUND; y <= GROUND + 6; y++) {
                assertTrue(stopsTheLaser(i, y, in) || stopsTheLaser(i, y, in - 1), "gap at " + i + " " + y + " " + in);
                assertTrue(stopsTheLaser(i, y, out) || stopsTheLaser(i, y, out + 1), "gap at " + i + " " + y + " " + out);
                assertTrue(stopsTheLaser(in, y, i) || stopsTheLaser(in - 1, y, i), "gap at " + in + " " + y + " " + i);
                assertTrue(stopsTheLaser(out, y, i) || stopsTheLaser(out + 1, y, i), "gap at " + out + " " + y + " " + i);
            }
        }
    }

    /** Standing cells reachable from the arena spawn, jumping gaps of up to {@code maxGap} blocks. */
    private Set<Long> reach(Voxels voxels, int maxGap) {
        return Walk.reach(voxels, (int) Math.floor(map.arena().spawnX()), (int) map.arena().spawnY(),
                (int) Math.floor(map.arena().spawnZ()), maxGap);
    }

    private List<int[]> floor(int y) {
        List<int[]> cells = new ArrayList<>();
        for (int x = LaserTagYard.LOW; x <= LaserTagYard.HIGH; x++) {
            for (int z = LaserTagYard.LOW; z <= LaserTagYard.HIGH; z++) {
                if (Walk.standable(v, x, y, z)) {
                    cells.add(new int[]{x, y, z});
                }
            }
        }
        return cells;
    }

    private void assertLadderClimbsToTheCatwalks(int x, int z, Set<Long> reach) {
        String state = v.get(x, GROUND, z);
        Facing facing = Facing.valueOf(state.substring(state.indexOf('=') + 1, state.indexOf(']')).toUpperCase(Locale.ROOT));
        int wallX = x - facing.dx();
        int wallZ = z - facing.dz();
        for (int y = GROUND; y < CATWALK_STAND; y++) {
            assertEquals(state, v.get(x, y, z), "gap in the ladder at " + x + " " + y + " " + z);
            assertFalse(v.isAir(wallX, y, wallZ), "ladder on nothing at " + x + " " + y + " " + z);
        }
        assertTrue(Walk.standable(v, x + facing.dx(), GROUND, z + facing.dz()), "no way to the ladder foot");
        assertTrue(v.isAir(x, CATWALK_STAND, z) && v.isAir(x, CATWALK_STAND + 1, z), "ladder is capped");
        assertTrue(reach.contains(Walk.key(wallX, CATWALK_STAND, wallZ)), "ladder leads nowhere");
    }

    /** The stair blocks of the yard, grouped into flights of blocks that touch. */
    private List<List<int[]>> stairFlights() {
        Set<Long> left = new HashSet<>();
        List<int[]> stairs = new ArrayList<>();
        for (int x = LaserTagYard.LOW; x <= LaserTagYard.HIGH; x++) {
            for (int z = LaserTagYard.LOW; z <= LaserTagYard.HIGH; z++) {
                for (int y = GROUND; y < CATWALK_STAND; y++) {
                    if (kind(v.get(x, y, z)).endsWith("_stairs")) {
                        left.add(Walk.key(x, y, z));
                        stairs.add(new int[]{x, y, z});
                    }
                }
            }
        }
        List<List<int[]>> flights = new ArrayList<>();
        for (int[] first : stairs) {
            if (!left.remove(key(first))) {
                continue;
            }
            List<int[]> flight = new ArrayList<>();
            ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(first));
            while (!queue.isEmpty()) {
                int[] cell = queue.poll();
                flight.add(cell);
                for (int[] other : stairs) {
                    boolean touching = Math.abs(other[0] - cell[0]) <= 1 && Math.abs(other[1] - cell[1]) <= 1
                            && Math.abs(other[2] - cell[2]) <= 1;
                    if (touching && left.remove(key(other))) {
                        queue.add(other);
                    }
                }
            }
            flights.add(flight);
        }
        return flights;
    }

    /** Whether the next level can be walked to when only {@code open} of the tier's flights is left standing. */
    private boolean reachesLevelAbove(int bottom, List<List<int[]>> tier, List<int[]> open) {
        Voxels copy = LaserTagYard.build().voxels();
        for (List<int[]> flight : tier) {
            if (flight != open) {
                flight.forEach(cell -> copy.set(cell[0], cell[1], cell[2], "cobweb"));
            }
        }
        return reach(copy, 0).stream().anyMatch(k -> (short) (k >> 16) == bottom + 3);
    }

    private List<int[]> groundCells(int stride) {
        List<int[]> cells = new ArrayList<>();
        for (int x = LaserTagYard.LOW; x <= LaserTagYard.HIGH; x += stride) {
            for (int z = LaserTagYard.LOW; z <= LaserTagYard.HIGH; z += stride) {
                if (Walk.standable(v, x, GROUND, z)) {
                    cells.add(new int[]{x, z});
                }
            }
        }
        return cells;
    }

    private boolean clear(int[] a, int[] b) {
        double dx = b[0] - a[0];
        double dz = b[1] - a[1];
        int steps = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i < steps; i++) {
            int x = (int) Math.floor(a[0] + 0.5 + dx * i / steps);
            int z = (int) Math.floor(a[1] + 0.5 + dz * i / steps);
            if (!v.isAir(x, EYE_ROW, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean seesFromAnyStance(int[] from, int[] to) {
        for (double[] a : STANCES) {
            for (double[] b : STANCES) {
                if (sees(point(from, a, EYE), point(to, b, EYE))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** {@code height} above the feet of a player at {@code stance} (x, z within the block) of a cell. */
    private static double[] point(int[] cell, double[] stance, double height) {
        return new double[]{cell[0] + stance[0], cell[1] + height, cell[2] + stance[1]};
    }

    private boolean sees(double[] a, double[] b) {
        int[] cell = new int[3];
        int[] step = new int[3];
        double[] next = new double[3];
        double[] delta = new double[3];
        for (int i = 0; i < 3; i++) {
            double d = b[i] - a[i];
            cell[i] = (int) Math.floor(a[i]);
            step[i] = (int) Math.signum(d);
            delta[i] = step[i] == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / d);
            next[i] = step[i] == 0 ? Double.POSITIVE_INFINITY
                    : (step[i] > 0 ? cell[i] + 1 - a[i] : a[i] - cell[i]) * delta[i];
        }
        // visit every cell the segment passes through, in order
        for (double t = Math.min(next[0], Math.min(next[1], next[2])); t <= 1.0;
             t = Math.min(next[0], Math.min(next[1], next[2]))) {
            for (int i = 0; i < 3; i++) {
                if (next[i] - t < 1e-9) {
                    cell[i] += step[i];
                    next[i] += delta[i];
                }
            }
            if (stopsTheLaser(cell[0], cell[1], cell[2])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whole blocks only: anything with a gap in it is counted as see-through, which is the harsher case, and so are
     * the invisible lights.
     */
    private boolean stopsTheLaser(int x, int y, int z) {
        String id = kind(v.get(x, y, z));
        return !(id.equals(Voxels.AIR) || id.endsWith("_stairs") || id.endsWith("_slab") || id.endsWith("_fence")
                || id.endsWith("iron_bars") || id.endsWith(":ladder") || id.endsWith("_chain")
                || id.endsWith(":lantern") || id.endsWith(":water") || id.endsWith(":light"));
    }

    private boolean hasCover(int x, int z) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (!v.isAir(x + dx, EYE_ROW, z + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasCargoNearby(int[] cell) {
        for (int x = Math.max(LaserTagYard.LOW, cell[0] - 3); x <= Math.min(LaserTagYard.HIGH, cell[0] + 3); x++) {
            for (int z = Math.max(LaserTagYard.LOW, cell[2] - 3); z <= Math.min(LaserTagYard.HIGH, cell[2] + 3); z++) {
                if (stopsTheLaser(x, cell[1] + 1, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Facing side(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Facing.EAST : Facing.WEST;
        }
        return dz > 0 ? Facing.SOUTH : Facing.NORTH;
    }

    /** Distance from a marker to the nearest edge of the yard. */
    private static double fromWall(Marker m) {
        return Math.min(Math.min(m.x() - LaserTagYard.LOW, LaserTagYard.HIGH + 1 - m.x()),
                Math.min(m.z() - LaserTagYard.LOW, LaserTagYard.HIGH + 1 - m.z()));
    }

    private static double distance(int[] a, int[] b) {
        double dx = (double) a[0] - b[0];
        double dy = (double) a[1] - b[1];
        double dz = (double) a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static long key(int[] cell) {
        return Walk.key(cell[0], cell[1], cell[2]);
    }

    /** The cell a {@link Walk#key} stands for. */
    private static int[] cell(long key) {
        return new int[]{(short) (key >> 32), (short) (key >> 16), (short) key};
    }

    private static String at(int[] cell) {
        return cell[0] + " " + cell[1] + " " + cell[2];
    }

    /** Block id without its state. */
    private static String kind(String state) {
        int bracket = state.indexOf('[');
        return bracket < 0 ? state : state.substring(0, bracket);
    }

    /** The state a block has one clockwise quarter turn further on: only a horizontal facing changes. */
    private static String turned(String state) {
        for (Facing facing : Facing.values()) {
            String from = "facing=" + facing.id();
            if (state.contains(from)) {
                return state.replace(from, "facing=" + facing.turn(1).id());
            }
        }
        return state;
    }

    /** The arena box a map declares, as a plain containment check. */
    private record MinigameArenaSpecAccess(GreyboxMap map) {
        boolean contains(double x, double z) {
            return x >= map.arena().minX() && x <= map.arena().maxX() + 1
                    && z >= map.arena().minZ() && z <= map.arena().maxZ() + 1;
        }
    }
}
