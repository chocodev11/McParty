package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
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

class LaserTagYardTest {

    private static final int GROUND = LaserTagYard.GROUND;
    private static final int ROOF = LaserTagYard.ROOF;
    private static final double EYE = 1.62;
    /** Launch speeds of {@code minigame.laser_tag.jump-pad} in the default config. */
    private static final double PAD_FORWARD = 0.6;
    private static final double PAD_UP = 0.95;

    private final GreyboxMap map = LaserTagYard.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    /** Everywhere a player gets to on foot, jumping gaps of up to three blocks. */
    private final Set<Long> reach = Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ()), 3);

    @Test
    void theDistrictIsEightyWideAndNobodyLeavesIt() {
        assertEquals(80, LaserTagYard.HIGH - LaserTagYard.LOW + 1);
        int highest = 0;
        for (int[] at : cells(reach)) {
            assertTrue(at[0] >= LaserTagYard.LOW && at[0] <= LaserTagYard.HIGH && at[2] >= LaserTagYard.LOW
                    && at[2] <= LaserTagYard.HIGH, "a way out at " + Arrays.toString(at));
            highest = Math.max(highest, at[1]);
        }
        assertTrue(arena.minX() < LaserTagYard.LOW && arena.maxX() > LaserTagYard.HIGH);
        assertTrue(arena.maxY() >= highest + 8, "no air over " + highest);
        assertTrue(level(reach, GROUND).size() > 4000, "ground");
        assertTrue(level(reach, ROOF).size() > 1400, "roofs");
    }

    /** Wide means that a 3x3 square fits; the wide part alone has to lead everywhere. */
    @Test
    void noWayIsNarrowerThanThree() {
        for (int y : new int[]{GROUND, ROOF}) {
            Set<Long> level = level(reach, y);
            Set<Long> centres = new HashSet<>();
            Set<Long> wide = new HashSet<>();
            for (int[] at : cells(level)) {
                if (around(at).stream().allMatch(level::contains)) {
                    centres.add(key(at));
                    wide.addAll(around(at));
                }
            }
            assertTrue(wide.size() >= 0.95 * level.size(), wide.size() + " of " + level.size() + " wide at " + y);
            // one square on overlaps the next, also diagonally as on the skew bridges
            Set<Long> joined = new HashSet<>(Set.of(centres.iterator().next()));
            ArrayDeque<Long> queue = new ArrayDeque<>(joined);
            while (!queue.isEmpty()) {
                for (long next : around(position(queue.poll()))) {
                    if (centres.contains(next) && joined.add(next)) {
                        queue.add(next);
                    }
                }
            }
            assertEquals(centres.size(), joined.size(), "a narrow way at " + y);
        }
    }

    @Test
    void noSpotIsTheOnlyWayToAnother() {
        for (int y : new int[]{GROUND, ROOF}) {
            Set<Long> level = level(reach, y);
            // a low plinth or the hood of a car is a step on the way, not a wall
            cells(level(reach, y + 1)).forEach(at -> level.add(Walk.key(at[0], y, at[2])));
            for (int[] at : cells(level)) {
                if (at[0] % 3 != 0 || at[2] % 3 != 0) {
                    continue;
                }
                Set<Long> rest = new HashSet<>(level);
                around(at).forEach(rest::remove);
                int cutOff = rest.size() - flood(rest, largestStart(rest, at)).size();
                // a few cells behind a lamp or a tree do not make a dead end
                assertTrue(cutOff <= 6, cutOff + " cells have their only way past " + Arrays.toString(at));
            }
        }
    }

    @Test
    void eightStairsLeadUpToTheRoofs() {
        Set<Long> steps = new HashSet<>();
        for (int[] at : cells(level(Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ())), ROOF - 1))) {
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
        assertEquals(8, flights);
    }

    @Test
    void everyJumpPadThrowsARunnerOntoARoof() {
        List<Marker> pads = map.markers("jump_pad");
        assertEquals(8, pads.size());
        for (Marker pad : pads) {
            for (double side : new double[]{-0.9, 0.0, 0.9}) {
                for (double back : new double[]{-0.9, 0.0, 0.9}) {
                    assertEquals(ROOF, fly(pad, side, back), 0.01, pad + " from " + side + " " + back);
                }
            }
        }
    }

    @Test
    void spawnsAreFarApartAndOutOfSight() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(16, spawns.size());
        for (Marker from : spawns) {
            assertTrue(reach.contains(Walk.key(cell(from.x()), (int) from.y(), cell(from.z()))), "cut off: " + from);
            for (double ahead = 0; ahead <= 4; ahead += 0.5) {
                int x = cell(from.x() - Math.sin(Math.toRadians(from.yaw())) * ahead);
                int z = cell(from.z() + Math.cos(Math.toRadians(from.yaw())) * ahead);
                assertTrue(Walk.standable(v, x, (int) from.y(), z), from + " looks at a wall");
            }
            for (Marker to : spawns) {
                if (from == to) {
                    continue;
                }
                assertTrue(Math.hypot(from.x() - to.x(), from.z() - to.z()) >= 20, from + " next to " + to);
                for (double dx : new double[]{-0.5, 0, 0.5}) {
                    for (double dz : new double[]{-0.5, 0, 0.5}) {
                        for (double dy : new double[]{0.2, 1.0, 1.8}) {
                            assertFalse(sees(from.x(), from.y() + EYE, from.z(), to.x() + dx, to.y() + dy, to.z() + dz),
                                    from + " sees " + to);
                        }
                    }
                }
            }
        }
        // the first ones are what a small party gets
        assertTrue(Math.hypot(spawns.get(0).x() - spawns.get(1).x(), spawns.get(0).z() - spawns.get(1).z()) >= 30);
    }

    /** Duels happen over 20 to 35 blocks; a longer view is a rare slit and none crosses the district. */
    @Test
    void nobodyLooksAcrossTheWholeMap() {
        List<int[]> spots = cells(reach).stream()
                .filter(at -> (at[1] == GROUND || at[1] == ROOF) && at[0] % 3 == 0 && at[2] % 3 == 0).toList();
        int views = 0;
        int far = 0;
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                int[] a = spots.get(i);
                int[] b = spots.get(j);
                if (sees(a[0] + 0.5, a[1] + EYE, a[2] + 0.5, b[0] + 0.5, b[1] + EYE, b[2] + 0.5)) {
                    double distance = Math.hypot(a[0] - b[0], a[2] - b[2]);
                    assertTrue(distance < 72, Arrays.toString(a) + " sees " + Arrays.toString(b));
                    views++;
                    far += distance > 45 ? 1 : 0;
                }
            }
        }
        assertTrue(far < 0.02 * views, far + " of " + views + " views are longer than 45");
    }

    /** Blocks are painted without physics, so whatever obeys gravity has to lie on something already. */
    @Test
    void nothingWouldFall() {
        v.forEach((x, y, z, state) -> assertFalse(state.endsWith("_powder") && v.isAir(x, y - 1, z),
                state + " hangs at " + x + " " + y + " " + z));
    }

    /** Feet height where a player lands who sprints over the pad and keeps running; a wall only stops the run. */
    private double fly(Marker pad, double side, double back) {
        double dx = -Math.sin(Math.toRadians(pad.yaw()));
        double dz = Math.cos(Math.toRadians(pad.yaw()));
        double x = pad.x() + side * dz - back * dx;
        double z = pad.z() + side * dx - back * dz;
        double y = pad.y();
        double up = PAD_UP;
        // the first tick still has the friction of the ground
        double run = PAD_FORWARD + 0.1;
        double friction = 0.546;
        for (int tick = 0; tick < 60; tick++) {
            double nextY = y + up;
            if (up < 0 && !Walk.passable(v, cell(x), cell(nextY), cell(z))) {
                return Math.floor(nextY) + 1;
            }
            y = nextY;
            // 0.3 ahead is the front of the player
            int aheadX = cell(x + dx * (run + 0.3));
            int aheadZ = cell(z + dz * (run + 0.3));
            if (Walk.passable(v, aheadX, cell(y), aheadZ) && Walk.passable(v, aheadX, cell(y + 1.8), aheadZ)) {
                x += dx * run;
                z += dz * run;
            } else {
                run = 0;
            }
            up = (up - 0.08) * 0.98;
            run = run * friction + 0.0255;
            friction = 0.91;
        }
        return y;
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
        return keys.stream().map(LaserTagYardTest::position).toList();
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

    /** A cell well away from the closed spot, so that the flood starts on the main part of the level. */
    private static long largestStart(Set<Long> cells, int[] closed) {
        long start = 0;
        double best = -1;
        for (int[] at : cells(cells)) {
            double distance = Math.hypot(at[0] - closed[0], at[2] - closed[2]);
            if (distance > best && cells.containsAll(around(at))) {
                best = distance;
                start = key(at);
            }
        }
        return start;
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
