package dev.epicc.minigame.lasertag;

import java.util.Map;

/** Parsed {@code minigame.laser_tag} config; values are already clamped by {@code PluginConfig}. */
public record LaserTagSettings(
        int durationSeconds,
        int hitScore,
        int cooldownMissTicks,
        int cooldownHitTicks,
        double range,
        double raySize,
        int respawnDelayTicks,
        int spawnProtectionTicks,
        double spawnLosCheckBlocks,
        boolean meleeTag,
        /** Streak length → coins paid once on reaching it. */
        Map<Integer, Integer> streakCoins,
        int streakBonusCap,
        boolean nightVision,
        /** Speed effect for everyone, counted from 0; -1 for none. */
        int speedAmplifier,
        /** Tags count double in the last seconds of the match. */
        int frenzySeconds,
        double jumpPadForward,
        double jumpPadUp,
        int smokeGrenades,
        int smokeTicks,
        double smokeRadius
) {
}
