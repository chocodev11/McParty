package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.brawl.BrawlLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrawlPitTest {

    private static final int GROUND = BrawlPit.GROUND;
    private static final int PIT_FLOOR = BrawlPit.PIT_FLOOR;
    private static final double EYE = 1.62;
    /** The radius {@code minigame.brawl.pit-radius} has by default. */
    private static final double PIT_RADIUS = 4.5;

    private final GreyboxMap map = BrawlPit.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    private final BrawlLayout layout = BrawlLayout.parse(ArenaMap.of(map)).orElseThrow();
    private final Set<Long> reach = Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ()));

    @Test
    void theMarkersFitTheGame() {
        assertEquals(8, layout.spawns().size());
        assertTrue(layout.pit().isPresent());
        assertEquals(Double.NEGATIVE_INFINITY, layout.fallY(), "nothing in the yard leads out of it");
        assertTrue(arena.isValid());
        for (Marker marker : map.markers()) {
            assertTrue(marker.x() >= arena.minX() && marker.x() <= arena.maxX() + 1 && marker.z() >= arena.minZ()
                    && marker.z() <= arena.maxZ() + 1, "outside the box: " + marker);
        }
    }

    @Test
    void theYardIsFortyOneWideAndNobodyLeavesIt() {
        int highest = 0;
        for (int[] at : cells(reach)) {
            assertTrue(Math.abs(at[0]) <= BrawlPit.HALF + 1 && Math.abs(at[2]) <= BrawlPit.HALF + 1,
                    "a way out at " + Arrays.toString(at));
            assertTrue(at[0] >= arena.minX() && at[0] <= arena.maxX() && at[2] >= arena.minZ() && at[2] <= arena.maxZ(),
                    "outside the box at " + Arrays.toString(at));
            highest = Math.max(highest, at[1]);
        }
        assertTrue(arena.maxY() >= highest + 4, "no air over " + highest);
        assertTrue(arena.minY() < PIT_FLOOR);
        assertTrue(level(reach, GROUND).size() > 1000, "ground");
    }

    @Test
    void everySpawnAndThePitCanBeReached() {
        for (Marker spawn : layout.spawns()) {
            assertEquals(GROUND, spawn.y());
            assertTrue(reach.contains(Walk.key(cell(spawn.x()), GROUND, cell(spawn.z()))), "cut off: " + spawn);
        }
        Marker pit = layout.pit().orElseThrow();
        assertTrue(reach.contains(Walk.key(cell(pit.x()), PIT_FLOOR, cell(pit.z()))) || reach.contains(
                Walk.key(cell(pit.x()) + 2, PIT_FLOOR, cell(pit.z()))), "the pit is cut off");
        assertTrue(reach.contains(Walk.key(cell(arena.spawnX()), GROUND, cell(arena.spawnZ()))));
    }

    /** The marker radius covers the hole and nothing else a player can stand on, not even its stairs. */
    @Test
    void theHoleIsNineWideAndOnlyTheHoleCountsAsPit() {
        int west = Integer.MAX_VALUE;
        int east = Integer.MIN_VALUE;
        for (int[] at : cells(reach)) {
            boolean inPit = layout.inPit(at[0] + 0.5, at[2] + 0.5, PIT_RADIUS);
            assertEquals(at[1] == PIT_FLOOR, inPit, "pit and floor disagree at " + Arrays.toString(at));
            if (inPit) {
                west = Math.min(west, at[0]);
                east = Math.max(east, at[0]);
            }
        }
        assertEquals(9, east - west + 1);
        assertTrue(level(reach, PIT_FLOOR).size() > 40);
    }

    @Test
    void fourStairsLeadOutOfTheHole() {
        Set<Long> pit = level(reach, PIT_FLOOR);
        Set<Long> steps = new HashSet<>();
        for (int[] at : cells(level(reach, PIT_FLOOR + 1))) {
            if (v.get(at[0], at[1] - 1, at[2]).contains("stairs")) {
                steps.add(key(at));
            }
        }
        int flights = 0;
        while (!steps.isEmpty()) {
            Set<Long> flight = flood(steps, steps.iterator().next());
            assertTrue(flight.size() >= 3, "a flight narrower than three");
            steps.removeAll(flight);
            flights++;
        }
        assertEquals(4, flights);
        assertFalse(pit.isEmpty());
    }

    @Test
    void noWayIsNarrowerThanThree() {
        Set<Long> level = level(reach, GROUND);
        Set<Long> centres = new HashSet<>();
        Set<Long> wide = new HashSet<>();
        for (int[] at : cells(level)) {
            if (around(at).stream().allMatch(level::contains)) {
                centres.add(key(at));
                wide.addAll(around(at));
            }
        }
        assertTrue(wide.size() >= 0.95 * level.size(), wide.size() + " of " + level.size() + " wide");
        Set<Long> joined = new HashSet<>(Set.of(centres.iterator().next()));
        ArrayDeque<Long> queue = new ArrayDeque<>(joined);
        while (!queue.isEmpty()) {
            for (long next : around(position(queue.poll()))) {
                if (centres.contains(next) && joined.add(next)) {
                    queue.add(next);
                }
            }
        }
        assertEquals(centres.size(), joined.size(), "a narrow way on the ground");
    }

    @Test
    void spawnsAreFarApartLookAtOpenFloorAndSeeNoOtherSpawn() {
        List<Marker> spawns = layout.spawns();
        for (Marker from : spawns) {
            for (double ahead = 0; ahead <= 4; ahead += 0.5) {
                int x = cell(from.x() - Math.sin(Math.toRadians(from.yaw())) * ahead);
                int z = cell(from.z() + Math.cos(Math.toRadians(from.yaw())) * ahead);
                assertTrue(Walk.standable(v, x, GROUND, z), from + " looks at a wall");
            }
            for (Marker to : spawns) {
                if (from == to) {
                    continue;
                }
                assertTrue(Math.hypot(from.x() - to.x(), from.z() - to.z()) >= 12, from + " next to " + to);
                for (double dx : new double[]{-0.3, 0, 0.3}) {
                    for (double dz : new double[]{-0.3, 0, 0.3}) {
                        for (double dy : new double[]{0.2, 1.0, 1.8}) {
                            assertFalse(sees(from.x(), from.y() + EYE, from.z(), to.x() + dx, to.y() + dy, to.z() + dz),
                                    from + " sees " + to);
                        }
                    }
                }
            }
        }
    }

    /** A bow wins at range, so long views have to be rare: the stack, the walls and the pillars cut them. */
    @Test
    void longViewsAreRare() {
        List<int[]> spots = cells(reach).stream()
                .filter(at -> at[1] == GROUND && at[0] % 3 == 0 && at[2] % 3 == 0).toList();
        int views = 0;
        int far = 0;
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                int[] a = spots.get(i);
                int[] b = spots.get(j);
                if (sees(a[0] + 0.5, a[1] + EYE, a[2] + 0.5, b[0] + 0.5, b[1] + EYE, b[2] + 0.5)) {
                    views++;
                    far += Math.hypot(a[0] - b[0], a[2] - b[2]) > 26 ? 1 : 0;
                }
            }
        }
        assertTrue(views > 0);
        assertTrue(far < 0.15 * views, far + " of " + views + " views are longer than 26");
    }

    @Test
    void theMapIsTheSameEveryTime() {
        GreyboxMap again = BrawlPit.build();
        assertEquals(map.markers(), again.markers());
        assertEquals(v.count(), again.voxels().count());
    }

    /** The forge lava, the cistern and the pond are walled in beside and below, so nothing flows once pasted. */
    @Test
    void lavaAndWaterStayPut() {
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};
        int[] liquids = {0};
        v.forEach((x, y, z, state) -> {
            String liquid = liquid(state);
            if (liquid == null) {
                return;
            }
            liquids[0]++;
            for (int[] side : sides) {
                int nx = x + side[0];
                int ny = y + side[1];
                int nz = z + side[2];
                String next = liquid(v.get(nx, ny, nz));
                assertTrue(liquid.equals(next) || next == null && !Walk.passable(v, nx, ny, nz),
                        liquid + " runs into " + v.get(nx, ny, nz) + " at " + nx + " " + ny + " " + nz);
            }
        });
        assertTrue(liquids[0] > 0, "the forge has lava");
    }

    /** Sand and gravel rest on something, lanterns hang from or stand on a block. */
    @Test
    void nothingHangsOnAir() {
        v.forEach((x, y, z, state) -> {
            String id = state.replace("minecraft:", "");
            boolean falls = id.equals("sand") || id.equals("gravel") || id.endsWith("concrete_powder");
            if (falls || id.startsWith("lantern[hanging=false") || id.equals("lantern") || id.equals("torch")) {
                assertFalse(v.isAir(x, y - 1, z), id + " over air at " + x + " " + y + " " + z);
            } else if (id.startsWith("lantern[hanging=true")) {
                assertFalse(v.isAir(x, y + 1, z), id + " under air at " + x + " " + y + " " + z);
            }
        });
    }

    private static String liquid(String state) {
        int bracket = state.indexOf('[');
        String id = (bracket < 0 ? state : state.substring(0, bracket)).replace("minecraft:", "");
        return id.equals("lava") || id.equals("water") ? id : null;
    }

    private boolean sees(double ax, double ay, double az, double bx, double by, double bz) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = (int) (length * 5);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            if (!Walk.passable(v, cell(ax + (bx - ax) * t), cell(ay + (by - ay) * t), cell(az + (bz - az) * t))) {
                return false;
            }
        }
        return true;
    }

    private static int cell(double at) {
        return (int) Math.floor(at);
    }

    private static long key(int[] at) {
        return Walk.key(at[0], at[1], at[2]);
    }

    private static List<int[]> cells(Set<Long> keys) {
        return keys.stream().map(BrawlPitTest::position).toList();
    }

    /** The inverse of {@link Walk#key}. */
    private static int[] position(long key) {
        return new int[]{(short) (key >> 32), (short) (key >> 16), (short) key};
    }

    private static Set<Long> level(Set<Long> from, int y) {
        Set<Long> level = new HashSet<>();
        for (int[] at : cells(from)) {
            if (at[1] == y) {
                level.add(key(at));
            }
        }
        return level;
    }

    private static List<Long> around(int[] at) {
        List<Long> square = new ArrayList<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                square.add(Walk.key(at[0] + dx, at[1], at[2] + dz));
            }
        }
        return square;
    }

    /** The part of {@code cells} on one level that hangs together with {@code start}. */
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
}
