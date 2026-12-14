package dev.epicc.lobby.parkour;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface ParkourLeaderboardStore extends AutoCloseable {

    CompletableFuture<ParkourSubmission> submit(
            String courseId,
            UUID playerId,
            String playerName,
            long completionTimeMs
    );

    CompletableFuture<List<ParkourLeaderboardEntry>> top(String courseId, int limit);

    default CompletableFuture<Long> bestTime(String courseId, UUID playerId) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    void close();
}
