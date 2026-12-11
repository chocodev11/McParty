package dev.epicc.minigame.greybox;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextureTest {

    @Test
    void mixPaintsPatchesAndGivesEveryBlockItsShare() {
        Map<String, Integer> seen = new HashMap<>();
        int pairs = 0;
        int same = 0;
        for (int x = -30; x < 30; x++) {
            for (int z = -30; z < 30; z++) {
                String block = Texture.mix(x, 64, z, 4, "stone", "stone", "andesite", "cobblestone");
                assertEquals(block, Texture.mix(x, 64, z, 4, "stone", "stone", "andesite", "cobblestone"));
                seen.merge(block, 1, Integer::sum);
                pairs++;
                same += block.equals(Texture.mix(x + 1, 64, z, 4, "stone", "stone", "andesite", "cobblestone")) ? 1 : 0;
            }
        }
        assertTrue(seen.get("stone") > seen.get("andesite") && seen.get("stone") > seen.get("cobblestone"), "" + seen);
        assertTrue(seen.get("andesite") > 360 && seen.get("cobblestone") > 360, "" + seen);
        // per-block noise would agree with its neighbour only 3 times in 8
        assertTrue(same > pairs * 0.7, same + " of " + pairs);
    }

    @Test
    void gradientKeepsItsOrderFromBottomToTop() {
        for (int x = -20; x < 20; x++) {
            assertEquals("deepslate", Texture.gradient(x, 40, 3, 40, 69, "deepslate", "tuff", "stone"));
            assertEquals("stone", Texture.gradient(x, 69, 3, 40, 69, "deepslate", "tuff", "stone"));
            assertEquals("tuff", Texture.gradient(x, 54, 3, 40, 69, "deepslate", "tuff", "stone"));
        }
    }

    @Test
    void retextureTouchesOnlyTheNamedBlock() {
        Voxels voxels = new Voxels(0, 0, 0, 3, 0, 0);
        voxels.set(0, 0, 0, "stone");
        voxels.set(1, 0, 0, "dirt");
        voxels.retexture("stone", (x, y, z) -> "andesite");
        assertEquals("minecraft:andesite", voxels.get(0, 0, 0));
        assertEquals("minecraft:dirt", voxels.get(1, 0, 0));
        assertEquals(2, voxels.count());
    }
}
