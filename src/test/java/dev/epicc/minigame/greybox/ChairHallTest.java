package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.chairs.ChairsLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChairHallTest {

    private static final int GROUND = ChairHall.GROUND;
    private static final int FLOOR = ChairHall.FLOOR;
    /** The row of cells at the wall is closed by planters and pilasters. */
    private static final int PLAY = ChairHall.HALF - 1;

    private final GreyboxMap map = ChairHall.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    private final int spawnX = (int) Math.floor(arena.spawnX());
    private final int spawnZ = (int) Math.floor(arena.spawnZ());
    private final Set<Long> reach = Walk.reach(v, spawnX, GROUND, spawnZ, 3);
    private final List<Marker> seats = map.markers("seat");
    private final List<Marker> spawns = map.markers("spawn");

    @Test
    void theIdAndTheTemplateAreThoseOfTheGame() {
        assertEquals("musical_chairs", map.id());
        assertEquals("musical_chairs_arena", map.template());
        assertEquals(ChairHall.TEMPLATE, arena.template());
        assertTrue(arena.isValid());
        assertEquals(map.id() + "_arena", map.template());
    }

    @Test
    void theMarkersFitTheGame() {
        ChairsLayout layout = ChairsLayout.parse(ArenaMap.of(map)).orElseThrow();
        assertEquals(16, layout.seats().size());
        assertEquals(16, layout.spawns().size());
        assertTrue(map.markers("fall").isEmpty());
    }

    /** Nobody gets out of the courtyard, nor onto a planter, a table or the rim of the fountain. */
    @Test
    void everyReachableCellIsOnTheFloorInsideThePlaySpace() {
        for (long key : reach) {
            int x = (short) (key >> 32);
            int y = (short) (key >> 16);
            int z = (short) key;
            assertEquals(GROUND, y, "off the floor at " + x + " " + z);
            assertTrue(Math.abs(x) <= PLAY && Math.abs(z) <= PLAY, "a way out at " + x + " " + z);
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ());
        }
        assertTrue(arena.maxY() >= GROUND + 4, "no air over the floor");
        assertTrue(arena.minY() < FLOOR);
        for (int y = GROUND + 1; y <= GROUND + 6; y++) {
            for (int x = -ChairHall.HALF; x <= ChairHall.HALF; x++) {
                assertFalse(reach.contains(Walk.key(x, y, ChairHall.HALF)));
                assertFalse(reach.contains(Walk.key(ChairHall.HALF, y, x)));
            }
        }
    }

    @Test
    void everyFreeCellOfTheFloorIsReached() {
        int free = 0;
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                if (Walk.standable(v, x, GROUND, z)) {
                    free++;
                    assertTrue(reach.contains(Walk.key(x, GROUND, z)), "cut off: " + x + " " + z);
                }
            }
        }
        assertEquals(free, reach.size());
        assertTrue(free > 700, "only " + free + " free cells");
    }

    /** A table is a block of cloth with a slab or its raised runner on it: too high to climb and with no way under it. */
    @Test
    void theTablesCannotBeClimbedOrCrossed() {
        int tables = 0;
        for (int quarter = 0; quarter < 4; quarter++) {
            for (int z = ChairHall.TABLE_Z0; z <= ChairHall.TABLE_Z1; z++) {
                for (int x = ChairHall.TABLE_X0; x <= ChairHall.TABLE_X1; x++) {
                    int tx = x;
                    int tz = z;
                    for (int i = 0; i < quarter; i++) {
                        int next = -tz;
                        tz = tx;
                        tx = next;
                    }
                    assertFalse(Walk.passable(v, tx, GROUND, tz), "open under the table at " + tx + " " + tz);
                    assertTrue(v.get(tx, GROUND + 1, tz).contains("slab") || v.get(tx, GROUND + 1, tz).contains("planks"));
                    assertFalse(reach.contains(Walk.key(tx, GROUND, tz)));
                    assertFalse(reach.contains(Walk.key(tx, GROUND + 1, tz)));
                    assertFalse(reach.contains(Walk.key(tx, GROUND + 2, tz)));
                    tables++;
                }
            }
        }
        assertEquals(4 * 14, tables);
    }

    @Test
    void sixteenSeatsStandInThreeRingsRoundTheFountain() {
        assertEquals(16, seats.size());
        List<Double> radii = seats.stream().map(seat -> Math.hypot(seat.x() - 0.5, seat.z() - 0.5)).sorted().toList();
        assertTrue(radii.subList(0, 4).stream().allMatch(r -> r > 5.0 && r < 7.0), radii.toString());
        assertTrue(radii.subList(4, 12).stream().allMatch(r -> r > 10.0 && r < 12.0), radii.toString());
        assertTrue(radii.subList(12, 16).stream().allMatch(r -> r > 14.0 && r < 17.0), radii.toString());
        Set<Long> cells = new HashSet<>();
        for (Marker seat : seats) {
            cells.add(Walk.key((int) Math.floor(seat.x()), 0, (int) Math.floor(seat.z())));
        }
        assertEquals(16, cells.size(), "two seats on one cell");
        // quarter-turn symmetry: the turned cell of every seat is a seat
        for (Marker seat : seats) {
            int x = (int) Math.floor(seat.x());
            int z = (int) Math.floor(seat.z());
            assertTrue(cells.contains(Walk.key(-z, 0, x)), "no turned partner for " + x + " " + z);
        }
    }

    @Test
    void everySeatIsOnAnOpenPadAndLooksAtTheFountain() {
        for (Marker seat : seats) {
            int x = (int) Math.floor(seat.x());
            int z = (int) Math.floor(seat.z());
            String where = seat.x() + " " + seat.z();
            assertEquals(x + 0.5, seat.x(), 1e-9, where);
            assertEquals(z + 0.5, seat.z(), 1e-9, where);
            assertEquals(GROUND, seat.y(), 1e-9, where);
            assertTrue(reach.contains(Walk.key(x, GROUND, z)), "unreachable seat " + where);
            // the chair is a display of one block, and its sitter needs the head room
            for (int dy = 0; dy <= 3; dy++) {
                assertTrue(v.isAir(x, GROUND + dy, z), "no room over the seat at " + where);
            }
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    assertTrue(v.get(x + dx, FLOOR, z + dz).equals("minecraft:polished_andesite") || isApron(x + dx, z + dz),
                            "pad at " + where);
                    assertTrue(v.isAir(x + dx, GROUND, z + dz), "something stands next to the seat at " + where);
                }
            }
            assertTrue(Math.max(Math.abs(x), Math.abs(z)) <= PLAY - 3, "seat too close to the wall: " + where);
            double yaw = Math.floorMod(Math.round(seat.yaw()), 360);
            assertEquals(0.0, yaw % 90.0, 1e-9, "yaw off the axes at " + where);
            double lookX = -Math.sin(Math.toRadians(seat.yaw()));
            double lookZ = Math.cos(Math.toRadians(seat.yaw()));
            assertTrue(lookX * (0.5 - seat.x()) + lookZ * (0.5 - seat.z()) > 3.0, "seat looks away from the fountain: " + where);
        }
        for (int i = 0; i < seats.size(); i++) {
            for (int j = i + 1; j < seats.size(); j++) {
                double distance = Math.hypot(seats.get(i).x() - seats.get(j).x(), seats.get(i).z() - seats.get(j).z());
                assertTrue(distance >= 4.0, "seats " + i + " and " + j + " are only " + distance + " apart");
            }
        }
    }

    private boolean isApron(int x, int z) {
        return x * x + z * z <= ChairHall.APRON * ChairHall.APRON + ChairHall.APRON;
    }

    @Test
    void sixteenSpawnsRunOnceRoundTheCircleFacingTheFountain() {
        assertEquals(16, spawns.size());
        Set<Long> cells = new HashSet<>();
        double previous = -Math.PI;
        for (Marker spawn : spawns) {
            int x = (int) Math.floor(spawn.x());
            int z = (int) Math.floor(spawn.z());
            assertEquals(x + 0.5, spawn.x(), 1e-9);
            assertTrue(reach.contains(Walk.key(x, GROUND, z)), "unreachable spawn at " + x + " " + z);
            assertTrue(cells.add(Walk.key(x, 0, z)), "two spawns on " + x + " " + z);
            double angle = Math.atan2(spawn.z() - 0.5, spawn.x() - 0.5);
            if (angle < previous - 1e-9 && spawn != spawns.getFirst()) {
                angle += 2.0 * Math.PI;
            }
            assertTrue(angle >= previous - 1e-9 || spawn == spawns.getFirst(), "out of order at " + x + " " + z);
            previous = spawn == spawns.getFirst() ? angle : Math.max(previous, angle);
            double lookX = -Math.sin(Math.toRadians(spawn.yaw()));
            double lookZ = Math.cos(Math.toRadians(spawn.yaw()));
            assertTrue(lookX * (0.5 - spawn.x()) + lookZ * (0.5 - spawn.z()) > 7.0, "spawn looks away at " + x + " " + z);
            assertTrue(Math.hypot(spawn.x() - 0.5, spawn.z() - 0.5) > 8.0 && Math.hypot(spawn.x() - 0.5, spawn.z() - 0.5) < 10.0);
            for (Marker seat : seats) {
                assertTrue(Math.hypot(seat.x() - spawn.x(), seat.z() - spawn.z()) >= 2.5, "spawn on a seat at " + x + " " + z);
            }
        }
    }

    /** The game gives n players every 16 / n-th spawn; those must lie apart. */
    @Test
    void aSmallPartyStartsSpreadOverTheWholeCourtyard() {
        for (int players : new int[]{2, 4, 8}) {
            int[] picked = ArenaSpawns.spread(spawns.size(), players);
            double nearest = Double.MAX_VALUE;
            for (int i = 0; i < players; i++) {
                for (int j = i + 1; j < players; j++) {
                    Marker a = spawns.get(picked[i]);
                    Marker b = spawns.get(picked[j]);
                    nearest = Math.min(nearest, Math.hypot(a.x() - b.x(), a.z() - b.z()));
                }
            }
            double chord = 2.0 * ChairHall.SPAWN_RING * Math.sin(Math.PI / players);
            assertTrue(nearest >= 0.9 * chord, players + " players, nearest " + nearest + " of " + chord);
        }
    }

    @Test
    void theArenaSpawnStandsInTheOpenOnTheSouthLane() {
        assertTrue(Walk.standable(v, spawnX, GROUND, spawnZ));
        assertTrue(spawnZ > 0);
        for (int z = spawnZ - 3; z <= spawnZ + 3; z++) {
            for (int x = spawnX - 3; x <= spawnX + 3; x++) {
                assertTrue(Walk.standable(v, x, GROUND, z), "not clear at " + x + " " + z);
            }
        }
        assertEquals(180.0f, arena.spawnYaw());
    }

    /** Wide means that a 3x3 square fits; the wide part alone has to lead everywhere. */
    @Test
    void noWayIsNarrowerThanThree() {
        Set<Long> centres = new HashSet<>();
        Set<Long> wide = new HashSet<>();
        for (int x = -PLAY; x <= PLAY; x++) {
            for (int z = -PLAY; z <= PLAY; z++) {
                if (squareFits(x, z)) {
                    centres.add(Walk.key(x, GROUND, z));
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            wide.add(Walk.key(x + dx, GROUND, z + dz));
                        }
                    }
                }
            }
        }
        assertTrue(wide.size() >= 0.97 * reach.size(), wide.size() + " of " + reach.size() + " wide");
        // the squares overlap into one connected area, also diagonally
        Set<Long> joined = new HashSet<>();
        List<int[]> queue = new ArrayList<>();
        queue.add(new int[]{spawnX, spawnZ});
        joined.add(Walk.key(spawnX, GROUND, spawnZ));
        for (int i = 0; i < queue.size(); i++) {
            int[] at = queue.get(i);
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    long next = Walk.key(at[0] + dx, GROUND, at[1] + dz);
                    if (centres.contains(next) && joined.add(next)) {
                        queue.add(new int[]{at[0] + dx, at[1] + dz});
                    }
                }
            }
        }
        assertEquals(centres.size(), joined.size(), "a narrow way between wide areas");
    }

    private boolean squareFits(int x, int z) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (!reach.contains(Walk.key(x + dx, GROUND, z + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Nothing in the courtyard is a single step: every solid cell on the floor carries a second block. */
    @Test
    void nothingOnTheFloorIsAStepUp() {
        for (int x = -ChairHall.HALF; x <= ChairHall.HALF; x++) {
            for (int z = -ChairHall.HALF; z <= ChairHall.HALF; z++) {
                if (Walk.passable(v, x, GROUND, z) || v.get(x, GROUND, z).contains("water")) {
                    continue;
                }
                assertFalse(Walk.passable(v, x, GROUND + 1, z), "a step up at " + x + " " + z);
            }
        }
    }

    /** Tree crowns, lamps and arches stay clear of a runner's head and jump. */
    @Test
    void nothingHangsLowOverTheFloor() {
        for (long key : reach) {
            int x = (short) (key >> 32);
            int z = (short) key;
            for (int y = GROUND + 2; y <= GROUND + 3; y++) {
                assertTrue(Walk.passable(v, x, y, z), "low overhang at " + x + " " + y + " " + z);
            }
        }
    }

    /** The deck is two blocks over the floor behind a closed front, and the arena spawn looks straight at it. */
    @Test
    void theBandstandIsOutOfReachWhereTheArenaSpawnLooks() {
        for (int x = -ChairHall.STAGE; x <= ChairHall.STAGE; x++) {
            assertFalse(Walk.passable(v, x, GROUND, -ChairHall.HALF), "open front at " + x);
            assertFalse(Walk.passable(v, x, GROUND + 1, -ChairHall.HALF), "low front at " + x);
            for (int z = ChairHall.STAGE_BACK + 1; z <= -ChairHall.HALF; z++) {
                assertTrue(Walk.standable(v, x, ChairHall.DECK, z) || !Walk.passable(v, x, ChairHall.DECK, z));
                assertFalse(reach.contains(Walk.key(x, ChairHall.DECK, z)));
            }
        }
        assertEquals("minecraft:jukebox", v.get(0, ChairHall.DECK, -19));
        int notes = 0;
        for (int x = -ChairHall.STAGE; x <= ChairHall.STAGE; x++) {
            for (int z = ChairHall.STAGE_BACK + 1; z <= -ChairHall.HALF; z++) {
                notes += v.get(x, ChairHall.DECK, z).equals("minecraft:note_block") ? 1 : 0;
            }
        }
        assertTrue(notes >= 4, notes + " note blocks");
        assertEquals(0.0, -Math.sin(Math.toRadians(arena.spawnYaw())), 1e-9);
        assertTrue(Math.cos(Math.toRadians(arena.spawnYaw())) < -0.99, "the arena spawn does not look north");
        assertTrue(Math.abs(arena.spawnX() - 0.5) < ChairHall.STAGE);
    }

    /** Cakes, candles and pots stand on full blocks, never in the air over a slab. */
    @Test
    void theDressingStandsOnFullBlocks() {
        List<String> problems = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (!(state.contains("cake") || state.contains("candle") || state.contains("potted_"))) {
                return;
            }
            String below = v.get(x, y - 1, z);
            if (below.equals(Voxels.AIR) || below.contains("type=bottom") || below.contains("carpet")) {
                problems.add(state + " at " + x + " " + y + " " + z + " on " + below);
            }
        });
        assertTrue(problems.isEmpty(), problems.toString());
    }

    /** The basin and the bowl on the column hold their water on every side and below. */
    @Test
    void everyPoolOfWaterIsClosed() {
        List<String> leaks = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (!state.equals("minecraft:water")) {
                return;
            }
            for (int[] next : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) {
                if (v.isAir(x + next[0], y + next[1], z + next[2])) {
                    leaks.add(x + " " + y + " " + z);
                }
            }
        });
        assertTrue(leaks.isEmpty(), "water runs out at " + leaks);
        assertEquals("minecraft:water", v.get(1, GROUND + 3, 0), "no water in the bowl");
    }

    @Test
    void theFountainHoldsStillWaterAndItsColumnIsTheLandmark() {
        int water = 0;
        for (int x = -ChairHall.BASIN; x <= ChairHall.BASIN; x++) {
            for (int z = -ChairHall.BASIN; z <= ChairHall.BASIN; z++) {
                if (!v.get(x, GROUND, z).equals("minecraft:water")) {
                    continue;
                }
                water++;
                for (int[] next : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    String beside = v.get(x + next[0], GROUND, z + next[1]);
                    assertTrue(!beside.equals(Voxels.AIR), "water would run out at " + x + " " + z);
                }
                assertTrue(v.isAir(x, GROUND + 1, z) || (x == 0 && z == 0));
            }
        }
        assertTrue(water >= 8, water + " water cells");
        int top = GROUND;
        for (int y = GROUND; y <= v.maxY(); y++) {
            if (!v.isAir(0, y, 0)) {
                top = y;
            }
        }
        assertTrue(top >= GROUND + 10, "the column is only " + (top - GROUND) + " high");
        assertFalse(reach.contains(Walk.key(0, GROUND, 0)));
    }

    @Test
    void nothingFloatsAndNothingFalls() {
        List<String> problems = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            String id = state.substring(state.indexOf(':') + 1);
            String at = id + " at " + x + " " + y + " " + z;
            if (id.startsWith("sand") || id.startsWith("gravel") || id.contains("concrete_powder") || id.contains("torch")) {
                problems.add("falls or hangs: " + at);
            }
            // a standing lantern needs a block under it, a hanging one a block over it
            if (state.equals("minecraft:lantern") && v.isAir(x, y - 1, z)) {
                problems.add("lantern on nothing: " + at);
            }
            if (state.startsWith("minecraft:lantern[hanging=true") && v.isAir(x, y + 1, z)) {
                problems.add("lantern hanging from nothing: " + at);
            }
        });
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void theMapIsTheSameEveryTime() {
        GreyboxMap again = ChairHall.build();
        assertEquals(v.count(), again.voxels().count());
        assertEquals(map.markers(), again.markers());
        for (int y = GROUND - 2; y <= GROUND + 20; y += 3) {
            for (int x = -30; x <= 30; x += 7) {
                for (int z = -30; z <= 30; z += 5) {
                    assertEquals(v.get(x, y, z), again.voxels().get(x, y, z));
                }
            }
        }
        assertTrue(v.maxX() - v.minX() < 250 && v.maxY() - v.minY() < 160 && v.maxZ() - v.minZ() < 250);
    }
}
