package dev.epicc.minigame.sumo;

/** Parsed {@code minigame.sumo} config; values are already clamped by {@code PluginConfig}. */
public record SumoSettings(
        int durationSeconds,
        /** Horizontal speed of a shove; a sprinting attacker multiplies it. */
        double push,
        double lift,
        double sprintMultiplier,
        /** A player who was just shoved cannot be shoved again for this long. */
        int hitImmunityTicks,
        int shrinkAfterSeconds,
        int shrinkEverySeconds,
        double minRadius,
        /** Layers of the floor, counted down from its surface; the shrink clears them all. */
        int floorDepth,
        int killCreditSeconds
) {
}
