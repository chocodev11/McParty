package dev.epicc.stats;

import dev.epicc.minigame.RecordKind;

import java.time.Instant;
import java.util.UUID;

/** One player's best value in one minigame. */
public record MinigameRecord(
        String gameId,
        RecordKind kind,
        UUID playerId,
        String playerName,
        long value,
        Instant achievedAt
) {
}
