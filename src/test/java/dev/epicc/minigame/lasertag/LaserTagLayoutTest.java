package dev.epicc.minigame.lasertag;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.LaserTagYard;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LaserTagLayoutTest {

    @Test
    void theDemoYardFitsTheGame() {
        ArenaMap map = ArenaMap.of(LaserTagYard.build());
        LaserTagLayout layout = LaserTagLayout.parse(map).orElseThrow();

        assertEquals(16, layout.spawns().size());
        assertEquals(8, layout.jumpPads().size());
        assertTrue(layout.spawns().stream().allMatch(spawn -> map.arena().minX() <= spawn.x()
                && spawn.x() <= map.arena().maxX() + 1 && map.arena().minZ() <= spawn.z()
                && spawn.z() <= map.arena().maxZ() + 1), "spawns inside the arena");
    }

    @Test
    void aMapWithoutTwoSpawnsDoesNotFit() {
        ArenaMap map = ArenaMap.of(LaserTagYard.build());
        ArenaMap bare = new ArenaMap(map.id(), map.setupWorld(), map.arena(), List.of(map.markers("spawn").getFirst()));
        assertTrue(LaserTagLayout.parse(bare).isEmpty());
    }
}
