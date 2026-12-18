package dev.epicc.minigame.brawl;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BrawlScoringTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    void aKillIsWorthOnePoint() {
        BrawlScoring scoring = new BrawlScoring(1, 3);
        BrawlScoring.Kill kill = scoring.kill(a, b, false);
        assertEquals(1, kill.points());
        assertFalse(kill.pit());
        assertFalse(kill.bounty());
        assertEquals(1, kill.streak());
    }

    @Test
    void aKillInThePitAddsTheBonus() {
        BrawlScoring scoring = new BrawlScoring(2, 3);
        BrawlScoring.Kill kill = scoring.kill(a, b, true);
        assertEquals(3, kill.points());
        assertTrue(kill.pit());
    }

    @Test
    void noBonusMeansNoPitPoints() {
        BrawlScoring scoring = new BrawlScoring(0, 3);
        BrawlScoring.Kill kill = scoring.kill(a, b, true);
        assertEquals(1, kill.points());
        assertFalse(kill.pit());
    }

    @Test
    void endingAStreakOfThreePaysABounty() {
        BrawlScoring scoring = new BrawlScoring(1, 3);
        scoring.kill(b, UUID.randomUUID(), false);
        scoring.kill(b, UUID.randomUUID(), false);
        scoring.kill(b, UUID.randomUUID(), false);
        assertEquals(3, scoring.streak(b));

        BrawlScoring.Kill kill = scoring.kill(a, b, false);
        assertTrue(kill.bounty());
        assertEquals(3, kill.broken());
        assertEquals(2, kill.points());
        assertEquals(0, scoring.streak(b));
    }

    @Test
    void aShortStreakPaysNothingExtra() {
        BrawlScoring scoring = new BrawlScoring(1, 3);
        scoring.kill(b, UUID.randomUUID(), false);
        scoring.kill(b, UUID.randomUUID(), false);
        BrawlScoring.Kill kill = scoring.kill(a, b, false);
        assertFalse(kill.bounty());
        assertEquals(1, kill.points());
    }

    @Test
    void bountyAndPitBonusAddUp() {
        BrawlScoring scoring = new BrawlScoring(1, 2);
        scoring.kill(b, UUID.randomUUID(), false);
        scoring.kill(b, UUID.randomUUID(), false);
        assertEquals(3, scoring.kill(a, b, true).points());
    }

    @Test
    void aDeathWithoutCreditStillEndsTheStreak() {
        BrawlScoring scoring = new BrawlScoring(1, 3);
        scoring.kill(a, b, false);
        scoring.kill(a, b, false);
        assertEquals(2, scoring.streak(a));
        scoring.died(a);
        assertEquals(0, scoring.streak(a));
        assertEquals(1, scoring.kill(a, b, false).streak());
    }

    @Test
    void theVictimStartsOverAfterTheKill() {
        BrawlScoring scoring = new BrawlScoring(1, 1);
        scoring.kill(b, UUID.randomUUID(), false);
        scoring.kill(a, b, false);
        assertFalse(scoring.kill(a, b, false).bounty(), "the second kill finds no streak to end");
        assertEquals(2, scoring.streak(a));
    }
}
