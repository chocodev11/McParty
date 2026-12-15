package dev.epicc.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FinaleSettingsTest {

    @Test
    void theLastRoundsOfALimitedMatchAreTheFinale() {
        FinaleSettings finale = new FinaleSettings(3, 2, 20, true, true);
        // 15 rounds: rounds 13, 14 and 15 start after 12, 13 and 14 minigames
        assertFalse(finale.active(11, 15));
        assertTrue(finale.active(12, 15));
        assertTrue(finale.active(14, 15));
        assertTrue(finale.opens(12, 15));
        assertFalse(finale.opens(13, 15));
        assertEquals(1, finale.multiplier(11, 15));
        assertEquals(2, finale.multiplier(13, 15));
    }

    @Test
    void noFinaleWithoutARoundLimitOrWhenOff() {
        assertFalse(new FinaleSettings(3, 2, 20, true, true).active(40, 0));
        assertFalse(FinaleSettings.off().active(14, 15));
        // A match shorter than the finale is all finale, and it opens on the first round
        FinaleSettings finale = new FinaleSettings(3, 2, 0, false, false);
        assertTrue(finale.opens(0, 2));
        assertTrue(finale.active(1, 2));
    }
}
