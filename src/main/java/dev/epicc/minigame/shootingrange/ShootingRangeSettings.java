package dev.epicc.minigame.shootingrange;

import java.util.Map;

public record ShootingRangeSettings(
        int durationSeconds,
        int refreshTicks,
        int targetsBase,
        int targetsPerPlayer,
        int targetsCap,
        Map<TargetKind, Integer> points,
        int penaltyPercent,
        double railSpeed,
        int goldenIntervalSeconds,
        int goldenLifetimeSeconds,
        int goldenCoins,
        double goldenRunHalfLength,
        double goldenSpeed,
        int powerUpIntervalSeconds,
        int powerUpMax,
        int doublePointsSeconds,
        int rapidFireSeconds,
        int accuracyMinShots,
        double accuracyMinRatio,
        int accuracyCoins,
        int bonusCoinCap
) {

    public int points(TargetKind kind) {
        return points.getOrDefault(kind, kind.defaultPoints());
    }
}
