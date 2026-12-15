package dev.epicc.minigame;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MinigameResult {

    /** placement 1..n */
    private final Map<UUID, Integer> placements = new LinkedHashMap<>();
    private final Map<UUID, Integer> coinRewards = new LinkedHashMap<>();
    private RecordKind recordKind;
    /** Record value per player who set one this run (a finisher's time, a score); see {@link RecordKind}. */
    private final Map<UUID, Long> records = new LinkedHashMap<>();

    public void setPlacement(UUID playerId, int place) {
        placements.put(playerId, place);
    }

    public void setCoins(UUID playerId, int coins) {
        coinRewards.put(playerId, coins);
    }

    public Map<UUID, Integer> placements() {
        return placements;
    }

    public Map<UUID, Integer> coinRewards() {
        return coinRewards;
    }

    public MinigameResult withRecords(RecordKind kind, Map<UUID, Long> values) {
        recordKind = kind;
        records.putAll(values);
        return this;
    }

    public Optional<RecordKind> recordKind() {
        return Optional.ofNullable(recordKind);
    }

    public Map<UUID, Long> records() {
        return records;
    }
}
