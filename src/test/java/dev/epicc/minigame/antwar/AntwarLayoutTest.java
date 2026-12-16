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

    /** The rings are the ones the demo map fills, so ore that grows back stays where its kind belongs. */
    @Test
    void ringsMatchTheOreOfTheDemoMap() {
        // iron lies in two rings
        Map<String, Integer> rings = Map.of("minecraft:diamond_ore", 0, "minecraft:amethyst_block", 0,
                "minecraft:gold_ore", 1, "minecraft:redstone_ore", 1, "minecraft:coal_ore", 2,
                "minecraft:copper_ore", 2);
        int compared = 0;
        for (int x = -32; x <= 31; x++) {
            for (int y = 40; y <= 59; y++) {
                for (int z = -32; z <= 31; z++) {
                    Integer ring = rings.get(block(x, y, z));
                    if (ring != null) {
                        compared++;
                        assertEquals(ring, LAYOUT.ringAt(x, z), x + " " + y + " " + z);
                    }
                }
            }
        }
        assertTrue(compared > 3000, "ore compared: " + compared);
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
