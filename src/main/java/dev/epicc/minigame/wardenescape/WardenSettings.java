package dev.epicc.minigame.wardenescape;

public record WardenSettings(
        int timeoutSeconds,
        int openingSeconds,
        int wardenCount,
        int extraWardenAtPlayers,
        int distractionItems,
        boolean eliminateOnHit,
        NoiseMeter.Rates rates,
        double jumpNoise,
        double sensorNoise,
        double shriekerNoise,
        double fallNoise,
        int lockSeconds,
        int lockReleaseAnger,
        int calmPerSecond,
        double lureRadius,
        int lureAngerCap,
        int shardCoins,
        int shardCap,
        int silentBonusCoins,
        int bonusCoinCap
) {
}
