package dev.epicc.minigame.greybox;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AntwarNestTest {

    private static final int LOW = AntwarNest.LOW;
    private static final int HIGH = AntwarNest.HIGH;
    private static final int BOTTOM = AntwarNest.BOTTOM;
    private static final int TOP = AntwarNest.TOP;
    private static final int FLOOR = AntwarNest.FLOOR;
    private static final int HALL = AntwarNest.HALL;
    private static final int MINE_BLOCKS = 64 * 64 * 20;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    /** The earth of the nest: all dig at the same speed with a shovel. */
    private static final Set<String> EARTH = Set.of("coarse_dirt", "dirt", "rooted_dirt");
    /** The rock of each ring from the centre outwards; the blocks of one ring dig at the same speed. */
    private static final List<Set<String>> RING_ROCK = List.of(
            Set.of("deepslate"), Set.of("tuff"), Set.of("stone", "andesite"));
    /** Ore values of the spec's timeout ranking. */
    private static final Map<String, Integer> ORE_VALUE = Map.of("coal_ore", 1, "copper_ore", 1, "iron_ore", 2,
            "redstone_ore", 2, "gold_ore", 3, "amethyst_block", 3, "diamond_ore", 5);
    /** The spec's ore weights in percent, from the centre ring outwards. */
    private static final List<Map<String, Integer>> RING_WEIGHTS = List.of(
            Map.of("diamond_ore", 60, "amethyst_block", 40),
            Map.of("iron_ore", 40, "gold_ore", 30, "redstone_ore", 30),
            Map.of("coal_ore", 35, "copper_ore", 30, "iron_ore", 35));

    private static final GreyboxMap MAP = AntwarNest.build();
    private static final Voxels V = MAP.voxels();

    @Test
    void twelveBurrowsSitEvenlyOnTheCircleOfRadiusTwentySix() {
        List<Marker> spawns = MAP.markers("spawn");
        assertEquals(12, spawns.size());
        assertEquals(12, MAP.markers("core").size());
        assertEquals(2, MAP.markers("diamond").size());
        assertEquals(1, MAP.markers("center").size());
        for (int i = 0; i < 12; i++) {
            Marker spawn = spawns.get(i);
            double dx = spawn.x() - 0.5;
            double dz = spawn.z() - 0.5;
            assertEquals(26.0, Math.hypot(dx, dz), 0.5, "radius of burrow " + i);
            double off = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dz, dx)) - 30 * i) + 180, 360L) - 180;
            assertTrue(Math.abs(off) <= 3, "burrow " + i + " is " + off + " degrees off its place");
            Marker next = spawns.get((i + 1) % 12);
            double gap = Math.hypot(next.x() - spawn.x(), next.z() - spawn.z());
            assertTrue(gap >= 12.5 && gap <= 14.0, "neighbours of " + i + " are " + gap + " apart");
            int[] at = cell(spawn);
            assertTrue(Walk.standable(V, at[0], at[1], at[2]), "spawn " + i);
            double yaw = Math.toRadians(spawn.yaw());
            double towards = (Math.sin(yaw) * dx - Math.cos(yaw) * dz) / Math.hypot(dx, dz);
            assertTrue(towards > 0.999, "spawn " + i + " does not look at the middle");
        }
    }

    @Test
    void everyCoreIsAnUnchargedAnchorAgainstTheBackWall() {
        for (int i = 0; i < 12; i++) {
            int[] spawn = cell(MAP.markers("spawn").get(i));
            int[] core = cell(MAP.markers("core").get(i));
            // a charged anchor explodes when right-clicked outside the Nether
            assertEquals("minecraft:respawn_anchor[charges=0]", V.get(core[0], core[1], core[2]), "core " + i);
            int dx = core[0] - spawn[0];
            int dz = core[2] - spawn[2];
            assertEquals(2, Math.abs(dx) + Math.abs(dz), "core " + i + " is not at the end of the chamber");
            assertTrue(dx * spawn[0] + dz * spawn[2] > 0, "core " + i + " is not on the far side");
            assertFalse(open(core[0] + dx / 2, core[1], core[2] + dz / 2), "no wall behind core " + i);
            // a path is 15/16 high and would leave a gap under the anchor
            String below = id(core[0], core[1] - 1, core[2]);
            assertFalse(open(core[0], core[1] - 1, core[2]) || below.equals("dirt_path"), "core " + i + " floats");
        }
    }

    @Test
    void eachBurrowIsAChamberAndATunnelPointingAtTheMiddleAndNothingElse() {
        for (int i = 0; i < 12; i++) {
            int[] spawn = cell(MAP.markers("spawn").get(i));
            int[] core = cell(MAP.markers("core").get(i));
            int outX = (core[0] - spawn[0]) / 2;
            int outZ = (core[2] - spawn[2]) / 2;
            Set<Long> hollow = flood(spawn, AntwarNestTest::open);
            // 5x5x3 chamber minus the core, plus a 2x3 tunnel 6 long: sealed off from everything else
            assertEquals(5 * 5 * 3 - 1 + 2 * 3 * 6, hollow.size(), "burrow " + i);
            for (int x = spawn[0] - 2; x <= spawn[0] + 2; x++) {
                for (int z = spawn[2] - 2; z <= spawn[2] + 2; z++) {
                    for (int y = FLOOR; y <= FLOOR + 2; y++) {
                        boolean isCore = x == core[0] && y == core[1] && z == core[2];
                        assertEquals(!isCore, hollow.contains(Walk.key(x, y, z)), "chamber " + i);
                    }
                }
            }
            Set<Long> walked = Walk.reach(V, spawn[0], spawn[1], spawn[2]);
            for (int step = 3; step <= 8; step++) {
                List<int[]> column = new ArrayList<>();
                for (int x = spawn[0] - 10; x <= spawn[0] + 10; x++) {
                    for (int z = spawn[2] - 10; z <= spawn[2] + 10; z++) {
                        boolean along = (x - spawn[0]) * outX + (z - spawn[2]) * outZ == -step;
                        if (along && hollow.contains(Walk.key(x, FLOOR, z))) {
                            column.add(new int[]{x, z});
                            assertTrue(hollow.contains(Walk.key(x, FLOOR + 2, z)), "tunnel " + i + " is low");
                            assertTrue(walked.contains(Walk.key(x, FLOOR, z)), "tunnel " + i + " not walkable");
                        }
                    }
                }
                assertEquals(2, column.size(), "tunnel " + i + " width at step " + step);
                double x = (column.get(0)[0] + column.get(1)[0]) / 2.0;
                double z = (column.get(0)[1] + column.get(1)[1]) / 2.0;
                // distance of the tunnel's centre line from the line burrow -> middle of the mine
                double drift = Math.abs(x * spawn[2] - z * spawn[0]) / Math.hypot(spawn[0], spawn[2]);
                assertTrue(drift <= 0.6, "tunnel " + i + " drifts " + drift + " at step " + step);
                if (step == 8) {
                    for (int[] end : column) {
                        for (int y = FLOOR; y <= FLOOR + 2; y++) {
                            assertTrue(rock(end[0] - outX, y, end[1] - outZ), "tunnel " + i + " does not end in rock");
                        }
                    }
                }
            }
        }
    }

    /**
     * Past the doorway a gallery is part of the nest, earthen walls and roof over a trodden floor, up to its far
     * end: a 2x3 face of bare ring rock where the colony stops and the digging starts.
     */
    @Test
    void galleriesAreEarthenUpToAFaceOfBareRock() {
        for (int i = 0; i < 12; i++) {
            int[] spawn = cell(MAP.markers("spawn").get(i));
            int[] core = cell(MAP.markers("core").get(i));
            int outX = (core[0] - spawn[0]) / 2;
            int outZ = (core[2] - spawn[2]) / 2;
            Set<Long> hollow = flood(spawn, AntwarNestTest::open);
            int face = 0;
            for (int x = spawn[0] - 10; x <= spawn[0] + 10; x++) {
                for (int z = spawn[2] - 10; z <= spawn[2] + 10; z++) {
                    int step = -((x - spawn[0]) * outX + (z - spawn[2]) * outZ);
                    for (int y = FLOOR; y <= FLOOR + 2; y++) {
                        if (step < 4 || !hollow.contains(Walk.key(x, y, z))) {
                            continue;
                        }
                        for (int[] side : SIDES) {
                            int nx = x + side[0];
                            int ny = y + side[1];
                            int nz = z + side[2];
                            int next = -((nx - spawn[0]) * outX + (nz - spawn[2]) * outZ);
                            String id = id(nx, ny, nz);
                            String at = "gallery " + i + ": " + id + " at " + nx + " " + ny + " " + nz;
                            if (hollow.contains(Walk.key(nx, ny, nz)) || next <= 3) {
                                continue;
                            }
                            if (next == 9) {
                                assertTrue(rock(nx, ny, nz), at);
                                face++;
                            } else {
                                assertTrue(side[1] < 0 ? id.equals("dirt_path") : EARTH.contains(id), at);
                            }
                        }
                    }
                }
            }
            assertEquals(2 * 3, face, "end face of gallery " + i);
        }
    }

    @Test
    void burrowRegionsDoNotOverlap() {
        List<Marker> spawns = MAP.markers("spawn");
        for (int i = 0; i < spawns.size(); i++) {
            for (int j = i + 1; j < spawns.size(); j++) {
                double dx = Math.abs(spawns.get(i).x() - spawns.get(j).x());
                double dz = Math.abs(spawns.get(i).z() - spawns.get(j).z());
                assertTrue(dx >= 7 || dz >= 7, "7x7 regions of burrows " + i + " and " + j + " overlap");
            }
        }
    }

    /** Bedrock all round, the lid too: a shaft dug to the top never opens onto daylight. */
    @Test
    void theBedrockShellStaysClosedEvenWhenTheWholeMineIsDugOut() {
        Set<Long> dug = flood(new int[]{0, FLOOR, 0}, (x, y, z) -> {
            if (id(x, y, z).equals("bedrock")) {
                return false;
            }
            assertTrue(x >= LOW && x <= HIGH && z >= LOW && z <= HIGH && y >= BOTTOM && y <= TOP,
                    "the shell leaks at " + x + " " + y + " " + z);
            return true;
        });
        assertEquals(MINE_BLOCKS, dug.size(), "the resource region is 64x64x20");
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                assertEquals("bedrock", id(x, TOP + 1, z), "lid at " + x + " " + z);
            }
        }
    }

    /**
     * The sealed 9x9x5 hall: open everywhere but four root pillars on the diagonals, the crown of roots they carry
     * above head height, and the middle column the nodes hang in. The whole floor round the pillars is walkable.
     */
    @Test
    void theSealedHallIsNineByNineByFiveAndOpenRoundFourPillars() {
        int[] centre = cell(MAP.markers("center").get(0));
        assertEquals(List.of(0, FLOOR, 0), List.of(centre[0], centre[1], centre[2]));
        assertEquals(centre[0] + 0.5, MAP.arena().spawnX());
        Set<Long> hollow = flood(centre, AntwarNestTest::open);
        Set<Long> walked = Walk.reach(V, centre[0], centre[1], centre[2]);
        int open = 0;
        for (int x = -HALL; x <= HALL; x++) {
            for (int z = -HALL; z <= HALL; z++) {
                boolean pillar = Math.abs(x) == 2 && Math.abs(z) == 2;
                assertEquals(!pillar, walked.contains(Walk.key(x, FLOOR, z)), "floor " + x + " " + z);
                for (int y = FLOOR; y <= FLOOR + 4; y++) {
                    boolean crown = y == FLOOR + 4 && Math.abs(x) == Math.abs(z) && Math.abs(x) <= 2;
                    boolean nodes = x == 0 && z == 0 && y >= FLOOR + 2;
                    boolean solid = pillar || crown || nodes;
                    assertEquals(!solid, hollow.contains(Walk.key(x, y, z)), x + " " + y + " " + z);
                    open += solid ? 0 : 1;
                }
            }
        }
        // nothing beyond the box: the hall stays sealed until somebody digs in
        assertEquals(open, hollow.size());
        for (Marker node : MAP.markers("diamond")) {
            int[] at = cell(node);
            assertEquals("diamond_ore", id(at[0], at[1], at[2]));
            // the middle column: the same distance from every burrow
            assertEquals(0, at[0]);
            assertEquals(0, at[2]);
            assertTrue(at[1] - (FLOOR + 1.62) <= 4.5, "node out of reach from the floor");
        }
    }

    @Test
    void oreIsAboutSixPercentOfTheMine() {
        double share = (double) ores().size() / MINE_BLOCKS;
        assertEquals(0.06, share, 0.002);
    }

    @Test
    void everyOreLiesInItsRingAtTheConfiguredWeights() {
        List<Map<String, Integer>> counts = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>());
        for (int[] ore : ores()) {
            double d = Math.hypot(ore[0], ore[2]);
            assertTrue(d < 32, "ore in a corner at " + ore[0] + " " + ore[1] + " " + ore[2]);
            int ring = d < 10 ? 0 : d < 20 ? 1 : 2;
            String id = id(ore[0], ore[1], ore[2]);
            assertTrue(RING_WEIGHTS.get(ring).containsKey(id), id + " in ring " + ring);
            counts.get(ring).merge(id, 1, Integer::sum);
        }
        for (int ring = 0; ring < 3; ring++) {
            int total = counts.get(ring).values().stream().mapToInt(Integer::intValue).sum();
            for (Map.Entry<String, Integer> weight : RING_WEIGHTS.get(ring).entrySet()) {
                double share = 100.0 * counts.get(ring).getOrDefault(weight.getKey(), 0) / total;
                assertEquals(weight.getValue(), share, 2.0, weight.getKey() + " share of ring " + ring);
            }
        }
    }

    @Test
    void veinsHoldTwoToFiveBlocks() {
        Set<Long> seen = new HashSet<>();
        for (int[] ore : ores()) {
            if (seen.contains(Walk.key(ore[0], ore[1], ore[2]))) {
                continue;
            }
            String id = id(ore[0], ore[1], ore[2]);
            Set<Long> vein = flood(ore, (x, y, z) -> id(x, y, z).equals(id));
            seen.addAll(vein);
            assertTrue(vein.size() >= 2 && vein.size() <= 5,
                    id + " vein of " + vein.size() + " at " + ore[0] + " " + ore[1] + " " + ore[2]);
        }
    }

    @Test
    void noOreShowsBeforeAnyoneDigsExceptTheNodes() {
        for (int[] ore : ores()) {
            if (ore[0] == 0 && ore[2] == 0 && (ore[1] == FLOOR + 2 || ore[1] == FLOOR + 3)) {
                continue;
            }
            for (int[] side : SIDES) {
                assertFalse(open(ore[0] + side[0], ore[1] + side[1], ore[2] + side[2]),
                        "exposed ore at " + ore[0] + " " + ore[1] + " " + ore[2]);
            }
        }
    }

    /**
     * The game regrows a mined ore in rock of the same ring, and a digger reads the ring off the walls: every rock
     * block is the one of its ring. The granite seams fill exactly their rows of ring rock.
     */
    @Test
    void theRockNamesItsRingAndTheSeamsRunLevel() {
        List<Integer> seams = Arrays.stream(AntwarNest.SEAMS).boxed().toList();
        int seam = 0;
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                int d = x * x + z * z;
                int ring = d < 100 ? 0 : d < 400 ? 1 : d < 1024 ? 2 : -1;
                for (int y = BOTTOM; y <= TOP; y++) {
                    String id = id(x, y, z);
                    String at = id + " at " + x + " " + y + " " + z;
                    if (rock(x, y, z)) {
                        assertTrue(ring >= 0 && RING_ROCK.get(ring).contains(id), at);
                        assertFalse(seams.contains(y), at + " in a seam row");
                    } else if (id.equals("cobbled_deepslate")) {
                        assertEquals(-1, ring, at);
                    } else if (id.equals("granite")) {
                        assertTrue(seams.contains(y) && ring >= 0, at);
                        seam++;
                    }
                }
            }
        }
        assertTrue(seam > 2 * 0.8 * Math.PI * 32 * 32, "seams with gaps: " + seam);
    }

    @Test
    void theMineRepeatsEveryQuarterTurnAboutTheMiddleBlock() {
        for (int x = LOW + 1; x <= HIGH; x++) {
            for (int z = LOW + 1; z <= HIGH; z++) {
                for (int y = BOTTOM; y <= TOP; y++) {
                    assertEquals(untinted(id(x, y, z)), untinted(id(-z, y, x)), x + " " + y + " " + z);
                }
            }
        }
        // 64 blocks have no middle block: the one spare row and column on the low side is bare rubble
        for (int c = LOW; c <= HIGH; c++) {
            for (int y = BOTTOM; y <= TOP; y++) {
                assertEquals("cobbled_deepslate", id(LOW, y, c));
                assertEquals("cobbled_deepslate", id(c, y, LOW));
            }
        }
    }

    @Test
    void allTwelveSlicesAndHomeColumnsHoldExactlyTheSameOre() {
        List<Map<String, Integer>> slices = new ArrayList<>();
        List<Map<String, Integer>> homes = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            slices.add(new HashMap<>());
            homes.add(new HashMap<>());
        }
        for (int[] ore : ores()) {
            if (ore[0] == 0 && ore[2] == 0) {
                continue;
            }
            String id = id(ore[0], ore[1], ore[2]);
            double angle = Math.toDegrees(Math.atan2(ore[2], ore[0]));
            slices.get(Math.floorMod((int) Math.floor(angle / 30 + 0.5), 12)).merge(id, 1, Integer::sum);
            for (int i = 0; i < 12; i++) {
                int[] spawn = cell(MAP.markers("spawn").get(i));
                if (Math.pow(ore[0] - spawn[0], 2) + Math.pow(ore[2] - spawn[2], 2) <= 29) {
                    homes.get(i).merge(id, 1, Integer::sum);
                }
            }
        }
        for (int i = 1; i < 12; i++) {
            assertEquals(slices.get(0), slices.get(i), "30 degree slice " + i);
            assertEquals(homes.get(0), homes.get(i), "ore around burrow " + i);
        }
        assertTrue(homes.get(0).values().stream().mapToInt(Integer::intValue).sum() >= 100, "bare surroundings");
    }

    /**
     * Beyond the identical home columns the slices are turned copies, rounded to blocks. Tolerance between any two
     * burrows, over everything within a horizontal radius: 10 blocks of one ore type and 4% of the ore value.
     */
    @Test
    void oreWithinReachOfEveryBurrowIsBalanced() {
        balanced(10, 10, 0.04);
        balanced(16, 15, 0.04);
    }

    private static void balanced(int radius, int blocks, double value) {
        List<Map<String, Integer>> near = new ArrayList<>();
        for (Marker spawn : MAP.markers("spawn")) {
            Map<String, Integer> counts = new HashMap<>();
            for (int[] ore : ores()) {
                if (Math.hypot(ore[0] + 0.5 - spawn.x(), ore[2] + 0.5 - spawn.z()) <= radius) {
                    counts.merge(id(ore[0], ore[1], ore[2]), 1, Integer::sum);
                }
            }
            near.add(counts);
        }
        for (String ore : ORE_VALUE.keySet()) {
            int min = near.stream().mapToInt(c -> c.getOrDefault(ore, 0)).min().orElseThrow();
            int max = near.stream().mapToInt(c -> c.getOrDefault(ore, 0)).max().orElseThrow();
            assertTrue(max - min <= blocks, ore + " within " + radius + ": " + min + " to " + max);
        }
        List<Integer> totals = near.stream()
                .map(c -> c.entrySet().stream().mapToInt(e -> e.getValue() * ORE_VALUE.get(e.getKey())).sum())
                .toList();
        int min = totals.stream().mapToInt(Integer::intValue).min().orElseThrow();
        int max = totals.stream().mapToInt(Integer::intValue).max().orElseThrow();
        assertTrue(max - min <= value * min, "ore value within " + radius + ": " + min + " to " + max);
    }

    /**
     * In a solid mine distance is blocks broken. Between any two burrows: the same number to the cavern (within 1),
     * within 2 to each of the two nearest rival cores and to the first block of every ore, and within 6% of the ore
     * value in reach of 20 and of 30 broken blocks.
     */
    @Test
    void everyBurrowBreaksAboutAsManyBlocksForTheSameThings() {
        List<int[]> ores = ores();
        List<Integer> cavern = new ArrayList<>();
        List<Integer> nearest = new ArrayList<>();
        List<Integer> second = new ArrayList<>();
        List<Integer> near = new ArrayList<>();
        List<Integer> far = new ArrayList<>();
        Map<String, List<Integer>> first = new HashMap<>();
        for (int i = 0; i < 12; i++) {
            Map<Long, Integer> broken = dig(cell(MAP.markers("spawn").get(i)), 30);
            int toCavern = Integer.MAX_VALUE;
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    toCavern = Math.min(toCavern, broken.getOrDefault(Walk.key(x, FLOOR, z), Integer.MAX_VALUE));
                }
            }
            cavern.add(toCavern);
            List<Integer> rivals = new ArrayList<>();
            for (int j = 0; j < 12; j++) {
                if (j != i) {
                    int[] core = cell(MAP.markers("core").get(j));
                    rivals.add(beside(broken, core, SIDES[0], SIDES[1], SIDES[4], SIDES[5]));
                }
            }
            rivals.sort(null);
            nearest.add(rivals.get(0));
            second.add(rivals.get(1));
            Map<String, Integer> cheapest = new HashMap<>();
            int in20 = 0;
            int in30 = 0;
            for (int[] ore : ores) {
                String id = id(ore[0], ore[1], ore[2]);
                // beside it, with it at head height, or right over the head
                int cost = beside(broken, ore, SIDES[0], SIDES[1], SIDES[4], SIDES[5], SIDES[3], new int[]{0, -2, 0});
                cheapest.merge(id, cost, Math::min);
                in20 += cost <= 20 ? ORE_VALUE.get(id) : 0;
                in30 += cost <= 30 ? ORE_VALUE.get(id) : 0;
            }
            near.add(in20);
            far.add(in30);
            cheapest.forEach((id, cost) -> first.computeIfAbsent(id, key -> new ArrayList<>()).add(cost));
        }
        assertTrue(spread(cavern) <= 1, "to the cavern " + cavern);
        assertTrue(spread(nearest) <= 2, "to the nearest rival " + nearest);
        assertTrue(spread(second) <= 2, "to the second rival " + second);
        first.forEach((id, costs) -> assertTrue(spread(costs) <= 2, "to the first " + id + " " + costs));
        assertTrue(spread(near) <= 0.06 * Collections.min(near), "ore value in reach of 20 " + near);
        assertTrue(spread(far) <= 0.06 * Collections.min(far), "ore value in reach of 30 " + far);
    }

    private static int spread(List<Integer> values) {
        return Collections.max(values) - Collections.min(values);
    }

    /** Cheapest cost of a feet cell at one of the offsets from {@code block}. */
    private static int beside(Map<Long, Integer> broken, int[] block, int[]... offsets) {
        int best = Integer.MAX_VALUE;
        for (int[] o : offsets) {
            long at = Walk.key(block[0] + o[0], block[1] + o[1], block[2] + o[2]);
            best = Math.min(best, broken.getOrDefault(at, Integer.MAX_VALUE));
        }
        return best;
    }

    /** Fewest blocks broken (feet and head) to get a player's feet to each cell, up to {@code budget}. */
    private static Map<Long, Integer> dig(int[] from, int budget) {
        Map<Long, Integer> broken = new HashMap<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>(Comparator.comparingInt(c -> c[3]));
        broken.put(Walk.key(from[0], from[1], from[2]), 0);
        queue.add(new int[]{from[0], from[1], from[2], 0});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (at[3] > broken.get(Walk.key(at[0], at[1], at[2]))) {
                continue;
            }
            for (int[] side : SIDES) {
                int x = at[0] + side[0];
                int y = at[1] + side[1];
                int z = at[2] + side[2];
                if (x < LOW || x > HIGH || z < LOW || z > HIGH || y < BOTTOM || y >= TOP) {
                    continue;
                }
                int cost = at[3] + (open(x, y, z) ? 0 : 1) + (open(x, y + 1, z) ? 0 : 1);
                if (cost <= budget && cost < broken.getOrDefault(Walk.key(x, y, z), Integer.MAX_VALUE)) {
                    broken.put(Walk.key(x, y, z), cost);
                    queue.add(new int[]{x, y, z, cost});
                }
            }
        }
        return broken;
    }

    @Test
    void hangingRootsHaveTheBlockTheyHangOn() {
        int[] found = new int[1];
        V.forEach((x, y, z, state) -> {
            if (state.equals("minecraft:hanging_roots")) {
                found[0]++;
                assertFalse(open(x, y + 1, z), "roots in the air at " + x + " " + y + " " + z);
            }
        });
        // four per burrow and eight in the hall
        assertEquals(12 * 4 + 8, found[0]);
    }

    /**
     * Twelve colonies, twelve colours: a burrow shows only its own, in a band all round its walls at eye level, and
     * none is an earth tone that would vanish against the rooted dirt.
     */
    @Test
    void everyColonyShowsItsOwnBrightColourAllRound() {
        Set<String> colours = new HashSet<>();
        for (int i = 0; i < 12; i++) {
            String colour = colony(i);
            int[] at = cell(MAP.markers("spawn").get(i));
            Set<String> own = new HashSet<>();
            int band = 0;
            for (int x = at[0] - 3; x <= at[0] + 3; x++) {
                for (int z = at[2] - 3; z <= at[2] + 3; z++) {
                    for (int y = FLOOR - 1; y <= FLOOR + 3; y++) {
                        String dye = dye(id(x, y, z));
                        if (dye != null) {
                            own.add(dye);
                        }
                    }
                    boolean wall = Math.max(Math.abs(x - at[0]), Math.abs(z - at[2])) == 3;
                    boolean seen = false;
                    for (int[] side : SIDES) {
                        int nx = x + side[0];
                        int nz = z + side[2];
                        seen |= side[1] == 0 && Math.max(Math.abs(nx - at[0]), Math.abs(nz - at[2])) <= 2
                                && open(nx, FLOOR + 1, nz);
                    }
                    if (wall && seen && !open(x, FLOOR + 1, z)) {
                        assertEquals(colour, dye(id(x, FLOOR + 1, z)), "band of burrow " + i + " at " + x + " " + z);
                        band++;
                    }
                }
            }
            assertEquals(Set.of(colour), own, "colours in burrow " + i);
            // four walls of five, less the doorway
            assertEquals(4 * 5 - 2, band, "band of burrow " + i);
            colours.add(colour);
        }
        assertEquals(12, colours.size());
        assertTrue(Collections.disjoint(colours, Set.of("brown", "black", "gray", "light_gray")), colours.toString());
    }

    /**
     * The hall is the compass of the mine: each colony's crest hangs under a strip of its colour where the line from
     * the middle to that burrow meets the wall. Its diggers break in right there, through plain earth under the
     * banner, so the banner is still standing after they arrive.
     */
    @Test
    void theHallBannersPointAtTheirColonies() {
        for (int i = 0; i < 12; i++) {
            String colour = colony(i);
            Marker spawn = MAP.markers("spawn").get(i);
            double bearing = Math.toDegrees(Math.atan2(spawn.z() - 0.5, spawn.x() - 0.5));
            List<int[]> crests = new ArrayList<>();
            for (int x = -HALL - 1; x <= HALL + 1; x++) {
                for (int z = -HALL - 1; z <= HALL + 1; z++) {
                    if (id(x, FLOOR + 2, z).equals(colour + "_glazed_terracotta")) {
                        crests.add(new int[]{x, z});
                    }
                }
            }
            assertEquals(1, crests.size(), "crests of colony " + i + " in the hall");
            int x = crests.get(0)[0];
            int z = crests.get(0)[1];
            assertEquals(HALL + 1, Math.max(Math.abs(x), Math.abs(z)), "crest of colony " + i + " is not in the wall");
            double off = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(z, x)) - bearing) + 180, 360L) - 180;
            assertTrue(Math.abs(off) <= 3, "banner of colony " + i + " is " + off + " degrees off its burrow");
            int inX = Math.abs(x) == HALL + 1 ? -Integer.signum(x) : 0;
            int inZ = inX == 0 ? -Integer.signum(z) : 0;
            assertTrue(open(x + inX, FLOOR + 2, z + inZ), "banner of colony " + i + " faces no hall");
            for (int y = FLOOR + 3; y <= FLOOR + 4; y++) {
                assertEquals(colour + "_concrete", id(x, y, z), "banner of colony " + i);
            }
            for (int y = FLOOR; y <= FLOOR + 1; y++) {
                assertTrue(EARTH.contains(id(x, y, z)), "colony " + i + " digs in through its own banner");
            }
        }
    }

    @Test
    void theArenaBoxIsTheShellAndHoldsEveryMarker() {
        var arena = MAP.arena();
        assertEquals(AntwarNest.TEMPLATE, MAP.template());
        assertEquals(List.of(LOW - 1, BOTTOM - 1, LOW - 1, HIGH + 1, TOP + 1, HIGH + 1),
                List.of(arena.minX(), arena.minY(), arena.minZ(), arena.maxX(), arena.maxY(), arena.maxZ()));
        for (Marker m : MAP.markers()) {
            assertTrue(m.x() > LOW && m.x() < HIGH && m.y() >= BOTTOM && m.y() <= TOP && m.z() > LOW
                    && m.z() < HIGH, m.kind());
        }
        assertTrue(V.count() < 150_000, "too heavy to clone: " + V.count());
    }

    private static int[] cell(Marker m) {
        return new int[]{(int) Math.floor(m.x()), (int) m.y(), (int) Math.floor(m.z())};
    }

    /** Block id without namespace and state. */
    private static String id(int x, int y, int z) {
        String state = V.get(x, y, z);
        int bracket = state.indexOf('[');
        return state.substring("minecraft:".length(), bracket < 0 ? state.length() : bracket);
    }

    /** Air and the plants a player walks and sees through. */
    private static boolean open(int x, int y, int z) {
        String id = id(x, y, z);
        return id.equals("air") || id.equals("hanging_roots");
    }

    private static boolean rock(int x, int y, int z) {
        String id = id(x, y, z);
        return RING_ROCK.stream().anyMatch(ring -> ring.contains(id));
    }

    private static String untinted(String id) {
        String dye = dye(id);
        return dye == null ? id : id.substring(dye.length() + 1);
    }

    /** The colour of a colony block, null for anything else. */
    private static String dye(String id) {
        for (String kind : List.of("_glazed_terracotta", "_concrete")) {
            if (id.endsWith(kind)) {
                return id.substring(0, id.length() - kind.length());
            }
        }
        return null;
    }

    /** Colour of burrow {@code i}: its crest on the back wall, just over the anchor. */
    private static String colony(int i) {
        int[] spawn = cell(MAP.markers("spawn").get(i));
        int[] core = cell(MAP.markers("core").get(i));
        String crest = id(core[0] + (core[0] - spawn[0]) / 2, FLOOR + 1, core[2] + (core[2] - spawn[2]) / 2);
        assertTrue(crest.endsWith("_glazed_terracotta"), "no crest behind core " + i + ": " + crest);
        return dye(crest);
    }

    private static List<int[]> ores() {
        List<int[]> ores = new ArrayList<>();
        for (int x = LOW; x <= HIGH; x++) {
            for (int y = BOTTOM; y <= TOP; y++) {
                for (int z = LOW; z <= HIGH; z++) {
                    if (ORE_VALUE.containsKey(id(x, y, z))) {
                        ores.add(new int[]{x, y, z});
                    }
                }
            }
        }
        return ores;
    }

    /** Face-connected cells matching the test, starting at {@code from}. */
    private static Set<Long> flood(int[] from, CellTest passes) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen.add(Walk.key(from[0], from[1], from[2]));
        queue.add(from);
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] side : SIDES) {
                int x = at[0] + side[0];
                int y = at[1] + side[1];
                int z = at[2] + side[2];
                if (!seen.contains(Walk.key(x, y, z)) && passes.test(x, y, z)) {
                    seen.add(Walk.key(x, y, z));
                    queue.add(new int[]{x, y, z});
                }
            }
        }
        return seen;
    }

    @FunctionalInterface
    private interface CellTest {
        boolean test(int x, int y, int z);
    }
}
