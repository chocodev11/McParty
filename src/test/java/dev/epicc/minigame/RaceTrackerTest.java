package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class RaceTrackerTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();
    private final UUID e = UUID.randomUUID();

    @Test
    void finishersThenRacersByStepAndDistanceThenLeavers() {
        RaceTracker race = new RaceTracker(List.of(a, b, c, d, e));
        race.step(a, 3, 50);
        race.leave(a);
        race.step(b, 2, 90);
        race.remaining(b, 30);
        race.step(c, 2, 95);
        race.remaining(c, 20);
        assertEquals(1, race.finish(d, 100));
        assertEquals(2, race.finish(e, 100));
        race.leave(d);
        assertEquals(List.of(d, e, c, b, a), race.ranked());
        assertFalse(race.hasLeft(d), "a finisher who leaves keeps the place");
        assertEquals(1, race.finish(d, 200), "finishing twice changes nothing");
        assertEquals(100, race.finishTick(d));
        assertEquals(2, race.racingCount());
    }

    @Test
    void equalStepsGoToWhoeverGotThereFirstThenToFewerResets() {
        RaceTracker race = new RaceTracker(List.of(a, b, c));
        race.step(a, 5, 40);
        race.step(b, 5, 30);
        race.step(c, 5, 30);
        race.reset(b);
        assertEquals(List.of(c, b, a), race.ranked());
        // a fall back down the chain
        race.step(c, 2, 50);
        assertEquals(List.of(b, a, c), race.ranked());
    }

    @Test
    void theClockShowsHundredths() {
        assertEquals("0:44.55", RaceTracker.time(44 * 20 + 11));
        assertEquals("1:05.00", RaceTracker.time(65 * 20));
    }
}
