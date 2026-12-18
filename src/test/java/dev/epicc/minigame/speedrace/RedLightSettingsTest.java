package dev.epicc.minigame.speedrace;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RedLightSettingsTest {

    private final RedLightSettings settings = new RedLightSettings(90, 40, 120, 0.2, 12, 40, 80, 10, 0.25);

    @Test
    void aSlowConnectionGetsOneTickOfGracePerFiftyMillisecondsUpToSix() {
        assertEquals(10, settings.graceFor(0));
        assertEquals(10, settings.graceFor(49));
        assertEquals(11, settings.graceFor(50));
        assertEquals(12, settings.graceFor(120));
        assertEquals(16, settings.graceFor(300));
        assertEquals(16, settings.graceFor(5000));
        assertEquals(10, settings.graceFor(-20));
    }

    @Test
    void aRacerIsCaughtOnlyPastTheToleranceOnTheGroundPlane() {
        assertFalse(settings.moved(10.0, 5.0, 10.2, 5.0));
        assertFalse(settings.moved(10.0, 5.0, 10.0, 5.25), "exactly the tolerance is still fine");
        assertTrue(settings.moved(10.0, 5.0, 10.0, 5.3));
        assertTrue(settings.moved(10.0, 5.0, 10.2, 5.2), "the diagonal counts as a distance");
        assertTrue(settings.moved(10.0, 5.0, 9.5, 5.0));
    }

    /** A bot that waits this long is caught, so the window must reach past the end of amber and grace. */
    @Test
    void theSlowestBotReactsJustAfterTheGraceEnds() {
        assertEquals(26, settings.slowestBotReaction());
        assertTrue(settings.slowestBotReaction() > settings.amberTicks() + settings.graceTicks());
    }
}
