package dev.epicc.stats;

import java.util.UUID;

/** Totals a player keeps across matches: board results and the stars and coins they ended with. */
public record CareerStats(
        UUID playerId,
        String playerName,
        int gamesPlayed,
        int wins,
        int stars,
        int coins,
        int minigameWins
) {
}
