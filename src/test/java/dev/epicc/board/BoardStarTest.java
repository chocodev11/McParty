package dev.epicc.board;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BoardStarTest {

    @Test
    void forwardMovesPassOrLandOnTheStar() {
        BoardStar star = new BoardStar();
        assertFalse(star.passedBy(0, 30));

        star.relocate(4, 4, 30, i -> i == 6, new Random(1));
        assertEquals(6, star.index());
        assertTrue(star.passedBy(5, 6));
        assertTrue(star.passedBy(2, 9));
        assertFalse(star.passedBy(6, 9));
        assertFalse(star.passedBy(2, 5));
    }

    @Test
    void relocationStaysBetweenTheLastPlayerAndTheLeaderAndMoves() {
        BoardStar star = new BoardStar();
        Random rng = new Random(7);
        for (int i = 0; i < 500; i++) {
            int before = star.index();
            star.relocate(3, 10, 40, space -> space % 3 != 0, rng);
            assertTrue(star.index() >= 5 && star.index() <= 18, "index " + star.index());
            assertNotEquals(0, star.index() % 3);
            assertNotEquals(before, star.index());
        }
    }

    @Test
    void neverStartOrFinishAndGoneWhenNoSpaceIsLeftAhead() {
        BoardStar star = new BoardStar();
        Random rng = new Random(3);
        for (int i = 0; i < 200; i++) {
            star.relocate(0, 0, 6, space -> false, rng);
            assertTrue(star.index() >= 2 && star.index() <= 5);
        }
        star.relocate(5, 5, 6, space -> true, rng);
        assertFalse(star.placed());
    }
}
