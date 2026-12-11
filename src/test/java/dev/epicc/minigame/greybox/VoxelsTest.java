package dev.epicc.minigame.greybox;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VoxelsTest {

    @Test
    void fenceReachesWholeBlocksThatOnlySoundThin() {
        for (String whole : List.of("sea_lantern", "jack_o_lantern", "shroomlight", "ochre_froglight",
                "light_gray_wool", "crafting_table")) {
            assertEquals("minecraft:oak_fence[east=true]", fenceBeside(whole), whole);
        }
    }

    @Test
    void fenceKeepsClearOfThinBlocks() {
        for (String thin : List.of("lantern", "soul_lantern", "lightning_rod", "oak_trapdoor[facing=east]",
                "spruce_stairs[facing=west]", "enchanting_table", "light")) {
            assertEquals("minecraft:oak_fence", fenceBeside(thin), thin);
        }
    }

    /** The state the painter would write for a fence with {@code neighbor} to its east. */
    private static String fenceBeside(String neighbor) {
        Voxels v = new Voxels(0, 0, 0, 1, 0, 0);
        v.set(0, 0, 0, "oak_fence");
        v.set(1, 0, 0, neighbor);
        String[] fence = new String[1];
        v.forEach((x, y, z, state) -> {
            if (x == 0) {
                fence[0] = state;
            }
        });
        return fence[0];
    }
}
