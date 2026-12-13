package dev.epicc.minigame;

public record ElytraSettings(
        int timeoutSeconds,
        int finishGraceSeconds,
        /** Blocks per tick that a ring adds along the line of sight, anywhere in it and through its middle. */
        double ringPush,
        double centerPush,
        int centerBonusCoins,
        int bonusCoinCap
) {
}
