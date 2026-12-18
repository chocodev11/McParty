package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotPotatoPierTest {

    private static final int GROUND = HotPotatoPier.GROUND;
    private static final int WATER = HotPotatoPier.WATER;
    private static final int BED = HotPotatoPier.BED;
    private static final int LOW = HotPotatoPier.LOW;
    private static final int HIGH = HotPotatoPier.HIGH;
    private static final int QUAY = HotPotatoPier.QUAY;
    private static final int TIP = HotPotatoPier.TIP;
    private static final int SOUTH = HotPotatoPier.SOUTH;
    private static final int[] PIER_A = {-13, -7};
    private static final int[] PIER_B = {-3, 3};
    private static final int[] PIER_C = {7, 13};
    /** The three upright cells of a cut row: nothing hops over it. */
    private static final int CUT = 3;
    private static final int STARTS = 12;

    private final GreyboxMap map = HotPotatoPier.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    private final int spawnX = cell(arena.spawnX());
    private final int spawnZ = cell(arena.spawnZ());
    private final Set<Long> walk = Walk.reach(v, spawnX, GROUND, spawnZ);
    /** Everywhere a player gets to when he also sprint-jumps gaps of up to three blocks. */
    private final Set<Long> jump = Walk.reach(v, spawnX, GROUND, spawnZ, 3);

    @Test
    void identityAndSize() {
        assertEquals("hot_potato@pier", map.id());
        assertEquals("hot_potato_pier", map.template());
        assertEquals("hot_potato_pier", arena.template());
        assertEquals(51, HIGH - LOW + 1);
        assertEquals(41, SOUTH - LOW + 1);
        assertTrue(arena.isValid());
        assertTrue(arena.minX() < LOW && arena.maxX() > HIGH && arena.minZ() < LOW && arena.maxZ() > SOUTH);
        assertTrue(v.contains(arena.minX(), arena.minY(), arena.minZ()));
        assertTrue(v.contains(arena.maxX(), arena.maxY(), arena.maxZ()));
        assertTrue(arena.spawnX() > LOW && arena.spawnX() < HIGH && arena.spawnZ() > LOW && arena.spawnZ() < SOUTH);
    }

    /** Everyone reachable on foot or by jumping is inside the box, with four blocks of air above the highest spot. */
    @Test
    void nobodyLeavesTheBox() {
        int highest = 0;
        for (Set<Long> reach : List.of(walk, jump)) {
            for (int[] at : cells(reach)) {
                assertTrue(at[0] >= LOW && at[0] <= HIGH && at[2] >= LOW && at[2] <= SOUTH, "a way out at " + at[0] + " " + at[1] + " " + at[2]);
                assertTrue(at[1] >= GROUND - 1 && at[1] <= HotPotatoPier.GALLERY + 2, "height " + at[1]);
                highest = Math.max(highest, at[1]);
            }
        }
        assertTrue(arena.maxY() >= highest + 4, "no air over " + highest);
        assertTrue(arena.minY() < BED);
        assertEquals(highest, jump.stream().mapToInt(key -> position(key)[1]).max().orElseThrow());
    }

    /** The middle holds the spawn ring and the first round: flat, open floor out to a radius of five. */
    @Test
    void theSpawnCircleIsClearFloor() {
        assertTrue(Walk.standable(v, spawnX, GROUND, spawnZ));
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                if (dx * dx + dz * dz > 36) {
                    continue;
                }
                int x = spawnX + dx;
                int z = spawnZ + dz;
                assertTrue(Walk.standable(v, x, GROUND, z), x + " " + z + " is not clear floor");
                assertTrue(walk.contains(Walk.key(x, GROUND, z)), x + " " + z + " is cut off");
                for (int y = GROUND + 2; y <= GROUND + 4; y++) {
                    assertTrue(Walk.passable(v, x, y, z), "a roof over " + x + " " + z + " at " + y);
                }
            }
        }
    }

    @Test
    void twelveStartsStandFreeAndFaceTheMiddle() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(STARTS, spawns.size());
        assertEquals(STARTS, map.markers().size());
        for (Marker m : spawns) {
            int x = cell(m.x());
            int z = cell(m.z());
            assertTrue(x >= LOW && x <= HIGH && z >= LOW && z <= QUAY, m + " is not on the main deck");
            assertEquals(GROUND, m.y(), 0.0);
            assertTrue(Walk.standable(v, x, GROUND, z), m + " is not standable");
            assertTrue(walk.contains(Walk.key(x, GROUND, z)), m + " is cut off");
            double dx = arena.spawnX() - m.x();
            double dz = arena.spawnZ() - m.z();
            double distance = Math.hypot(dx, dz);
            assertTrue(distance >= 5.5 && distance <= 12, m + " is " + distance + " from the middle");
            double yaw = Math.toRadians(m.yaw());
            assertEquals(1.0, (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / distance, 0.001, "faces away: " + m);
            for (double ahead = 1; ahead <= 4; ahead++) {
                assertTrue(Walk.standable(v, cell(m.x() - Math.sin(yaw) * ahead), GROUND, cell(m.z() + Math.cos(yaw) * ahead)),
                        m + " looks at a prop");
            }
            for (Marker other : spawns) {
                assertTrue(other == m || Math.hypot(other.x() - m.x(), other.z() - m.z()) >= 3.0, m + " crowds " + other);
            }
        }
    }

    /** ArenaSpawns.spread takes list indices, so the markers must come in ring order: each one next to the last. */
    @Test
    void theStartsAreListedInRingOrder() {
        List<Marker> spawns = map.markers("spawn");
        double total = 0;
        for (int i = 0; i < STARTS; i++) {
            double step = Math.toDegrees(angle(spawns.get((i + 1) % STARTS)) - angle(spawns.get(i)));
            step = Math.floorMod(Math.round(step * 100), 36000) / 100.0;
            assertTrue(step > 15 && step < 60, "start " + i + " is " + step + " degrees from the next");
            total += step;
        }
        assertEquals(360.0, total, 0.5);
    }

    /** A replica of ArenaSpawns.spread(12, n): any party size starts spread round the ring, never bunched on one side. */
    @Test
    void anyPartySizeStartsSpreadRoundTheRing() {
        List<Marker> spawns = map.markers("spawn");
        for (int players = 2; players <= STARTS; players++) {
            int steps = STARTS / players;
            double ideal = Double.MAX_VALUE;
            for (int k = 0; k < STARTS; k++) {
                ideal = Math.min(ideal, distance(spawns.get(k), spawns.get((k + steps) % STARTS)));
            }
            int[] picked = new int[players];
            double narrowest = Double.MAX_VALUE;
            for (int i = 0; i < players; i++) {
                picked[i] = i * STARTS / players;
                for (int j = 0; j < i; j++) {
                    narrowest = Math.min(narrowest, distance(spawns.get(picked[i]), spawns.get(picked[j])));
                }
            }
            assertTrue(narrowest >= ideal * 0.9, players + " players start " + narrowest + " apart, ring spacing " + ideal);
            if (players >= 3) {
                // no empty stretch of the ring longer than one more step than the even spread
                for (int i = 0; i < players; i++) {
                    int gap = Math.floorMod(picked[(i + 1) % players] - picked[i] - 1, STARTS) + 1;
                    assertTrue(gap <= steps + 1, players + " players leave " + gap + " steps empty");
                }
            }
        }
    }

    /** Whatever can be stood on at deck level is reached: no pocket and no cell behind a prop. */
    @Test
    void everythingWalkableIsReachable() {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= SOUTH; z++) {
                if (HotPotatoPier.floor(x, z) && Walk.standable(v, x, GROUND, z)) {
                    assertTrue(walk.contains(Walk.key(x, GROUND, z)), "no way to " + x + " " + z);
                }
            }
        }
        // the gallery, its stairs and the boat's deck are on the walk too
        for (int x = 10; x <= HIGH; x++) {
            for (int z = LOW + 1; z <= LOW + 2; z++) {
                assertTrue(walk.contains(Walk.key(x, HotPotatoPier.GALLERY, z)), "gallery " + x + " " + z);
            }
        }
        for (int z = 6; z <= 10; z++) {
            for (int x = -6; x <= -4; x++) {
                if (!Walk.standable(v, x, GROUND - 1, z)) {
                    continue;
                }
                assertTrue(walk.contains(Walk.key(x, GROUND - 1, z)), "boat deck " + x + " " + z);
            }
        }
        for (int[] b : HotPotatoPier.BRIDGES) {
            for (int x = b[0]; x <= b[1]; x++) {
                for (int z = b[2]; z <= b[3]; z++) {
                    assertTrue(walk.contains(Walk.key(x, GROUND, z)), "footbridge " + x + " " + z);
                }
            }
        }
    }

    /** Both gangplanks are three wide and clear: the stairs, the air over them and the pier cell they climb to. */
    @Test
    void theGangplanksAreThreeWideAndClear() {
        for (int x : new int[]{-8, -2}) {
            int toward = x == -8 ? -1 : 1;
            for (int z = 7; z <= 9; z++) {
                assertTrue(v.get(x, WATER, z).contains("stairs"), "no stairs at " + x + " " + z);
                for (int y = GROUND; y <= GROUND + 3; y++) {
                    assertTrue(Walk.passable(v, x, y, z), "something over the gangplank at " + x + " " + y + " " + z);
                    assertTrue(Walk.passable(v, x + toward, y + 1, z), "something over its landing at " + (x + toward) + " " + z);
                }
                assertTrue(walk.contains(Walk.key(x, GROUND - 1, z)), "gangplank cut off at " + x + " " + z);
                assertTrue(walk.contains(Walk.key(x + toward, GROUND, z)), "landing cut off at " + (x + toward) + " " + z);
                assertTrue(walk.contains(Walk.key(x - toward, GROUND - 1, z)), "gate cut off at " + (x - toward) + " " + z);
            }
        }
    }

    /** Two groups of things that cannot be walked through never leave a lane under three wide between them. */
    @Test
    void noLaneIsNarrowerThanThree() {
        List<Set<List<Integer>>> props = obstacles();
        assertTrue(props.size() >= 20, "only " + props.size() + " props and walls");
        double narrowest = Double.MAX_VALUE;
        String where = "";
        for (int i = 0; i < props.size(); i++) {
            for (int j = i + 1; j < props.size(); j++) {
                for (List<Integer> a : props.get(i)) {
                    for (List<Integer> b : props.get(j)) {
                        double gap = Math.hypot(Math.max(0, Math.abs(a.get(0) - b.get(0)) - 1),
                                Math.max(0, Math.abs(a.get(1) - b.get(1)) - 1));
                        if (gap < narrowest) {
                            narrowest = gap;
                            where = a + " to " + b;
                        }
                    }
                }
            }
        }
        assertTrue(narrowest >= 3.0, narrowest + " from " + where);
    }

    /**
     * Every connected body of water has at least two flights of steps up out of it, counted by flooding the water and
     * collecting the separate groups of deck-level steps and edges it touches; nothing is judged by x-range.
     */
    @Test
    void everyBodyOfWaterHasTwoWaysOut() {
        Set<Long> water = water();
        assertTrue(water.size() > 200, "only " + water.size() + " water cells");
        Set<Long> unseen = new HashSet<>(water);
        int bodies = 0;
        while (!unseen.isEmpty()) {
            Set<Long> body = flood(unseen, unseen.iterator().next());
            unseen.removeAll(body);
            bodies++;
            Set<Long> exits = exits(body);
            int flights = 0;
            while (!exits.isEmpty()) {
                exits.removeAll(flood(exits, exits.iterator().next()));
                flights++;
            }
            int[] at = position(body.iterator().next());
            assertTrue(flights >= 2, "water at " + at[0] + " " + at[2] + " (" + body.size() + " cells) has " + flights + " ways out");
        }
        assertTrue(bodies >= 2, "only " + bodies + " bodies of water");
    }

    /** From any cell of water a flight of steps is within four cells, whichever way a swimmer or a bot turns. */
    @Test
    void stepsAreNeverFarFromAnyWater() {
        Set<Long> water = water();
        Map<Long, Integer> distance = new HashMap<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        for (long cell : exits(water)) {
            int[] at = position(cell);
            for (Facing f : Facing.values()) {
                long next = Walk.key(at[0] + f.dx(), WATER, at[2] + f.dz());
                if (water.contains(next) && distance.putIfAbsent(next, 1) == null) {
                    queue.add(next);
                }
            }
        }
        while (!queue.isEmpty()) {
            long at = queue.poll();
            int[] p = position(at);
            for (Facing f : Facing.values()) {
                long next = Walk.key(p[0] + f.dx(), WATER, p[2] + f.dz());
                if (water.contains(next) && distance.putIfAbsent(next, distance.get(at) + 1) == null) {
                    queue.add(next);
                }
            }
        }
        int farthest = 0;
        for (long cell : water) {
            assertTrue(distance.containsKey(cell), "water at " + position(cell)[0] + " " + position(cell)[2] + " never reaches steps");
            farthest = Math.max(farthest, distance.get(cell));
        }
        assertTrue(farthest <= 4, "water is " + farthest + " cells from the nearest steps");
    }

    /**
     * The water is two deep over a gravel bed, and every flight has the shape a bot that sinks can walk up: a post
     * under a stair on the water row, a stair of the same kind one row lower in front of it, and floor behind it.
     */
    @Test
    void everyFlightIsReachedByHalfBlockSteps() {
        List<int[]> flights = HotPotatoPier.flights();
        assertTrue(flights.size() >= 30, "only " + flights.size() + " flights");
        for (int[] f : flights) {
            Facing ascent = Facing.values()[f[2]];
            String at = f[0] + " " + f[1];
            assertTrue(v.get(f[0], WATER, f[1]).contains("stairs[facing=" + ascent.id()), "no stair at " + at);
            assertEquals(v.get(f[0], WATER, f[1]), v.get(f[0] - ascent.dx(), BED + 1, f[1] - ascent.dz()), "no first step before " + at);
            assertTrue(v.get(f[0], BED + 1, f[1]).contains("planks"), "no post under " + at);
            assertTrue(v.get(f[0] - ascent.dx(), WATER, f[1] - ascent.dz()).equals("minecraft:water"), "no water over the first step at " + at);
            assertTrue(HotPotatoPier.floor(f[0] + ascent.dx(), f[1] + ascent.dz()) || HotPotatoPier.pier(f[0] + ascent.dx(), f[1] + ascent.dz()),
                    "steps at " + at + " lead nowhere");
            assertTrue(walk.contains(Walk.key(f[0], GROUND - 1, f[1])), "steps at " + at + " are cut off");
        }
        v.forEach((x, y, z, state) -> {
            if (state.equals("minecraft:water") && x >= LOW && x <= HIGH && z > QUAY && z <= SOUTH) {
                assertTrue(y == BED + 1 || y == WATER, "water at " + x + " " + y + " " + z);
                assertFalse(v.isAir(x, BED, z) || v.get(x, BED, z).equals("minecraft:water"), "no bed at " + x + " " + z);
            }
        });
    }

    /**
     * A bot that sinks to the bed walks and only climbs half blocks. Walking on the bed from any cell of water, with
     * moves along the four axes, it gets to a first step it can climb from its low side, which leads straight on to
     * the stair of a flight. A side wall of a pier is no way out, so this is what the flights have to guarantee.
     */
    @Test
    void aBotOnTheSeaBedAlwaysWalksOut() {
        int bed = BED + 1;
        Set<Long> cells = new HashSet<>();
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = QUAY + 1; z <= SOUTH; z++) {
                if (v.get(x, bed, z).equals("minecraft:water")) {
                    cells.add(Walk.key(x, bed, z));
                }
            }
        }
        // cells from which a walker steps onto the first step of a flight and on to its stair, upwards all the way
        Set<Long> ways = new HashSet<>();
        for (int[] f : HotPotatoPier.flights()) {
            Facing ascent = Facing.values()[f[2]];
            long approach = Walk.key(f[0] - 2 * ascent.dx(), bed, f[1] - 2 * ascent.dz());
            if (cells.contains(approach)) {
                ways.add(approach);
            }
        }
        assertTrue(ways.size() >= 20, "only " + ways.size() + " approaches to flights");
        Set<Long> out = new HashSet<>(ways);
        ArrayDeque<Long> queue = new ArrayDeque<>(ways);
        while (!queue.isEmpty()) {
            int[] at = position(queue.poll());
            for (Facing f : Facing.values()) {
                long next = Walk.key(at[0] + f.dx(), bed, at[2] + f.dz());
                if (cells.contains(next) && out.add(next)) {
                    queue.add(next);
                }
            }
        }
        for (long cell : cells) {
            assertTrue(out.contains(cell), "a bot on the bed at " + position(cell)[0] + " " + position(cell)[2] + " walks no way out");
        }
    }

    /** Nothing swimming stays in the water or below the deck: every cell of the sea bed is covered by water or stone. */
    @Test
    void theWaterIsClosedInAndLowerThanThePlanks() {
        v.forEach((x, y, z, state) -> {
            if (!state.equals("minecraft:water")) {
                return;
            }
            assertTrue(y <= WATER, "water too high at " + x + " " + y + " " + z);
            assertFalse(v.isAir(x, y - 1, z), "no bed at " + x + " " + z);
            if (x < LOW || x > HIGH || z > SOUTH) {
                return;
            }
            for (Facing f : Facing.values()) {
                assertFalse(v.isAir(x + f.dx(), y, z + f.dz()), "open water at " + x + " " + y + " " + z);
            }
        });
    }

    /**
     * A bot picks its targets uniformly over the box, so the share of the box that is floor is the share of time it
     * spends in reach: most of the box is floor, a modest part is water, and no water is out of reach of steps.
     */
    @Test
    void mostOfTheBoxIsFloorForBotTargets() {
        Set<Long> columns = new HashSet<>();
        for (int[] at : cells(walk)) {
            columns.add(Walk.key(at[0], 0, at[2]));
        }
        int total = 0;
        int floor = 0;
        int water = 0;
        for (int x = arena.minX() + 1; x <= arena.maxX() - 1; x++) {
            for (int z = arena.minZ() + 1; z <= arena.maxZ() - 1; z++) {
                total++;
                if (columns.contains(Walk.key(x, 0, z))) {
                    floor++;
                } else if (v.get(x, WATER, z).equals("minecraft:water")) {
                    water++;
                }
            }
        }
        assertTrue(floor * 100 >= total * 78, floor + " of " + total + " target cells are floor");
        assertTrue(water * 100 <= total * 17, water + " of " + total + " target cells are water");
        int blocked = total - floor - water;
        assertTrue(blocked * 100 <= total * 10, blocked + " of " + total + " target cells are props or walls a bot stalls against");
    }

    /** A dead end of a pier, counted in rows from its tip, stays within six rows. */
    @Test
    void noPierEndsInADeadEndOfMoreThanSixRows() {
        for (int[] pier : List.of(PIER_A, PIER_B, PIER_C)) {
            int stub = 0;
            for (int z = TIP - 1; z > QUAY; z--) {
                if (!cutOff(pier, z)) {
                    break;
                }
                stub++;
            }
            assertTrue(stub + 1 <= 6, "pier " + pier[0] + " has a dead end of " + (stub + 1) + " rows");
            assertTrue(stub >= 1, "the check did not find the tip of pier " + pier[0]);
        }
    }

    /** Cutting row z of the pier leaves some of the pier south of it unreachable. */
    private boolean cutOff(int[] pier, int z) {
        List<String> saved = new ArrayList<>();
        for (int x = pier[0]; x <= pier[1]; x++) {
            for (int y = GROUND; y < GROUND + CUT; y++) {
                saved.add(v.get(x, y, z));
                v.set(x, y, z, "stone");
            }
        }
        try {
            Set<Long> after = Walk.reach(v, spawnX, GROUND, spawnZ);
            for (int x = pier[0]; x <= pier[1]; x++) {
                for (int south = z + 1; south <= TIP; south++) {
                    if (walk.contains(Walk.key(x, GROUND, south)) && !after.contains(Walk.key(x, GROUND, south))) {
                        return true;
                    }
                }
            }
            return false;
        } finally {
            int i = 0;
            for (int x = pier[0]; x <= pier[1]; x++) {
                for (int y = GROUND; y < GROUND + CUT; y++) {
                    v.set(x, y, z, saved.get(i++));
                }
            }
        }
    }

    /**
     * Five circuits a chased player can run. With every pier and quay walled off from the deck, what is left to join
     * them is a chain: the west quay to the first pier by its footbridge, the first pier to the second by the boat's
     * gangplanks, the second to the third by its footbridge and the third to the east quay by its footbridge. Each
     * link closes a ring with the deck, and taking one link away splits the chain exactly there. The gallery's two
     * flights close a sixth ring over the deck, with a long walk on the ground between their feet.
     */
    @Test
    void fiveRingsToRunRoundAndTheGallery() {
        int row = QUAY + 3;
        List<String> saved = new ArrayList<>();
        for (int x = LOW; x <= HIGH; x++) {
            for (int y = GROUND; y < GROUND + CUT; y++) {
                saved.add(v.get(x, y, row));
                v.set(x, y, row, "stone");
            }
        }
        int[][] stations = {{-21, 12}, {-10, 12}, {0, 12}, {10, 12}, {21, 12}};
        try {
            for (int[] station : stations) {
                assertTrue(Walk.standable(v, station[0], GROUND, station[1]), "station " + station[0] + " " + station[1]);
            }
            Set<Long> all = Walk.reach(v, stations[0][0], GROUND, stations[0][1]);
            for (int i = 0; i < 5; i++) {
                assertTrue(all.contains(Walk.key(stations[i][0], GROUND, stations[i][1])), "the chain does not reach station " + i);
            }
            // each link in turn: take it away and see which stations still hang together
            List<Runnable[]> links = new ArrayList<>();
            links.add(removeBridge(0));
            links.add(removeGangplanks());
            links.add(removeBridge(1));
            links.add(removeBridge(2));
            for (int link = 0; link < links.size(); link++) {
                links.get(link)[0].run();
                try {
                    for (int i = 0; i < 5; i++) {
                        Set<Long> side = Walk.reach(v, stations[i][0], GROUND, stations[i][1]);
                        for (int j = 0; j < 5; j++) {
                            // the stations on either side of the missing link are apart, all the others still together
                            boolean sameSide = (i <= link) == (j <= link);
                            assertEquals(sameSide, side.contains(Walk.key(stations[j][0], GROUND, stations[j][1])),
                                    "link " + link + " between stations " + i + " and " + j);
                        }
                    }
                } finally {
                    links.get(link)[1].run();
                }
            }
        } finally {
            int i = 0;
            for (int x = LOW; x <= HIGH; x++) {
                for (int y = GROUND; y < GROUND + CUT; y++) {
                    v.set(x, y, row, saved.get(i++));
                }
            }
        }

        // the gallery: two flights of three or more across, a deck between them, and a long way round below
        int flightCells = 0;
        for (int z = LOW; z <= LOW + 3; z++) {
            assertTrue(walk.contains(Walk.key(8, GROUND + 1, z)) && walk.contains(Walk.key(9, GROUND + 2, z)), "west flight at " + z);
            flightCells += 2;
        }
        for (int x = 22; x <= HIGH; x++) {
            assertTrue(walk.contains(Walk.key(x, GROUND + 1, -20)) && walk.contains(Walk.key(x, GROUND + 2, -21)), "east flight at " + x);
            flightCells += 2;
        }
        assertEquals(16, flightCells);
        for (int x = 10; x <= HIGH; x++) {
            for (int z = LOW + 1; z <= LOW + 2; z++) {
                assertTrue(Walk.standable(v, x, HotPotatoPier.GALLERY, z), "gallery " + x + " " + z);
                assertTrue(walk.contains(Walk.key(x, HotPotatoPier.GALLERY, z)), "gallery cut off at " + x + " " + z);
            }
        }
        Set<Long> ground = new HashSet<>();
        for (int[] at : cells(walk)) {
            if (at[1] == GROUND) {
                ground.add(key(at));
            }
        }
        assertTrue(shortest(ground, Walk.key(7, GROUND, -23), Walk.key(23, GROUND, -19)) >= 18, "the way on the ground is short");
    }

    /** Takes the planks of one footbridge away, and puts them back. */
    private Runnable[] removeBridge(int index) {
        int[] b = HotPotatoPier.BRIDGES[index];
        List<String> saved = new ArrayList<>();
        return new Runnable[]{() -> {
            for (int x = b[0]; x <= b[1]; x++) {
                for (int z = b[2]; z <= b[3]; z++) {
                    saved.add(v.get(x, GROUND - 1, z));
                    v.set(x, GROUND - 1, z, Voxels.AIR);
                }
            }
        }, () -> {
            int i = 0;
            for (int x = b[0]; x <= b[1]; x++) {
                for (int z = b[2]; z <= b[3]; z++) {
                    v.set(x, GROUND - 1, z, saved.get(i++));
                }
            }
        }};
    }

    /** Takes the three stairs of each gangplank away, and puts them back. */
    private Runnable[] removeGangplanks() {
        List<String> saved = new ArrayList<>();
        return new Runnable[]{() -> {
            for (int x : new int[]{-8, -2}) {
                for (int z = 7; z <= 9; z++) {
                    saved.add(v.get(x, WATER, z));
                    v.set(x, WATER, z, "water");
                }
            }
        }, () -> {
            int i = 0;
            for (int x : new int[]{-8, -2}) {
                for (int z = 7; z <= 9; z++) {
                    v.set(x, WATER, z, saved.get(i++));
                }
            }
        }};
    }

    /**
     * Walk-out steps are cut into the wall of every channel, slip and berth on each of its two edges: the head of the
     * channel has them across its whole width, and from there no stretch of an edge is longer than eight rows
     * without a flight that climbs onto that edge's wall. Each row is {column of water against the wall, which side
     * the wall is (-1 west, 1 east), last row of the edge}.
     */
    @Test
    void stepsAreCutIntoEveryChannelEdgeAtLeastEveryEightBlocks() {
        int[][] edges = {{-16, -1, SOUTH}, {-14, 1, TIP}, {-6, -1, HotPotatoPier.BERTH_NORTH - 1},
                {-4, 1, HotPotatoPier.BERTH_NORTH - 1}, {4, -1, TIP}, {6, 1, TIP}, {14, -1, TIP}, {16, 1, SOUTH}};
        for (int[] edge : edges) {
            String climbs = "stairs[facing=" + (edge[1] < 0 ? "west" : "east");
            assertTrue(v.get(edge[0], WATER, QUAY + 1).contains("stairs[facing=north"), "no steps at the head of column " + edge[0]);
            int previous = QUAY + 1;
            for (int z = QUAY + 2; z <= edge[2]; z++) {
                if (!v.get(edge[0], WATER, z).contains(climbs)) {
                    continue;
                }
                assertTrue(HotPotatoPier.floor(edge[0] + edge[1], z), "steps at " + edge[0] + " " + z + " lead onto no wall");
                assertTrue(z - previous <= 8, "column " + edge[0] + " has no steps between rows " + previous + " and " + z);
                previous = z;
            }
            assertTrue(edge[2] - previous <= 8, "column " + edge[0] + " has no steps after row " + previous);
        }
    }

    /** One rowing boat lies against a pier in each slip as scenery; the other column of the slip stays open water. */
    @Test
    void aRowingBoatIsMooredInEachSlip() {
        for (int[] boat : new int[][]{{-14, -15, -16}, {14, 15, 16}}) {
            for (int z = 2; z <= 7; z++) {
                for (int x : new int[]{boat[0], boat[1]}) {
                    assertTrue(v.get(x, WATER, z).contains("oak_planks"), "no deck at " + x + " " + z);
                    assertTrue(v.get(x, BED + 1, z).contains("planks"), "no hull under " + x + " " + z);
                }
                assertEquals("minecraft:water", v.get(boat[2], WATER, z), "the slip is shut beside the boat at " + z);
                assertEquals("minecraft:water", v.get(boat[2], BED + 1, z), "the sea bed is shut beside the boat at " + z);
            }
            assertTrue(v.get(boat[1], GROUND - 1, 4).equals("minecraft:red_wool"), "no red gunwale");
            // a hop down from the pier leads onto the deck, which is the one dry place of the boat
            assertTrue(walk.contains(Walk.key(boat[0], GROUND - 1, 4)), "the deck cannot be boarded");
        }
    }

    /** Walls, roofs and decks are one family of timber and sandstone; red and white wool stay a trim. */
    @Test
    void theBuildIsOneFamilyWithTheAccentOnlyOnTrims() {
        List<String> banned = List.of("brick", "terracotta", "calcite", "andesite", "spruce", "deepslate", "cobblestone",
                "granite", "diorite", "minecraft:stone");
        int[] counts = new int[2];
        v.forEach((x, y, z, state) -> {
            for (String id : banned) {
                assertFalse(state.contains(id) && !state.equals("minecraft:stone_slab"), state + " at " + x + " " + y + " " + z);
            }
            counts[0]++;
            if (state.equals("minecraft:red_wool") || state.equals("minecraft:white_wool")) {
                counts[1]++;
            }
        });
        assertTrue(counts[1] > 100, "no accent");
        assertTrue(counts[1] * 100 <= counts[0] * 3, counts[1] + " of " + counts[0] + " blocks are the accent");
    }

    /** Stalls have two-colour striped awnings, and barrels, crates, lamp posts and nets stand along the way. */
    @Test
    void theMarketHasStripedAwningsAndProps() {
        int white = 0;
        int red = 0;
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= SOUTH; z++) {
                String at = v.get(x, GROUND + 3, z);
                if (at.equals("minecraft:white_wool")) {
                    white++;
                    assertTrue(v.get(x - 1, GROUND + 3, z).equals("minecraft:red_wool") && v.get(x + 1, GROUND + 3, z).equals("minecraft:red_wool"),
                            "white board between no red at " + x + " " + z);
                }
                red += at.equals("minecraft:red_wool") ? 1 : 0;
            }
        }
        assertTrue(white >= 18 && red >= 36, "only " + white + " white and " + red + " red awning boards at stall height");
        int[] props = new int[3];
        v.forEach((x, y, z, state) -> {
            if (x < LOW || x > HIGH || z < LOW || z > SOUTH || y < GROUND) {
                return;
            }
            props[0] += state.startsWith("minecraft:barrel") ? 1 : 0;
            props[1] += state.startsWith("minecraft:lantern") ? 1 : 0;
            props[2] += state.equals("minecraft:cobweb") ? 1 : 0;
        });
        assertTrue(props[0] >= 15, props[0] + " barrels");
        assertTrue(props[1] >= 25, props[1] + " lanterns");
        assertTrue(props[2] >= 3, props[2] + " net cells");
    }

    @Test
    void nothingWouldFall() {
        v.forEach((x, y, z, state) -> assertFalse(
                (state.endsWith("_powder") || state.endsWith("sand") || state.equals("minecraft:gravel")) && v.isAir(x, y - 1, z)
                        && y > BED, state + " hangs at " + x + " " + y + " " + z));
    }

    // ---- helpers ----

    /** Every cell of water inside the box, as keys on the water row. */
    private Set<Long> water() {
        Set<Long> water = new HashSet<>();
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = QUAY + 1; z <= SOUTH; z++) {
                if (v.get(x, WATER, z).equals("minecraft:water")) {
                    water.add(Walk.key(x, WATER, z));
                }
            }
        }
        return water;
    }

    /** The deck-level steps and edges, one row above the water row, that touch any of the given water. */
    private Set<Long> exits(Set<Long> water) {
        Set<Long> exits = new HashSet<>();
        for (int[] at : cells(walk)) {
            if (at[1] != GROUND - 1) {
                continue;
            }
            for (Facing f : Facing.values()) {
                if (water.contains(Walk.key(at[0] + f.dx(), WATER, at[2] + f.dz()))) {
                    exits.add(key(at));
                    break;
                }
            }
        }
        return exits;
    }

    /** Everything on the deck, the quays and the piers that a player cannot walk through, in groups of touching cells. */
    private List<Set<List<Integer>>> obstacles() {
        List<Set<List<Integer>>> groups = new ArrayList<>();
        Set<List<Integer>> seen = new HashSet<>();
        for (int x = LOW - 1; x <= HIGH + 1; x++) {
            for (int z = LOW - 1; z <= SOUTH + 1; z++) {
                if (blocked(x, z) && seen.add(List.of(x, z))) {
                    Set<List<Integer>> group = new HashSet<>(Set.of(List.of(x, z)));
                    ArrayDeque<List<Integer>> queue = new ArrayDeque<>(group);
                    while (!queue.isEmpty()) {
                        List<Integer> at = queue.poll();
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                List<Integer> next = List.of(at.get(0) + dx, at.get(1) + dz);
                                if (blocked(next.get(0), next.get(1)) && seen.add(next)) {
                                    group.add(next);
                                    queue.add(next);
                                }
                            }
                        }
                    }
                    groups.add(group);
                }
            }
        }
        return groups;
    }

    /** A wall, a prop or a post on a floor: solid at foot level where there is something to stand on. */
    private boolean blocked(int x, int z) {
        boolean quayWall = z > SOUTH && (x <= HotPotatoPier.WEST_QUAY || x >= HotPotatoPier.EAST_QUAY);
        boolean wall = x < LOW || x > HIGH || z < LOW || quayWall;
        return (wall || HotPotatoPier.floor(x, z)) && !Walk.passable(v, x, GROUND, z);
    }

    private static double distance(Marker a, Marker b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    /** Angle of a start round the middle of the ring, with the ellipse squashed into a circle. */
    private static double angle(Marker m) {
        return Math.atan2((m.z() - HotPotatoPier.SPAWN_Z) / 6.0, (m.x() - HotPotatoPier.SPAWN_X) / 10.0);
    }

    private static int cell(double at) {
        return (int) Math.floor(at);
    }

    private static long key(int[] at) {
        return Walk.key(at[0], at[1], at[2]);
    }

    private static List<int[]> cells(Set<Long> keys) {
        return keys.stream().map(HotPotatoPierTest::position).toList();
    }

    /** The inverse of {@link Walk#key}. */
    private static int[] position(long key) {
        return new int[]{(short) (key >> 32), (short) (key >> 16), (short) key};
    }

    /** The part of {@code cells} that hangs together with {@code start}, stepping along one level. */
    private static Set<Long> flood(Set<Long> cells, long start) {
        Set<Long> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Long> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            int[] at = position(queue.poll());
            for (Facing facing : Facing.values()) {
                long next = Walk.key(at[0] + facing.dx(), at[1], at[2] + facing.dz());
                if (cells.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    /** Steps from one cell to another over {@code cells}, or a large number when they are not joined. */
    private static int shortest(Set<Long> cells, long from, long to) {
        ArrayDeque<Long> queue = new ArrayDeque<>(Set.of(from));
        Map<Long, Integer> distance = new HashMap<>();
        distance.put(from, 0);
        while (!queue.isEmpty()) {
            long at = queue.poll();
            if (at == to) {
                return distance.get(at);
            }
            int[] p = position(at);
            for (Facing facing : Facing.values()) {
                long next = Walk.key(p[0] + facing.dx(), p[1], p[2] + facing.dz());
                if (cells.contains(next) && !distance.containsKey(next)) {
                    distance.put(next, distance.get(at) + 1);
                    queue.add(next);
                }
            }
        }
        return Integer.MAX_VALUE;
    }
}
