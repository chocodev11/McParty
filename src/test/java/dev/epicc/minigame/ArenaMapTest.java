package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ArenaMapTest {

    @Test
    void aMapIsReadyOnceItHasSpawnAndBoundary() {
        ArenaMap map = ArenaMap.empty("laser_tag", "build", "my_yard");
        assertFalse(map.arena().isValid());
        map = map.withSpawn(0.5, 64, 0.5, 90, 0);
        assertFalse(map.arena().isValid());
        // corners in any order
        map = map.withBoundary(20, 90, -20, -20, 50, 20);
        assertTrue(map.arena().isValid());
        assertEquals(-20, map.arena().minX());
        assertEquals(50, map.arena().minY());
        assertEquals(20, map.arena().maxZ());
        assertEquals(64, map.arena().spawnY());
    }

    @Test
    void undoTakesTheLastMarkerOfAKind() {
        Marker spawn = Marker.at("spawn", 1, 2, 3);
        Marker first = Marker.at("chest", 4, 5, 6);
        Marker second = Marker.at("chest", 7, 8, 9);
        Marker fall = Marker.at("fall", 0, 40, 0);
        ArenaMap map = ArenaMap.empty("mini_skywars", "build", "isles")
                .withMarker(spawn).withMarker(first).withMarker(second).withMarker(fall);
        assertEquals(List.of(spawn, first, fall), map.withoutLast("chest").markers());
        assertEquals(List.of(spawn, first, second), map.withoutLast(null).markers());
        assertEquals(map, map.withoutLast("core"));
    }
}
