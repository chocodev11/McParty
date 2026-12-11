package dev.epicc.minigame.kingofthehill;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Capture progress and standings. Only a player alone on the hill makes progress, company stops it, and leaving the
 * hill loses it; the total time held is kept for the ranking.
 */
public final class HillTracker {

    private static final class Entry {
        private int progress;
        private int total;
        private int stage;
        private long summitAt = Long.MAX_VALUE;
        private double distance = Double.MAX_VALUE;
    }

    public enum State { EMPTY, CAPTURING, CONTESTED }

    private final int holdTicks;
    private final Map<UUID, Entry> entries = new HashMap<>();
    private final Set<UUID> active = new LinkedHashSet<>();
    private final List<UUID> left = new ArrayList<>();
    private State state = State.EMPTY;
    private UUID captor;

    public HillTracker(Collection<UUID> players, int holdTicks) {
        this.holdTicks = holdTicks;
        for (UUID id : players) {
            entries.put(id, new Entry());
            active.add(id);
        }
    }

    /** {@code ticks} more with exactly these players on the hill. True once someone has held it long enough. */
    public boolean hold(Set<UUID> occupants, int ticks) {
        for (Map.Entry<UUID, Entry> entry : entries.entrySet()) {
            if (!occupants.contains(entry.getKey())) {
                entry.getValue().progress = 0;
            }
        }
        captor = null;
        if (occupants.size() != 1) {
            state = occupants.isEmpty() ? State.EMPTY : State.CONTESTED;
            return false;
        }
        state = State.CAPTURING;
        captor = occupants.iterator().next();
        Entry entry = entries.get(captor);
        entry.progress += ticks;
        entry.total += ticks;
        return entry.progress >= holdTicks;
    }

    /** True when this is further than the player has been. */
    public boolean stage(UUID id, int stage) {
        Entry entry = entries.get(id);
        if (stage <= entry.stage) {
            return false;
        }
        entry.stage = stage;
        return true;
    }

    /** True the first time this player gets there. */
    public boolean summit(UUID id, long tick) {
        Entry entry = entries.get(id);
        if (entry.summitAt != Long.MAX_VALUE) {
            return false;
        }
        entry.summitAt = tick;
        return true;
    }

    public void distance(UUID id, double distance) {
        entries.get(id).distance = distance;
    }

    public void leave(UUID id) {
        if (active.remove(id)) {
            entries.get(id).progress = 0;
            left.add(id);
        }
        if (id.equals(captor)) {
            captor = null;
            state = State.EMPTY;
        }
    }

    public State state() {
        return state;
    }

    /** Who is alone on the hill, or null. */
    public UUID captor() {
        return captor;
    }

    public boolean isActive(UUID id) {
        return active.contains(id);
    }

    public int activeCount() {
        return active.size();
    }

    public int progress(UUID id) {
        return entries.get(id).progress;
    }

    public int total(UUID id) {
        return entries.get(id).total;
    }

    public int stage(UUID id) {
        return entries.get(id).stage;
    }

    /** Whoever completed the capture, then by time held, summit arrival, stage and distance left; leavers last. */
    public List<UUID> ranked() {
        Comparator<UUID> order = Comparator.<UUID>comparingInt(id -> entries.get(id).progress >= holdTicks ? 0 : 1)
                .thenComparingInt(id -> -entries.get(id).total)
                .thenComparingLong(id -> entries.get(id).summitAt)
                .thenComparingInt(id -> -entries.get(id).stage)
                .thenComparingDouble(id -> entries.get(id).distance);
        List<UUID> ranked = new ArrayList<>(active.stream().sorted(order).toList());
        ranked.addAll(left.stream().sorted(order).toList());
        return ranked;
    }
}
