package dev.epicc.minigame;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Standings of a race over ordered steps (checkpoints, jumps): finishers in the order they finished, then the
 * players still racing by steps done, distance left, how early they got there and fewest resets, then everyone who
 * left before finishing, ranked the same way.
 */
public final class RaceTracker {

    private static final class Entry {
        private int step;
        private long stepTick;
        private long finishTick;
        private double remaining = Double.MAX_VALUE;
        private int resets;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();
    private final Set<UUID> racing = new LinkedHashSet<>();
    private final List<UUID> finished = new ArrayList<>();
    private final List<UUID> left = new ArrayList<>();

    public RaceTracker(Collection<UUID> players) {
        for (UUID id : players) {
            entries.put(id, new Entry());
            racing.add(id);
        }
    }

    /** {@code step} is also lowered, for games where a fall undoes progress. */
    public void step(UUID id, int step, long tick) {
        Entry entry = entries.get(id);
        entry.step = step;
        entry.stepTick = tick;
    }

    public void remaining(UUID id, double distance) {
        entries.get(id).remaining = distance;
    }

    public void reset(UUID id) {
        entries.get(id).resets++;
    }

    /** Place of the new finisher. */
    public int finish(UUID id, long tick) {
        if (racing.remove(id)) {
            entries.get(id).finishTick = tick;
            finished.add(id);
        }
        return finished.indexOf(id) + 1;
    }

    /** Finishers keep their place. */
    public void leave(UUID id) {
        if (racing.remove(id)) {
            left.add(id);
        }
    }

    public boolean isRacing(UUID id) {
        return racing.contains(id);
    }

    public boolean hasFinished(UUID id) {
        return finished.contains(id);
    }

    public boolean hasLeft(UUID id) {
        return left.contains(id);
    }

    public int racingCount() {
        return racing.size();
    }

    public int step(UUID id) {
        return entries.get(id).step;
    }

    public long stepTick(UUID id) {
        return entries.get(id).stepTick;
    }

    public long finishTick(UUID id) {
        return entries.get(id).finishTick;
    }

    /** Finish tick of every finisher, in finishing order. */
    public Map<UUID, Long> finishTimes() {
        Map<UUID, Long> times = new LinkedHashMap<>();
        for (UUID id : finished) {
            times.put(id, entries.get(id).finishTick);
        }
        return times;
    }

    public double remaining(UUID id) {
        return entries.get(id).remaining;
    }

    public int resets(UUID id) {
        return entries.get(id).resets;
    }

    public List<UUID> ranked() {
        Comparator<UUID> order = Comparator.<UUID>comparingInt(id -> -entries.get(id).step)
                .thenComparingDouble(id -> entries.get(id).remaining)
                .thenComparingLong(id -> entries.get(id).stepTick)
                .thenComparingInt(id -> entries.get(id).resets);
        List<UUID> ranked = new ArrayList<>(finished);
        racing.stream().sorted(order).forEach(ranked::add);
        left.stream().sorted(order).forEach(ranked::add);
        return ranked;
    }

    /** Race clock as m:ss.cc. */
    public static String time(long ticks) {
        return String.format("%d:%02d.%02d", ticks / 1200, ticks / 20 % 60, ticks % 20 * 5);
    }
}
