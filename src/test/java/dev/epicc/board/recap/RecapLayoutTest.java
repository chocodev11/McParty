package dev.epicc.board.recap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RecapLayoutTest {

    @Test
    void fiftyFiveSpacesLieInFiveRowsOfElevenAsWideAsTheCanvas() {
        RecapLayout layout = RecapLayout.of(55);
        assertEquals(11, layout.columns());
        assertEquals(5, layout.rows());
        assertEquals((11.0 * RecapLayout.PITCH + 2 * RecapLayout.SIDE) / RecapLayout.CANVAS_WIDTH, layout.scale(), 1e-9);
    }

    @Test
    void everyTileHasItsOwnPlaceBelowTheHeaderAndInsideTheCanvas() {
        for (int size = 1; size <= 90; size++) {
            RecapLayout layout = RecapLayout.of(size);
            for (int i = 0; i < size; i++) {
                RecapLayout.Point a = layout.centre(i);
                assertTrue(a.x() - 6 >= 0 && a.x() + 6 <= layout.width(), "size " + size + " space " + i);
                assertTrue(a.y() - 6 >= RecapLayout.HEADER && a.y() + 8 <= layout.height(), "size " + size + " space " + i);
                for (int j = 0; j < i; j++) {
                    assertNotEquals(a, layout.centre(j), "size " + size + " spaces " + j + " and " + i);
                }
            }
        }
    }

    @Test
    void neighboursInARowSitOnePitchApartAndAtMostOnePixelOff() {
        for (int size : new int[]{7, 20, 55, 80}) {
            RecapLayout layout = RecapLayout.of(size);
            for (int i = 0; i + 1 < size; i++) {
                if (layout.turn(i)) {
                    continue;
                }
                RecapLayout.Point a = layout.centre(i);
                RecapLayout.Point b = layout.centre(i + 1);
                assertEquals(RecapLayout.PITCH, Math.abs(b.x() - a.x()), 1e-9, "size " + size + " space " + i);
                assertTrue(Math.abs(b.y() - a.y()) <= 1, "size " + size + " space " + i);
                double right = a.x() < b.x() ? b.y() - a.y() : a.y() - b.y();
                assertEquals(right, layout.step(i), 1e-9, "size " + size + " space " + i);
            }
        }
    }

    @Test
    void rowsJoinAtAlternatingEndsOneRowUp() {
        RecapLayout layout = RecapLayout.of(55);
        boolean right = true;
        int turns = 0;
        for (int i = 0; i + 1 < 55; i++) {
            if (!layout.turn(i)) {
                continue;
            }
            RecapLayout.Point a = layout.centre(i);
            RecapLayout.Point b = layout.centre(i + 1);
            assertEquals(a.x(), b.x(), 1e-9);
            assertEquals(-RecapLayout.ROW_PITCH, b.y() - a.y(), 1e-9);
            assertEquals(right, layout.turnsRight(i), "turn after " + i);
            right = !right;
            turns++;
        }
        assertEquals(4, turns);
        assertFalse(layout.turn(54));
    }

    @Test
    void theRoadRunsWithoutJumpsAndBulgesRoundEachTurn() {
        RecapLayout layout = RecapLayout.of(55);
        for (int i = 0; i < 55; i++) {
            assertEquals(layout.centre(i), layout.along(i));
        }
        RecapLayout.Point last = layout.along(0.0);
        for (int k = 1; k <= 5400; k++) {
            RecapLayout.Point next = layout.along(k / 100.0);
            assertTrue(Math.hypot(next.x() - last.x(), next.y() - last.y()) < 0.5, "at " + k / 100.0);
            last = next;
        }
        RecapLayout.Point a = layout.centre(10);
        RecapLayout.Point mid = layout.along(10.5);
        assertEquals(a.x() + RecapLayout.ROW_PITCH / 2.0, mid.x(), 1e-9);
        assertEquals(a.y() - RecapLayout.ROW_PITCH / 2.0, mid.y(), 1e-9);
        assertEquals(layout.centre(21).x() - RecapLayout.ROW_PITCH / 2.0, layout.along(21.5).x(), 1e-9);
    }

    @Test
    void shortBoardsGetBiggerPixelsUpToTheLimit() {
        for (int size : new int[]{1, 3, 10, 20}) {
            double scale = RecapLayout.of(size).scale();
            assertTrue(scale < 1.0 && scale >= RecapLayout.MIN_SCALE, "size " + size);
        }
        assertEquals(RecapLayout.MIN_SCALE, RecapLayout.of(3).scale(), 1e-9);
    }

    @Test
    void tokensOnOneSpaceFanOutEvenlyAndCloserWhenCrowded() {
        assertEquals(0.0, RecapLayout.fan(0, 1), 1e-9);
        assertEquals(-4.0, RecapLayout.fan(0, 2), 1e-9);
        assertEquals(4.0, RecapLayout.fan(1, 2), 1e-9);
        double lastGap = Double.MAX_VALUE;
        for (int count = 2; count <= 8; count++) {
            double sum = 0.0;
            for (int slot = 0; slot < count; slot++) {
                sum += RecapLayout.fan(slot, count);
            }
            assertEquals(0.0, sum, 1e-9, "count " + count);
            double gap = RecapLayout.fan(1, count) - RecapLayout.fan(0, count);
            assertTrue(gap > 0 && gap <= lastGap, "count " + count);
            lastGap = gap;
        }
    }
}
