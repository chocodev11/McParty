package dev.epicc.minigame.greybox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LavaFlowTest {

    @Test
    void aSpringOnFlatGroundRunsThreeBlocks() {
        Voxels v = floor();
        v.set(0, 1, 0, "lava");
        LavaFlow.settle(v);
        assertEquals("minecraft:lava[level=2]", v.get(1, 1, 0));
        assertEquals("minecraft:lava[level=4]", v.get(1, 1, 1));
        assertEquals("minecraft:lava[level=6]", v.get(0, 1, -3));
        assertTrue(v.isAir(0, 1, 4));
    }

    @Test
    void theLavaHeadsForTheNearestDropAndFalls() {
        Voxels v = floor();
        v.set(2, 0, 0, "air");
        v.fill(-8, -3, -8, 8, -3, 8, "stone");
        v.set(0, 1, 0, "lava");
        LavaFlow.settle(v);
        assertEquals("minecraft:lava[level=8]", v.get(2, -2, 0));
        assertTrue(v.isAir(-1, 1, 0));
        assertTrue(v.isAir(0, 1, 1));
    }

    /** A spring in mid air runs one block out on every side, so its fall is a cross of five columns. */
    @Test
    void lavaAtRestStaysPut() {
        Voxels v = floor();
        v.set(0, 3, 0, "lava");
        assertTrue(LavaFlow.settle(v) > 0);
        assertEquals("minecraft:lava[level=8]", v.get(0, 1, 0));
        assertEquals("minecraft:lava[level=8]", v.get(1, 1, 0));
        assertEquals("minecraft:lava[level=2]", v.get(2, 1, 0));
        assertEquals(0, LavaFlow.settle(v));
    }

    @Test
    void lavaWithNothingFeedingItDrains() {
        Voxels v = floor();
        v.set(0, 1, 0, "lava[level=2]");
        v.set(1, 1, 0, "lava[level=4]");
        LavaFlow.settle(v);
        assertTrue(v.isAir(0, 1, 0));
        assertTrue(v.isAir(1, 1, 0));
    }

    /** Stone floor at y 0 with room under it. */
    private static Voxels floor() {
        Voxels v = new Voxels(-8, -4, -8, 8, 6, 8);
        v.fill(-8, 0, -8, 8, 0, 8, "stone");
        return v;
    }
}
