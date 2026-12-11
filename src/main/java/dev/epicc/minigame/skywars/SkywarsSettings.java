package dev.epicc.minigame.skywars;

import org.bukkit.Material;

public record SkywarsSettings(
        int durationSeconds,
        int graceSeconds,
        int borderShrinkStartSeconds,
        double borderStartSize,
        double borderEndSize,
        double borderDamage,
        double borderDamageBuffer,
        Material kitBlock,
        int kitBlocks,
        int heightCap,
        double heightCapDamage,
        double snowballPush,
        int killCreditSeconds,
        int levelsPerKill,
        int killBonusCoins,
        int killBonusCap,
        LootTable islandLoot,
        LootTable middleLoot,
        LootTable supplyLoot
) {
}
