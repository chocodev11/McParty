package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class RankedResultTest {

    @Test
    void placesFollowTheRankingAndBonusIsCapped() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        MinigameResult result = RankedResult.of(List.of(a, b, c), List.of(20, 16), Map.of(a, 3, c, 40), 10);

        assertEquals(1, result.placements().get(a));
        assertEquals(2, result.placements().get(b));
        assertEquals(3, result.placements().get(c));
        assertEquals(23, result.coinRewards().get(a));
        assertEquals(16, result.coinRewards().get(b));
        assertEquals(11, result.coinRewards().get(c), "beyond the table 1 coin, bonus cut to the cap");
    }

    @Test
    void spreadTakesEvenlySpacedSpawns() {
        assertArrayEquals(new int[]{0, 1, 3, 4, 6, 7, 9, 10}, ArenaSpawns.spread(12, 8));
        assertArrayEquals(new int[]{0, 4, 8}, ArenaSpawns.spread(12, 3));
        assertArrayEquals(new int[]{0, 1, 0}, ArenaSpawns.spread(2, 3));
    }
}
