package dev.epicc.stats;

import dev.epicc.minigame.RecordKind;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Persistent career totals and minigame records; replace the adapter for MySQL later. */
public interface StatsStore extends AutoCloseable {

    /**
     * What one player takes from one finished match into their career: totals, the ids of the titles
     * they earned and whether they finished last and start their next match punished.
     */
    record MatchOutcome(UUID playerId, String playerName, boolean won, int stars, int coins, int minigameWins,
                        List<String> titles, boolean punished) {
        public MatchOutcome {
            titles = List.copyOf(titles);
        }

        public MatchOutcome(UUID playerId, String playerName, boolean won, int stars, int coins, int minigameWins) {
            this(playerId, playerName, won, stars, coins, minigameWins, List.of(), false);
        }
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

    /** How many times the player earned each title, most earned first. */
    CompletableFuture<Map<String, Integer>> titles(UUID playerId);

    /** Which of {@code playerIds} start this match punished; their punishment is used up. */
    CompletableFuture<Set<UUID>> takePunishments(Collection<UUID> playerIds);

    /** The best record of every minigame. */
    CompletableFuture<List<MinigameRecord>> serverRecords();

    @Override
    void close();
}
