package dev.epicc.minigame.greybox;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;

/** Copies a {@link Voxels} grid into a world. The only Bukkit code of the greybox maps. */
public final class VoxelPainter {

    private VoxelPainter() {
    }

    /** Main thread. Writes without physics; the template is saved right after. */
    public static void paint(World world, Voxels voxels) {
        Map<String, BlockData> parsed = new HashMap<>();
        voxels.forEach((x, y, z, state) ->
                world.getBlockAt(x, y, z).setBlockData(parsed.computeIfAbsent(state, Bukkit::createBlockData), false));
    }
}
