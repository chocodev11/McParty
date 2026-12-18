package dev.epicc.minigame.chairs;

import net.kyori.adventure.key.Key;

import java.util.List;

/** Parsed {@code minigame.musical_chairs} config; values are already clamped by {@code PluginConfig}. */
public record ChairsSettings(
        /** The music of a round runs for a random time between these two. */
        int musicMinSeconds,
        int musicMaxSeconds,
        /** From the music stopping to the chairs appearing. */
        int armTicks,
        /** From the chairs appearing to the end of the grab, if they are not all taken before. */
        int claimTicks,
        /** Who is out stays on screen this long before the next round. */
        int resultTicks,
        /** Share of the players who go out each round; at least one always does. */
        double outPerRound,
        double push,
        double lift,
        int maxSeconds,
        /** Sound events of music discs, already checked against the sound registry. */
        List<Key> songs
) {
}
