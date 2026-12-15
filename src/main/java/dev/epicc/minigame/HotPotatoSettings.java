package dev.epicc.minigame;

/** Parsed {@code minigame.hot_potato} config; values are already clamped by {@code PluginConfig}. */
public record HotPotatoSettings(
        MinigameArenaSpec arena,
        double spawnRadius,
        int fuseSeconds,
        /** Every round burns this much faster, down to {@code minFuseSeconds}. */
        int fuseStepSeconds,
        int minFuseSeconds,
        int breakTicks,
        int playersPerPotato,
        double throwVelocity,
        int runnerSpeedAmplifier,
        int holderSpeedAmplifier,
        int milkTeas,
        int milkTeaTicks,
        /** Speed amplifier of the tea burst; above both running speeds, so it takes over and then hands back. */
        int milkTeaAmplifier
) {

    /** Potatoes in a round; somebody always starts it without one. */
    public int potatoes(int alive) {
        return Math.clamp(Math.ceilDiv(alive, playersPerPotato), 1, Math.max(1, alive - 1));
    }

    public int fuseTicks(int round) {
        return Math.max(minFuseSeconds, fuseSeconds - fuseStepSeconds * (round - 1)) * 20;
    }
}
