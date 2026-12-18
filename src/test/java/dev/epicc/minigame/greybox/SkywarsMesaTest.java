package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.skywars.SkywarsLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkywarsMesaTest {

    private static final int GROUND = SkywarsMesa.GROUND;
    private static final int LOW = SkywarsMesa.LOW;
    private static final int LEDGE = SkywarsMesa.LEDGE;
    private static final int SUMMIT = SkywarsMesa.SUMMIT;
    /** The longest bridge the crystal isles ask for: its pillars are 12 to 15 apart. */
    private static final double LONGEST_BRIDGE = 15.0;
    /** Sprint jump cannot cross this; the tests allow bots even that. */
    private static final int JUMP = 5;
    private static final Set<String> TERRACOTTA = Set.of("minecraft:red_terracotta", "minecraft:orange_terracotta",
            "minecraft:white_terracotta", "minecraft:yellow_terracotta", "minecraft:brown_terracotta");

    private final GreyboxMap map = SkywarsMesa.build();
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
    void theMarkersParseIntoALayoutWithTwelveSpawnsAndEnoughChests() {
        SkywarsLayout layout = SkywarsLayout.parse(ArenaMap.of(map)).orElseThrow();
        assertEquals(12, layout.spawns().size());
        assertTrue(layout.islandChests().size() >= layout.spawns().size());
        assertEquals(12, layout.islandChests().size());
        assertEquals(8, layout.middleChests().size());
        assertEquals(1, layout.supplyChests().size());
        assertEquals(GROUND, layout.groundY());
        assertEquals(0.5, layout.centerX(), 0.01);
        assertEquals(0.5, layout.centerZ(), 0.01);
        assertEquals("mini_skywars@mesa", map.id());
        assertEquals("mini_skywars_mesa", map.template());
        assertEquals("mini_skywars", map.id().substring(0, map.id().indexOf('@')));
        assertEquals("Cao Nguyên Đỏ", map.name());
    }

    @Test
    void everyMarkerLiesInsideTheBoxAndOnSomethingToStandOn() {
        MinigameArenaSpec arena = map.arena();
        assertTrue(arena.isValid());
        for (Marker m : map.markers()) {
            assertTrue(m.x() >= arena.minX() && m.x() <= arena.maxX() + 1 && m.z() >= arena.minZ()
                    && m.z() <= arena.maxZ() + 1 && m.y() >= arena.minY() && m.y() <= arena.maxY(), "outside " + m);
        }
        for (Marker spawn : map.markers("spawn")) {
            Pos at = Pos.of(spawn);
            assertTrue(Walk.standable(v, at.x(), at.y(), at.z()), "spawn " + at);
            assertEquals(GROUND, at.y());
        }
        int sx = (int) Math.floor(arena.spawnX());
        int sz = (int) Math.floor(arena.spawnZ());
        assertTrue(Walk.standable(v, sx, (int) arena.spawnY(), sz), "arena spawn");
        assertTrue(Walk.reach(v, sx, (int) arena.spawnY(), sz).contains(
                Walk.key(Pos.of(map.markers("enchant").get(0)).x() + 1, SUMMIT, 0)), "arena spawn does not reach the summit");
        // everything a player can reach is inside the box and at least 4 air blocks under the ceiling
        for (long cell : Walk.reach(v, sx, (int) arena.spawnY(), sz)) {
            int y = (int) (cell >> 16 & 0xFFFF);
            assertTrue(y + 4 <= arena.maxY(), "no air above " + y);
        }
        assertTrue(map.markers("fall").get(0).y() > arena.minY());
        assertTrue(map.markers("fall").get(0).y() < lowest(), "the fall height is above the lowest rock");
    }

    @Test
    void twelveSpawnsSitOnTwelveSeparatePillarsOfTheSameRoom() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        List<Set<Pos>> pillars = new ArrayList<>();
        for (Marker spawn : spawns) {
            Set<Pos> pillar = island(Pos.of(spawn).below());
            for (Set<Pos> other : pillars) {
                assertFalse(other.contains(Pos.of(spawn).below()), "two spawns share a pillar");
            }
            pillars.add(pillar);
            Set<Column> top = layer(pillar, GROUND - 1);
            // a disc about 9 by 9
            assertTrue(top.size() >= 57 && top.size() <= 80, "top of " + Pos.of(spawn) + " has " + top.size());
            // room to stand and place the chest, whatever the outline does
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    assertTrue(top.contains(new Column(Pos.of(spawn).x() + dx, Pos.of(spawn).z() + dz)),
                            "no room beside " + Pos.of(spawn));
                }
            }
        }
    }

    @Test
    void thePillarsSitOnOneRingWithinOneBlockAndFaceTheMiddle() {
        double min = Double.MAX_VALUE;
        double max = 0;
        for (Marker spawn : map.markers("spawn")) {
            double radius = Math.hypot(spawn.x() - 0.5, spawn.z() - 0.5);
            min = Math.min(min, radius);
            max = Math.max(max, radius);
            double toX = 0.5 - spawn.x();
            double toZ = 0.5 - spawn.z();
            double facing = (-Math.sin(Math.toRadians(spawn.yaw())) * toX + Math.cos(Math.toRadians(spawn.yaw())) * toZ)
                    / Math.hypot(toX, toZ);
            assertTrue(facing > 0.999, "spawn does not face the middle " + Pos.of(spawn));
        }
        assertTrue(max - min <= 1.0, "ring radii " + min + " to " + max);
        assertTrue(min >= 37.0 && max <= 39.0, "ring radii " + min + " to " + max);
        // twelve spawns a twelfth of a turn apart: the angle between neighbours is the same everywhere
        List<Double> angles = new ArrayList<>(map.markers("spawn").stream()
                .map(s -> Math.toDegrees(Math.atan2(s.z() - 0.5, s.x() - 0.5))).sorted().toList());
        for (int i = 0; i < angles.size(); i++) {
            double next = angles.get((i + 1) % angles.size()) + (i + 1 == angles.size() ? 360.0 : 0.0);
            assertEquals(30.0, next - angles.get(i), 1.5, "neighbour angle at " + i);
        }
    }

    @Test
    void eachSpawnIsAGlassCageThatOpensOntoItsOwnPillarOnly() {
        List<Marker> spawns = map.markers("spawn");
        for (Marker spawn : spawns) {
            Pos at = Pos.of(spawn);
            assertEquals(Set.of(Walk.key(at.x(), at.y(), at.z())), Walk.reach(v, at.x(), at.y(), at.z()),
                    "not caged " + at);
        }
        openCages();
        for (Marker spawn : spawns) {
            Pos at = Pos.of(spawn);
            Set<Column> own = footprint(island(at.below()));
            // with sprint jumps allowed, nothing outside the own pillar may be reached without bridging
            Set<Long> reach = Walk.reach(v, at.x(), at.y(), at.z(), JUMP);
            int onPillar = 0;
            for (Column c : own) {
                for (int y = GROUND - 4; y <= GROUND + 6; y++) {
                    if (reach.contains(Walk.key(c.x(), y, c.z()))) {
                        onPillar++;
                    }
                }
            }
            assertEquals(reach.size(), onPillar, "left the pillar from " + at);
            assertTrue(onPillar >= 25, "only " + onPillar + " cells free on the pillar at " + at);
        }
    }

    @Test
    void noIslandIsReachableOnFootYetEveryGapIsWithinTheBridgesOfTheCrystalIsles() {
        List<Set<Column>> pillars = footprints("spawn");
        List<Set<Column>> satellites = footprints("chest_satellite");
        Set<Column> centre = centre();
        assertEquals(12, pillars.size());
        assertEquals(4, satellites.size());
        List<Set<Column>> all = new ArrayList<>(pillars);
        all.addAll(satellites);
        all.add(centre);
        // no two of the 17 islands come closer than a sprint jump can cross, and the ones that do not touch stay apart
        for (int a = 0; a < all.size(); a++) {
            for (int b = a + 1; b < all.size(); b++) {
                assertTrue(gap(all.get(a), all.get(b)) >= 6.0, "islands " + a + " and " + b + " are only "
                        + gap(all.get(a), all.get(b)) + " apart");
            }
        }
        for (Set<Column> pillar : pillars) {
            double[] neighbours = pillars.stream().filter(o -> o != pillar).mapToDouble(o -> gap(pillar, o)).sorted()
                    .toArray();
            for (int i = 0; i < 2; i++) {
                assertTrue(neighbours[i] >= 6.0 && neighbours[i] <= LONGEST_BRIDGE, "to a neighbour " + neighbours[i]);
            }
            double toSatellite = satellites.stream().mapToDouble(s -> gap(pillar, s)).min().orElseThrow();
            assertTrue(toSatellite >= 6.0 && toSatellite <= LONGEST_BRIDGE, "to a satellite " + toSatellite);
        }
        for (Set<Column> satellite : satellites) {
            double toCentre = gap(satellite, centre);
            assertTrue(toCentre >= 6.0 && toCentre <= 10.0, "satellite to the ledge " + toCentre);
        }
        // every pillar chains to the middle by bridges no longer than the longest one
        Set<Integer> linked = new HashSet<>(Set.of(all.size() - 1));
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int a = 0; a < all.size(); a++) {
                for (int b : List.copyOf(linked)) {
                    if (!linked.contains(a) && gap(all.get(a), all.get(b)) <= LONGEST_BRIDGE) {
                        linked.add(a);
                        grew = true;
                    }
                }
            }
        }
        assertEquals(all.size(), linked.size(), "an island is out of reach of every bridge");
    }

    @Test
    void theCentreIsTheHighestPointAndTheLowerSatellitesSitUnderThePillars() {
        int[] highest = {Integer.MIN_VALUE};
        int[][] where = {{0, 0}};
        v.forEach((x, y, z, state) -> {
            if (y > highest[0]) {
                highest[0] = y;
                where[0] = new int[] {x, z};
            }
        });
        assertTrue(Math.hypot(where[0][0], where[0][1]) <= 6, "highest block " + highest[0] + " at "
                + where[0][0] + " " + where[0][1]);
        Set<Pos> middle = island(Pos.of(map.markers("enchant").get(0)).below());
        int outside = Integer.MIN_VALUE;
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int y = v.maxY(); y >= v.minY(); y--) {
                    if (!v.isAir(x, y, z)) {
                        if (!middle.contains(new Pos(x, y, z))) {
                            outside = Math.max(outside, y);
                        }
                        break;
                    }
                }
            }
        }
        // the lanterns on the crown of an arch are the highest thing outside the middle
        assertTrue(outside <= LOW - 1 + SkywarsMesa.CROWN_RISE + 2, "something outside the middle reaches " + outside);
        assertTrue(highest[0] >= SUMMIT + 2 && SUMMIT - GROUND >= 10, "the summit is not tall");
        // the lanterns of the summit still have the four blocks of air the height cap leaves above a player
        assertTrue(highest[0] + 4 <= GROUND + 18, "no room under the height cap: " + highest[0]);
        assertTrue(LEDGE == GROUND && LOW < GROUND && LEDGE < SUMMIT);
        for (Marker m : map.markers("chest_satellite")) {
            assertEquals(LOW, (int) m.y());
        }
        for (Marker m : map.markers("chest_t2")) {
            assertEquals(LEDGE, (int) m.y());
        }
        assertEquals(SUMMIT, (int) map.markers("chest_t3").get(0).y());
        assertEquals(SUMMIT, (int) map.markers("enchant").get(0).y());
    }

    @Test
    void pillarsTaperToAPointAndShowFiveBandsOfTerracotta() {
        Set<String> seen = new HashSet<>();
        for (Marker spawn : map.markers("spawn")) {
            Set<Pos> pillar = island(Pos.of(spawn).below());
            int bottom = pillar.stream().mapToInt(Pos::y).min().orElseThrow();
            int top = layer(pillar, GROUND - 1).size();
            assertTrue(GROUND - 1 - bottom >= 15, "pillar at " + Pos.of(spawn) + " is only " + (GROUND - bottom) + " deep");
            assertTrue(layer(pillar, bottom).size() <= 3, "no point under " + Pos.of(spawn));
            int middle = layer(pillar, bottom + (GROUND - 1 - bottom) * 2 / 3).size();
            int lower = layer(pillar, bottom + (GROUND - 1 - bottom) / 4).size();
            assertTrue(lower < middle || lower <= top / 3, "no taper under " + Pos.of(spawn));
            assertTrue(lower < top * 0.6, "a stump under " + Pos.of(spawn));
            Set<String> kinds = new HashSet<>();
            for (Pos p : pillar) {
                String kind = kind(p);
                if (TERRACOTTA.contains(kind)) {
                    kinds.add(kind);
                }
            }
            assertTrue(kinds.size() >= 4, "only " + kinds + " on " + Pos.of(spawn));
            seen.addAll(kinds);
        }
        assertEquals(TERRACOTTA, seen);
    }

    @Test
    void theMapIsRedRockWithCreamTrimAndGreenAsTheOnlyContrast() {
        Set<String> red = Set.of("minecraft:red_sandstone", "minecraft:smooth_red_sandstone",
                "minecraft:cut_red_sandstone", "minecraft:red_sand", "minecraft:red_sandstone_stairs",
                "minecraft:terracotta");
        Set<String> cream = Set.of("minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:cut_sandstone",
                "minecraft:chiseled_sandstone", "minecraft:sand", "minecraft:sandstone_stairs",
                "minecraft:smooth_sandstone_stairs", "minecraft:sandstone_wall", "minecraft:coarse_dirt");
        Set<String> green = Set.of("minecraft:acacia_leaves", "minecraft:acacia_log", "minecraft:grass_block",
                "minecraft:short_grass", "minecraft:cactus");
        int[] total = {0};
        int[] reds = {0};
        int[] creams = {0};
        int[] greens = {0};
        v.forEach((x, y, z, state) -> {
            total[0]++;
            String id = state.indexOf('[') < 0 ? state : state.substring(0, state.indexOf('['));
            if (TERRACOTTA.contains(id) || red.contains(id)) {
                reds[0]++;
            } else if (cream.contains(id)) {
                creams[0]++;
            } else if (green.contains(id)) {
                greens[0]++;
            }
        });
        assertTrue(reds[0] > total[0] * 0.8, "only " + reds[0] + " of " + total[0] + " blocks are red rock");
        assertTrue(creams[0] >= total[0] * 0.03, "cream trim is only " + creams[0]);
        assertTrue(greens[0] >= total[0] * 0.03, "green is only " + greens[0]);
        assertTrue(reds[0] + creams[0] + greens[0] > total[0] * 0.97, "too many other blocks");
    }

    @Test
    void chestsAndTheTableStandWhereTheMarkersSay() {
        assertEquals(12, map.markers("chest").size());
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
        for (int i = 0; i < 12; i++) {
            Set<Pos> pillar = island(Pos.of(map.markers("spawn").get(i)).below());
            assertTrue(pillar.contains(Pos.of(map.markers("chest").get(i))), "chest " + i + " is not on its pillar");
            assertEquals(GROUND, Pos.of(map.markers("chest").get(i)).y());
        }
        for (Marker m : map.markers("chest_satellite")) {
            Set<Pos> satellite = ridge(Pos.of(m).below());
            assertTrue(satellite.contains(Pos.of(m)));
            assertTrue(layer(satellite, LOW - 1).size() >= 17, "a satellite top of " + layer(satellite, LOW - 1).size());
        }
        Set<Pos> middle = island(Pos.of(map.markers("enchant").get(0)).below());
        for (Marker m : map.markers("chest_t2")) {
            assertTrue(middle.contains(Pos.of(m)) && m.y() == LEDGE, "tier 2 chest off the ledge");
        }
        assertTrue(middle.contains(Pos.of(map.markers("chest_t3").get(0))));
    }

    @Test
    void everyChestOpensFromSomewhereAPlayerCanStand() {
        openCages();
        for (String type : List.of("chest", "chest_satellite", "chest_t2", "chest_t3")) {
            for (Marker chest : map.markers(type)) {
                Pos at = Pos.of(chest);
                assertTrue(v.isAir(at.x(), at.y() + 1, at.z()), "lid blocked on " + at);
            }
        }
        for (int i = 0; i < 12; i++) {
            Pos spawn = Pos.of(map.markers("spawn").get(i));
            Set<Long> reach = Walk.reach(v, spawn.x(), spawn.y(), spawn.z());
            assertTrue(inReach(reach, map.markers("chest").get(i)), "pillar chest " + i);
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
    void theArenaSpawnWalksUpTheTrailsToTheTableAndNowhereElse() {
        openCages();
        Pos table = Pos.of(map.markers("enchant").get(0));
        Set<Long> reach = fromArenaSpawn();
        for (Facing side : Facing.values()) {
            assertTrue(reach.contains(Walk.key(table.x() + side.dx(), table.y(), table.z() + side.dz())),
                    "cannot stand " + side + " of the table");
        }
        Set<Column> middle = footprint(island(table.below()));
        MinigameArenaSpec arena = map.arena();
        for (long cell : reach) {
            int x = x(cell);
            int z = z(cell);
            assertTrue(middle.contains(new Column(x, z)), "walked off the middle to " + x + " " + z);
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ());
        }
        // every tread of a trail and of the summit is a place to stand
        int treads = 0;
        for (int x = -SkywarsMesa.LIP; x <= SkywarsMesa.LIP; x++) {
            for (int z = -SkywarsMesa.LIP; z <= SkywarsMesa.LIP; z++) {
                for (int y = SUMMIT - 1; y >= LEDGE; y--) {
                    String id = kind(new Pos(x, y, z));
                    if (!id.equals("minecraft:sandstone_stairs") && !id.equals("minecraft:smooth_sandstone")) {
                        continue;
                    }
                    if (!v.isAir(x, y + 1, z) || !v.isAir(x, y + 2, z)) {
                        break;
                    }
                    treads++;
                    assertTrue(reach.contains(Walk.key(x, y + 1, z)), "tread out of reach at " + x + " " + y + " " + z);
                    break;
                }
            }
        }
        assertTrue(treads >= 60, "only " + treads + " treads");
    }

    @Test
    void eachTrailClimbsToTheSummitOnItsOwn() {
        for (int side = -1; side <= 1; side += 2) {
            GreyboxMap fresh = SkywarsMesa.build();
            Voxels w = fresh.voxels();
            // take the other trail away: all of it beyond the inner ring, down to the flat ledge
            for (int x = -SkywarsMesa.LIP; x <= SkywarsMesa.LIP; x++) {
                for (int z = -SkywarsMesa.LIP; z <= SkywarsMesa.LIP; z++) {
                    if (x * -side > 0 && z * -side > 0 && Math.hypot(x, z) > 6.2) {
                        w.clear(x, LEDGE, z, x, SUMMIT + 3, z);
                    }
                }
            }
            MinigameArenaSpec arena = fresh.arena();
            Set<Long> reach = Walk.reach(w, (int) Math.floor(arena.spawnX()), (int) arena.spawnY(),
                    (int) Math.floor(arena.spawnZ()));
            assertTrue(reach.contains(Walk.key(1, SUMMIT, 0)), "the " + (side < 0 ? "west" : "east")
                    + " trail alone does not reach the table");
            assertTrue(reach.contains(Walk.key(0, SUMMIT, -2)), "cannot walk the dais");
        }
    }

    @Test
    void theStairsClimbFromALowerStepAndTheTrailsRiseToTheSummit() {
        int[] trail = {0};
        int[] arch = {0};
        int[] top = {0};
        int[] archTop = {0};
        v.forEach((x, y, z, state) -> {
            boolean onTrail = state.startsWith("minecraft:sandstone_stairs");
            boolean onArch = state.startsWith("minecraft:red_sandstone_stairs");
            if (!onTrail && !onArch) {
                return;
            }
            assertTrue(state.contains("half=bottom"));
            Facing up = Arrays.stream(Facing.values()).filter(f -> state.contains("facing=" + f.id())).findFirst()
                    .orElseThrow();
            // the step behind is one lower and free to stand on, so the stair is climbed from it without a jump
            int bx = x - up.dx();
            int bz = z - up.dz();
            assertFalse(v.isAir(bx, y - 1, bz), "no step behind the stair at " + x + " " + y + " " + z);
            assertTrue(v.isAir(bx, y, bz) && v.isAir(bx, y + 1, bz), "step behind blocked at " + x + " " + y + " " + z);
            assertTrue(v.isAir(x, y + 1, z) && v.isAir(x, y + 2, z), "no room over the stair at " + x + " " + y + " " + z);
            if (onTrail) {
                trail[0]++;
                top[0] = Math.max(top[0], y + 1);
            } else {
                arch[0]++;
                archTop[0] = Math.max(archTop[0], y + 1);
            }
        });
        assertTrue(trail[0] >= 30, "only " + trail[0] + " stairs on the trails");
        assertEquals(SUMMIT, top[0], "the trails do not end level with the summit");
        assertTrue(arch[0] >= 30, "only " + arch[0] + " stairs on the arches");
        assertEquals(LOW - 1 + SkywarsMesa.CROWN_RISE + 1, archTop[0], "no stair reaches the crown of an arch");
    }

    @Test
    void theMiddleFitsTheFinalBorderOnEverySide() {
        // the border closes to 20 blocks around 0.5, so the blocks -9 to 9 are inside it on both sides
        Set<Column> middle = centre();
        assertTrue(middle.stream().allMatch(c -> Math.abs(c.x()) <= SkywarsMesa.LIP && Math.abs(c.z()) <= SkywarsMesa.LIP),
                "the middle leaves the final border");
        int[] reach = {0, 0, 0, 0};
        for (Column c : middle) {
            reach[0] = Math.min(reach[0], c.x());
            reach[1] = Math.max(reach[1], c.x());
            reach[2] = Math.min(reach[2], c.z());
            reach[3] = Math.max(reach[3], c.z());
        }
        // and it fills it the same way on both sides of each axis
        assertTrue(Math.abs(reach[0] + reach[1]) <= 1 && Math.abs(reach[2] + reach[3]) <= 1, Arrays.toString(reach));
        for (long cell : fromArenaSpawn()) {
            assertTrue(Math.abs(x(cell)) <= SkywarsMesa.LIP && Math.abs(z(cell)) <= SkywarsMesa.LIP);
        }
    }

    @Test
    void eachSatelliteBridgeArrivesAtAOneBlockStepOfTheLedge() {
        // the satellites stand two under the ledge: the bridge climbs a step cut into the lip, then the ledge
        assertEquals(2, LEDGE - LOW);
        assertEquals(1, LEDGE - 1 - LOW);
        record Lip(Facing out, int from, int to) {
        }
        List<Lip> lips = List.of(new Lip(Facing.EAST, -3, -1), new Lip(Facing.WEST, 1, 3), new Lip(Facing.SOUTH, -2, 0),
                new Lip(Facing.NORTH, 0, 2));
        for (Lip lip : lips) {
            for (int across = lip.from(); across <= lip.to(); across++) {
                int along = SkywarsMesa.LIP + 1;
                while (along >= 0 && v.isAir(lip.out().dx() != 0 ? lip.out().dx() * along : across, LEDGE - 2,
                        lip.out().dx() != 0 ? across : lip.out().dz() * along)) {
                    along--;
                }
                int x = lip.out().dx() != 0 ? lip.out().dx() * along : across;
                int z = lip.out().dx() != 0 ? across : lip.out().dz() * along;
                assertTrue(v.isAir(x, LEDGE - 1, z), "no step at " + lip.out() + " " + across);
                assertTrue(Walk.standable(v, x, LEDGE - 1, z), "step not standable at " + lip.out() + " " + across);
                int ix = x - lip.out().dx();
                int iz = z - lip.out().dz();
                assertTrue(Walk.standable(v, ix, LEDGE, iz), "no ledge behind the step at " + lip.out() + " " + across);
            }
        }
    }

    @Test
    void everyPillarIsAboutAsFarFromItsSatelliteAsTheOthers() {
        List<Set<Column>> pillars = footprints("spawn");
        List<Set<Column>> satellites = footprints("chest_satellite");
        double nearest = Double.MAX_VALUE;
        double farthest = 0;
        for (Set<Column> pillar : pillars) {
            double gap = satellites.stream().mapToDouble(s -> gap(pillar, s)).min().orElseThrow();
            nearest = Math.min(nearest, gap);
            farthest = Math.max(farthest, gap);
        }
        // the ridges are laid along the ring: the off axis pillars are no longer 3 blocks farther than the ones on it
        assertTrue(nearest >= 8.0 && farthest <= 11.5, "pillar to satellite " + nearest + " to " + farthest);
        assertTrue(farthest - nearest <= 2.5, "uneven access to the satellites: " + nearest + " to " + farthest);
        for (Set<Column> satellite : satellites) {
            long along = satellite.stream().mapToInt(Column::x).max().orElseThrow()
                    - satellite.stream().mapToInt(Column::x).min().orElseThrow();
            long across = satellite.stream().mapToInt(Column::z).max().orElseThrow()
                    - satellite.stream().mapToInt(Column::z).min().orElseThrow();
            assertTrue(Math.max(along, across) >= 2 * Math.min(along, across) - 1, "a ridge, not a round butte");
        }
    }

    @Test
    void everyButteEndsInAKnotOfSeveralBlocksNotANeedle() {
        for (String type : List.of("spawn", "chest_satellite")) {
            for (Marker m : map.markers(type)) {
                Set<Pos> butte = type.equals("spawn") ? island(Pos.of(m).below()) : ridge(Pos.of(m).below());
                int bottom = butte.stream().mapToInt(Pos::y).min().orElseThrow();
                int[] widths = new int[5];
                for (int i = 0; i < widths.length; i++) {
                    widths[i] = layer(butte, bottom + i).size();
                }
                assertTrue(widths[0] >= 2 && widths[0] <= 3, "tip of " + Pos.of(m) + " is " + widths[0] + " wide");
                for (int i = 1; i < 3; i++) {
                    assertTrue(widths[i] >= 4, "a needle under " + Pos.of(m) + ": " + Arrays.toString(widths));
                }
                assertTrue(widths[3] >= 3 && widths[4] >= 3, "a needle under " + Pos.of(m) + ": " + Arrays.toString(widths));
            }
        }
    }

    @Test
    void theStrataStayLevelInsteadOfBreakingIntoBlotches() {
        double sum = 0;
        int count = 0;
        for (Marker spawn : map.markers("spawn")) {
            Set<Pos> pillar = island(Pos.of(spawn).below());
            int bottom = pillar.stream().mapToInt(Pos::y).min().orElseThrow();
            for (int y = bottom + 4; y <= GROUND - 4; y++) {
                int level = y;
                List<Pos> row = pillar.stream().filter(p -> p.y() == level).toList();
                if (row.size() < 8) {
                    continue;
                }
                int commonest = row.stream().collect(java.util.stream.Collectors.groupingBy(this::kind,
                        java.util.stream.Collectors.counting())).values().stream().mapToInt(Long::intValue).max()
                        .orElseThrow();
                double share = commonest / (double) row.size();
                assertTrue(share >= 0.4, "layer " + y + " of " + Pos.of(spawn) + " is blotchy: " + share);
                sum += share;
                count++;
            }
        }
        assertTrue(sum / count >= 0.68, "the layers share one block on average only " + sum / count);
    }

    @Test
    void allEightShelvesPowerTheTable() {
        Pos table = Pos.of(map.markers("enchant").get(0));
        assertEquals(SUMMIT, table.y());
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
    void bridgeLanesStayOpen() {
        // nothing a butte carries may stand in the straight lines players bridge along: no free step, no wall
        List<Marker> spawns = map.markers("spawn");
        List<Marker> satellites = map.markers("chest_satellite");
        Marker middle = map.markers("enchant").get(0);
        for (Marker spawn : spawns) {
            assertLaneOpen(spawn, satellites.stream().min(Comparator.comparingDouble(s -> distance(spawn, s)))
                    .orElseThrow(), LOW, GROUND);
            spawns.stream().filter(o -> o != spawn).sorted(Comparator.comparingDouble(o -> distance(spawn, o)))
                    .limit(2).forEach(o -> assertLaneOpen(spawn, o, GROUND, GROUND));
        }
        // a satellite's bridge starts at its own level and climbs to the ledge
        for (Marker satellite : satellites) {
            assertLaneOpen(satellite, middle, LOW, LEDGE);
        }
    }

    @Test
    void sandOnlyLiesOnRockAndEveryPlantAndLampStandsOnSomethingThatHoldsIt() {
        int[] lanterns = {0};
        int[] cacti = {0};
        int[] bushes = {0};
        int[] tufts = {0};
        v.forEach((x, y, z, state) -> {
            String id = state.indexOf('[') < 0 ? state : state.substring(0, state.indexOf('['));
            String below = kind(new Pos(x, y - 1, z));
            switch (id) {
                case "minecraft:red_sand", "minecraft:sand" -> {
                    assertFalse(v.isAir(x, y - 1, z), "sand over air at " + x + " " + y + " " + z);
                    // the sand that falls when its support is broken is held by a deeper layer of rock
                    assertFalse(v.isAir(x, y - 2, z) && v.isAir(x, y - 1, z));
                }
                case "minecraft:lantern" -> {
                    lanterns[0]++;
                    assertEquals("minecraft:sandstone_wall", below, "lantern at " + x + " " + y + " " + z);
                }
                case "minecraft:dead_bush" -> {
                    bushes[0]++;
                    assertTrue(Set.of("minecraft:red_sand", "minecraft:sand", "minecraft:coarse_dirt").contains(below),
                            "bush at " + x + " " + y + " " + z + " on " + below);
                }
                case "minecraft:short_grass" -> {
                    tufts[0]++;
                    assertEquals("minecraft:grass_block", below, "grass at " + x + " " + y + " " + z);
                }
                case "minecraft:cactus" -> {
                    cacti[0]++;
                    assertTrue(Set.of("minecraft:red_sand", "minecraft:sand", "minecraft:cactus").contains(below), "cactus on " + below);
                    // a cactus hurts, so none stands where a player can walk: only on the backdrop beyond the border
                    assertTrue(Math.max(Math.abs(x), Math.abs(z)) >= 50, "cactus at " + x + " " + y + " " + z);
                    for (Facing side : Facing.values()) {
                        assertTrue(v.isAir(x + side.dx(), y, z + side.dz()), "cactus touches a block at " + x + " " + y + " " + z);
                    }
                }
                case "minecraft:acacia_leaves" -> assertTrue(state.contains("persistent=true"), "leaves would decay");
                default -> {
                }
            }
        });
        assertTrue(lanterns[0] >= 12 && bushes[0] >= 8 && cacti[0] >= 6 && tufts[0] >= 40, lanterns[0] + " lamps, "
                + bushes[0] + " bushes, " + cacti[0] + " cactus blocks, " + tufts[0] + " tufts");
    }

    @Test
    void theSceneryStaysBeyondTheBorderAndBelowTheSummit() {
        MinigameArenaSpec arena = map.arena();
        assertEquals(List.of(-48, 24, -48, 48, 110, 48), List.of(arena.minX(), arena.minY(), arena.minZ(),
                arena.maxX(), arena.maxY(), arena.maxZ()));
        int[] beyond = {0};
        int[] highest = {0};
        v.forEach((x, y, z, state) -> {
            // a 96 wide border ends at 47 or 48 whether it is centred on the middle block or on its corner,
            // and beyond it nobody can build or break, so what stands out there is only a backdrop
            int out = Math.max(Math.abs(x), Math.abs(z));
            assertTrue(out <= 47 || out >= 50, "on the border: " + x + " " + y + " " + z);
            assertTrue(out >= 50 || y <= GROUND + 18, "above the height cap: " + x + " " + y + " " + z);
            if (out >= 50) {
                beyond[0]++;
                highest[0] = Math.max(highest[0], y);
            }
        });
        assertTrue(beyond[0] > 0, "no backdrop");
        assertTrue(highest[0] < SUMMIT, "scenery as high as the summit: " + highest[0]);
        assertTrue(playedLowest() - 4 >= map.markers("fall").get(0).y(), "lowest played block " + playedLowest());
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

    @Test
    void eachArchJoinsTwoNeighbouringRidgesByAWalkableRampAndNoOtherPair() {
        List<Marker> chests = map.markers("chest_satellite");
        assertEquals(4, chests.size());
        // east and south, west and north: the satellites sit a quarter turn apart in this order
        int[][] joined = {{0, 1}, {1, 0}, {2, 3}, {3, 2}};
        for (int[] pair : joined) {
            Set<Long> reach = fromSatellite(chests.get(pair[0]));
            Pos other = Pos.of(chests.get(pair[1]));
            assertTrue(Arrays.stream(Facing.values()).anyMatch(f -> reach.contains(Walk.key(other.x() + f.dx(), LOW,
                    other.z() + f.dz()))), "no walk from satellite " + pair[0] + " to " + pair[1]);
            int crown = reach.stream().mapToInt(c -> (int) (c >> 16 & 0xFFFF)).max().orElseThrow();
            assertEquals(LOW + SkywarsMesa.CROWN_RISE, crown, "crown of the arch from satellite " + pair[0]);
        }
        for (int[] pair : new int[][] {{0, 2}, {0, 3}, {1, 2}, {1, 3}}) {
            Set<Long> reach = fromSatellite(chests.get(pair[0]));
            Pos other = Pos.of(chests.get(pair[1]));
            for (Facing f : Facing.values()) {
                assertFalse(reach.contains(Walk.key(other.x() + f.dx(), LOW, other.z() + f.dz())),
                        "satellite " + pair[0] + " walks to " + pair[1]);
            }
        }
    }

    @Test
    void anArchIsAtLeastThreeWideAndStaysAwayFromThePillarsAndTheMiddle() {
        Set<Long> reach = fromSatellite(map.markers("chest_satellite").get(0));
        Set<Column> deck = new HashSet<>();
        for (long cell : reach) {
            int y = (int) (cell >> 16 & 0xFFFF);
            if (y >= LOW + 3) {
                deck.add(new Column(x(cell), z(cell)));
            }
        }
        assertTrue(deck.size() >= 60, "the arch has only " + deck.size() + " columns");
        // along the span, in a thin wedge seen from the middle of the map, the deck is more than three blocks across even
        // where a lamp post takes one (the distance is between the middles of the outer cells)
        for (int degrees = 25; degrees <= 65; degrees += 5) {
            double angle = Math.toRadians(degrees);
            double nearest = Double.MAX_VALUE;
            double farthest = 0;
            for (Column c : deck) {
                if (Math.abs(Math.atan2(c.z(), c.x()) - angle) <= 0.05) {
                    nearest = Math.min(nearest, Math.hypot(c.x(), c.z()));
                    farthest = Math.max(farthest, Math.hypot(c.x(), c.z()));
                }
            }
            assertTrue(farthest - nearest >= 2.5 && farthest - nearest <= 6.0,
                    "deck " + (farthest - nearest) + " across at " + degrees + " degrees");
        }
        for (Set<Column> pillar : footprints("spawn")) {
            assertTrue(gap(deck, pillar) >= 8.0, "an arch is " + gap(deck, pillar) + " from a pillar");
        }
        assertTrue(gap(deck, centre()) >= 8.0, "an arch is " + gap(deck, centre()) + " from the middle");
        // it never rises above the height cap the game counts from the spawns
        assertTrue(LOW + SkywarsMesa.CROWN_RISE + 6 <= GROUND + 18);
    }

    @Test
    void everyTopIsSandAndDirtInPatchesWithACreamRimNeverTerracotta() {
        int[] kinds = new int[3];
        int[] cells = {0};
        int[] lonely = {0};
        int[] rim = {0};
        int[] bevels = {0};
        Set<String> floor = Set.of("minecraft:red_sand", "minecraft:sand", "minecraft:coarse_dirt");
        for (Marker spawn : map.markers("spawn")) {
            Set<Pos> pillar = island(Pos.of(spawn).below());
            int pillarRim = 0;
            for (Pos p : pillar) {
                if (p.y() != GROUND - 1) {
                    continue;
                }
                String id = kind(p);
                assertFalse(TERRACOTTA.contains(id), "terracotta on the top at " + p);
                if (floor.contains(id)) {
                    cells[0]++;
                    kinds[id.equals("minecraft:red_sand") ? 0 : id.equals("minecraft:sand") ? 1 : 2]++;
                    boolean same = false;
                    for (Facing f : Facing.values()) {
                        same |= kind(new Pos(p.x() + f.dx(), p.y(), p.z() + f.dz())).equals(id);
                    }
                    lonely[0] += same ? 0 : 1;
                } else if (id.contains("sandstone") && !id.contains("red")) {
                    pillarRim++;
                    bevels[0] += id.endsWith("_stairs") ? 1 : 0;
                }
            }
            assertTrue(pillarRim >= 14, "rim of " + Pos.of(spawn) + " is only " + pillarRim);
            rim[0] += pillarRim;
        }
        assertTrue(kinds[0] >= cells[0] * 0.3 && kinds[1] >= cells[0] * 0.08 && kinds[2] >= cells[0] * 0.08,
                Arrays.toString(kinds) + " of " + cells[0]);
        // patches, not static: few cells have no neighbour of their own kind
        assertTrue(lonely[0] <= cells[0] * 0.12, lonely[0] + " lonely cells of " + cells[0]);
        assertTrue(bevels[0] >= 20, "only " + bevels[0] + " stairs bevel the rims");
    }

    @Test
    void acaciasStandOnTheHeartAndTheSatellitesAndNeverOnAPillar() {
        for (Marker spawn : map.markers("spawn")) {
            for (Pos p : island(Pos.of(spawn).below())) {
                assertFalse(kind(p).equals("minecraft:acacia_log") || kind(p).equals("minecraft:acacia_leaves"),
                        "a tree on the pillar at " + Pos.of(spawn));
            }
        }
        for (Marker m : map.markers("chest_satellite")) {
            int[] logs = {0};
            int[] leaves = {0};
            Set<Column> ridge = footprint(ridge(Pos.of(m).below()));
            v.forEach((x, y, z, state) -> {
                if (Math.hypot(x - m.x(), z - m.z()) > 9) {
                    return;
                }
                if (state.startsWith("minecraft:acacia_log") && ridge.contains(new Column(x, z))) {
                    logs[0]++;
                }
                if (state.startsWith("minecraft:acacia_leaves")) {
                    leaves[0]++;
                    // the canopy stays over the head of a player bridging in under it
                    assertTrue(y >= LOW + 4, "leaves low over a satellite at " + x + " " + y + " " + z);
                }
            });
            assertTrue(logs[0] >= 3 && leaves[0] >= 30, logs[0] + " logs, " + leaves[0] + " leaves at " + Pos.of(m));
        }
        int[] heart = {0, 0};
        Set<Pos> middle = island(Pos.of(map.markers("enchant").get(0)).below());
        for (Pos p : middle) {
            heart[0] += kind(p).equals("minecraft:acacia_log") ? 1 : 0;
            heart[1] += kind(p).equals("minecraft:acacia_leaves") ? 1 : 0;
        }
        assertTrue(heart[0] >= 6 && heart[1] >= 60, "trees on the middle: " + Arrays.toString(heart));
        // the chests under them stay open: no log or leaf touches a chest
        for (String type : List.of("chest", "chest_satellite", "chest_t2", "chest_t3")) {
            for (Marker chest : map.markers(type)) {
                Pos at = Pos.of(chest);
                for (Facing f : Facing.values()) {
                    String next = kind(new Pos(at.x() + f.dx(), at.y(), at.z() + f.dz()));
                    assertFalse(next.contains("acacia"), "a tree against the chest at " + at);
                }
            }
        }
    }

    private Set<Long> fromSatellite(Marker chest) {
        Pos at = Pos.of(chest);
        for (Facing side : Facing.values()) {
            if (Walk.standable(v, at.x() + side.dx(), at.y(), at.z() + side.dz())) {
                return Walk.reach(v, at.x() + side.dx(), at.y(), at.z() + side.dz());
            }
        }
        throw new AssertionError("nowhere to stand beside " + at);
    }

    @Test
    void theBuildIsTheSameEveryTime() {
        GreyboxMap again = SkywarsMesa.build();
        assertEquals(v.count(), again.voxels().count());
        long[] sums = new long[2];
        v.forEach((x, y, z, state) -> sums[0] += ((x * 31L + y) * 31L + z) * 31L + state.hashCode());
        again.voxels().forEach((x, y, z, state) -> sums[1] += ((x * 31L + y) * 31L + z) * 31L + state.hashCode());
        assertEquals(sums[0], sums[1]);
        assertEquals(map.markers(), again.markers());
    }

    /**
     * Every cell a straight bridge between two islands passes, from one block under the lower of the two walking
     * levels to head height over the higher, is air.
     */
    private void assertLaneOpen(Marker from, Marker to, int fromLevel, int toLevel) {
        Set<Column> ends = new HashSet<>(footprint(island(Pos.of(from).below())));
        ends.addAll(footprint(island(Pos.of(to).below())));
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            int x = (int) Math.floor(from.x() + (to.x() - from.x()) * t);
            int z = (int) Math.floor(from.z() + (to.z() - from.z()) * t);
            if (ends.contains(new Column(x, z))) {
                continue;
            }
            for (int y = Math.min(fromLevel, toLevel) - 1; y <= Math.max(fromLevel, toLevel) + 1; y++) {
                assertTrue(v.isAir(x, y, z), "lane " + Pos.of(from) + " to " + Pos.of(to) + " blocked at "
                        + x + " " + y + " " + z + " by " + v.get(x, y, z));
            }
        }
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
                if (v.isAir(p.x(), p.y(), p.z())) {
                    continue;
                }
                assertTrue(kind(p).endsWith("glass"), "cage block " + p + " is " + kind(p));
                v.set(p.x(), p.y(), p.z(), Voxels.AIR);
            }
        }
    }

    private Set<Long> fromArenaSpawn() {
        MinigameArenaSpec arena = map.arena();
        return Walk.reach(v, (int) Math.floor(arena.spawnX()), (int) arena.spawnY(), (int) Math.floor(arena.spawnZ()));
    }

    /** Lowest block of any pillar, satellite and of the middle: the fall height has to clear all of them. */
    private int playedLowest() {
        int lowest = Integer.MAX_VALUE;
        List<Marker> marks = new ArrayList<>(map.markers("spawn"));
        marks.addAll(map.markers("chest_satellite"));
        marks.add(map.markers("enchant").get(0));
        for (Marker m : marks) {
            lowest = Math.min(lowest, island(Pos.of(m).below()).stream().mapToInt(Pos::y).min().orElseThrow());
        }
        return lowest;
    }

    private int lowest() {
        int[] lowest = {Integer.MAX_VALUE};
        v.forEach((x, y, z, state) -> lowest[0] = Math.min(lowest[0], y));
        return lowest[0];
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

    /** Every block joined to the start, diagonals included: one butte with all it carries. */
    private Set<Pos> island(Pos start) {
        return island(start, Integer.MAX_VALUE);
    }

    /**
     * The rock of a satellite: its ridge and the foot of the arch on it, nothing above the walking level. Higher up
     * the arch joins the ridge to the next one, and the tree stands on it.
     */
    private Set<Pos> ridge(Pos start) {
        return island(start, LOW);
    }

    private Set<Pos> island(Pos start, int ceiling) {
        assertTrue(!v.isAir(start.x(), start.y(), start.z()), "no island at " + start);
        Set<Pos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Pos> queue = new ArrayDeque<>(Set.of(start));
        while (!queue.isEmpty()) {
            Pos at = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Pos next = new Pos(at.x() + dx, at.y() + dy, at.z() + dz);
                        if (next.y() <= ceiling && !v.isAir(next.x(), next.y(), next.z()) && seen.add(next)) {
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
            result.add(footprint(type.equals("chest_satellite") ? ridge(Pos.of(m).below()) : island(Pos.of(m).below())));
        }
        return result;
    }

    private Set<Column> centre() {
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

    private static int x(long cell) {
        int x = (int) (cell >> 32 & 0xFFFF);
        return x > 32767 ? x - 65536 : x;
    }

    private static int z(long cell) {
        int z = (int) (cell & 0xFFFF);
        return z > 32767 ? z - 65536 : z;
    }

    /** Block id without its state. */
    private String kind(Pos p) {
        String state = v.get(p.x(), p.y(), p.z());
        int bracket = state.indexOf('[');
        return bracket < 0 ? state : state.substring(0, bracket);
    }
}
