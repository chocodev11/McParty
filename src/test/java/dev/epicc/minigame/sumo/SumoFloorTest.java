package dev.epicc.minigame.sumo;

import dev.epicc.minigame.sumo.SumoFloor.Column;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SumoFloorTest {

    /** Columns round the block 0, 0, whose middle is the centre 0.5, 0.5: a column's offset is its coordinate. */
    private static List<Column> disc(int r) {
        List<Column> columns = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= r * r + r) {
                    columns.add(new Column(x, z));
                }
            }
        }
        return columns;
    }

    private static SumoFloor floor(Set<Column> columns) {
        return new SumoFloor(0.5, 0.5, columns);
    }

    /** What a shrink to {@code radius} must take, worked out from the squared offsets alone. */
    private static Set<Column> beyond(Set<Column> columns, double radius) {
        return columns.stream().filter(c -> c.x() * c.x() + c.z() * c.z() > radius * radius)
                .collect(Collectors.toSet());
    }

    /** Rows of the picture are z and its characters x; every '#' is a column with floor. */
    private static Set<Column> drawn(String... rows) {
        Set<Column> columns = new HashSet<>();
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) {
                if (rows[z].charAt(x) == '#') {
                    columns.add(new Column(x, z));
                }
            }
        }
        return columns;
    }

    @Test
    void theStartRadiusFitsThePlayersAndNeverExceedsTheFloor() {
        assertEquals(11.5, SumoFloor.startRadius(11.5, 8, 3.0));
        assertEquals(11.5, SumoFloor.startRadius(11.5, 12, 3.0));
        assertEquals(6.0, SumoFloor.startRadius(11.5, 2, 3.0));
        assertEquals(8.0, SumoFloor.startRadius(11.5, 4, 3.0));
        assertEquals(7.0, SumoFloor.startRadius(7.0, 20, 3.0));
        // a minimum above the player rule wins, but a floor smaller than the minimum stays as it is
        assertEquals(9.0, SumoFloor.startRadius(11.5, 2, 9.0));
        assertEquals(2.5, SumoFloor.startRadius(2.5, 2, 3.0));
    }

    @Test
    void aStepTakesOneBlockOffTheRadiusDownToTheMinimum() {
        assertEquals(10.5, SumoFloor.shrunk(11.5, 3.0));
        assertEquals(3.5, SumoFloor.shrunk(4.5, 3.0));
        assertEquals(3.0, SumoFloor.shrunk(3.5, 3.0));
        assertEquals(3.0, SumoFloor.shrunk(3.0, 3.0));
    }

    @Test
    void aColumnGoesWhenItsMiddleIsFurtherThanTheRadius() {
        Set<Column> columns = Set.of(new Column(5, 0), new Column(0, -5), new Column(-4, 3), new Column(3, 4));
        SumoFloor floor = floor(columns);
        // all four middles are exactly 5 from the centre: d² = 25 is not above 5², so they stay
        assertEquals(List.of(), floor.beyond(5.0));
        assertEquals(columns, new HashSet<>(floor.beyond(4.99)));
        assertEquals(4, floor.size());
    }

    @Test
    void aRoundFloorLosesItsOuterRingAtEveryStepDownToTheMinimum() {
        Set<Column> remaining = new HashSet<>(disc(11));
        SumoFloor floor = floor(remaining);
        assertEquals(remaining.size(), floor.size());
        assertEquals(List.of(), floor.beyond(11.5), "the demo floor starts with nothing to trim");
        double radius = 11.5;
        int steps = 0;
        while (radius > 3.0) {
            radius = SumoFloor.shrunk(radius, 3.0);
            Set<Column> expected = beyond(remaining, radius);
            assertTrue(expected.size() > 0, "a step that takes nothing at radius " + radius);
            assertEquals(expected, new HashSet<>(floor.cut(radius)), "radius " + radius);
            remaining.removeAll(expected);
            assertEquals(remaining.size(), floor.size());
            steps++;
        }
        assertEquals(9, steps);
        // the disc of radius 3 is what is left: the 29 columns with d² <= 9
        assertEquals(29, floor.size());
    }

    @Test
    void theFirstStepOfTheFullDiscTakesOnlyItsOuterRing() {
        SumoFloor floor = floor(new HashSet<>(disc(11)));
        Set<Column> cut = new HashSet<>(floor.cut(10.5));
        assertTrue(cut.contains(new Column(11, 0)));
        assertTrue(cut.contains(new Column(0, -11)));
        assertTrue(cut.contains(new Column(8, 8)));
        assertTrue(cut.stream().allMatch(c -> c.x() * c.x() + c.z() * c.z() > 110.25));
        assertTrue(!cut.contains(new Column(10, 0)) && !cut.contains(new Column(7, 7)));
    }

    @Test
    void theWarningNamesExactlyTheColumnsTheStepRemoves() {
        SumoFloor floor = floor(new HashSet<>(disc(11)));
        int size = floor.size();
        double next = SumoFloor.shrunk(11.5, 3.0);
        List<Column> warned = floor.beyond(next);
        assertEquals(size, floor.size(), "warning must not touch the floor");
        assertEquals(warned, floor.cut(next));
        assertEquals(List.of(), floor.beyond(next), "nothing left to warn about");
    }

    @Test
    void aSquareRingShrinksFromItsCornersAndAHollowOneKeepsItsHole() {
        Set<Column> square = new HashSet<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                square.add(new Column(x, z));
            }
        }
        SumoFloor floor = floor(new HashSet<>(square));
        // corners are 5.66 out, the middle of a side 4: the corners go first, and nothing else at radius 5
        assertEquals(Set.of(new Column(-4, -4), new Column(-4, 4), new Column(4, -4), new Column(4, 4)),
                new HashSet<>(floor.cut(5.0)));
        assertEquals(77, floor.size());
        assertEquals(beyond(square, 4.0).size() - 4, floor.cut(4.0).size());
        assertEquals(List.of(), floor.beyond(4.0));
        assertTrue(floor.beyond(3.0).contains(new Column(4, 0)));

        Set<Column> hollow = new HashSet<>();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) > 2) {
                    hollow.add(new Column(x, z));
                }
            }
        }
        SumoFloor ring = floor(new HashSet<>(hollow));
        assertEquals(beyond(hollow, 4.0), new HashSet<>(ring.cut(4.0)));
        assertEquals(hollow.size() - beyond(hollow, 4.0).size(), ring.size());
        // the hole is still a hole: no column of it appeared, and every one left lies within 4 of the middle
        assertEquals(List.of(), ring.beyond(4.0));
        assertTrue(ring.beyond(2.0).stream().noneMatch(c -> Math.max(Math.abs(c.x()), Math.abs(c.z())) <= 2));
    }

    @Test
    void theCentreOfTheFloorDoesNotHaveToBeTheOrigin() {
        SumoFloor floor = new SumoFloor(20.5, -30.5, List.of(new Column(25, -31), new Column(26, -31),
                new Column(20, -35), new Column(20, -26)));
        // the middles are 5, 6, 4 and 5 from 20.5, -30.5
        assertEquals(List.of(new Column(26, -31)), floor.beyond(5.5));
        assertEquals(List.of(new Column(25, -31), new Column(26, -31), new Column(20, -26)), floor.beyond(4.5));
    }

    @Test
    void theFloorIsTheColumnsThatJoinTheSeedEdgeToEdge() {
        Set<Column> floor = drawn(
                "###.....##",
                "###.....##",
                "####.#..#.",
                "###..#....",
                "###.......");
        // a pillar of two apart at x 5, a block at the far corner, and the floor with a bump at (3, 2)
        List<Column> island = SumoFloor.island(List.of(new Column(1, 1)), floor::contains);
        assertEquals(drawn(
                "###",
                "###",
                "####",
                "###",
                "###"), new HashSet<>(island));
        assertEquals(island.size(), new HashSet<>(island).size());
    }

    @Test
    void aSeedWithoutFloorGrowsNothingAndATouchingCornerIsNotJoined() {
        Set<Column> floor = drawn(
                "##..",
                "##..",
                "..##",
                "..##");
        assertEquals(List.of(), SumoFloor.island(List.of(new Column(3, 0)), floor::contains));
        assertEquals(drawn("##", "##"), new HashSet<>(SumoFloor.island(List.of(new Column(0, 0)), floor::contains)));
        assertEquals(floor, new HashSet<>(SumoFloor.island(List.of(new Column(0, 0), new Column(3, 3)),
                floor::contains)));
    }
}
