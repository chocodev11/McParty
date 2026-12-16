package dev.epicc.board.recap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RecapBounceTest {

    @Test
    void aTokenWaitsOnItsSpaceUntilItsTurn() {
        RecapBounce.Pose pose = RecapBounce.at(4, 9, 20, 15);
        assertEquals(new RecapBounce.Pose(4.0, 0.0, 0, false), pose);
        assertEquals(new RecapBounce.Pose(4.0, 0.0, 0, false), RecapBounce.at(4, 9, 20, 20));
        assertEquals(new RecapBounce.Pose(4.0, 0.0, 0, false), RecapBounce.at(4, 4, 0, 50));
    }

    @Test
    void longMovesHopFasterSoNoneDrags() {
        assertEquals(12, RecapBounce.length(3));
        assertEquals(8, RecapBounce.length(-2));
        assertEquals(27, RecapBounce.length(9));
        assertEquals(40, RecapBounce.length(20));
        assertEquals(0, RecapBounce.length(0));
    }

    @Test
    void everyHopTouchesDownOnItsSpaceAndPeaksHalfwayThere() {
        for (int spaces : new int[]{1, 3, 8, 15, -4}) {
            int per = RecapBounce.hopTicks(spaces);
            for (int k = 1; k < Math.abs(spaces); k++) {
                RecapBounce.Pose pose = RecapBounce.at(10, 10 + spaces, 0, k * per);
                assertEquals(10 + Integer.signum(spaces) * k, pose.position(), 1e-9, "spaces " + spaces + " hop " + k);
                assertEquals(0.0, pose.lift(), 1e-9, "spaces " + spaces + " hop " + k);
                assertTrue(pose.moving());
            }
        }
        RecapBounce.Pose apex = RecapBounce.at(0, 3, 0, 2);
        assertEquals(RecapBounce.height(3), apex.lift(), 1e-9);
        assertEquals(0.5, apex.position(), 1e-9);
    }

    @Test
    void aTokenSinksOnePixelForTwoTicksAfterLandingThenStands() {
        int end = RecapBounce.length(5);
        assertEquals(new RecapBounce.Pose(5.0, 0.0, 1, false), RecapBounce.at(0, 5, 0, end));
        assertEquals(new RecapBounce.Pose(5.0, 0.0, 1, false), RecapBounce.at(0, 5, 0, end + RecapBounce.DIP - 1));
        assertEquals(new RecapBounce.Pose(5.0, 0.0, 0, false), RecapBounce.at(0, 5, 0, end + RecapBounce.DIP));
    }

    @Test
    void movesBackHopDownTheRoadWithoutEverOvershooting() {
        double last = 12.0;
        for (int tick = 0; tick <= RecapBounce.length(-3) + 3; tick++) {
            RecapBounce.Pose pose = RecapBounce.at(12, 9, 0, tick);
            assertTrue(pose.position() <= last && pose.position() >= 9.0, "tick " + tick);
            assertTrue(pose.lift() >= 0.0 && pose.lift() <= RecapBounce.height(-3), "tick " + tick);
            last = pose.position();
        }
        assertFalse(RecapBounce.at(12, 9, 0, RecapBounce.length(-3)).moving());
    }
}
