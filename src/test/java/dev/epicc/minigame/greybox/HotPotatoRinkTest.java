package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaSpawns;
import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class HotPotatoRinkTest {

    private static final int GROUND = HotPotatoRink.GROUND;
    private static final int FLOOR = HotPotatoRink.FLOOR;
    private static final int HALF = HotPotatoRink.HALF;
    private static final int RINK = HotPotatoRink.RINK;
    private static final int BOARDS = HotPotatoRink.BOARDS;
    private static final int ICE_LIMIT = RINK * RINK + RINK;
    private static final int BOARD_LIMIT = BOARDS * BOARDS + BOARDS;

    private final GreyboxMap map = HotPotatoRink.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    private final int spawnX = (int) Math.floor(arena.spawnX());
    private final int spawnZ = (int) Math.floor(arena.spawnZ());
    /** Everywhere a player gets to on foot, jumping gaps of up to three blocks. */
    private final Set<Long> reach = Walk.reach(v, spawnX, GROUND, spawnZ, 3);

    @Test
    void theIdAndTheTemplateAreThoseOfTheSecondMap() {
        assertEquals("hot_potato@rink", map.id());
        assertEquals("hot_potato_rink", map.template());
        assertEquals(HotPotatoRink.TEMPLATE, arena.template());
        assertTrue(arena.isValid());
    }

    /** Nobody gets out of the hall or onto anything higher than a board or a counter step. */
    @Test
    void everyReachableCellIsInsideTheBoxAndNothingLeaksOut() {
        int highest = 0;
        for (long key : reach) {
            int x = (short) (key >> 32);
            int y = (short) (key >> 16);
            int z = (short) key;
            assertTrue(Math.abs(x) <= HALF && Math.abs(z) <= HALF, "outside the hall at " + x + " " + y + " " + z);
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ(), "outside the box");
            assertTrue(y >= GROUND && y <= GROUND + 1, "off the floor at " + x + " " + y + " " + z);
            highest = Math.max(highest, y);
        }
        assertTrue(arena.maxY() >= highest + 4, "no air over " + highest);
        assertTrue(arena.minY() < FLOOR);
        assertTrue(arena.spawnX() > arena.minX() && arena.spawnX() < arena.maxX());
    }

    /** Every standable cell of the ground level, in the rink, on the walkway and in the corners, can be walked to. */
    @Test
    void everyFreeCellOfTheFloorIsReached() {
        int free = 0;
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (Walk.standable(v, x, GROUND, z)) {
                    free++;
                    assertTrue(reach.contains(Walk.key(x, GROUND, z)), "cut off: " + x + " " + z);
                }
            }
        }
        assertTrue(free > 1400, "only " + free + " free cells");
    }

    /** The whole rink disc is packed ice: blue ice is too fast, plain ice would melt where the light is. */
    @Test
    void theRinkFloorIsPackedIceAndNeverPlainIce() {
        int cells = 0;
        for (int x = -RINK; x <= RINK; x++) {
            for (int z = -RINK; z <= RINK; z++) {
                if (x * x + z * z > ICE_LIMIT) {
                    continue;
                }
                cells++;
                assertEquals("minecraft:packed_ice", v.get(x, FLOOR, z), "rink floor at " + x + " " + z);
            }
        }
        assertTrue(cells > 800, cells + " ice cells");
        v.forEach((x, y, z, state) -> {
            assertFalse(state.equals("minecraft:ice") || state.equals("minecraft:snow_block") && y == FLOOR
                    && x * x + z * z <= ICE_LIMIT, "plain ice at " + x + " " + y + " " + z);
        });
        // nothing outside the rink is slippery: the walkway and the market floor keep their grip
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (x * x + z * z > ICE_LIMIT) {
                    String floor = v.get(x, FLOOR, z);
                    assertFalse(floor.contains("ice"), floor + " outside the rink at " + x + " " + z);
                }
            }
        }
    }

    /**
     * One block high boards round the ice with at least four gates, three wide, that lead onto the walkway. The only
     * thing over a board is its red carpet rail, a sixteenth of a block thin; the glowing gate posts have none.
     */
    @Test
    void boardsAreOneBlockHighAndHaveGatesToTheWalkway() {
        int rails = 0;
        List<int[]> ring = new ArrayList<>();
        for (int x = -BOARDS; x <= BOARDS; x++) {
            for (int z = -BOARDS; z <= BOARDS; z++) {
                int d = x * x + z * z;
                if (d > ICE_LIMIT && d <= BOARD_LIMIT) {
                    ring.add(new int[]{x, z});
                }
            }
        }
        Set<Long> open = new HashSet<>();
        for (int[] cell : ring) {
            boolean gate = Walk.standable(v, cell[0], GROUND, cell[1]);
            if (gate) {
                open.add(Walk.key(cell[0], GROUND, cell[1]));
                continue;
            }
            // a board or a gate post, which is exactly one block high: nothing here is a pillar a runner can clip
            assertFalse(Walk.passable(v, cell[0], GROUND, cell[1]), "hole in the boards at " + cell[0] + " " + cell[1]);
            boolean post = v.get(cell[0], GROUND, cell[1]).equals("minecraft:shroomlight");
            assertEquals(post ? Voxels.AIR : "minecraft:red_carpet", v.get(cell[0], GROUND + 1, cell[1]),
                    "taller than a board, or no rail, at " + cell[0] + " " + cell[1]);
            assertEquals(Voxels.AIR, v.get(cell[0], GROUND + 2, cell[1]), "taller than a board at " + cell[0] + " " + cell[1]);
            if (!post) {
                rails++;
            }
        }
        assertTrue(rails >= 40, rails + " cells of rail");
        List<Set<Long>> gates = groups(open);
        assertTrue(gates.size() >= 4, gates.size() + " gates");
        assertEquals(HotPotatoRink.GATES, gates.size());
        for (Set<Long> gate : gates) {
            assertTrue(gate.size() >= 3, "gate only " + gate.size() + " wide");
            double x = 0;
            double z = 0;
            for (long key : gate) {
                x += (short) (key >> 32);
                z += (short) key;
            }
            double angle = (Math.toDegrees(Math.atan2(z, x)) + 360.0) % 30.0;
            assertTrue(Math.min(angle, 30.0 - angle) < 2.0, "gate off its angle: " + angle);
        }
        assertTrue(open.size() * 2 < ring.size(), "more gate than board");
        // walking flat, without hopping the boards, from the spawn through a gate to every part of the walkway
        Set<Long> flat = flat(spawnX, spawnZ);
        int through = 0;
        for (Set<Long> gate : gates) {
            if (gate.stream().anyMatch(flat::contains)) {
                through++;
            }
        }
        assertEquals(gates.size(), through, "gates the spawn walks to without a hop");
        for (int angle = 0; angle < 360; angle += 15) {
            int x = (int) Math.round(Math.cos(Math.toRadians(angle)) * 19);
            int z = (int) Math.round(Math.sin(Math.toRadians(angle)) * 19);
            assertTrue(flat.contains(Walk.key(x, GROUND, z)), "the walkway is not reached flat at " + x + " " + z);
        }
    }

    @Test
    void theBoardsAndTheGatesTurnWithTheQuarters() {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                assertEquals(Walk.passable(v, x, GROUND, z), Walk.passable(v, -z, GROUND, x), x + " " + z);
            }
        }
    }

    /** A gate on an axis is as wide on one side of the axis as on the other, so no gate leans to a side. */
    @Test
    void theBoardsMirrorAcrossBothAxes() {
        int ring = 0;
        for (int x = -BOARDS; x <= BOARDS; x++) {
            for (int z = -BOARDS; z <= BOARDS; z++) {
                int d = x * x + z * z;
                if (d <= ICE_LIMIT || d > BOARD_LIMIT) {
                    continue;
                }
                ring++;
                assertEquals(boardKind(x, z), boardKind(x, -z), "z mirror at " + x + " " + z);
                assertEquals(boardKind(x, z), boardKind(-x, z), "x mirror at " + x + " " + z);
            }
        }
        assertTrue(ring > 90, ring + " cells in the ring of boards");
    }

    /**
     * Where the ice meets the walkway the floor changes in plain steps along every gate: packed ice, a threshold of
     * smooth stone in the gate, a red curb all round outside the boards, then the grey walkway.
     */
    @Test
    void theEdgeWhereTheIceEndsIsTrimmed() {
        int curb = 0;
        for (int x = -BOARDS - 1; x <= BOARDS + 1; x++) {
            for (int z = -BOARDS - 1; z <= BOARDS + 1; z++) {
                int d = x * x + z * z;
                if (d > BOARD_LIMIT && d <= (BOARDS + 1) * (BOARDS + 1) + BOARDS + 1) {
                    assertEquals("minecraft:red_terracotta", v.get(x, FLOOR, z), "no curb at " + x + " " + z);
                    curb++;
                } else if (d > ICE_LIMIT && d <= BOARD_LIMIT && Walk.standable(v, x, GROUND, z)) {
                    assertEquals("minecraft:smooth_stone", v.get(x, FLOOR, z), "no threshold in the gate at " + x + " " + z);
                }
            }
        }
        assertTrue(curb > 100, curb + " cells of curb");
        for (int gate = 0; gate < HotPotatoRink.GATES; gate++) {
            double angle = Math.toRadians(360.0 / HotPotatoRink.GATES * gate);
            assertEquals("minecraft:packed_ice", floorAt(angle, RINK));
            assertEquals("minecraft:smooth_stone", floorAt(angle, BOARDS));
            assertEquals("minecraft:red_terracotta", floorAt(angle, BOARDS + 1));
            String walkway = floorAt(angle, BOARDS + 3);
            assertFalse(walkway.contains("red") || walkway.contains("ice") || walkway.contains("smooth"), walkway + " on the walkway");
        }
    }

    private String floorAt(double angle, int radius) {
        return v.get((int) Math.round(Math.cos(angle) * radius), FLOOR, (int) Math.round(Math.sin(angle) * radius));
    }

    /** One warm accent runs through the hall: shroomlight bands on every pillar and a red and white awning on every kiosk. */
    @Test
    void theWarmAccentRunsThroughTheHall() {
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int x = sx * 8;
                int z = sz * 8;
                assertEquals("minecraft:shroomlight", v.get(x, GROUND + 2, z), "pillar band at " + x + " " + z);
                assertEquals("minecraft:shroomlight", v.get(x, GROUND + 5, z), "pillar band at " + x + " " + z);
                assertEquals("minecraft:shroomlight", v.get(x + 1, GROUND + 3, z), "pillar glow at " + x + " " + z);
                int red = 0;
                int white = 0;
                for (int ax = 1; ax <= HALF; ax++) {
                    for (int az = 1; az <= HALF; az++) {
                        for (int y = GROUND + 4; y <= GROUND + 6; y++) {
                            String state = v.get(sx * ax, y, sz * az);
                            red += state.equals("minecraft:red_wool") ? 1 : 0;
                            white += state.equals("minecraft:white_wool") ? 1 : 0;
                        }
                    }
                }
                assertTrue(red >= 10 && white >= 6, "awnings of the quarter " + sx + " " + sz + ": " + red + " red " + white + " white");
            }
        }
    }

    /**
     * The snowfield outside the hall is no plain: drifts rise to several blocks, only a small share of it lies level, and
     * boulders and groves of spruce on bare forest floor stand on it, all of them outside the walls.
     */
    @Test
    void theSnowfieldOutsideIsBrokenUpByDriftsRocksAndGroves() {
        int cells = 0;
        int level = 0;
        int highest = 0;
        java.util.TreeSet<Integer> heights = new java.util.TreeSet<>();
        for (int x = -47; x <= 47; x++) {
            for (int z = -47; z <= 47; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) < HotPotatoRink.WALL + 7) {
                    continue;
                }
                int eighths = snowEighths(x, z);
                cells++;
                level += eighths == 0 ? 1 : 0;
                highest = Math.max(highest, eighths);
                heights.add(eighths / 4);
            }
        }
        assertTrue(level * 100 <= cells * 20, level + " of " + cells + " cells are level");
        assertTrue(highest >= 24, "no drift higher than " + highest + " eighths");
        assertTrue(heights.size() >= 10, heights.size() + " different heights");
        int rock = 0;
        int forestFloor = 0;
        int trunks = 0;
        for (int x = -48; x <= 48; x++) {
            for (int z = -48; z <= 48; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) <= HotPotatoRink.WALL + 6) {
                    continue;
                }
                for (int y = GROUND; y <= GROUND + 12; y++) {
                    String state = v.get(x, y, z);
                    rock += state.equals("minecraft:stone") || state.equals("minecraft:andesite")
                            || state.equals("minecraft:cobblestone") ? 1 : 0;
                    forestFloor += state.equals("minecraft:podzol") ? 1 : 0;
                    trunks += state.startsWith("minecraft:spruce_log") ? 1 : 0;
                }
            }
        }
        assertTrue(rock >= 100, rock + " blocks of boulders");
        assertTrue(forestFloor >= 150, forestFloor + " blocks of forest floor");
        assertTrue(trunks >= 100, trunks + " blocks of trunk");
        // everything the scenery brings stays outside the hall: no podzol on the floor of the hall but in the planters
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                assertFalse(v.get(x, FLOOR, z).contains("podzol") || v.get(x, FLOOR, z).contains("snow"), "snow in the hall at " + x + " " + z);
            }
        }
    }

    /** Height of the snow in this column over the floor row, in eighths of a block; layers count as eighths. */
    private int snowEighths(int x, int z) {
        for (int y = GROUND + 20; y >= FLOOR; y--) {
            String state = v.get(x, y, z);
            if (state.equals(Voxels.AIR) || state.contains("leaves") || state.contains("log") || state.contains("fence")
                    || state.contains("lantern")) {
                continue;
            }
            int layers = state.startsWith("minecraft:snow[") ? Integer.parseInt(state.replaceAll(".*layers=(\\d).*", "$1")) : 0;
            return layers > 0 ? (y - 1 - FLOOR) * 8 + layers : (y - FLOOR) * 8;
        }
        return 0;
    }

    /** Gate, post or board: the texture patches of the boards differ from cell to cell, their shape does not. */
    private char boardKind(int x, int z) {
        if (Walk.standable(v, x, GROUND, z)) {
            return 'g';
        }
        return v.get(x, GROUND, z).equals("minecraft:shroomlight") ? 'p' : 'b';
    }

    /** Players arrive in a ring of four round the spawn; all of it, and a block more, is bare ice. */
    @Test
    void theCircleRoundTheSpawnIsClearIce() {
        double cx = arena.spawnX();
        double cz = arena.spawnZ();
        assertTrue(spawnX * spawnX + spawnZ * spawnZ <= ICE_LIMIT, "spawn is not on the ice");
        int cells = 0;
        for (int x = (int) Math.floor(cx - HotPotatoRink.SPAWN_CLEAR) - 1; x <= cx + HotPotatoRink.SPAWN_CLEAR + 1; x++) {
            for (int z = (int) Math.floor(cz - HotPotatoRink.SPAWN_CLEAR) - 1; z <= cz + HotPotatoRink.SPAWN_CLEAR + 1; z++) {
                if (Math.hypot(x + 0.5 - cx, z + 0.5 - cz) > HotPotatoRink.SPAWN_CLEAR) {
                    continue;
                }
                cells++;
                assertTrue(Walk.standable(v, x, GROUND, z), "blocked at " + x + " " + z);
                assertEquals("minecraft:packed_ice", v.get(x, FLOOR, z), "no ice at " + x + " " + z);
                assertTrue(x * x + z * z <= ICE_LIMIT, "ice ends at " + x + " " + z);
            }
        }
        assertTrue(cells >= 70, cells + " cells in the circle");
    }

    /** Standing on the ice or on a board, there is at least five blocks of air over every floor. */
    @Test
    void everyFloorHasFiveBlocksOfHeadroom() {
        int floors = 0;
        for (long key : reach) {
            int x = (short) (key >> 32);
            int y = (short) (key >> 16);
            int z = (short) key;
            for (int up = 0; up < 5; up++) {
                assertTrue(Walk.passable(v, x, y + up, z), "low roof over " + x + " " + y + " " + z + " at +" + up);
            }
            floors++;
        }
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (Walk.standable(v, x, GROUND, z)) {
                    for (int up = 0; up < 5; up++) {
                        assertTrue(Walk.passable(v, x, GROUND + up, z), "low roof over " + x + " " + z + " at +" + up);
                    }
                }
            }
        }
        assertTrue(floors > 1500);
    }

    /** The market is outside the walkway: between the boards and the ring that closes the walkway nothing stands. */
    @Test
    void theWalkwayIsFreeAllRound() {
        int cells = 0;
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                int d = x * x + z * z;
                if (d > BOARD_LIMIT && d <= HotPotatoRink.WALKWAY * HotPotatoRink.WALKWAY + HotPotatoRink.WALKWAY) {
                    cells++;
                    assertTrue(Walk.standable(v, x, GROUND, z), "something on the walkway at " + x + " " + z);
                    assertTrue(reach.contains(Walk.key(x, GROUND, z)), "cut off: " + x + " " + z);
                }
            }
        }
        assertTrue(cells > 250, cells + " cells of walkway");
        // everything else that stands in the hall and is not the fountain or a pillar lies further out: in every corner a
        // chalet, two kiosks, two stacks of crates and two planters, joined into one L along the two walls with a gap
        // in the middle of each wall for the portal
        long market = obstacles().stream()
                .filter(group -> group.stream().allMatch(cell -> cell.get(0) * cell.get(0) + cell.get(1) * cell.get(1)
                        > HotPotatoRink.WALKWAY * HotPotatoRink.WALKWAY + HotPotatoRink.WALKWAY))
                .count();
        assertEquals(4, market);
    }

    /** A fountain of radius about three and four pillars stand on the ice, five obstacles with no way into them. */
    @Test
    void aFountainAndFourPillarsStandOnTheIce() {
        Set<Long> blocked = new HashSet<>();
        for (int x = -RINK; x <= RINK; x++) {
            for (int z = -RINK; z <= RINK; z++) {
                if (x * x + z * z <= ICE_LIMIT && !Walk.passable(v, x, GROUND, z)) {
                    blocked.add(Walk.key(x, 0, z));
                }
            }
        }
        List<Set<Long>> things = groups(blocked);
        assertEquals(5, things.size());
        for (Set<Long> thing : things) {
            double cx = 0;
            double cz = 0;
            for (long key : thing) {
                cx += (short) (key >> 32);
                cz += (short) key;
            }
            cx /= thing.size();
            cz /= thing.size();
            if (thing.size() > 6) {
                assertEquals(0.0, Math.hypot(cx, cz), 0.5, "the fountain is not in the middle");
                assertTrue(thing.size() >= 25 && thing.size() <= 41, "fountain of " + thing.size() + " cells");
            } else {
                assertEquals(5, thing.size());
                assertEquals(8.0 * Math.sqrt(2), Math.hypot(cx, cz), 0.01);
            }
            for (long key : thing) {
                int x = (short) (key >> 32);
                int z = (short) key;
                assertFalse(reach.contains(Walk.key(x, GROUND + 1, z)) || reach.contains(Walk.key(x, GROUND, z)), "climbable: " + x + " " + z);
            }
        }
        assertEquals("minecraft:sea_lantern", v.get(0, GROUND + 9, 0));
    }

    /** Free-standing obstacles are far enough apart to run between: lanes of at least four. */
    @Test
    void noLaneIsNarrowerThanFour() {
        List<Set<List<Integer>>> props = obstacles();
        assertTrue(props.size() >= 9, props.size() + " obstacles");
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
        assertTrue(narrowest >= 4.0, narrowest + " from " + where);
    }

    @Test
    void aThirdOfTheHallAtMostIsBlocked() {
        int blocked = 0;
        int cells = (2 * HALF + 1) * (2 * HALF + 1);
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (!Walk.passable(v, x, GROUND, z)) {
                    blocked++;
                }
            }
        }
        assertTrue(blocked * 100 <= cells * 30, blocked + " of " + cells + " cells blocked");
        assertTrue(blocked * 100 >= cells * 10, "only " + blocked + " of " + cells + " cells blocked");
    }

    /** The twelve starts stand on bare ice on a circle round the fountain, with room all round, facing the fountain. */
    @Test
    void twelveSpawnsLieOnTheIceRoundTheFountainAndFaceIt() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        assertEquals(12, map.markers().size());
        for (Marker m : spawns) {
            int x = (int) Math.floor(m.x());
            int z = (int) Math.floor(m.z());
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ(), "outside the box: " + m);
            assertTrue(m.y() >= arena.minY() && m.y() + 4 <= arena.maxY(), "height: " + m);
            assertTrue(Walk.standable(v, x, (int) m.y(), z), "no floor under " + m);
            assertTrue(reach.contains(Walk.key(x, (int) m.y(), z)), "cut off: " + m);
            assertEquals("minecraft:packed_ice", v.get(x, FLOOR, z), "not on the ice: " + m);
            double dx = 0.5 - m.x();
            double dz = 0.5 - m.z();
            assertEquals(HotPotatoRink.SPAWN_RING, Math.hypot(dx, dz), 0.01, m.toString());
            double yaw = Math.toRadians(m.yaw());
            assertEquals(1.0, (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / Math.hypot(dx, dz), 0.001, "faces away: " + m);
            for (int ax = x - 3; ax <= x + 3; ax++) {
                for (int az = z - 3; az <= z + 3; az++) {
                    if (Math.hypot(ax + 0.5 - m.x(), az + 0.5 - m.z()) <= 2.0) {
                        assertTrue(Walk.standable(v, ax, GROUND, az), "something within reach of " + m + " at " + ax + " " + az);
                    }
                }
            }
            assertTrue(spawns.stream().filter(o -> o != m).allMatch(o -> Math.hypot(o.x() - m.x(), o.z() - m.z()) >= 4.9),
                    "starts too close: " + m);
        }
    }

    /**
     * The markers run once round the circle in order, because the game takes {@code ArenaSpawns.spread(12, n)} of
     * them: evenly spaced indices are only evenly spaced places if the list is.
     */
    @Test
    void spawnsRunRoundTheCircleInOrder() {
        List<Marker> spawns = map.markers("spawn");
        for (int slot = 0; slot < spawns.size(); slot++) {
            assertEquals(30.0 * slot, angleOf(spawns.get(slot)), 0.5, "slot " + slot);
        }
    }

    /** Whatever the party size, the starts the game picks are spread over the rink and nobody starts next to another. */
    @Test
    void everyPartySizeStartsSpreadOverTheRink() {
        List<Marker> spawns = map.markers("spawn");
        for (int players = 2; players <= 12; players++) {
            int[] picked = ArenaSpawns.spread(spawns.size(), players);
            List<Double> angles = new ArrayList<>();
            for (int i = 0; i < players; i++) {
                angles.add(angleOf(spawns.get(picked[i])));
                for (int j = i + 1; j < players; j++) {
                    Marker a = spawns.get(picked[i]);
                    Marker b = spawns.get(picked[j]);
                    assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) >= 4.9, players + " players start close: " + a + " " + b);
                }
            }
            angles.sort(null);
            double widest = 360.0 + angles.get(0) - angles.get(players - 1);
            for (int i = 1; i < players; i++) {
                widest = Math.max(widest, angles.get(i) - angles.get(i - 1));
            }
            assertTrue(widest <= 360.0 / players + 30.0, players + " players leave a gap of " + widest + " degrees");
        }
    }

    /** Angle in degrees, 0 to 360, of a marker round the fountain. */
    private static double angleOf(Marker m) {
        return (Math.toDegrees(Math.atan2(m.z() - 0.5, m.x() - 0.5)) + 360.0) % 360.0;
    }

    /** No pocket against a wall: along the row next to every wall the free stretches are at least eight wide. */
    @Test
    void noPocketIsLeftAgainstTheWalls() {
        for (int side = 0; side < 4; side++) {
            int run = 0;
            for (int t = -HALF; t <= HALF + 1; t++) {
                int x = side == 0 ? t : side == 1 ? HALF : side == 2 ? -t : -HALF;
                int z = side == 0 ? -HALF : side == 1 ? t : side == 2 ? HALF : -t;
                if (t <= HALF && Walk.passable(v, x, GROUND, z)) {
                    run++;
                    continue;
                }
                assertTrue(run == 0 || run >= 8, "a pocket of " + run + " against the wall, side " + side + " ending at " + t);
                run = 0;
            }
        }
    }

    /** A tower stands on every outside corner, taller than the vault, and a porch with a ridge in front of every portal. */
    @Test
    void theSkylineHasATowerOnEveryCornerAndAPorchOnEverySide() {
        for (int[] corner : new int[][]{{-26, -26}, {26, -26}, {26, 26}, {-26, 26}}) {
            assertTrue(top(corner[0], corner[1]) >= GROUND + 24, "no spire at " + corner[0] + " " + corner[1]);
        }
        for (int[] front : new int[][]{{0, -27}, {27, 0}, {0, 27}, {-27, 0}}) {
            assertTrue(top(front[0], front[1]) >= GROUND + 14, "no porch at " + front[0] + " " + front[1]);
            assertTrue(top(front[0], front[1]) <= GROUND + 16, "porch too tall at " + front[0] + " " + front[1]);
        }
    }

    private int top(int x, int z) {
        int top = GROUND;
        for (int y = GROUND; y <= v.maxY(); y++) {
            if (!v.isAir(x, y, z)) {
                top = y;
            }
        }
        return top;
    }

    @Test
    void theArenaSpawnFacesTheFountain() {
        assertEquals(180.0f, arena.spawnYaw(), 0.01f);
        assertTrue(Walk.standable(v, spawnX, GROUND, spawnZ));
        assertEquals(arena.spawnY(), GROUND, 0.001);
    }

    /** The rim of the vault is high over everything, it is mostly glass, and the hall is lit from inside. */
    @Test
    void theVaultIsHighAndTheHallIsLit() {
        int rim = 0;
        int glass = 0;
        for (int y = HotPotatoRink.SPRING; y <= v.maxY(); y++) {
            for (int x = -HALF - 2; x <= HALF + 2; x++) {
                for (int z = -HALF - 2; z <= HALF + 2; z++) {
                    if (v.get(x, y, z).equals("minecraft:glass")) {
                        glass++;
                        rim = Math.max(rim, y);
                    }
                }
            }
        }
        assertTrue(rim >= GROUND + 18, "vault only " + (rim - GROUND) + " over the floor");
        assertTrue(glass > 800, "only " + glass + " blocks of glass in the vault");
        int lanterns = 0;
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                for (int y = GROUND; y <= GROUND + 12; y++) {
                    if (v.get(x, y, z).contains("lantern")) {
                        lanterns++;
                    }
                }
            }
        }
        assertTrue(lanterns >= 60, lanterns + " lanterns");
    }

    /** Over the rink and its walkway there is nothing: the vault opens on the sky, and the ice stays in plain view. */
    @Test
    void theRinkLiesUnderTheSky() {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (x * x + z * z > 18 * 18) {
                    continue;
                }
                for (int y = HotPotatoRink.SPRING + 2; y <= v.maxY(); y++) {
                    assertTrue(v.isAir(x, y, z), v.get(x, y, z) + " over the rink at " + x + " " + y + " " + z);
                }
            }
        }
    }

    /** The roof is glass in thin fence ribs: no solid timber over the market, glass far outweighs the ribs. */
    @Test
    void theVaultIsGlassInThinRibs() {
        int glass = 0;
        int ribs = 0;
        for (int x = -HALF + 1; x <= HALF - 1; x++) {
            for (int z = -HALF + 1; z <= HALF - 1; z++) {
                for (int y = HotPotatoRink.SPRING + 5; y <= v.maxY(); y++) {
                    String state = v.get(x, y, z);
                    if (state.equals(Voxels.AIR) || state.contains("lantern")) {
                        continue;
                    }
                    if (state.equals("minecraft:glass")) {
                        glass++;
                    } else if (state.startsWith("minecraft:spruce_fence")) {
                        ribs++;
                    } else {
                        fail(state + " in the vault at " + x + " " + y + " " + z);
                    }
                }
            }
        }
        assertTrue(glass > 200, glass + " panes of glass in the vault");
        assertTrue(ribs > 20 && ribs * 3 < glass, ribs + " ribs against " + glass + " panes of glass");
    }

    /** Blocks that need a support or flow are not used, so painting without physics changes nothing. */
    @Test
    void noBlockNeedsPhysics() {
        v.forEach((x, y, z, state) -> {
            assertFalse(state.contains("sand") || state.contains("gravel") || state.contains("concrete_powder")
                    || state.contains("water") || state.contains("lava") || state.equals("minecraft:ice"),
                    state + " at " + x + " " + y + " " + z);
            if (state.startsWith("minecraft:lantern") && !state.contains("hanging=true")) {
                assertFalse(v.isAir(x, y - 1, z), "lantern in the air at " + x + " " + y + " " + z);
            }
        });
        assertTrue(v.maxX() - v.minX() < 250 && v.maxY() - v.minY() < 160);
    }

    @Test
    void buildingTwiceGivesTheSameMap() {
        GreyboxMap again = HotPotatoRink.build();
        assertEquals(v.count(), again.voxels().count());
        assertEquals(map.markers(), again.markers());
        for (int x = -HALF; x <= HALF; x += 3) {
            for (int z = -HALF; z <= HALF; z += 3) {
                for (int y = GROUND - 2; y <= GROUND + 12; y++) {
                    assertEquals(v.get(x, y, z), again.voxels().get(x, y, z));
                }
            }
        }
    }

    // ---- helpers ----

    /** The standing cells (at ground level) one can walk to from here without ever hopping up. */
    private Set<Long> flat(int sx, int sz) {
        Set<Long> seen = new HashSet<>(Set.of(Walk.key(sx, GROUND, sz)));
        ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{sx, sz}));
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (Facing facing : Facing.values()) {
                int x = at[0] + facing.dx();
                int z = at[1] + facing.dz();
                if (Math.abs(x) <= HALF && Math.abs(z) <= HALF && Walk.standable(v, x, GROUND, z) && seen.add(Walk.key(x, GROUND, z))) {
                    queue.add(new int[]{x, z});
                }
            }
        }
        return seen;
    }

    /** Eight-neighbour groups of ground cells, each key made with {@link Walk#key}. */
    private static List<Set<Long>> groups(Set<Long> cells) {
        List<Set<Long>> groups = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (long start : cells) {
            if (!seen.add(start)) {
                continue;
            }
            Set<Long> group = new HashSet<>(Set.of(start));
            ArrayDeque<Long> queue = new ArrayDeque<>(group);
            while (!queue.isEmpty()) {
                long at = queue.poll();
                int x = (short) (at >> 32);
                int y = (short) (at >> 16);
                int z = (short) at;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long next = Walk.key(x + dx, y, z + dz);
                        if (cells.contains(next) && seen.add(next)) {
                            group.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
            groups.add(group);
        }
        return groups;
    }

    /**
     * Everything on the ground a player cannot walk through, in groups of touching cells, without the boards and the
     * walls: a kiosk against the wall is one thing and the gap to the next one is a lane.
     */
    private List<Set<List<Integer>>> obstacles() {
        List<Set<List<Integer>>> groups = new ArrayList<>();
        Set<List<Integer>> seen = new HashSet<>();
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                if (!solid(x, z) || !seen.add(List.of(x, z))) {
                    continue;
                }
                Set<List<Integer>> group = new HashSet<>(Set.of(List.of(x, z)));
                ArrayDeque<List<Integer>> queue = new ArrayDeque<>(group);
                while (!queue.isEmpty()) {
                    List<Integer> at = queue.poll();
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            List<Integer> next = List.of(at.get(0) + dx, at.get(1) + dz);
                            if (Math.abs(next.get(0)) <= HALF && Math.abs(next.get(1)) <= HALF && solid(next.get(0), next.get(1))
                                    && seen.add(next)) {
                                group.add(next);
                                queue.add(next);
                            }
                        }
                    }
                }
                groups.add(group);
            }
        }
        return groups;
    }

    /** A cell a runner has to go round: not passable, and not part of the boards or their posts, which have gates. */
    private boolean solid(int x, int z) {
        int d = x * x + z * z;
        boolean board = d > ICE_LIMIT && d <= BOARD_LIMIT;
        return !board && !Walk.passable(v, x, GROUND, z);
    }
}
