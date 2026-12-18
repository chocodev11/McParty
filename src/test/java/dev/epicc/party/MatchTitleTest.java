package dev.epicc.party;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MatchTitleTest {

    @Test
    void theBestTallyEarnsATitleAndTiesShareIt() {
        PartyPlayer a = player("a");
        PartyPlayer b = player("b");
        PartyPlayer c = player("c");
        a.addMinigameWin();
        a.addMinigameWin();
        b.addMinigameWin();
        b.addCoinsStolen(12);
        c.addCoinsStolen(12);
        c.addMisfortune();

        List<MatchTitle.Award> awards = MatchTitle.award(List.of(a, b, c));

        assertEquals(List.of(
                new MatchTitle.Award(MatchTitle.MINIGAME_KING, a.uuid(), "a", 2),
                new MatchTitle.Award(MatchTitle.MASTER_THIEF, b.uuid(), "b", 12),
                new MatchTitle.Award(MatchTitle.MASTER_THIEF, c.uuid(), "c", 12)
        ), awards);
    }

    @Test
    void aTallyBelowTheMinimumEarnsNothing() {
        PartyPlayer a = player("a");
        a.addMinigameWin();
        a.addMisfortune();
        assertTrue(MatchTitle.award(List.of(a, player("b"))).isEmpty());
        assertTrue(MatchTitle.award(List.of()).isEmpty());
    }

    @Test
    void idsAreUnique() {
        // Stored in stats.db, so two titles must never share one
        assertEquals(MatchTitle.values().length,
                Arrays.stream(MatchTitle.values()).map(MatchTitle::id).distinct().count());
    }

    private static PartyPlayer player(String name) {
        return new PartyPlayer(UUID.randomUUID(), name, 0);
    }
}
