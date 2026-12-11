package dev.epicc.minigame.antwar;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.AntwarNest;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AntwarLayoutTest {

    private static final GreyboxMap NEST = AntwarNest.build();
    private static final AntwarLayout LAYOUT = AntwarLayout.parse(ArenaMap.of(NEST)).orElseThrow();

    @Test
    void everyCoreStandsInTheBurrowOfItsSpawn() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(2, LAYOUT.diamonds().size());
        for (int i = 0; i < 12; i++) {
            Marker core = LAYOUT.cores().get(i);
            assertEquals(i, LAYOUT.burrowAt(cell(core.x()), cell(core.y()), cell(core.z())));
            assertTrue(block(cell(core.x()), cell(core.y()), cell(core.z())).startsWith("minecraft:respawn_anchor"));
        }
        assertEquals(-1, LAYOUT.burrowAt(0, 48, 0));
    }

    @Test
    void theShellIsNotPartOfTheMine() {
        for (int x = NEST.voxels().minX(); x <= NEST.voxels().maxX(); x++) {
            for (int y = NEST.voxels().minY(); y <= NEST.voxels().maxY(); y++) {
                for (int z = NEST.voxels().minZ(); z <= NEST.voxels().maxZ(); z++) {
                    assertEquals(!block(x, y, z).equals("minecraft:bedrock"), LAYOUT.inMine(x, y, z));
                }
            }
        }
    }

    /** The rock names the ring, so ore that grows back stays where its kind belongs. */
    @Test
    void ringsMatchTheRockOfTheDemoMap() {
        Map<String, Integer> rings = Map.of("minecraft:deepslate", 0, "minecraft:tuff", 1);
        int compared = 0;
        for (int x = -31; x <= 30; x++) {
            for (int z = -31; z <= 30; z++) {
                Integer ring = rings.get(block(x, 45, z));
                if (ring != null) {
                    compared++;
                    assertEquals(ring, LAYOUT.ringAt(x, z), x + " " + z);
                }
            }
        }
        assertTrue(compared > 500);
    }

    @Test
    void randomCellsStayInTheirRingAndOutOfTheBurrows() {
        Random random = new Random(7);
        for (int i = 0; i < 3000; i++) {
            AntwarLayout.Cell cell = LAYOUT.randomCell(i % 3, random);
            assertTrue(LAYOUT.inMine(cell.x(), cell.y(), cell.z()));
            assertEquals(i % 3, LAYOUT.ringAt(cell.x(), cell.z()));
            assertFalse(LAYOUT.burrowAt(cell.x(), cell.y(), cell.z()) >= 0);
        }
    }

    private static String block(int x, int y, int z) {
        return NEST.voxels().get(x, y, z);
    }

    private static int cell(double value) {
        return (int) Math.floor(value);
    }
}
