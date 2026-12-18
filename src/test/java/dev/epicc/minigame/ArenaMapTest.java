package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.SpleefSky;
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

    @Test
    void aVariantKeyNamesItsGame() {
        ArenaMap first = ArenaMap.empty("laser_tag", "build", "yard");
        ArenaMap second = ArenaMap.empty("laser_tag@shipyard", "build", "shipyard").withName("Xưởng Tàu");
        assertEquals("laser_tag", first.gameId());
        assertEquals("", first.variant());
        assertEquals("laser_tag", second.gameId());
        assertEquals("shipyard", second.variant());
        // Edits keep the name
        assertEquals("Xưởng Tàu", second.withSpawn(0, 64, 0, 0, 0).withMarker(Marker.at("spawn", 0, 64, 0)).name());
    }

    @Test
    void spleefRulesFollowTheFallAndFloorMarkersOfAStoredMap() {
        SpleefPlatform platform = new SpleefPlatform(0, 0, 16, 64, 10, 3, null);
        MinigameArenaSpec configArena = new MinigameArenaSpec("spleef_arena", 0.5, 85, 0.5, 0, 0, -20, 50, -20, 20, 120, 20);
        SpleefSettings config = new SpleefSettings(120, 61, 7.0, configArena, List.of(), platform, 1.4, 8, 2, 6, 4, 2, 30, 10);
        ArenaMap sky = ArenaMap.empty("spleef@sky", "build", "spleef_sky")
                .withSpawn(100.5, 115, -40.5, 0, 0)
                .withBoundary(80, 90, -60, 120, 130, -20);
        assertTrue(config.on(sky).isEmpty());

        ArenaMap marked = sky.withMarker(Marker.at("fall", 100, 95, -40))
                .withMarker(Marker.at("floor", 100, 114, -40))
                .withMarker(Marker.at("floor", 90, 100, -40))
                .withMarker(Marker.at("floor", 110, 107, -40));
        SpleefSettings onSky = config.on(marked).orElseThrow();
        assertEquals(sky.arena(), onSky.arena());
        assertEquals(95, onSky.fallY());
        assertEquals(100, onSky.platform().bottomY());
        assertEquals(7, onSky.platform().layerGap());
        assertEquals(3, onSky.platform().layers());
        assertEquals(100, onSky.platform().centerX());
        assertEquals(120, onSky.timeoutSeconds());

        // A fall height under the box would never end a fall
        assertTrue(config.on(sky.withMarker(Marker.at("fall", 100, 80, -40)).withMarker(Marker.at("floor", 100, 100, -40)))
                .isEmpty());
    }

    @Test
    void theSkyDemoMapGivesSpleefThreeFloorsTenApart() {
        SpleefPlatform platform = new SpleefPlatform(0, 0, 16, 64, 10, 3, null);
        MinigameArenaSpec configArena = new MinigameArenaSpec("spleef_arena", 0.5, 85, 0.5, 0, 0, -20, 50, -20, 20, 120, 20);
        SpleefSettings config = new SpleefSettings(120, 61, 7.0, configArena, List.of(), platform, 1.4, 8, 2, 6, 4, 2, 30, 10);
        SpleefSettings onSky = config.on(ArenaMap.of(SpleefSky.build())).orElseThrow();
        assertEquals(3, onSky.platform().layers());
        assertEquals(10, onSky.platform().layerGap());
        assertTrue(onSky.fallY() < onSky.platform().bottomY());
    }
}
