package dev.epicc.minigame.antwar;

public record AntwarSettings(
        int durationSeconds,
        int digSeconds,
        int respawnLives,
        int respawnDelayTicks,
        int oreRegenerationSeconds,
        int scoutPulseSeconds,
        int scoutGlowSeconds,
        int coreHealth,
        int coreDamageCooldownTicks,
        int tntFuseTicks,
        int tntRadius,
        double tntDamageRadius,
        double tntPlayerDamage,
        int tntCoreDamage,
        int suddenDeathSeconds,
        int coreLossTicks,
        int maxHearts,
        int killCreditSeconds,
        int goldCoins,
        int killCoins,
        int bonusCoinCap
) {
}
