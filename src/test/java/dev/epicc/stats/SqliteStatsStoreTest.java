package dev.epicc.stats;

import dev.epicc.minigame.RecordKind;
import dev.epicc.stats.StatsStore.MatchOutcome;
import dev.epicc.stats.StatsStore.RecordSubmission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SqliteStatsStoreTest {

    @TempDir
    Path temporaryDirectory;

    private SqliteStatsStore open() throws Exception {
        return new SqliteStatsStore(temporaryDirectory.resolve("stats.db"), Logger.getLogger("SqliteStatsStoreTest"));
    }

    @Test
    void careersAddUpAcrossMatches() throws Exception {
        UUID steve = UUID.randomUUID();
        UUID alex = UUID.randomUUID();
        try (SqliteStatsStore store = open()) {
            store.saveMatch(List.of(
                    new MatchOutcome(steve, "Steve", true, 3, 40, 2),
                    new MatchOutcome(alex, "Alex", false, 1, 25, 1))).join();
            store.saveMatch(List.of(new MatchOutcome(steve, "Steve2", false, 2, 10, 0))).join();

            CareerStats career = store.career(steve).join().orElseThrow();
            assertEquals(new CareerStats(steve, "Steve2", 2, 1, 5, 50, 2), career);
            assertEquals(alex, store.careerByName("alex").join().orElseThrow().playerId());
            assertTrue(store.career(UUID.randomUUID()).join().isEmpty());
        }
    }

    @Test
    void timeRecordsKeepTheFastestAndScoresTheHighest() throws Exception {
        UUID steve = UUID.randomUUID();
        UUID alex = UUID.randomUUID();
        try (SqliteStatsStore store = open()) {
            RecordSubmission first = store.submitRecord("speed_race", RecordKind.TIME, steve, "Steve", 900).join();
            RecordSubmission slower = store.submitRecord("speed_race", RecordKind.TIME, steve, "Steve", 950).join();
            RecordSubmission rival = store.submitRecord("speed_race", RecordKind.TIME, alex, "Alex", 920).join();
            RecordSubmission faster = store.submitRecord("speed_race", RecordKind.TIME, alex, "Alex", 880).join();

            assertTrue(first.personalBest() && first.serverRecord());
            assertFalse(slower.personalBest());
            assertEquals(900, slower.best().value());
            assertTrue(rival.personalBest());
            assertFalse(rival.serverRecord());
            assertTrue(faster.serverRecord());

            store.submitRecord("shooting_range", RecordKind.SCORE, steve, "Steve", 30).join();
            assertTrue(store.submitRecord("shooting_range", RecordKind.SCORE, alex, "Alex", 31).join().serverRecord());
            assertFalse(store.submitRecord("shooting_range", RecordKind.SCORE, steve, "Steve", 12).join().personalBest());
            assertTrue(store.submitRecord("speed_race@canyon", RecordKind.TIME, alex, "Alex", 1200).join().serverRecord());

            Map<String, MinigameRecord> top = store.serverRecords().join().stream()
                    .collect(Collectors.toMap(MinigameRecord::gameId, record -> record));
            assertEquals(alex, top.get("speed_race").playerId());
            assertEquals(880, top.get("speed_race").value());
            assertEquals(1200, top.get("speed_race@canyon").value());
            assertEquals(31, top.get("shooting_range").value());
            assertEquals(2, store.personalRecords(steve).join().size());
        }
    }

    @Test
    void titlesCountUpAndAPunishmentIsTakenOnce() throws Exception {
        UUID steve = UUID.randomUUID();
        UUID alex = UUID.randomUUID();
        try (SqliteStatsStore store = open()) {
            store.saveMatch(List.of(
                    new MatchOutcome(steve, "Steve", true, 3, 40, 2, List.of("minigame-king", "master-thief"), false),
                    new MatchOutcome(alex, "Alex", false, 0, 5, 0, List.of(), true))).join();
            store.saveMatch(List.of(
                    new MatchOutcome(steve, "Steve", false, 1, 10, 1, List.of("master-thief"), false))).join();

            assertEquals(Map.of("master-thief", 2, "minigame-king", 1), store.titles(steve).join());
            assertEquals(List.of("master-thief", "minigame-king"), List.copyOf(store.titles(steve).join().keySet()));
            assertTrue(store.titles(alex).join().isEmpty());

            assertEquals(java.util.Set.of(alex), store.takePunishments(List.of(steve, alex)).join());
            assertTrue(store.takePunishments(List.of(alex)).join().isEmpty());
        }
    }
}
