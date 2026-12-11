package dev.epicc.minigame.antwar;

import org.bukkit.Material;

/** What can be mined, and what it is worth in the ranking. */
public enum Ore {
    COAL(Material.COAL_ORE, 1),
    COPPER(Material.COPPER_ORE, 1),
    IRON(Material.IRON_ORE, 2),
    REDSTONE(Material.REDSTONE_ORE, 2),
    GOLD(Material.GOLD_ORE, 3),
    AMETHYST(Material.AMETHYST_BLOCK, 3),
    DIAMOND(Material.DIAMOND_ORE, 5);

    private final Material block;
    private final int value;

    Ore(Material block, int value) {
        this.block = block;
        this.value = value;
    }

    public Material block() {
        return block;
    }

    public int value() {
        return value;
    }

    /** Null for anything that is no ore. */
    public static Ore of(Material material) {
        for (Ore ore : values()) {
            if (ore.block == material) {
                return ore;
            }
        }
        return null;
    }
}
