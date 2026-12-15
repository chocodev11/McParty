package dev.epicc.board;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.random.RandomGenerator;

/**
 * Where the Star space sits on the path. A forward move that passes or lands on it may buy the Star;
 * afterwards it moves to a space between the last player and a little past the leader, so it stays
 * reachable for everyone behind it.
 */
public final class BoardStar {

    static final int MIN_AHEAD_OF_LAST = 2;
    static final int MAX_AHEAD_OF_LEADER = 8;

    private int index = -1;

    /** Path index of the Star space, or -1 when no space ahead of the players is left. */
    public int index() {
        return index;
    }

    public boolean placed() {
        return index >= 0;
    }

    /** True when a forward move from {@code from} to {@code to} passes or lands on the Star. */
    public boolean passedBy(int from, int to) {
        return index >= 0 && from < index && index <= to;
    }

    /**
     * Moves the Star into {@code [lowest + 2, highest + 8]}, never onto the start or finish, preferring
     * {@code free} spaces and a space other than the current one.
     */
    public void relocate(int lowest, int highest, int lastIndex, IntPredicate free, RandomGenerator rng) {
        int from = Math.max(1, lowest + MIN_AHEAD_OF_LAST);
        int to = Math.min(lastIndex - 1, Math.max(from, highest + MAX_AHEAD_OF_LEADER));
        List<Integer> preferred = new ArrayList<>();
        List<Integer> any = new ArrayList<>();
        for (int i = from; i <= to; i++) {
            if (i == index) {
                continue;
            }
            any.add(i);
            if (free.test(i)) {
                preferred.add(i);
            }
        }
        List<Integer> pool = preferred.isEmpty() ? any : preferred;
        if (!pool.isEmpty()) {
            index = pool.get(rng.nextInt(pool.size()));
        } else if (index < from || index > to) {
            index = -1;
        }
    }
}
