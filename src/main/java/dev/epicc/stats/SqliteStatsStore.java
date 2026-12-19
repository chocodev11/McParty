package dev.epicc.stats;

import dev.epicc.minigame.RecordKind;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/** SQLite adapter with its own file, so its {@code user_version} never meets the parkour schema's. */
public final class SqliteStatsStore implements StatsStore {

    private static final int CURRENT_SCHEMA_VERSION = 2;
    private static final String CREATE_STATS = """
            CREATE TABLE IF NOT EXISTS player_stats (
                player_uuid TEXT PRIMARY KEY,
                player_name TEXT NOT NULL,
                games_played INTEGER NOT NULL DEFAULT 0,
                wins INTEGER NOT NULL DEFAULT 0,
                stars INTEGER NOT NULL DEFAULT 0,
                coins INTEGER NOT NULL DEFAULT 0,
                minigame_wins INTEGER NOT NULL DEFAULT 0,
                updated_at TEXT NOT NULL
            )
            """;
    private static final String CREATE_STATS_NAME_INDEX = """
            CREATE INDEX IF NOT EXISTS idx_player_stats_name
            ON player_stats (player_name COLLATE NOCASE, updated_at)
            """;
    private static final String CREATE_RECORDS = """
            CREATE TABLE IF NOT EXISTS minigame_records (
                game_id TEXT NOT NULL,
                player_uuid TEXT NOT NULL,
                player_name TEXT NOT NULL,
                kind TEXT NOT NULL,
                best_value INTEGER NOT NULL,
                achieved_at TEXT NOT NULL,
                PRIMARY KEY (game_id, player_uuid)
            )
            """;
    private static final String CREATE_TITLES = """
            CREATE TABLE IF NOT EXISTS player_titles (
                player_uuid TEXT NOT NULL,
                title TEXT NOT NULL,
                times INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (player_uuid, title)
            )
            """;
    /** The last player of their latest match, until their next match starts. */
    private static final String CREATE_PUNISHMENTS = """
            CREATE TABLE IF NOT EXISTS punishments (
                player_uuid TEXT PRIMARY KEY,
                given_at TEXT NOT NULL
            )
            """;
    /** Ascending sort key that puts the best value of any kind first. */
    private static final String BEST_FIRST = "CASE WHEN kind IN ("
            + Arrays.stream(RecordKind.values())
                    .filter(RecordKind::lowerIsBetter)
                    .map(kind -> "'" + kind.name() + "'")
                    .collect(Collectors.joining(", "))
            + ") THEN best_value ELSE -best_value END";
    private static final String RECORD_COLUMNS = "game_id, kind, player_uuid, player_name, best_value, achieved_at";

    private final Path databaseFile;
    private final Logger logger;
    private final ExecutorService executor;
    private final AtomicBoolean closed = new AtomicBoolean();

