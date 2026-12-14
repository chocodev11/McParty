package dev.epicc.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

final class BoardSpaceLayoutTest {

    @Test
    void startAndFinishAlwaysPlacedAndAllNormalWhenDisabled() {
        BoardSpaceLayout disabled = BoardSpaceLayout.generate(12, 42L, false);
        assertEquals(BoardSpaceType.START, disabled.typeAt(0));
        assertEquals(BoardSpaceType.FINISH, disabled.typeAt(11));
        for (int i = 1; i < 11; i++) {
            assertEquals(BoardSpaceType.NORMAL, disabled.typeAt(i));
        }
    }

    @Test
    void earlyIndicesSafeAndTrapsEventsNeverAdjacentAcrossSeeds() {
        for (long seed = 0; seed < 100; seed++) {
            BoardSpaceLayout layout = BoardSpaceLayout.generate(40, seed, true);
            BoardSpaceLayout replay = BoardSpaceLayout.generate(40, seed, true);
            assertEquals(layout.all(), replay.all());

            assertEquals(BoardSpaceType.START, layout.typeAt(0));
            assertEquals(BoardSpaceType.FINISH, layout.typeAt(39));
            assertNotEquals(BoardSpaceType.TRAP, layout.typeAt(1));
            assertNotEquals(BoardSpaceType.EVENT, layout.typeAt(1));
            assertNotEquals(BoardSpaceType.TRAP, layout.typeAt(2));

            for (int i = 1; i < 38; i++) {
                BoardSpaceType cur = layout.typeAt(i);
                BoardSpaceType next = layout.typeAt(i + 1);
                boolean curVolatile = cur == BoardSpaceType.TRAP || cur == BoardSpaceType.EVENT;
                boolean nextVolatile = next == BoardSpaceType.TRAP || next == BoardSpaceType.EVENT;
                assertFalse(curVolatile && nextVolatile,
                        "Adjacent volatile spaces at index " + i + " for seed " + seed);
            }
        }
    }
}
