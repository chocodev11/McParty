package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ColorChaosPatternTest {

    private static final int PALETTE = 8;
    private static final int[] SIZES = {24, 32, 40};
    /** Colours on the floor and shape size, from the first rounds to the last. */
    private static final int[][] STAGES = {{3, 5}, {4, 4}, {5, 3}, {6, 2}};

    @Test
    void everySeedIsOrderlyAndPlayable() {
        long cells = 0;
        long lonely = 0;
        for (long seed = 0; seed < 400; seed++) {
            for (int size : SIZES) {
                for (int[] stage : STAGES) {
                    ColorChaosPattern pattern = ColorChaosPattern.generate(seed, size, PALETTE, stage[0], stage[1]);
                    String where = "seed " + seed + " size " + size + " colours " + stage[0] + " shape " + stage[1];

                    int[] hues = pattern.hues();
                    assertEquals(stage[0], hues.length, "wrong colour count at " + where);
                    boolean[] onFloor = new boolean[PALETTE];
                    for (int hue : hues) {
                        assertTrue(!onFloor[hue], "colour used twice at " + where);
                        onFloor[hue] = true;
                    }
                    byte[] grid = pattern.cells();
                    for (byte cell : grid) {
                        assertTrue(onFloor[cell], "colour outside the floor's own set at " + where);
                    }

                    int called = pattern.call(new Random(seed), 16, 8);
                    assertTrue(onFloor[called] && pattern.count(called) > 0, "called a colour nobody can stand on at " + where);

                    cells += grid.length;
                    lonely += lonelyCells(grid, size);
                }
            }
        }
        // Designs are bands and tiles, never per-cell noise
        assertTrue(lonely * 100 < cells, lonely + " of " + cells + " cells have no same-coloured neighbour");
    }

    private static int lonelyCells(byte[] grid, int size) {
        int lonely = 0;
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                byte color = grid[z * size + x];
                boolean paired = x > 0 && grid[z * size + x - 1] == color
                        || x < size - 1 && grid[z * size + x + 1] == color
                        || z > 0 && grid[(z - 1) * size + x] == color
                        || z < size - 1 && grid[(z + 1) * size + x] == color;
                if (!paired) {
                    lonely++;
                }
            }
        }
        return lonely;
    }

    @Test
    void callPrefersAColourEveryoneCanReach() {
        for (long seed = 0; seed < 200; seed++) {
            ColorChaosPattern pattern = ColorChaosPattern.generate(seed, 32, PALETTE, 4, 4);
            int reachable = -1;
            for (int hue : pattern.hues()) {
                if (pattern.count(hue) >= 16 && farthest(pattern, hue) <= 10) {
                    reachable = hue;
                }
            }
            if (reachable < 0) {
                continue;
            }
            int called = pattern.call(new Random(seed), 16, 10);
            assertTrue(farthest(pattern, called) <= 10, "seed " + seed + " called an out-of-reach colour");
        }
    }

    private static int farthest(ColorChaosPattern pattern, int hue) {
        int farthest = 0;
        for (int steps : pattern.distances(hue)) {
            farthest = Math.max(farthest, steps);
        }
        return farthest;
    }

    @Test
    void sameSeedGivesTheSameFloor() {
        ColorChaosPattern first = ColorChaosPattern.generate(42L, 32, PALETTE, 4, 4);
        ColorChaosPattern second = ColorChaosPattern.generate(42L, 32, PALETTE, 4, 4);

        assertArrayEquals(first.cells(), second.cells());
        assertArrayEquals(first.hues(), second.hues());
    }
}
