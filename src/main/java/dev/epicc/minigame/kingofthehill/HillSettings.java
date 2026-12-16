package dev.epicc.minigame.kingofthehill;

public record HillSettings(
        int timeoutSeconds,
        int holdSeconds,
        int overtimeSeconds,
        int bridgeBlocks,
        int respawnDelayTicks,
        double antiTrapMargin,
        double punchPush,
        double punchLift,
        int clogs,
        double clogPush,
        double clogLift,
        int secondsPerCoin,
        int coinCap
) {
}
