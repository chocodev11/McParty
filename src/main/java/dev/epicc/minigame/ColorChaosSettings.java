package dev.epicc.minigame;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

/** Parsed {@code minigame.color_chaos} config; values are already clamped by {@code PluginConfig}. */
public record ColorChaosSettings(
        MinigameArenaSpec arena,
        int floorY,
        /** 0 picks a size from the player count. */
        int floorSize,
        int firstDelayTicks,
        int minDelayTicks,
        int delayStepTicks,
        int maxRounds,
        int timeoutSeconds,
        int dropHoldTicks,
        int paintTicks,
        int harderEveryRounds,
        int floorColorsStart,
        int floorColorsMax,
        int shapeSizeStart,
        int shapeSizeMin,
        int powerupFirstRound,
        int powerupEveryRounds,
        int powerupMaxOnFloor
) {
    public static final int MAX_FLOOR = 40;
    /** The ground eliminated players land on sits this far below the floor. */
    private static final int GROUND_DROP = 4;
    private static final int GROUND_MARGIN = 6;
    /** A call starts with a moment to spot the colour; after that players sprint. */
    private static final int REACTION_TICKS = 8;
    /** Sprinting covers 0.28 blocks a tick; steps count along the grid, so a diagonal costs more. */
    private static final double STEPS_PER_TICK = 0.36;

    public int centerX() {
        return (int) Math.floor(arena.spawnX());
    }

    public int centerZ() {
        return (int) Math.floor(arena.spawnZ());
    }

    /** The largest floor, the ground below it and head room above must fit inside the arena box. */
    public boolean isValid() {
        int half = MAX_FLOOR / 2;
        return arena.isValid()
                && centerX() - half >= arena.minX() && centerX() + half - 1 <= arena.maxX()
                && centerZ() - half >= arena.minZ() && centerZ() + half - 1 <= arena.maxZ()
                && floorY - GROUND_DROP > arena.minY() && floorY + 4 <= arena.maxY();
    }

    public int sizeFor(int players) {
        if (floorSize > 0) {
            return floorSize;
        }
        return players <= 4 ? 24 : players <= 8 ? 32 : MAX_FLOOR;
    }

    /** Rounds past {@code max-rounds} are sudden death at the shortest call. */
    public int callTicks(int round) {
        return round > maxRounds
                ? minDelayTicks
                : Math.max(minDelayTicks, firstDelayTicks - (round - 1) * delayStepTicks);
    }

    /** More colours on the floor leave less of each one to stand on. */
    public int floorColors(int round) {
        return Math.min(floorColorsMax, floorColorsStart + (round - 1) / harderEveryRounds);
    }

    /** Width of the floor's bands and tiles; it shrinks as the colours multiply. */
    public int shapeSize(int round) {
        return Math.max(shapeSizeMin, shapeSizeStart - (round - 1) / harderEveryRounds);
    }

    /** Steps a player can cover during this round's call; no colour further away gets called. */
    public int reachableSteps(int round) {
        return (int) ((callTicks(round) - REACTION_TICKS) * STEPS_PER_TICK);
    }

    /**
     * Main thread. Bakes the ground under the floor into the template; the floor itself is
     * repainted by the game every round. Writes without physics; the template is saved right after.
     */
    public void paintGround(World world) {
        BlockData ground = Material.SMOOTH_STONE.createBlockData();
        int half = MAX_FLOOR / 2 + GROUND_MARGIN;
        int minX = Math.max(arena.minX(), centerX() - half);
        int maxX = Math.min(arena.maxX(), centerX() + half - 1);
        int minZ = Math.max(arena.minZ(), centerZ() - half);
        int maxZ = Math.min(arena.maxZ(), centerZ() + half - 1);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.getBlockAt(x, floorY - GROUND_DROP, z).setBlockData(ground, false);
            }
        }
    }
}
