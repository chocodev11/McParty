package dev.epicc.minigame.brawl;

/** Parsed {@code minigame.brawl} config; values are already clamped by {@code PluginConfig}. */
public record BrawlSettings(
        BrawlMode mode,
        int durationSeconds,
        /** A player who was brought down stands still this long. */
        int respawnHoldTicks,
        /** Nobody can hurt them from the respawn until this long after the hold; their own attack ends it earlier. */
        int spawnProtectionTicks,
        /** A respawn avoids spots a rival can see from this close. */
        double spawnLosCheckBlocks,
        /** A fall or a death within this long of a hit goes to whoever hit last. */
        int killCreditSeconds,
        /** Kills made within this radius of the pit marker count as pit kills. */
        double pitRadius,
        int pitBonus,
        /** Ending a streak of at least this many kills is worth one more point. */
        int streakBounty,
        /** Health a kill gives back to the killer. */
        double killHeal,
        /** Arrows a kill brings in a bow match. */
        int killArrows,
        /** Arrows of the sword kit, handed out again at every respawn. */
        int swordArrows
) {
}
