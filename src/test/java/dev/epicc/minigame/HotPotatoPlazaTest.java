package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Facing;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.Voxels;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The plaza is walked in half blocks, so slabs, the half block a fence stands into the cell above, and wading
 * through the fountain all count. Feet heights below are in half blocks.
 */
final class HotPotatoPlazaTest {

    private static final MinigameArenaSpec ARENA = arena(0.5, 64.0, 0.5, -50, 0, 50, 256);
    private static final GreyboxMap MAP = HotPotatoPlaza.map(ARENA);
    private static final Voxels V = MAP.voxels();
    private static final int PLAY = HotPotatoPlaza.PLAY;
    private static final int GROUND = 2 * 64;
    private static final int UPPER = 2 * (64 + HotPotatoPlaza.DECK + 1);
    private static final int NONE = Integer.MIN_VALUE;
    /** What the upper level is made of: gallery planks, red bridges and landings, the top steps and the pads. */
    private static final Set<String> DECK_FLOOR = Set.of("spruce_planks", "mangrove_planks", "spruce_stairs", "ochre_froglight");

    @Test
    void theArenaSpawnIsTheDryStageInTheMiddleOfTheFountain() {
        assertTrue(stands(V, 0, GROUND, 0));
        assertEquals("minecraft:water", V.get(3, 64, 0));
        assertEquals("minecraft:water", V.get(0, 64, -3));
        List<Marker> center = MAP.markers("center");
        assertEquals(1, center.size());
        assertEquals(ARENA.spawnX(), center.get(0).x());
        assertEquals(ARENA.spawnZ(), center.get(0).z());
    }

    /** A round fountain eight to ten blocks across with a free path two blocks wide round it: the juke loop. */
    @Test
    void theFountainIsAJukeLoopEightToTenAcross() {
        int west = -8;
        while (runs(west, GROUND, 0)) {
            west++;
        }
        int north = -8;
        while (runs(0, GROUND, north)) {
            north++;
        }
        assertEquals(west, north);
        int radius = -west;
        assertTrue(2 * radius + 1 >= 8 && 2 * radius + 1 <= 10, "fountain is " + (2 * radius + 1) + " across");
        int inner = (2 * radius + 1) * (2 * radius + 1);
        int outer = (2 * radius + 5) * (2 * radius + 5);
        for (int x = -radius - 3; x <= radius + 3; x++) {
            for (int z = -radius - 3; z <= radius + 3; z++) {
                int d = 4 * (x * x + z * z);
                if (d > inner && d <= outer) {
                    assertTrue(runs(x, GROUND, z), "the ring path is blocked at " + x + " " + z);
                }
            }
        }
    }

