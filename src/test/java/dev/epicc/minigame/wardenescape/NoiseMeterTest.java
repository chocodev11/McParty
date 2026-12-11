package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.wardenescape.NoiseMeter.Pace;
import dev.epicc.minigame.wardenescape.NoiseMeter.Reaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class NoiseMeterTest {

    private final NoiseMeter noise = new NoiseMeter(new NoiseMeter.Rates(-10, -6, 2, 8, 30, 40, 75));

    @Test
    void thePaceMovesTheLevelWithinItsBounds() {
        noise.pass(Pace.QUIET, 5);
        assertEquals(0.0, noise.level());
        noise.pass(Pace.SPRINT, 5);
        noise.pass(Pace.WALK, 5);
        assertEquals(50.0, noise.level(), 1.0E-9);
        noise.pass(Pace.DAMPENED, 5);
        assertEquals(20.0, noise.level(), 1.0E-9);
        noise.add(500);
        assertEquals(100.0, noise.level());
    }

    @Test
    void theWardenReactsStepByStep() {
        assertEquals(Reaction.CALM, noise.reaction());
        noise.add(30);
        assertEquals(Reaction.NONE, noise.reaction());
        noise.add(10);
        assertEquals(Reaction.INVESTIGATE, noise.reaction());
        noise.add(34.9);
        assertEquals(Reaction.INVESTIGATE, noise.reaction());
        assertTrue(noise.silentRun());
        noise.add(0.1);
        assertEquals(Reaction.CHASE, noise.reaction());
        noise.add(25);
        assertEquals(Reaction.LOCK, noise.reaction());
        noise.set(0);
        assertFalse(noise.silentRun(), "one loud moment is remembered");
    }
}
