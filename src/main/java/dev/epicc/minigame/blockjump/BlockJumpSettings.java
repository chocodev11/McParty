package dev.epicc.minigame.blockjump;

public record BlockJumpSettings(
        int timeoutSeconds,
        int finishGraceSeconds,
        int jumpCount,
        int startHeight,
        int generateDelayTicks,
        int maxCheckpoints,
        int checkpointDelayTicks,
        int resetPenaltySeconds,
        int cleanFinishBonusCoins
) {
}
