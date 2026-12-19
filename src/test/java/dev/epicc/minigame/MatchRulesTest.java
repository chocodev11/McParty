package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchRulesTest {

    @Test
    void everythingThatChangesTheArenaStartsDenied() {
        MatchRules rules = MatchRules.builder().build();
        assertFalse(rules.damage());
        assertFalse(rules.fallDamage());
        assertFalse(rules.inventoryLocked());
        assertFalse(rules.breaking());
        assertFalse(rules.placing());
        assertFalse(rules.blockUse());
        assertFalse(rules.drops());
        assertFalse(rules.pickups());
        assertTrue(rules.collision());
        assertTrue(rules.regen());
        assertTrue(rules.nameTags());
        assertEquals(1.0, rules.knockbackHorizontal());
        assertEquals(1.0, rules.knockbackVertical());
    }

    @Test
    void overridesTuneButNeverRedefineTheGame() {
        MatchRules game = MatchRules.builder().damage().breaking().noCollision().build();
        MatchRules tuned = game.with(new MatchRules.Overrides(true, 0.5, null, true, false, null));
        assertTrue(tuned.collision());
        assertEquals(0.5, tuned.knockbackHorizontal());
        assertEquals(1.0, tuned.knockbackVertical());
        assertTrue(tuned.fallDamage());
        assertFalse(tuned.regen());
        assertTrue(tuned.nameTags());
        assertTrue(tuned.damage());
        assertTrue(tuned.breaking());
        assertEquals(game, game.with(MatchRules.Overrides.NONE));
    }
}
