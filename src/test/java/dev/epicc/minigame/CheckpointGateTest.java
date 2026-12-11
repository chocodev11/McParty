package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CheckpointGateTest {

    @Test
    void onlyAForwardMoveThroughTheBoundsCrosses() {
        // south: along +z, corners given the wrong way round
        CheckpointGate south = CheckpointGate.of(new Marker("plane", 5, 70, 10, 0), new Marker("plane", -5, 60, 10, 0));
        assertTrue(south.crossed(0, 64, 9.9, 0, 64, 10.1));
        assertTrue(south.crossed(0, 64, 9.9, 0, 64, 10.0), "landing on the plane counts");
        assertFalse(south.crossed(0, 64, 10.0, 0, 64, 10.5), "so leaving it does not count again");
        assertFalse(south.crossed(0, 64, 10.1, 0, 64, 9.9), "backwards");
        assertFalse(south.crossed(6, 64, 9, 6, 64, 11), "past the side");
        assertFalse(south.crossed(0, 71, 9, 0, 71, 11), "over the top");
        assertFalse(south.crossed(4, 64, 9, 8, 64, 11), "leaves the bounds before the plane");
    }

    @Test
    void theYawPicksTheAxisAndDirection() {
        Marker low = new Marker("plane", 3, 60, -4, 270);
        CheckpointGate east = CheckpointGate.of(low, new Marker("plane", 3, 70, 4, 270));
        assertTrue(east.crossed(2, 64, 0, 4, 64, 0));
        assertFalse(east.crossed(4, 64, 0, 2, 64, 0));
        CheckpointGate west = CheckpointGate.of(new Marker("plane", 3, 60, -4, 90), new Marker("plane", 3, 70, 4, 90));
        assertTrue(west.crossed(4, 64, 0, 2, 64, 0));
        CheckpointGate alsoEast = CheckpointGate.of(new Marker("plane", 3, 60, -4, -90), new Marker("plane", 3, 70, 4, -90));
        assertEquals(east, alsoEast);
    }

    @Test
    void progressSumsTheLegsStillAhead() {
        TrackProgress track = new TrackProgress(List.of(Marker.at("c", 0, 0, 10), Marker.at("c", 10, 0, 10),
                Marker.at("f", 10, 0, 40)));
        assertEquals(50, track.remaining(0, 0, 0, 0), 1e-9);
        assertEquals(35, track.remaining(1, 5, 0, 10), 1e-9);
        assertEquals(0, track.remaining(3, 5, 0, 10), 1e-9);
    }
}
