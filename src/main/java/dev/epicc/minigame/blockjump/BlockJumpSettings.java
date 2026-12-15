package dev.epicc.minigame.blockjump;

public record BlockJumpSettings(
        int timeoutSeconds,
        int finishGraceSeconds,
        int jumpCount,
        int startHeight,
        int generateDelayTicks,
        int maxCheckpoints,
        int checkpointDelayTicks,
        int resetDelayTicks,
        int cleanFinishBonusCoins,
        int hats,
        int hatGlideTicks
) {
}
