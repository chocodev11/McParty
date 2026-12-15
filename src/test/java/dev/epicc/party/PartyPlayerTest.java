package dev.epicc.party;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PartyPlayerTest {

    @Test
    void spendCoinsNeedsEnoughCoins() {
        PartyPlayer player = new PartyPlayer(UUID.randomUUID(), "player", 30);

        assertFalse(player.spendCoins(31));
        assertEquals(30, player.coins());
        assertFalse(player.spendCoins(-1));
        assertTrue(player.spendCoins(30));
        assertEquals(0, player.coins());
    }

    @Test
    void standingRanksStarsThenSpaceThenCoins() {
        PartyPlayer stars = new PartyPlayer(UUID.randomUUID(), "stars", 0);
        stars.addStars(2);
        PartyPlayer ahead = new PartyPlayer(UUID.randomUUID(), "ahead", 0);
        ahead.addStars(1);
        ahead.setBoardIndex(30);
        PartyPlayer rich = new PartyPlayer(UUID.randomUUID(), "rich", 90);
        rich.addStars(1);
        rich.setBoardIndex(12);
        PartyPlayer poor = new PartyPlayer(UUID.randomUUID(), "poor", 10);
        poor.addStars(1);
        poor.setBoardIndex(12);

        List<PartyPlayer> ranked = new ArrayList<>(List.of(poor, rich, ahead, stars));
        ranked.sort(PartyPlayer.STANDING);
        assertEquals(List.of(stars, ahead, rich, poor), ranked);
    }
}
