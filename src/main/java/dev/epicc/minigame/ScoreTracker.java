package dev.epicc.minigame;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Score ranking shared by the points games: score, then scoring hits, then fewer times hit, then whoever reached
 * their final score first. Players who leave keep the score they had and rank below everyone still in.
 */
public final class ScoreTracker {

    private static final class Entry {
        private int score;
        private int hits;
        private int against;
        private long lastScoreTick = Long.MAX_VALUE;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();
    private final Set<UUID> active = new LinkedHashSet<>();
    private final List<UUID> left = new ArrayList<>();

    public ScoreTracker(Collection<UUID> players) {
        for (UUID id : players) {
            entries.put(id, new Entry());
            active.add(id);
        }
    }

    /** A hit worth {@code points} at match tick {@code tick}; a penalty (negative) is not a scoring hit. */
    public void score(UUID id, int points, long tick) {
        Entry entry = entries.get(id);
        if (entry == null || !active.contains(id)) {
            return;
        }
        entry.score += points;
        if (points > 0) {
            entry.hits++;
            entry.lastScoreTick = tick;
        }
    }

    /** {@code id} was hit by someone else. */
    public void hitBy(UUID id) {
        Entry entry = entries.get(id);
        if (entry != null) {
            entry.against++;
        }
    }

    public void leave(UUID id) {
        if (active.remove(id)) {
            left.add(id);
        }
    }

    public int score(UUID id) {
        Entry entry = entries.get(id);
        return entry == null ? 0 : entry.score;
    }

    public int hits(UUID id) {
        Entry entry = entries.get(id);
        return entry == null ? 0 : entry.hits;
    }

    public boolean isActive(UUID id) {
        return active.contains(id);
    }

    /** Players still in, best first, then leavers ranked the same way. Full ties land in random order. */
    public List<UUID> ranked() {
        Comparator<UUID> order = Comparator.<UUID>comparingInt(id -> -entries.get(id).score)
                .thenComparingInt(id -> -entries.get(id).hits)
                .thenComparingInt(id -> entries.get(id).against)
                .thenComparingLong(id -> entries.get(id).lastScoreTick);
        List<UUID> ranked = sorted(active, order);
        ranked.addAll(sorted(left, order));
        return ranked;
    }

    private static List<UUID> sorted(Collection<UUID> ids, Comparator<UUID> order) {
        List<UUID> sorted = new ArrayList<>(ids);
        Collections.shuffle(sorted, ThreadLocalRandom.current());
        sorted.sort(order);
        return sorted;
    }
}