    public SqliteStatsStore(Path databaseFile, Logger logger) throws IOException, SQLException {
        this.databaseFile = Objects.requireNonNull(databaseFile, "databaseFile").toAbsolutePath();
        this.logger = Objects.requireNonNull(logger, "logger");
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("SQLite JDBC driver is missing", exception);
        }
        Path parent = this.databaseFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        initializeSchema();
        executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "mcparty-stats-db");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public CompletableFuture<Void> saveMatch(List<MatchOutcome> outcomes) {
        List<MatchOutcome> copy = List.copyOf(outcomes);
        return execute(connection -> {
            saveMatch(connection, copy);
            return null;
        });
    }

    @Override
    public CompletableFuture<RecordSubmission> submitRecord(
            String gameId,
            RecordKind kind,
            UUID playerId,
            String playerName,
            long value
    ) {
        String validGameId = validateGameId(gameId);
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(playerName, "playerName");
        return execute(connection -> submitRecord(connection, validGameId, kind, playerId, playerName, value));
    }

    @Override
    public CompletableFuture<Optional<CareerStats>> career(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return execute(connection -> findCareer(connection, "player_uuid = ?", playerId.toString()));
    }

    @Override
    public CompletableFuture<Optional<CareerStats>> careerByName(String playerName) {
        Objects.requireNonNull(playerName, "playerName");
        return execute(connection -> findCareer(connection, "player_name = ? COLLATE NOCASE", playerName));
    }

    @Override
    public CompletableFuture<List<MinigameRecord>> personalRecords(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        String sql = "SELECT " + RECORD_COLUMNS + " FROM minigame_records WHERE player_uuid = ? ORDER BY game_id";
        return execute(connection -> readRecords(connection, sql, playerId.toString()));
    }

    @Override
    public CompletableFuture<Map<String, Integer>> titles(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return execute(connection -> {
            Map<String, Integer> titles = new LinkedHashMap<>();
            String sql = "SELECT title, times FROM player_titles WHERE player_uuid = ? ORDER BY times DESC, title";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, playerId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        titles.put(result.getString("title"), result.getInt("times"));
                    }
                }
            }
            return titles;
        });
    }

    @Override
    public CompletableFuture<Set<UUID>> takePunishments(Collection<UUID> playerIds) {
        List<UUID> copy = List.copyOf(playerIds);
        return execute(connection -> {
            Set<UUID> punished = new HashSet<>();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM punishments WHERE player_uuid = ?")) {
                for (UUID id : copy) {
                    statement.setString(1, id.toString());
                    if (statement.executeUpdate() > 0) {
                        punished.add(id);
                    }
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
            return punished;
        });
    }

    @Override
    public CompletableFuture<List<MinigameRecord>> serverRecords() {
        String sql = "SELECT " + RECORD_COLUMNS + " FROM ("
                + "SELECT *, ROW_NUMBER() OVER (PARTITION BY game_id ORDER BY " + BEST_FIRST
                + ", achieved_at, player_uuid) AS place FROM minigame_records"
                + ") WHERE place = 1 ORDER BY game_id";
        return execute(connection -> readRecords(connection, sql));
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            logger.log(Level.WARNING, "Interrupted while closing the stats database", exception);
        }
    }

    private <T> CompletableFuture<T> execute(SqlOperation<T> operation) {
        if (closed.get()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Stats store is closed"));
        }
        try {
            return CompletableFuture.supplyAsync(() -> {
                try (Connection connection = openConnection()) {
                    return operation.apply(connection);
                } catch (SQLException exception) {
                    throw new CompletionException(exception);
                }
            }, executor);
        } catch (RejectedExecutionException exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    private static void saveMatch(Connection connection, List<MatchOutcome> outcomes) throws SQLException {
        String sql = """
                INSERT INTO player_stats
                    (player_uuid, player_name, games_played, wins, stars, coins, minigame_wins, updated_at)
                VALUES (?, ?, 1, ?, ?, ?, ?, ?)
                ON CONFLICT (player_uuid) DO UPDATE SET
                    player_name = excluded.player_name,
                    games_played = games_played + 1,
                    wins = wins + excluded.wins,
                    stars = stars + excluded.stars,
                    coins = coins + excluded.coins,
                    minigame_wins = minigame_wins + excluded.minigame_wins,
                    updated_at = excluded.updated_at
                """;
        String titleSql = """
                INSERT INTO player_titles (player_uuid, title, times) VALUES (?, ?, 1)
                ON CONFLICT (player_uuid, title) DO UPDATE SET times = times + 1
                """;
        String punishSql = """
                INSERT INTO punishments (player_uuid, given_at) VALUES (?, ?)
                ON CONFLICT (player_uuid) DO UPDATE SET given_at = excluded.given_at
                """;
        String now = Instant.now().toString();
        connection.setAutoCommit(false);
        try (PreparedStatement statement = connection.prepareStatement(sql);
             PreparedStatement titles = connection.prepareStatement(titleSql);
             PreparedStatement punishments = connection.prepareStatement(punishSql)) {
            for (MatchOutcome outcome : outcomes) {
                String id = outcome.playerId().toString();
                statement.setString(1, id);
                statement.setString(2, outcome.playerName());
                statement.setInt(3, outcome.won() ? 1 : 0);
                statement.setInt(4, Math.max(0, outcome.stars()));
                statement.setInt(5, Math.max(0, outcome.coins()));
                statement.setInt(6, Math.max(0, outcome.minigameWins()));
                statement.setString(7, now);
                statement.addBatch();
                for (String title : outcome.titles()) {
                    titles.setString(1, id);
                    titles.setString(2, title);
                    titles.addBatch();
                }
                if (outcome.punished()) {
                    punishments.setString(1, id);
                    punishments.setString(2, now);
                    punishments.addBatch();
                }
            }
            statement.executeBatch();
            titles.executeBatch();
            punishments.executeBatch();
            connection.commit();
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        }
    }

    private static RecordSubmission submitRecord(
            Connection connection,
            String gameId,
            RecordKind kind,
            UUID playerId,
            String playerName,
            long value
    ) throws SQLException {
        connection.setAutoCommit(false);
        try {
            String order = kind.lowerIsBetter() ? "ASC" : "DESC";
            Optional<MinigameRecord> server = readRecords(connection, "SELECT " + RECORD_COLUMNS
                    + " FROM minigame_records WHERE game_id = ? AND kind = ?"
                    + " ORDER BY best_value " + order + ", achieved_at, player_uuid LIMIT 1", gameId, kind.name())
                    .stream().findFirst();
            Optional<MinigameRecord> own = readRecords(connection, "SELECT " + RECORD_COLUMNS
                    + " FROM minigame_records WHERE game_id = ? AND player_uuid = ?", gameId, playerId.toString())
                    .stream().findFirst();

            // A record of another kind was measured differently, so the new value replaces it
            boolean personalBest = own.isEmpty() || own.get().kind() != kind || kind.beats(value, own.get().value());
            if (!personalBest) {
                connection.commit();
                return new RecordSubmission(own.get(), false, false);
            }
            MinigameRecord best = new MinigameRecord(gameId, kind, playerId, playerName, value, Instant.now());
            String upsert = """
                    INSERT INTO minigame_records (game_id, player_uuid, player_name, kind, best_value, achieved_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (game_id, player_uuid) DO UPDATE SET
                        player_name = excluded.player_name,
                        kind = excluded.kind,
                        best_value = excluded.best_value,
                        achieved_at = excluded.achieved_at
                    """;
            try (PreparedStatement statement = connection.prepareStatement(upsert)) {
                statement.setString(1, gameId);
                statement.setString(2, playerId.toString());
                statement.setString(3, playerName);
                statement.setString(4, kind.name());
                statement.setLong(5, value);
                statement.setString(6, best.achievedAt().toString());
                statement.executeUpdate();
            }
            connection.commit();
            boolean serverRecord = server.isEmpty() || kind.beats(value, server.get().value());
            return new RecordSubmission(best, true, serverRecord);
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        }
    }

    private static Optional<CareerStats> findCareer(Connection connection, String where, String key)
            throws SQLException {
        String sql = """
                SELECT player_uuid, player_name, games_played, wins, stars, coins, minigame_wins
                FROM player_stats
                WHERE %s
                ORDER BY updated_at DESC
                LIMIT 1
                """.formatted(where);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new CareerStats(
                        UUID.fromString(result.getString("player_uuid")),
                        result.getString("player_name"),
                        result.getInt("games_played"),
                        result.getInt("wins"),
                        result.getInt("stars"),
                        result.getInt("coins"),
                        result.getInt("minigame_wins")
                ));
            }
        }
    }

    private static List<MinigameRecord> readRecords(Connection connection, String sql, String... parameters)
            throws SQLException {
        List<MinigameRecord> records = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setString(i + 1, parameters[i]);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(new MinigameRecord(
                            result.getString("game_id"),
                            RecordKind.valueOf(result.getString("kind")),
                            UUID.fromString(result.getString("player_uuid")),
                            result.getString("player_name"),
                            result.getLong("best_value"),
                            Instant.parse(result.getString("achieved_at"))
                    ));
                }
            }
        }
        return records;
    }

    private Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
        }
        return connection;
    }

    private void initializeSchema() throws SQLException {
        try (Connection connection = openConnection()) {
            int version;
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("PRAGMA user_version")) {
                version = result.next() ? result.getInt(1) : 0;
            }
            if (version > CURRENT_SCHEMA_VERSION) {
                throw new SQLException("Unsupported stats database schema version: " + version);
            }
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                if (version < 1) {
                    statement.executeUpdate(CREATE_STATS);
                    statement.executeUpdate(CREATE_STATS_NAME_INDEX);
                    statement.executeUpdate(CREATE_RECORDS);
                    statement.executeUpdate("PRAGMA user_version = 1");
                }
                if (version < 2) {
                    statement.executeUpdate(CREATE_TITLES);
                    statement.executeUpdate(CREATE_PUNISHMENTS);
                    statement.executeUpdate("PRAGMA user_version = 2");
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    private static String validateGameId(String gameId) {
        // Further maps of a game keep records of their own under <id>@<variant>
        if (gameId == null || !gameId.matches("[a-z0-9_@-]{1,64}")) {
            throw new IllegalArgumentException("gameId must match [a-z0-9_@-]{1,64}");
        }
        return gameId;
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T apply(Connection connection) throws SQLException;
    }
}
