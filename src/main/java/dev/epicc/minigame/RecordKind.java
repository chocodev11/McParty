package dev.epicc.minigame;

/** What a minigame record measures and which way is better. */
public enum RecordKind {
    /** Finish time in ticks; lower is better. */
    TIME,
    /** Points; higher is better. */
    SCORE,
    /** Blocks travelled; higher is better. */
    DISTANCE;

    public boolean lowerIsBetter() {
        return this == TIME;
    }

    public boolean beats(long value, long other) {
        return lowerIsBetter() ? value < other : value > other;
    }
}
