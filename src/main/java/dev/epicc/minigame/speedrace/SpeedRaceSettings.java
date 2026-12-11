package dev.epicc.minigame.speedrace;

/** Speed amplifiers are zero based: 1 is Speed II. */
public record SpeedRaceSettings(
        int timeoutSeconds,
        int finishGraceSeconds,
        int resetPenaltySeconds,
        int resetCooldownTicks,
        int baseSpeedAmplifier,
        boolean invisibleRacers,
        int coinBoostAmplifier,
        int coinBoostTicks,
        int boostPadAmplifier,
        int boostPadTicks,
        double trampolineForward,
        double trampolineUp,
        double fanLift,
        int pickupBonusCoins,
        int cleanRunBonusCoins,
        int bonusCoinCap
) {
}
