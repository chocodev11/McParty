package dev.epicc.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deterministic generator assigning special board spaces along a path while avoiding
 * back-to-back traps or events and keeping the opening pad safe.
 */
public final class BoardSpaceLayout {

    private final List<BoardSpaceType> spaces;

    private BoardSpaceLayout(List<BoardSpaceType> spaces) {
        this.spaces = List.copyOf(spaces);
    }

    public static BoardSpaceLayout generate(int size, long seed, boolean enabled) {
        if (size <= 0) {
            return new BoardSpaceLayout(List.of());
        }
        List<BoardSpaceType> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(BoardSpaceType.NORMAL);
        }
        list.set(0, BoardSpaceType.START);
        if (size > 1) {
            list.set(size - 1, BoardSpaceType.FINISH);
        }
        if (!enabled || size <= 3) {
            return new BoardSpaceLayout(list);
        }

        Random rng = new Random(seed);
        BoardSpaceType prev = BoardSpaceType.START;
        for (int i = 1; i < size - 1; i++) {
            BoardSpaceType pick = pickSpace(i, prev, rng);
            list.set(i, pick);
            prev = pick;
        }
        return new BoardSpaceLayout(list);
    }

    public static BoardSpaceLayout allNormal(int size) {
        return generate(size, 0L, false);
    }

    public BoardSpaceType typeAt(int index) {
        if (index < 0 || index >= spaces.size()) {
            return BoardSpaceType.NORMAL;
        }
        return spaces.get(index);
    }

    public List<BoardSpaceType> all() {
        return spaces;
    }

    public int size() {
        return spaces.size();
    }

    private static BoardSpaceType pickSpace(int index, BoardSpaceType prev, Random rng) {
        int roll = rng.nextInt(100);
        // Keep the very first spaces friendly so nobody loses coins on turn 1
        boolean canTrap = index >= 3 && prev != BoardSpaceType.TRAP && prev != BoardSpaceType.EVENT;
        boolean canEvent = index >= 2 && prev != BoardSpaceType.EVENT && prev != BoardSpaceType.TRAP;

        if (roll < 24 && prev != BoardSpaceType.COIN) {
            return BoardSpaceType.COIN;
        }
        if (roll < 38 && prev != BoardSpaceType.LUCKY) {
            return BoardSpaceType.LUCKY;
        }
        if (roll < 52 && canEvent) {
            return BoardSpaceType.EVENT;
        }
        if (roll < 64 && canTrap) {
            return BoardSpaceType.TRAP;
        }
        return BoardSpaceType.NORMAL;
    }
}
