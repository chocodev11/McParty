package dev.epicc.board.economy;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BountyBoardTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();

    @Test
    void onePlacementPerRoundAndNeverOnYourself() {
        BountyBoard board = new BountyBoard();
        assertFalse(board.place(a, a, 10, 0));
        assertTrue(board.place(a, b, 10, 0));
        assertFalse(board.place(a, c, 10, 0));
        assertTrue(board.place(c, b, 15, 0));
        assertTrue(board.place(a, b, 5, 1));
        assertEquals(30, board.pot(b));
        assertTrue(board.placedIn(a, 1));
        assertFalse(board.placedIn(c, 1));
    }

    @Test
    void huntersAboveTheTargetSplitThePotBestFirst() {
        BountyBoard board = new BountyBoard();
        board.add(c, 25);

        List<BountyBoard.Claim> claims = board.settle(places(d, b, c, a));
        assertEquals(1, claims.size());
        BountyBoard.Claim claim = claims.getFirst();
        assertEquals(c, claim.target());
        assertFalse(claim.kept());
        // 25 between two hunters: the 1st takes the odd coin
        assertEquals(Map.of(d, 13, b, 12), claim.shares());
        assertEquals(0, board.pot(c));
    }

    @Test
    void aTargetNobodyBeatsKeepsThePot() {
        BountyBoard board = new BountyBoard();
        board.add(a, 20);

        BountyBoard.Claim claim = board.settle(places(a, b, c)).getFirst();
        assertTrue(claim.kept());
        assertEquals(20, claim.pot());
        assertTrue(board.pots().isEmpty());
    }

    @Test
    void potsWaitForAResultThatRanksTheirTarget() {
        BountyBoard board = new BountyBoard();
        board.add(a, 10);

        assertTrue(board.settle(places(b)).isEmpty());
        assertTrue(board.settle(places(b, c)).isEmpty());
        assertEquals(10, board.pot(a));

        board.remove(a);
        assertTrue(board.pots().isEmpty());
    }

    @Test
    void aSmallPotIsNotSplitIntoZeroCoinShares() {
        BountyBoard board = new BountyBoard();
        board.add(d, 1);

        BountyBoard.Claim claim = board.settle(places(a, b, c, d)).getFirst();
        assertEquals(Map.of(a, 1), claim.shares());
    }

    private static Map<UUID, Integer> places(UUID... ranked) {
        Map<UUID, Integer> placements = new LinkedHashMap<>();
        for (int i = 0; i < ranked.length; i++) {
            placements.put(ranked[i], i + 1);
        }
        return placements;
    }
}
