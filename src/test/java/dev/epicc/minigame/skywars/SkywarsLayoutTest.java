package dev.epicc.minigame.skywars;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.SkywarsCrystalIsles;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SkywarsLayoutTest {

    private static final GreyboxMap ISLES = SkywarsCrystalIsles.build();
    private static final SkywarsLayout LAYOUT = SkywarsLayout.parse(ArenaMap.of(ISLES)).orElseThrow();

    @Test
    void theDemoIslesFitTheGame() {
        assertEquals(8, LAYOUT.spawns().size());
        assertEquals(8, LAYOUT.islandChests().size());
        assertEquals(8, LAYOUT.middleChests().size());
        assertEquals(1, LAYOUT.supplyChests().size());
        assertEquals(64, LAYOUT.groundY());
        assertEquals(0.5, LAYOUT.centerX(), 1.0E-9);
        assertEquals(0.5, LAYOUT.centerZ(), 1.0E-9);
        assertTrue(LAYOUT.fallY() > ISLES.arena().minY() + 1, "a fall is noticed before the arena wall stops it");
    }

    @Test
    void everyChestMarkerIsAChestBlock() {
        Stream.of(LAYOUT.islandChests(), LAYOUT.middleChests(), LAYOUT.supplyChests()).flatMap(List::stream)
                .forEach(chest -> {
                    String block = ISLES.voxels().get(cell(chest.x()), cell(chest.y()), cell(chest.z()));
                    assertTrue(block.startsWith("minecraft:chest"), block);
                });
    }

    @Test
    void theCageAroundASpawnIsGlassAndNothingElseThere() {
        for (Marker spawn : LAYOUT.spawns()) {
            int panes = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 2; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        String block = ISLES.voxels().get(cell(spawn.x()) + dx, cell(spawn.y()) + dy,
                                cell(spawn.z()) + dz);
                        panes += block.endsWith("glass") ? 1 : 0;
                    }
                }
            }
            assertEquals(9, panes);
        }
    }

    private static int cell(double value) {
        return (int) Math.floor(value);
    }
}
