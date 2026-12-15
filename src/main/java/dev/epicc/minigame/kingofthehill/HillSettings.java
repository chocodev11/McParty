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
        int flipFlops,
        double flipFlopPush,
        double flipFlopLift,
        int secondsPerCoin,
        int coinCap
) {
}