    /**
     * The whole ground and the whole deck are walked to from the spawn; anything else as high as the deck, such as
     * a stall roof, is at least jumped to. With sprint jumps over gaps of up to three blocks, still nobody leaves the
     * plaza or gets above its upper level.
     */
    @Test
    void everyFloorIsReachedFromTheSpawnAndNothingOutsideThePlaza() {
        Set<Long> walked = reach(0);
        Set<Long> jumped = reach(3);
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                for (int feet : new int[]{GROUND, UPPER}) {
                    if (!stands(V, x, feet, z) || V.get(x, feet / 2, z).endsWith("water")) {
                        continue;
                    }
                    String spot = x + " " + feet / 2.0 + " " + z + " on " + footing(V, x, feet, z);
                    boolean deck = DECK_FLOOR.contains(id(footing(V, x, feet, z)));
                    assertTrue((feet == GROUND || deck ? walked : jumped).contains(key(x, feet, z)), "cut off: " + spot);
                }
            }
        }
        for (long k : jumped) {
            String spot = x(k) + " " + feet(k) / 2.0 + " " + z(k) + " on " + footing(V, x(k), feet(k), z(k));
            assertTrue(Math.abs(x(k)) <= PLAY && Math.abs(z(k)) <= PLAY, "outside the plaza at " + spot);
            assertTrue(feet(k) <= UPPER, "above the upper level at " + spot);
        }
    }

    /** Nobody can walk or jump into a pit or onto a ledge that they cannot get out of again. */
    @Test
    void fromEverywhereThereIsAWayBackToTheFountain() {
        for (int maxGap : new int[]{0, 3}) {
            Map<Long, List<Long>> graph = graph(V, 0, GROUND, 0, maxGap);
            Set<Long> home = search(reversed(graph), key(0, GROUND, -6), k -> true);
            for (long k : graph.keySet()) {
                assertTrue(home.contains(k), "stuck at " + x(k) + " " + feet(k) / 2.0 + " " + z(k) + " with gaps of " + maxGap);
            }
        }
    }

    /** Spec: the upper level at +4, reached by at least four flights spread to all sides; each one leads up alone. */
    @Test
    void eachOfEightFlightsLeadsUpOnItsOwn() {
        List<List<int[]>> flights = flights();
        assertEquals(8, flights.size());
        Map<Long, List<Long>> graph = graph(V, 0, GROUND, 0, 0);
        Set<Facing> sides = new HashSet<>();
        for (List<int[]> open : flights) {
            int[] foot = open.get(0);
            sides.add(side(foot[0], foot[2]));
            Set<Long> shut = new HashSet<>();
            for (List<int[]> flight : flights) {
                if (flight != open) {
                    flight.forEach(cell -> shut.add(key(cell[0], 0, cell[2])));
                }
            }
            Set<Long> walked = search(graph, key(0, GROUND, 0), k -> !shut.contains(key(x(k), 0, z(k))));
            assertTrue(walked.stream().anyMatch(k -> feet(k) == UPPER),
                    "the flight up from " + foot[0] + " " + foot[2] + " does not reach the upper level");
        }
        assertEquals(4, sides.size());
    }

    /** Spec: bridges between the houses are two wide; here one runs in front of each gate tower. */
    @Test
    void theBridgesAreTwoWide() {
        for (int t = -3; t <= 3; t++) {
            for (int d = 13; d <= 14; d++) {
                assertTrue(stands(V, t, UPPER, -d), "bridge at " + t + " " + -d);
            }
        }
    }

    /**
     * Spec: every hiding spot has at least two exits. A chaser standing anywhere blocks the three by three blocks
     * round them, on both levels; from everywhere else there is still a way out to the far side of the fountain.
     */
    @Test
    void nowhereIsADeadEnd() {
        Map<Long, List<Long>> graph = graph(V, 0, GROUND, 0, 0);
        Map<Long, List<Long>> back = reversed(graph);
        for (long door : graph.keySet()) {
            // the other three quarters are turned copies
            if (x(door) < 0 || z(door) > 0) {
                continue;
            }
            Set<Long> out = search(back, key(-6, GROUND, 0), k -> !near(k, door));
            for (long k : graph.keySet()) {
                assertTrue(near(k, door) || out.contains(k), "the only way out of " + x(k) + " " + feet(k) / 2.0 + " "
                        + z(k) + " is past " + x(door) + " " + feet(door) / 2.0 + " " + z(door));
            }
        }
    }

    /** Spec: the longest straight chase line is at most 20 blocks, along the axes and the diagonals, on both levels. */
    @Test
    void noStraightChaseLineIsLongerThanTwenty() {
        for (int feet : new int[]{GROUND, UPPER}) {
            for (int[] dir : new int[][]{{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
                for (int x = -PLAY; x <= PLAY; x++) {
                    for (int z = -PLAY; z <= PLAY; z++) {
                        if (!runs(x, feet, z) || passes(x - dir[0], feet, z - dir[1], dir)) {
                            continue;
                        }
                        int n = 1;
                        while (passes(x + (n - 1) * dir[0], feet, z + (n - 1) * dir[1], dir)) {
                            n++;
                        }
                        double length = (n - 1) * Math.hypot(dir[0], dir[1]) + 1;
                        assertTrue(length <= 20.0, "a " + length + " block line runs from " + x + " " + feet / 2.0 + " "
                                + z + " along " + dir[0] + " " + dir[1]);
                    }
                }
            }
        }
    }

    /**
     * Spec: loops of 8 to 14 blocks round the obstacles all over the plaza. Every free-standing obstacle on the
     * ground with a walkable ring round it makes a loop of that length, and every floor cell lies near one; the
     * fountain is the big loop in the middle and the flights belong to the houses.
     */
    @Test
    void loopsOfEightToFourteenAreSpreadOverThePlaza() {
        Set<Long> obstacle = new HashSet<>();
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                if (x * x + z * z > 20 && !runs(x, GROUND, z) && !flight(x, z)) {
                    obstacle.add(key(x, 0, z));
                }
            }
        }
        List<Set<Long>> loops = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (long start : obstacle) {
            if (!seen.add(start)) {
                continue;
            }
            Set<Long> piece = new HashSet<>(List.of(start));
            ArrayDeque<Long> queue = new ArrayDeque<>(piece);
            while (!queue.isEmpty()) {
                long at = queue.poll();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long next = key(x(at) + dx, 0, z(at) + dz);
                        if (obstacle.contains(next) && seen.add(next)) {
                            piece.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
            Set<Long> ring = new HashSet<>();
            for (long cell : piece) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long next = key(x(cell) + dx, 0, z(cell) + dz);
                        if (!piece.contains(next)) {
                            ring.add(next);
                        }
                    }
                }
            }
            if (ring.stream().allMatch(k -> runs(x(k), GROUND, z(k)))) {
                assertTrue(ring.size() >= 8 && ring.size() <= 14, "a loop of " + ring.size() + " round " + x(start) + " " + z(start));
                loops.add(ring);
            }
        }
        assertTrue(loops.size() >= 40, "only " + loops.size() + " loops");
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                if (!runs(x, GROUND, z) || x * x + z * z <= 20) {
                    continue;
                }
                int cx = x;
                int cz = z;
                assertTrue(loops.stream().anyMatch(ring -> ring.stream().anyMatch(k ->
                        Math.abs(x(k) - cx) <= 4 && Math.abs(z(k) - cz) <= 4)), "no loop near " + x + " " + z);
            }
        }
    }

    /** Spec: twelve spawns on the plaza edge facing the centre; the same distance from it, so nobody starts closer. */
    @Test
    void twelveSpawnsRoundThePlazaEdgeFaceTheFountain() {
        List<Marker> spawns = MAP.markers("spawn");
        assertEquals(12, spawns.size());
        double near = Double.MAX_VALUE;
        double far = 0;
        for (Marker m : spawns) {
            int x = (int) Math.floor(m.x());
            int z = (int) Math.floor(m.z());
            assertTrue(stands(V, x, (int) (2 * m.y()), z), "spawn in the air or a wall: " + m);
            double dx = ARENA.spawnX() - m.x();
            double dz = ARENA.spawnZ() - m.z();
            double distance = Math.hypot(dx, dz);
            near = Math.min(near, distance);
            far = Math.max(far, distance);
            double yaw = Math.toDegrees(Math.atan2(-dx, dz));
            assertEquals(0.0, Math.abs(Math.IEEEremainder(yaw - m.yaw(), 360.0)), 1.0, "not facing the fountain: " + m);
            for (double ahead = 0; ahead <= 5.0; ahead += 0.25) {
                int ax = (int) Math.floor(m.x() + dx / distance * ahead);
                int az = (int) Math.floor(m.z() + dz / distance * ahead);
                assertTrue(V.isAir(ax, 64, az) && V.isAir(ax, 65, az), "blocked " + ahead + " blocks in front of " + m);
            }
            for (Marker other : spawns) {
                assertTrue(other == m || Math.hypot(other.x() - m.x(), other.z() - m.z()) >= 4.0, "spawns too close: " + m);
            }
        }
        assertTrue(near >= 10.0 && far <= 12.5 && far - near <= 0.5, "spawns from " + near + " to " + far + " out");
    }

    /** Spec: six to eight power-up spots, at least three upstairs; here four up and four down, each on its pad. */
    @Test
    void powerUpsSitOnTheirPadsHalfOfThemUpstairs() {
        List<Marker> pickups = MAP.markers("pickup");
        assertEquals(8, pickups.size());
        int upstairs = 0;
        for (Marker m : pickups) {
            int x = (int) Math.floor(m.x());
            int z = (int) Math.floor(m.z());
            int feet = (int) (2 * m.y());
            assertTrue(stands(V, x, feet, z), "pickup out of reach: " + m);
            assertEquals("minecraft:ochre_froglight", V.get(x, feet / 2 - 1, z), "pickup off its pad: " + m);
            upstairs += feet == UPPER ? 1 : 0;
        }
        assertEquals(4, upstairs);
    }

    @Test
    void theMarkersTurnWithTheSquare() {
        for (Marker m : MAP.markers()) {
            // turns about the spawn block centre: (x, z) goes to (1 - z, x)
            assertTrue(MAP.markers(m.kind()).stream().anyMatch(twin -> Math.abs(twin.x() - (1.0 - m.z())) < 1e-6
                    && Math.abs(twin.z() - m.x()) < 1e-6 && twin.y() == m.y()
                    && Math.floorMod(Math.round(twin.yaw() - m.yaw()) - 90, 360) == 0
                    || m.kind().equals("center")), "no quarter-turn twin of " + m);
        }
    }

    /** The plaza and the houses round it look the same from every side; only the scenery behind them differs. */
    @Test
    void theSquareLooksTheSameFromEveryQuarterTurn() {
        for (int y = V.minY(); y <= V.maxY(); y++) {
            for (int x = -26; x <= 26; x++) {
                for (int z = -26; z <= 26; z++) {
                    assertEquals(turned(V.get(x, y, z)), V.get(-z, y, x), "at " + x + " " + y + " " + z);
                }
            }
        }
    }

    /**
     * Since the quarters look alike, the landmarks beyond the roofs are what tells the sides apart: from every spot
     * of the ring path round the fountain that is open to the sky at least one shows over the roofs, and each of
     * them shows from some spot.
     */
    @Test
    void aLandmarkShowsOverTheRoofsFromTheRingPath() {
        // whatever stands beyond the back walls higher than the eaves, by the side it stands on
        Map<Facing, List<int[]>> landmarks = new EnumMap<>(Facing.class);
        V.forEach((x, y, z, state) -> {
            if (Math.max(Math.abs(x), Math.abs(z)) > 26 && y >= 64 + 8 && !seeThrough(state)) {
                landmarks.computeIfAbsent(side(x, z), f -> new ArrayList<>()).add(new int[]{x, y, z});
            }
        });
        assertEquals(4, landmarks.size());
        Set<Facing> shown = EnumSet.noneOf(Facing.class);
        int spots = 0;
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                int d = x * x + z * z;
                if (d <= 20 || d > 43 || !stands(V, x, GROUND, z) || !openSky(x, z)) {
                    continue;
                }
                spots++;
                boolean any = false;
                for (Map.Entry<Facing, List<int[]>> landmark : landmarks.entrySet()) {
                    if (shows(x + 0.5, 64 + 1.62, z + 0.5, landmark.getValue())) {
                        any = true;
                        shown.add(landmark.getKey());
                    }
                }
                assertTrue(any, "no landmark in view from " + x + " " + z);
            }
        }
        assertTrue(spots >= 40, "only " + spots + " spots of the ring path are open to the sky");
        assertEquals(landmarks.keySet(), shown, "landmarks never in view from the ring path");
    }

    /** Blocks are written without physics: the first block update must not move, break or flood anything. */
    @Test
    void nothingFlowsOrDrops() {
        V.forEach((x, y, z, state) -> {
            String at = x + " " + y + " " + z;
            String id = id(state);
            if (id.equals("water")) {
                for (Facing f : Facing.values()) {
                    assertFalse(V.isAir(x + f.dx(), y, z + f.dz()), "loose water at " + at);
                }
                assertFalse(V.isAir(x, y - 1, z), "water over nothing at " + at);
            } else if (id.equals("lantern") && state.contains("hanging=true")) {
                assertTrue(holdsFromAbove(V.get(x, y + 1, z)), "lantern hangs from " + V.get(x, y + 1, z) + " at " + at);
            } else if (id.equals("lantern")) {
                assertTrue(holdsFromBelow(V.get(x, y - 1, z)), "lantern stands on " + V.get(x, y - 1, z) + " at " + at);
            } else if (id.endsWith("_leaves")) {
                assertTrue(state.contains("persistent=true"), "leaves that decay at " + at);
            } else if (id.equals("pink_petals")) {
                assertTrue(Set.of("moss_block", "grass_block", "dirt").contains(id(V.get(x, y - 1, z))), "petals on stone at " + at);
            } else if (id.equals("lily_pad")) {
                assertEquals("water", id(V.get(x, y - 1, z)), "lily pad off the water at " + at);
            }
        });
    }

    @Test
    void theTemplateStaysSmall() {
        assertTrue(V.count() < 150_000, V.count() + " blocks");
    }

    /** The build follows the configured spawn: another spawn gives the same blocks, moved. */
    @Test
    void theMapMovesWithTheArenaSpawn() {
        GreyboxMap moved = HotPotatoPlaza.map(arena(100.7, 80.0, -40.5, 0, 0, 200, 256));
        Voxels w = moved.voxels();
        assertEquals(V.count(), w.count());
        V.forEach((x, y, z, state) -> assertEquals(V.get(x, y, z), w.get(x + 100, y + 16, z - 41), "at " + x + " " + y + " " + z));
        assertEquals(MAP.markers().size(), moved.markers().size());
        for (int i = 0; i < MAP.markers().size(); i++) {
            Marker a = MAP.markers().get(i);
            Marker b = moved.markers().get(i);
            assertEquals(a.x() + 100, b.x(), 1e-9);
            assertEquals(a.y() + 16, b.y(), 1e-9);
            assertEquals(a.z() - 41, b.z(), 1e-9);
        }
    }

    @Test
    void fitsOnlyWhenTheBoxHoldsTheWallsAndEverywhereAPlayerGets() {
        int wall = HotPotatoPlaza.WALL_OUTER;
        assertTrue(HotPotatoPlaza.fits(ARENA));
        assertTrue(HotPotatoPlaza.fits(arena(0.5, 64.0, 0.5, -wall, 63, wall, 73)));
        assertFalse(HotPotatoPlaza.fits(arena(0.5, 64.0, 0.5, -wall + 1, 63, wall, 73)));
        assertFalse(HotPotatoPlaza.fits(arena(0.5, 64.0, 0.5, -50, 64, 50, 256)), "floor sits one below the spawn");
        assertFalse(HotPotatoPlaza.fits(arena(0.5, 64.0, 0.5, -50, 0, 50, 72)), "wall top is nine above the spawn");
        for (long k : reach(3)) {
            assertTrue(Math.abs(x(k)) < wall && Math.abs(z(k)) < wall && feet(k) / 2.0 + 1.8 <= 64 + HotPotatoPlaza.WALL_TOP_Y,
                    "the smallest box that fits does not hold " + x(k) + " " + feet(k) / 2.0 + " " + z(k));
        }
        // the house fronts close the plaza on every side, as high as a player on the gallery can jump
        for (int i = -PLAY - 1; i <= PLAY + 1; i++) {
            for (int y = 64; y <= 64 + HotPotatoPlaza.DECK + 3; y++) {
                assertFalse(V.isAir(i, y, -PLAY - 1) || V.isAir(PLAY + 1, y, i), "gap in the house fronts at " + i + " " + y);
            }
        }
    }

    // ---- walking in half blocks ----

    /** Collision of a block within its cell: bit 0 the lower half, bit 1 the upper half. */
    private static int halves(String state) {
        String id = id(state);
        if (id.equals("air") || id.equals("water") || id.endsWith("_carpet") || id.equals("pink_petals")) {
            return 0;
        }
        if (id.endsWith("_slab")) {
            return state.contains("type=top") ? 2 : state.contains("type=double") ? 3 : 1;
        }
        return id.equals("lantern") && !state.contains("hanging=true") ? 1 : 3;
    }

    /** Fences and walls stand half a block into the cell above. */
    private static boolean tall(String state) {
        String id = id(state);
        return id.endsWith("_fence") || id.endsWith("_wall");
    }

    private static boolean occupied(Voxels v, int x, int slot, int z) {
        int y = Math.floorDiv(slot, 2);
        int half = Math.floorMod(slot, 2);
        return (halves(v.get(x, y, z)) >> half & 1) != 0 || half == 0 && tall(v.get(x, y - 1, z));
    }

    private static boolean clear(Voxels v, int x, int from, int to, int z) {
        for (int slot = from; slot <= to; slot++) {
            if (occupied(v, x, slot, z)) {
                return false;
            }
        }
        return true;
    }

    /** The block a player with these feet stands on. */
    private static String footing(Voxels v, int x, int feet, int z) {
        int y = Math.floorDiv(feet - 1, 2);
        String below = v.get(x, y, z);
        return Math.floorMod(feet - 1, 2) == 0 && halves(below) == 0 ? v.get(x, y - 1, z) : below;
    }

    /** Room for a body of 1.8 blocks over something that holds a player up. */
    private static boolean stands(Voxels v, int x, int feet, int z) {
        return clear(v, x, feet, feet + 3, z) && occupied(v, x, feet - 1, z);
    }

    /** Standing on the floor of that level and not in the fountain: where a chase can run straight. */
    private static boolean runs(int x, int feet, int z) {
        return Math.abs(x) <= PLAY && Math.abs(z) <= PLAY && stands(V, x, feet, z)
                && !V.get(x, feet / 2, z).endsWith("water");
    }

    /** Whether a runner gets from this cell to the next one along {@code dir}; diagonals need one open corner. */
    private static boolean passes(int x, int feet, int z, int[] dir) {
        if (!runs(x, feet, z) || !runs(x + dir[0], feet, z + dir[1])) {
            return false;
        }
        return dir[0] == 0 || dir[1] == 0 || runs(x + dir[0], feet, z) || runs(x, feet, z + dir[1]);
    }

    /** Feet after one step towards (nx, nz): walk or fall, step up half a block, or jump up a whole one. */
    private static int step(Voxels v, int x, int feet, int z, int nx, int nz) {
        if (clear(v, nx, feet, feet + 3, nz)) {
            int f = feet;
            while (f > 2 * v.minY() && !occupied(v, nx, f - 1, nz)) {
                f--;
            }
            return stands(v, nx, f, nz) ? f : NONE;
        }
        for (int up = 1; up <= 2; up++) {
            int f = feet + up;
            if (stands(v, nx, f, nz) && clear(v, x, feet, f + 3, z)) {
                return f;
            }
        }
        return NONE;
    }

    private static Set<Long> reach(int maxGap) {
        return graph(V, 0, GROUND, 0, maxGap).keySet();
    }

    /** Every position reachable from the start and where one move takes it; {@code maxGap} allows sprint jumps. */
    private static Map<Long, List<Long>> graph(Voxels v, int sx, int sfeet, int sz, int maxGap) {
        assertTrue(stands(v, sx, sfeet, sz), "start is not standable: " + sx + " " + sfeet / 2.0 + " " + sz);
        Map<Long, List<Long>> graph = new HashMap<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = key(sx, sfeet, sz);
        graph.put(start, new ArrayList<>());
        queue.add(start);
        while (!queue.isEmpty()) {
            long at = queue.poll();
            int x = x(at);
            int feet = feet(at);
            int z = z(at);
            List<Long> moves = graph.get(at);
            for (Facing f : Facing.values()) {
                int to = step(v, x, feet, z, x + f.dx(), z + f.dz());
                if (to != NONE) {
                    moves.add(key(x + f.dx(), to, z + f.dz()));
                }
            }
            if (maxGap > 0 && clear(v, x, feet, feet + 5, z)) {
                jumps(v, x, feet, z, maxGap, moves);
            }
            for (long next : moves) {
                if (!graph.containsKey(next)) {
                    graph.put(next, new ArrayList<>());
                    queue.add(next);
                }
            }
        }
        return graph;
    }

    private static Map<Long, List<Long>> reversed(Map<Long, List<Long>> graph) {
        Map<Long, List<Long>> back = new HashMap<>();
        graph.forEach((from, tos) -> tos.forEach(to -> back.computeIfAbsent(to, k -> new ArrayList<>()).add(from)));
        return back;
    }

    /** Positions the moves of {@code graph} lead to from {@code start} through allowed positions only. */
    private static Set<Long> search(Map<Long, List<Long>> graph, long start, LongPredicate allowed) {
        Set<Long> found = new HashSet<>(List.of(start));
        ArrayDeque<Long> queue = new ArrayDeque<>(found);
        while (!queue.isEmpty()) {
            for (long next : graph.getOrDefault(queue.poll(), List.of())) {
                if (allowed.test(next) && found.add(next)) {
                    queue.add(next);
                }
            }
        }
        return found;
    }

    /** Whether a player at {@code k} overlaps the three by three blocks a chaser at {@code door} blocks. */
    private static boolean near(long k, long door) {
        return Math.abs(x(k) - x(door)) <= 1 && Math.abs(z(k) - z(door)) <= 1 && Math.abs(feet(k) - feet(door)) <= 3;
    }

    /** Sprint jumps over a gap: level or down up to three blocks, or up one block over a shorter gap. */
    private static void jumps(Voxels v, int x, int feet, int z, int maxGap, List<Long> moves) {
        for (int dx = -maxGap - 1; dx <= maxGap + 1; dx++) {
            for (int dz = -maxGap - 1; dz <= maxGap + 1; dz++) {
                double gap = Math.hypot(dx, dz) - 1.0;
                if (gap <= 0.0 || gap > maxGap || !arc(v, x, feet, z, dx, dz)) {
                    continue;
                }
                int rise = gap <= maxGap - 1 ? 2 : 0;
                int top = feet + rise + 3;
                for (int f = feet + rise; f >= feet - 6; f--) {
                    if (!clear(v, x + dx, f, top, z + dz)) {
                        break;
                    }
                    if (stands(v, x + dx, f, z + dz)) {
                        moves.add(key(x + dx, f, z + dz));
                        break;
                    }
                }
            }
        }
    }

    /** Room for the body a block above the take-off along the whole flight. */
    private static boolean arc(Voxels v, int x, int feet, int z, int dx, int dz) {
        int steps = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i < steps; i++) {
            int px = (int) Math.floor(x + 0.5 + (double) dx * i / steps);
            int pz = (int) Math.floor(z + 0.5 + (double) dz * i / steps);
            if (!clear(v, px, feet + 2, feet + 5, pz)) {
                return false;
            }
        }
        return true;
    }

    // ---- block helpers ----

    /** A block whose underside holds a hanging lantern: a full face, a fence or wall post, or a hanging chain. */
    private static boolean holdsFromAbove(String state) {
        String id = id(state);
        if (id.endsWith("_leaves") || id.equals("air") || id.equals("lantern")) {
            return false;
        }
        if (id.equals("iron_chain")) {
            return state.contains("axis=y");
        }
        if (id.endsWith("_slab")) {
            return !state.contains("type=top");
        }
        return !id.endsWith("_stairs") || state.contains("half=bottom");
    }

    /** A block whose top holds a standing lantern: a full face, a top or double slab, or a fence or wall post. */
    private static boolean holdsFromBelow(String state) {
        String id = id(state);
        if (id.endsWith("_leaves") || id.equals("air") || id.equals("lantern") || id.equals("iron_chain")) {
            return false;
        }
        if (id.endsWith("_slab")) {
            return !state.contains("type=bottom");
        }
        return !id.endsWith("_stairs") || state.contains("half=top");
    }

    /** Whether the column holds a step of a flight. */
    private static boolean flight(int x, int z) {
        for (int y = 64; y <= 64 + HotPotatoPlaza.DECK; y++) {
            if (id(V.get(x, y, z)).endsWith("_stairs")) {
                return true;
            }
        }
        return false;
    }

    /** The stair blocks of the plaza, grouped into flights of blocks that touch; each list starts at the bottom step. */
    private static List<List<int[]>> flights() {
        List<int[]> stairs = new ArrayList<>();
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                for (int y = 64; y <= 64 + HotPotatoPlaza.DECK; y++) {
                    if (id(V.get(x, y, z)).endsWith("_stairs")) {
                        stairs.add(new int[]{x, y, z});
                    }
                }
            }
        }
        List<List<int[]>> flights = new ArrayList<>();
        Set<int[]> left = new HashSet<>(stairs);
        for (int[] first : stairs) {
            if (!left.remove(first)) {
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
                    if (touching && left.remove(other)) {
                        queue.add(other);
                    }
                }
            }
            flight.sort((a, b) -> Integer.compare(a[1], b[1]));
            flights.add(flight);
        }
        return flights;
    }

    private static Facing side(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x > 0 ? Facing.EAST : Facing.WEST;
        }
        return z > 0 ? Facing.SOUTH : Facing.NORTH;
    }

    // ---- looking round ----

    /** What the eye looks past: air, lanterns and their chains, fences, petals and lily pads. */
    private static boolean seeThrough(String state) {
        String id = id(state);
        return id.equals("air") || id.equals("lantern") || id.equals("iron_chain") || id.endsWith("_fence")
                || id.equals("pink_petals") || id.equals("lily_pad");
    }

    private static boolean openSky(int x, int z) {
        for (int y = 64; y <= V.maxY(); y++) {
            if (!seeThrough(V.get(x, y, z))) {
                return false;
            }
        }
        return true;
    }

    /** Whether at least five of the blocks are in a straight line of sight from the eye. */
    private static boolean shows(double ex, double ey, double ez, List<int[]> blocks) {
        int seen = 0;
        for (int[] block : blocks) {
            if (sightline(ex, ey, ez, block) && ++seen == 5) {
                return true;
            }
        }
        return false;
    }

    /** Walks the line from the eye to the middle of the block in quarter blocks; only the block itself may be solid. */
    private static boolean sightline(double ex, double ey, double ez, int[] block) {
        double dx = block[0] + 0.5 - ex;
        double dy = block[1] + 0.5 - ey;
        double dz = block[2] + 0.5 - ez;
        int steps = (int) (Math.sqrt(dx * dx + dy * dy + dz * dz) * 4) + 2;
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.floor(ex + dx * t);
            int y = (int) Math.floor(ey + dy * t);
            int z = (int) Math.floor(ez + dz * t);
            if ((x != block[0] || y != block[1] || z != block[2]) && !seeThrough(V.get(x, y, z))) {
                return false;
            }
        }
        return true;
    }

    /** The state a block has one clockwise quarter turn further on. */
    private static String turned(String state) {
        for (Facing facing : Facing.values()) {
            String from = "facing=" + facing.id();
            if (state.contains(from)) {
                return state.replace(from, "facing=" + facing.turn(1).id());
            }
        }
        if (state.contains("axis=x")) {
            return state.replace("axis=x", "axis=z");
        }
        return state.contains("axis=z") ? state.replace("axis=z", "axis=x") : state;
    }

    /** Block id without namespace and state. */
    private static String id(String state) {
        int bracket = state.indexOf('[');
        String name = bracket < 0 ? state : state.substring(0, bracket);
        return name.substring(name.indexOf(':') + 1);
    }

    private static long key(int x, int feet, int z) {
        return ((long) (x & 0xFFFF) << 32) | ((long) (feet & 0xFFFF) << 16) | (z & 0xFFFF);
    }

    private static int x(long key) {
        return (short) (key >> 32);
    }

    private static int feet(long key) {
        return (short) (key >> 16);
    }

    private static int z(long key) {
        return (short) key;
    }

    private static MinigameArenaSpec arena(double x, double y, double z, int min, int minY, int max, int maxY) {
        return new MinigameArenaSpec("hot_potato_arena", x, y, z, 0.0f, 0.0f, min, minY, min, max, maxY, max);
    }
}
