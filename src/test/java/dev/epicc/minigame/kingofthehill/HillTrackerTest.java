package dev.epicc.minigame.kingofthehill;

import dev.epicc.minigame.kingofthehill.HillTracker.State;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HillTrackerTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();

    @Test
    void onlyALonePlayerMakesProgressAndLeavingLosesIt() {
        HillTracker hill = new HillTracker(List.of(a, b, c, d), 40);
        assertFalse(hill.hold(Set.of(a), 20));
        assertEquals(State.CAPTURING, hill.state());
        assertEquals(a, hill.captor());
        assertFalse(hill.hold(Set.of(a, b), 20));
        assertEquals(State.CONTESTED, hill.state());
        assertNull(hill.captor());
        assertEquals(20, hill.progress(a), "company only pauses the capture");
        hill.hold(Set.of(b), 4);
        assertEquals(0, hill.progress(a), "leaving loses it");
        assertEquals(20, hill.total(a), "the time held still counts for the ranking");
        hill.hold(Set.of(), 4);
        assertEquals(State.EMPTY, hill.state());
        hill.hold(Set.of(a), 20);
        assertTrue(hill.hold(Set.of(a), 20));
    }

    @Test
    void theCaptorWinsThenTimeHeldArrivalStageAndDistance() {
        UUID e = UUID.randomUUID();
        UUID f = UUID.randomUUID();
        HillTracker hill = new HillTracker(List.of(a, b, c, d, e, f), 40);
        hill.hold(Set.of(f), 36);
        hill.hold(Set.of(), 4);
        hill.hold(Set.of(f), 36);
        hill.summit(d, 100);
        hill.summit(c, 90);
        assertFalse(hill.summit(c, 80), "only the first arrival counts");
        hill.stage(a, 2);
        hill.stage(b, 2);
        assertFalse(hill.stage(b, 1));
        hill.distance(a, 30);
        hill.distance(b, 20);
        // e held less in total than f but finishes the capture
        hill.hold(Set.of(e), 40);
        assertEquals(List.of(e, f, c, d, b, a), hill.ranked());
        hill.leave(e);
        assertNull(hill.captor());
        assertEquals(List.of(f, c, d, b, a, e), hill.ranked());
    }
}
