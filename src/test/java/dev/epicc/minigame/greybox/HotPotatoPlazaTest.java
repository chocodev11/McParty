package dev.epicc.minigame.greybox;

import dev.epicc.minigame.HotPotatoPlaza;
import dev.epicc.minigame.MinigameArenaSpec;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotPotatoPlazaTest {

    private static final int GROUND = 64;
    private static final int UPPER = GROUND + 4;
    /** Half the open field, and the outermost ring of the arcade and of the deck over it. */
    private static final int FIELD = 30;
    private static final int OUTER = 36;
    /** From here on |x| + |z| is under the deck, which cuts the corners of the field. */
    private static final int DECK_CUT = 56;

    private final GreyboxMap map = HotPotatoPlaza.map(arena(50));
    private final Voxels v = map.voxels();

    @Test
    void fitsTheDefaultArenaBoxAndNothingSmallerThanItsFronts() {
        assertTrue(HotPotatoPlaza.fits(arena(50)));
        assertTrue(HotPotatoPlaza.fits(arena(37)));
        assertFalse(HotPotatoPlaza.fits(arena(36)));
    }

    /** Eight players start in the middle, so it is flat and clear far beyond them. */
    @Test
    void theMiddleIsFlatAndClear() {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                assertTrue(Walk.standable(v, x, GROUND, z), x + " " + z);
            }
        }
    }

    @Test
    void obstaclesCoverLittleOfTheFieldAndLeaveTheSkyOpen() {
        int blocked = 0;
        for (int x = -FIELD; x <= FIELD; x++) {
            for (int z = -FIELD; z <= FIELD; z++) {
                boolean free = Walk.passable(v, x, GROUND, z);
                if (!free && !flight(x, z)) {
                    blocked++;
                }
                for (int y = GROUND; free && Math.abs(x) + Math.abs(z) < DECK_CUT && y < GROUND + 5; y++) {
                    assertTrue(Walk.passable(v, x, y, z), "roof over " + x + " " + z + " at " + y);
                }
            }
        }
        int cells = (2 * FIELD + 1) * (2 * FIELD + 1);
        assertTrue(blocked * 100 <= cells * 8, blocked + " of " + cells + " cells blocked");
    }

    /** Any two things on the ground that cannot be walked through are five blocks apart or touch. */
    @Test
    void everyLaneIsAtLeastFiveWide() {
        List<Set<List<Integer>>> props = obstacles();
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
        assertTrue(narrowest >= 5.0, narrowest + " from " + where);
    }

    @Test
    void everyQuarterHasItsObstaclesOnTheSameCells() {
        for (int x = -OUTER; x <= OUTER; x++) {
            for (int z = -OUTER; z <= OUTER; z++) {
                assertEquals(Walk.passable(v, x, GROUND, z), Walk.passable(v, -z, GROUND, x), x + " " + z);
            }
        }
    }

    @Test
    void everyFreeCellOfBothLevelsCanBeReached() {
        Set<Long> reached = Walk.reach(v, 0, GROUND, 0);
        for (int x = -OUTER; x <= OUTER; x++) {
            for (int z = -OUTER; z <= OUTER; z++) {
                boolean deck = Math.max(Math.abs(x), Math.abs(z)) > FIELD;
                for (int y = GROUND; y <= (deck ? UPPER : GROUND); y += UPPER - GROUND) {
                    if (Walk.standable(v, x, y, z)) {
                        assertTrue(reached.contains(Walk.key(x, y, z)), x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    @Test
    void nobodyGetsOntoTheRoofsOrIntoTheLake() {
        for (long key : Walk.reach(v, 0, GROUND, 0, 4)) {
            int x = (short) (key >> 32);
            int y = (short) (key >> 16);
            int z = (short) key;
            assertTrue(Math.max(Math.abs(x), Math.abs(z)) <= OUTER && y <= UPPER + 4, x + " " + y + " " + z);
        }
    }

    @Test
    void eightFlightsFiveWideLeadUp() {
        v.quarters(0, 0, turn -> {
            for (int middle : new int[]{-12, 12}) {
                for (int x = middle - 2; x <= middle + 2; x++) {
                    for (int step = 0; step < 4; step++) {
                        assertTrue(Walk.standable(v, turn.x(x, -27 - step), GROUND + 1 + step, turn.z(x, -27 - step)), x + " " + step);
                    }
                }
            }
        });
    }

    /** The deck stays one loop when it is cut on any one side, and is five blocks wide everywhere. */
    @Test
    void theDeckIsAWideLoopWithAnOpenEdge() {
        v.quarters(0, 0, turn -> {
            int open = 0;
            for (int x = -OUTER; x <= OUTER; x++) {
                int wide = 0;
                for (int z = -OUTER; z < -FIELD; z++) {
                    wide += deckRow(turn.x(x, z), turn.z(x, z)) > 0 ? 1 : 0;
                }
                assertTrue(wide >= 5, "deck " + wide + " wide at " + x);
                if (Math.abs(x) <= FIELD && Walk.passable(v, turn.x(x, -31), UPPER + 1, turn.z(x, -31))) {
                    open++;
                }
            }
            assertTrue(open >= 59, "only " + open + " of 61 edge columns are open");
        });
        Set<List<Integer>> seen = new HashSet<>(Set.of(List.of(1, -33)));
        ArrayDeque<List<Integer>> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            List<Integer> at = queue.poll();
            for (Facing facing : Facing.values()) {
                List<Integer> next = List.of(at.get(0) + facing.dx(), at.get(1) + facing.dz());
                int row = deckRow(next.get(0), next.get(1));
                boolean cut = next.get(0) == 0 && next.get(1) < 0;
                if (!cut && row > 0 && Math.abs(row - deckRow(at.get(0), at.get(1))) <= 1 && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        assertTrue(seen.contains(List.of(-1, -33)));
    }

    @Test
    void markersStandFreeAndFair() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(16, spawns.size());
        assertEquals(8, map.markers("pickup").size());
        assertEquals(4, map.markers("pickup").stream().filter(m -> m.y() > UPPER).count());
        assertEquals(1, map.markers("center").size());
        for (Marker m : map.markers()) {
            assertTrue(Walk.standable(v, (int) Math.floor(m.x()), (int) m.y(), (int) Math.floor(m.z())), m.toString());
        }
        for (Marker m : spawns) {
            double dx = 0.5 - m.x();
            double dz = 0.5 - m.z();
            assertEquals(11.2, Math.hypot(dx, dz), 0.5, m.toString());
            double yaw = Math.toRadians(m.yaw());
            assertEquals(1.0, (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / Math.hypot(dx, dz), 0.001, "faces away: " + m);
            assertTrue(spawns.stream().filter(o -> o != m).allMatch(o -> Math.hypot(o.x() - m.x(), o.z() - m.z()) >= 4.0));
        }
    }

    /** The blueprint is painted without physics, so water must already lie still. */
    @Test
    void theLakeIsClosedInAndEveryBlockExists() {
        Set<String> unknown = new TreeSet<>();
        v.forEach((x, y, z, state) -> {
            int end = state.indexOf('[');
            String block = state.substring("minecraft:".length(), end < 0 ? state.length() : end);
            if (Material.getMaterial(block.toUpperCase(Locale.ROOT)) == null) {
                unknown.add(block);
            }
            if (block.equals("water")) {
                assertFalse(v.isAir(x, y - 1, z), "no bed at " + x + " " + z);
                for (Facing f : Facing.values()) {
                    assertFalse(v.isAir(x + f.dx(), y, z + f.dz()), "open water at " + x + " " + z);
                }
            }
        });
        assertEquals(Set.of(), unknown);
    }

    /** Height at which a player stands on the deck or a bridge in this column, 0 where there is neither. */
    private int deckRow(int x, int z) {
        for (int y = UPPER + 1; y >= UPPER; y--) {
            if (Walk.standable(v, x, y, z)) {
                return y;
            }
        }
        return 0;
    }

    private static boolean flight(int x, int z) {
        int along = Math.min(Math.abs(x), Math.abs(z));
        return along >= 10 && along <= 14 && Math.max(Math.abs(x), Math.abs(z)) >= 27;
    }

    /** Everything on the ground a player cannot walk through, in groups of touching cells. */
    private List<Set<List<Integer>>> obstacles() {
        List<Set<List<Integer>>> groups = new ArrayList<>();
        Set<List<Integer>> seen = new HashSet<>();
        for (int x = -OUTER - 1; x <= OUTER + 1; x++) {
            for (int z = -OUTER - 1; z <= OUTER + 1; z++) {
                if (Walk.passable(v, x, GROUND, z) || !seen.add(List.of(x, z))) {
                    continue;
                }
                Set<List<Integer>> group = new HashSet<>(Set.of(List.of(x, z)));
                ArrayDeque<List<Integer>> queue = new ArrayDeque<>(group);
                while (!queue.isEmpty()) {
                    List<Integer> at = queue.poll();
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            List<Integer> next = List.of(at.get(0) + dx, at.get(1) + dz);
                            if (Math.max(Math.abs(next.get(0)), Math.abs(next.get(1))) <= OUTER + 1
                                    && !Walk.passable(v, next.get(0), GROUND, next.get(1)) && seen.add(next)) {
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

    private static MinigameArenaSpec arena(int half) {
        return new MinigameArenaSpec("hot_potato_arena", 0.5, GROUND, 0.5, 0.0f, 0.0f, -half, 0, -half, half, 256, half);
    }
}
