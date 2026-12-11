package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkywarsCrystalIslesTest {

    private static final int GROUND = SkywarsCrystalIsles.GROUND;
    private static final int UPPER = SkywarsCrystalIsles.UPPER;
    private static final int SURFACE = GROUND - 1;
    /** Blocks a cluster or a lantern may hang from or stand on. */
    private static final Set<String> FULL = Set.of("minecraft:amethyst_block", "minecraft:sandstone",
            "minecraft:smooth_sandstone", "minecraft:cut_sandstone", "minecraft:chiseled_sandstone",
            "minecraft:polished_granite", "minecraft:terracotta", "minecraft:granite",
            "minecraft:dripstone_block");
    /** What an island body is made of, from the crust down to the keel. */
    private static final Set<String> ROCK = Set.of("minecraft:sandstone", "minecraft:terracotta",
            "minecraft:granite", "minecraft:dripstone_block");

    private final GreyboxMap map = SkywarsCrystalIsles.build();
    private final Voxels v = map.voxels();

    private record Pos(int x, int y, int z) {
        static Pos of(Marker m) {
            return new Pos((int) Math.floor(m.x()), (int) m.y(), (int) Math.floor(m.z()));
        }

        Pos below() {
            return new Pos(x, y - 1, z);
        }
    }

    private record Column(int x, int z) {
    }

    @Test
    void islandTopsKeepTheirSpecSizesAndLoseOnlyCorners() {
        // a bounding box alone would also accept a plus shape or a floor full of holes
        for (Marker spawn : map.markers("spawn")) {
            assertTop(7, 43, spawn);
        }
        for (Marker chest : map.markers("chest_satellite")) {
            assertTop(5, 21, chest);
        }
        assertTop(15, 213, map.markers("enchant").get(0));
    }

    @Test
    void playerIslandsAreSevenBySevenOverThreeOrFourLayersOfTaperedRock() {
        for (Marker spawn : map.markers("spawn")) {
            Set<Pos> island = island(Pos.of(spawn).below());
            Set<Column> above = layer(island, SURFACE);
            assertSize(7, above);
            int layers = 0;
            for (int y = SURFACE - 1; y >= v.minY(); y--) {
                Set<Column> rock = new HashSet<>();
                for (Pos p : island) {
                    if (p.y() == y && ROCK.contains(kind(p))) {
                        rock.add(new Column(p.x(), p.z()));
                    }
                }
                if (rock.isEmpty()) {
                    continue;
                }
                assertTrue(above.containsAll(rock) && rock.size() < above.size(), "not tapered at y " + y);
                above = rock;
                layers++;
            }
            assertTrue(layers >= 3 && layers <= 4, layers + " rock layers");
        }
    }

    @Test
    void eachSpawnIsAGlassCageThatOpensOntoItsOwnIslandOnly() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(8, spawns.size());
        for (Marker spawn : spawns) {
            Pos at = Pos.of(spawn);
            assertTrue(Walk.standable(v, at.x(), at.y(), at.z()), "spawn " + at);
            assertEquals(Set.of(Walk.key(at.x(), at.y(), at.z())), Walk.reach(v, at.x(), at.y(), at.z()),
                    "not caged " + at);
            double toX = 0.5 - spawn.x();
            double toZ = 0.5 - spawn.z();
            double facing = (-Math.sin(Math.toRadians(spawn.yaw())) * toX + Math.cos(Math.toRadians(spawn.yaw())) * toZ)
                    / Math.hypot(toX, toZ);
            assertTrue(facing > 0.999, "spawn does not face the middle " + at);
        }
        openCages();
        for (Marker spawn : spawns) {
            Pos at = Pos.of(spawn);
            Set<Column> own = footprint(island(at.below()));
            // with sprint jumps allowed, nothing outside the own island may be reached without bridging
            Set<Long> reach = Walk.reach(v, at.x(), at.y(), at.z(), 3);
            int onIsland = 0;
            for (Column c : own) {
                for (int y = GROUND - 4; y <= GROUND + 6; y++) {
                    if (reach.contains(Walk.key(c.x(), y, c.z()))) {
                        onIsland++;
                    }
                }
            }
            assertEquals(reach.size(), onIsland, "left the island from " + at);
            assertTrue(onIsland >= 30, "only " + onIsland + " cells free on the island at " + at);
        }
    }

    @Test
    void gapsStayWithinOneBlockOfTheSpec() {
        List<Set<Column>> players = footprints("spawn");
        List<Set<Column>> satellites = footprints("chest_satellite");
        Set<Column> center = center();
        assertEquals(4, satellites.size());
        for (Marker spawn : map.markers("spawn")) {
            double radius = Math.hypot(spawn.x() - 0.5, spawn.z() - 0.5);
            assertTrue(Math.abs(radius - 28.0) <= 1.0, "player ring radius " + radius);
        }
        for (Marker chest : map.markers("chest_satellite")) {
            double radius = Math.hypot(chest.x() - 0.5, chest.z() - 0.5);
            assertTrue(Math.abs(radius - 16.0) <= 1.0, "satellite ring radius " + radius);
        }
        for (Set<Column> player : players) {
            // spec: island to satellite 8-9
            double toSatellite = satellites.stream().mapToDouble(s -> gap(player, s)).min().orElseThrow();
            assertTrue(toSatellite >= 7.0 && toSatellite <= 10.0, "island to satellite " + toSatellite);
            // spec: island to each neighbour on the ring 13-14
            double[] others = players.stream().filter(o -> o != player).mapToDouble(o -> gap(player, o)).sorted()
                    .toArray();
            for (int i = 0; i < 2; i++) {
                assertTrue(others[i] >= 12.0 && others[i] <= 15.0, "island to neighbour " + others[i]);
            }
        }
        for (Set<Column> satellite : satellites) {
            assertSize(5, satellite);
            // spec: satellite to centre 6
            double toCenter = gap(satellite, center);
            assertTrue(toCenter >= 5.0 && toCenter <= 7.0, "satellite to centre " + toCenter);
        }
    }

    @Test
    void everyPlayerIslandHasTheSameDistancesAndSharesASatelliteWithOneOther() {
        List<Set<Column>> players = footprints("spawn");
        List<Set<Column>> satellites = footprints("chest_satellite");
        Set<Column> center = center();
        List<Marker> spawns = map.markers("spawn");
        Map<Integer, Integer> users = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < spawns.size(); i++) {
            Set<Column> player = players.get(i);
            int mine = 0;
            for (int s = 1; s < satellites.size(); s++) {
                if (gap(player, satellites.get(s)) < gap(player, satellites.get(mine))) {
                    mine = s;
                }
            }
            users.merge(mine, 1, Integer::sum);
            double[] neighbours = players.stream().filter(o -> o != player).mapToDouble(o -> gap(player, o)).sorted()
                    .limit(2).toArray();
            seen.add(String.format("satellite %.4f/%.4f centre %.4f t2 %.4f t3 %.4f neighbours %.4f %.4f",
                    gap(player, satellites.get(mine)),
                    distance(spawns.get(i), map.markers("chest_satellite").get(mine)),
                    gap(player, center),
                    nearest(spawns.get(i), "chest_t2"),
                    nearest(spawns.get(i), "chest_t3"),
                    neighbours[0], neighbours[1]));
        }
        assertEquals(1, seen.size(), () -> "islands differ: " + seen);
        assertEquals(Map.of(0, 2, 1, 2, 2, 2, 3, 2), users);
    }

    @Test
    void theMapIsTheSameUnderEveryTurnAndMirror() {
        // whole states, so a chest, stair or crystal facing the wrong way on one island is caught as well; only a
        // block on a diagonal, like a tier 2 chest, cannot face along it, so there the block alone has to match
        v.forEach((x, y, z, state) -> {
            if (Math.abs(x) == Math.abs(z)) {
                String here = kind(new Pos(x, y, z));
                assertEquals(here, kind(new Pos(-z, y, x)), "turned: " + x + " " + y + " " + z);
                assertEquals(here, kind(new Pos(x, y, -z)), "mirrored: " + x + " " + y + " " + z);
                return;
            }
            assertEquals(moved(state, false), v.get(-z, y, x), "turned: " + x + " " + y + " " + z);
            assertEquals(moved(state, true), v.get(x, y, -z), "mirrored: " + x + " " + y + " " + z);
        });
    }

    @Test
    void chestsAndTheTableStandWhereTheMarkersSay() {
        assertEquals(8, map.markers("chest").size());
        assertEquals(4, map.markers("chest_satellite").size());
        assertEquals(4, map.markers("chest_t2").size());
        assertEquals(1, map.markers("chest_t3").size());
        assertEquals(1, map.markers("enchant").size());
        Set<Pos> marked = new HashSet<>();
        for (String type : List.of("chest", "chest_satellite", "chest_t2", "chest_t3")) {
            for (Marker m : map.markers(type)) {
                assertEquals("minecraft:chest", kind(Pos.of(m)), type + " " + Pos.of(m));
                marked.add(Pos.of(m));
            }
        }
        Set<Pos> placed = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (state.startsWith("minecraft:chest")) {
                placed.add(new Pos(x, y, z));
            }
        });
        assertEquals(marked, placed, "a chest without a marker would never be filled");
        assertEquals("minecraft:enchanting_table", kind(Pos.of(map.markers("enchant").get(0))));
        for (int i = 0; i < 8; i++) {
            Set<Pos> island = island(Pos.of(map.markers("spawn").get(i)).below());
            assertTrue(island.contains(Pos.of(map.markers("chest").get(i))), "chest " + i + " is not on its island");
        }
        Set<Pos> middle = island(Pos.of(map.markers("enchant").get(0)).below());
        for (Marker m : map.markers("chest_t2")) {
            assertTrue(middle.contains(Pos.of(m)) && m.y() == GROUND, "tier 2 chest off the centre ground");
        }
        assertTrue(middle.contains(Pos.of(map.markers("chest_t3").get(0))));
        assertTrue(map.markers("chest_t3").get(0).y() > UPPER, "tier 3 chest is not up on the platform");
    }

    @Test
    void everyChestOpensFromSomewhereAPlayerCanStand() {
        openCages();
        for (String type : List.of("chest", "chest_satellite", "chest_t2", "chest_t3")) {
            for (Marker chest : map.markers(type)) {
                Pos at = Pos.of(chest);
                String lid = kind(new Pos(at.x(), at.y() + 1, at.z()));
                assertTrue(lid.equals(Voxels.AIR) || lid.equals("minecraft:iron_chain"), "lid blocked by " + lid);
            }
        }
        for (int i = 0; i < 8; i++) {
            Pos spawn = Pos.of(map.markers("spawn").get(i));
            Set<Long> reach = Walk.reach(v, spawn.x(), spawn.y(), spawn.z());
            assertTrue(inReach(reach, map.markers("chest").get(i)), "island chest " + i);
        }
        for (Marker chest : map.markers("chest_satellite")) {
            Pos at = Pos.of(chest);
            for (Facing side : Facing.values()) {
                assertTrue(Walk.standable(v, at.x() + side.dx(), at.y(), at.z() + side.dz()), "satellite " + at);
            }
        }
        Set<Long> middle = fromArenaSpawn();
        for (Marker chest : map.markers("chest_t2")) {
            assertTrue(inReach(middle, chest), "tier 2 " + Pos.of(chest));
        }
        assertTrue(inReach(middle, map.markers("chest_t3").get(0)), "tier 3");
    }

    @Test
    void theUpperPlatformIsFourUpReachableAndAllEightShelvesPowerTheTable() {
        Pos table = Pos.of(map.markers("enchant").get(0));
        assertEquals(GROUND + 4, table.y());
        Set<Long> reach = fromArenaSpawn();
        for (Facing side : Facing.values()) {
            assertTrue(reach.contains(Walk.key(table.x() + side.dx(), table.y(), table.z() + side.dz())),
                    "cannot stand " + side + " of the table");
        }
        // stairs must climb towards the middle, otherwise every step needs a jump
        v.forEach((x, y, z, state) -> {
            if (state.startsWith("minecraft:smooth_sandstone_stairs")) {
                Facing up = Math.abs(x) > Math.abs(z)
                        ? (x > 0 ? Facing.WEST : Facing.EAST)
                        : (z > 0 ? Facing.NORTH : Facing.SOUTH);
                assertTrue(state.contains("facing=" + up.id()), state + " at " + x + " " + y + " " + z);
            }
        });
        // vanilla rule: a shelf two out, level or one up, with air in the cell halfway to it
        int powering = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == 2
                            && kind(new Pos(table.x() + dx, table.y() + dy, table.z() + dz)).equals("minecraft:bookshelf")
                            && v.isAir(table.x() + dx / 2, table.y() + dy, table.z() + dz / 2)) {
                        powering++;
                    }
                }
            }
        }
        assertEquals(8, powering);
        int[] shelves = {0};
        v.forEach((x, y, z, state) -> shelves[0] += state.equals("minecraft:bookshelf") ? 1 : 0);
        assertEquals(8, shelves[0]);
    }

    @Test
    void theGeodesStayBeyondTheBorderAndNothingInsidePassesTheHeightCap() {
        MinigameArenaSpec arena = map.arena();
        assertEquals(List.of(-48, 40, -48, 48, 160, 48), List.of(arena.minX(), arena.minY(), arena.minZ(),
                arena.maxX(), arena.maxY(), arena.maxZ()));
        int[] lowest = {Integer.MAX_VALUE};
        int[] beyond = {0};
        v.forEach((x, y, z, state) -> {
            // a 96 wide border ends at 47 or 48 whether it is centred on the middle block or on its corner,
            // and beyond it nobody can build or break, so what stands out there is only a backdrop
            int out = Math.max(Math.abs(x), Math.abs(z));
            assertTrue(out <= 47 || out >= 50, "on the border: " + x + " " + y + " " + z);
            assertTrue(out >= 50 || y <= GROUND + 18, "above the height cap: " + x + " " + y + " " + z);
            beyond[0] += out >= 50 ? 1 : 0;
            lowest[0] = Math.min(lowest[0], y);
        });
        assertTrue(beyond[0] > 0, "no backdrop");
        // the kill plane sits 10 under the lowest island; below the box a falling player would be held, not killed
        assertTrue(lowest[0] - 10 >= arena.minY(), "lowest block " + lowest[0]);
    }

    @Test
    void bridgeLanesStayOpen() {
        // nothing an island carries may stand in the straight lines players bridge along: no free step, no wall
        List<Marker> spawns = map.markers("spawn");
        List<Marker> satellites = map.markers("chest_satellite");
        Marker middle = map.markers("enchant").get(0);
        for (Marker spawn : spawns) {
            assertLaneOpen(spawn, middle);
            assertLaneOpen(spawn, satellites.stream().min(Comparator.comparingDouble(s -> distance(spawn, s)))
                    .orElseThrow());
            spawns.stream().filter(o -> o != spawn).sorted(Comparator.comparingDouble(o -> distance(spawn, o)))
                    .limit(2).forEach(o -> assertLaneOpen(spawn, o));
        }
        for (Marker satellite : satellites) {
            assertLaneOpen(satellite, middle);
        }
    }

    @Test
    void everyCrystalGrowsOnAFullBlock() {
        // the template is written without physics: an unsupported cluster would pop off at the first update
        Set<String> seen = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (state.startsWith("minecraft:amethyst_cluster")) {
                String facing = state.substring(state.indexOf("facing=") + 7).split("[],]")[0];
                seen.add(facing);
                int[] out = switch (facing) {
                    case "up" -> new int[] {0, 1, 0};
                    case "down" -> new int[] {0, -1, 0};
                    default -> {
                        Facing side = Facing.valueOf(facing.toUpperCase(Locale.ROOT));
                        yield new int[] {side.dx(), 0, side.dz()};
                    }
                };
                Pos support = new Pos(x - out[0], y - out[1], z - out[2]);
                assertTrue(FULL.contains(kind(support)),
                        state + " at " + x + " " + y + " " + z + " on " + kind(support));
            }
        });
        assertEquals(6, seen.size(), "the roots break out on every side: " + seen);
    }

    @Test
    void everyLanternHangsFromOrStandsOnSomethingThatHoldsIt() {
        int[] lanterns = {0};
        v.forEach((x, y, z, state) -> {
            if (state.startsWith("minecraft:lantern")) {
                boolean hanging = state.contains("hanging=true");
                String holder = kind(new Pos(x, hanging ? y + 1 : y - 1, z));
                String thin = hanging ? "minecraft:iron_chain" : "minecraft:sandstone_wall";
                assertTrue(FULL.contains(holder) || holder.equals(thin),
                        state + " at " + x + " " + y + " " + z + " on " + holder);
                lanterns[0]++;
            }
        });
        assertEquals(12, lanterns[0]);
    }

    @Test
    void sceneryNeverBecomesAStepBetweenIslands() {
        Set<Pos> played = new HashSet<>(island(Pos.of(map.markers("enchant").get(0)).below()));
        for (Marker m : map.markers("spawn")) {
            played.addAll(island(Pos.of(m).below()));
        }
        for (Marker m : map.markers("chest_satellite")) {
            played.addAll(island(Pos.of(m).below()));
        }
        Set<Column> ground = footprint(played);
        Set<Column> scenery = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (!played.contains(new Pos(x, y, z))) {
                scenery.add(new Column(x, z));
            }
        });
        double nearest = gap(scenery, ground);
        assertTrue(nearest >= 10.0, "scenery " + nearest + " from an island");
    }

    /** Every cell a straight bridge between two islands passes, from the bridge row to head height, is air. */
    private void assertLaneOpen(Marker from, Marker to) {
        Set<Column> ends = new HashSet<>(footprint(island(Pos.of(from).below())));
        ends.addAll(footprint(island(Pos.of(to).below())));
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            int x = (int) Math.floor(from.x() + (to.x() - from.x()) * t);
            int z = (int) Math.floor(from.z() + (to.z() - from.z()) * t);
            if (ends.contains(new Column(x, z))) {
                continue;
            }
            for (int y = SURFACE; y <= GROUND + 1; y++) {
                assertTrue(v.isAir(x, y, z), "lane " + Pos.of(from) + " to " + Pos.of(to) + " blocked at "
                        + x + " " + y + " " + z + " by " + v.get(x, y, z));
            }
        }
    }

    /** The state as it is after the whole map is turned a quarter clockwise, or mirrored north to south. */
    private static String moved(String state, boolean mirrored) {
        for (Facing side : Facing.values()) {
            String from = "facing=" + side.id();
            if (state.contains(from)) {
                Facing to = mirrored ? (side.dz() == 0 ? side : side.opposite()) : side.turn(1);
                return state.replace(from, "facing=" + to.id());
            }
        }
        return state;
    }

    /** Removes what the game removes at GO, checking that it really is glass. */
    private void openCages() {
        for (Marker spawn : map.markers("spawn")) {
            Pos at = Pos.of(spawn);
            List<Pos> cage = new ArrayList<>();
            for (Facing side : Facing.values()) {
                cage.add(new Pos(at.x() + side.dx(), at.y(), at.z() + side.dz()));
                cage.add(new Pos(at.x() + side.dx(), at.y() + 1, at.z() + side.dz()));
            }
            cage.add(new Pos(at.x(), at.y() + 2, at.z()));
            for (Pos p : cage) {
                assertTrue(kind(p).endsWith("glass"), "cage block " + p + " is " + kind(p));
                v.set(p.x(), p.y(), p.z(), Voxels.AIR);
            }
        }
    }

    private Set<Long> fromArenaSpawn() {
        MinigameArenaSpec arena = map.arena();
        return Walk.reach(v, (int) Math.floor(arena.spawnX()), (int) arena.spawnY(), (int) Math.floor(arena.spawnZ()));
    }

    /** Whether some reached cell sees the chest within the 4.5 block interaction range. */
    private boolean inReach(Set<Long> reach, Marker chest) {
        Pos at = Pos.of(chest);
        for (int x = at.x() - 4; x <= at.x() + 4; x++) {
            for (int y = at.y() - 6; y <= at.y() + 4; y++) {
                for (int z = at.z() - 4; z <= at.z() + 4; z++) {
                    if (reach.contains(Walk.key(x, y, z)) && sees(x + 0.5, y + 1.62, z + 0.5, at)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Whether the eye has a clear line to the middle of some uncovered face of the chest. */
    private boolean sees(double x, double y, double z, Pos chest) {
        int[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] face : faces) {
            double dx = chest.x() + 0.5 + 0.5 * face[0] - x;
            double dy = chest.y() + 0.5 + 0.5 * face[1] - y;
            double dz = chest.z() + 0.5 + 0.5 * face[2] - z;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean turnedToEye = dx * face[0] + dy * face[1] + dz * face[2] < 0;
            if (turnedToEye && length <= 4.5
                    && Walk.passable(v, chest.x() + face[0], chest.y() + face[1], chest.z() + face[2])
                    && clear(x, y, z, dx, dy, dz, chest)) {
                return true;
            }
        }
        return false;
    }

    private boolean clear(double x, double y, double z, double dx, double dy, double dz, Pos chest) {
        for (int i = 0; i < 100; i++) {
            double t = i / 100.0;
            Pos on = new Pos((int) Math.floor(x + dx * t), (int) Math.floor(y + dy * t), (int) Math.floor(z + dz * t));
            if (!on.equals(chest) && !Walk.passable(v, on.x(), on.y(), on.z())) {
                return false;
            }
        }
        return true;
    }

    /** The top of the island under a marker spans a {@code side} square and keeps at least {@code cells} of it. */
    private void assertTop(int side, int cells, Marker marker) {
        Set<Column> top = layer(island(Pos.of(marker).below()), SURFACE);
        assertSize(side, top);
        assertTrue(top.size() >= cells, "top under " + marker.kind() + " has only " + top.size() + " cells");
    }

    /** Every block joined to the start, diagonals included: one island with all it carries. */
    private Set<Pos> island(Pos start) {
        assertTrue(!v.isAir(start.x(), start.y(), start.z()), "no island at " + start);
        Set<Pos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Pos> queue = new ArrayDeque<>(Set.of(start));
        while (!queue.isEmpty()) {
            Pos at = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Pos next = new Pos(at.x() + dx, at.y() + dy, at.z() + dz);
                        if (!v.isAir(next.x(), next.y(), next.z()) && seen.add(next)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return seen;
    }

    /** Footprints of the islands under each marker of one kind, in marker order. */
    private List<Set<Column>> footprints(String type) {
        List<Set<Column>> result = new ArrayList<>();
        for (Marker m : map.markers(type)) {
            result.add(footprint(island(Pos.of(m).below())));
        }
        return result;
    }

    private Set<Column> center() {
        return footprint(island(Pos.of(map.markers("enchant").get(0)).below()));
    }

    private static Set<Column> footprint(Set<Pos> blocks) {
        Set<Column> columns = new HashSet<>();
        for (Pos p : blocks) {
            columns.add(new Column(p.x(), p.z()));
        }
        return columns;
    }

    private static Set<Column> layer(Set<Pos> blocks, int y) {
        return footprint(new HashSet<>(blocks.stream().filter(p -> p.y() == y).toList()));
    }

    private static void assertSize(int side, Set<Column> columns) {
        assertEquals(side, columns.stream().mapToInt(Column::x).max().orElseThrow()
                - columns.stream().mapToInt(Column::x).min().orElseThrow() + 1);
        assertEquals(side, columns.stream().mapToInt(Column::z).max().orElseThrow()
                - columns.stream().mapToInt(Column::z).min().orElseThrow() + 1);
    }

    /** Open distance between the nearest edges of two footprints. */
    private static double gap(Set<Column> a, Set<Column> b) {
        double best = Double.MAX_VALUE;
        for (Column p : a) {
            for (Column q : b) {
                best = Math.min(best, Math.hypot(Math.max(0, Math.abs(p.x() - q.x()) - 1),
                        Math.max(0, Math.abs(p.z() - q.z()) - 1)));
            }
        }
        return best;
    }

    private static double distance(Marker a, Marker b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    private double nearest(Marker from, String type) {
        return map.markers(type).stream().mapToDouble(m -> distance(from, m)).min().orElseThrow();
    }

    /** Block id without its state, so a turned stair or chest still matches its twin. */
    private String kind(Pos p) {
        String state = v.get(p.x(), p.y(), p.z());
        int bracket = state.indexOf('[');
        return bracket < 0 ? state : state.substring(0, bracket);
    }
}
