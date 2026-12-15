package dev.epicc.stats;

import dev.epicc.minigame.RecordKind;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Persistent career totals and minigame records; replace the adapter for MySQL later. */
public interface StatsStore extends AutoCloseable {

    /** What one player takes from one finished match into their career. */
    record MatchOutcome(UUID playerId, String playerName, boolean won, int stars, int coins, int minigameWins) {
    }

    /** The player's stored best after a submission, and what the submitted value improved. */
    record RecordSubmission(MinigameRecord best, boolean personalBest, boolean serverRecord) {
    }

    CompletableFuture<Void> saveMatch(List<MatchOutcome> outcomes);

    CompletableFuture<RecordSubmission> submitRecord(
            String gameId,
            RecordKind kind,
            UUID playerId,
            String playerName,
            long value
    );

    CompletableFuture<Optional<CareerStats>> career(UUID playerId);

    /** Most recently active player who used this name, case ignored. */
    CompletableFuture<Optional<CareerStats>> careerByName(String playerName);

    CompletableFuture<List<MinigameRecord>> personalRecords(UUID playerId);

    /** The best record of every minigame. */
    CompletableFuture<List<MinigameRecord>> serverRecords();

    @Override
    void close();
}
