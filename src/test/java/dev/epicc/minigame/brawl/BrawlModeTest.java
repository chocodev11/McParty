package dev.epicc.minigame.brawl;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class BrawlModeTest {

    @Test
    void randomDrawsBothKitsAndNeverItself() {
        Random random = new Random(7);
        Set<BrawlMode> seen = EnumSet.noneOf(BrawlMode.class);
        for (int i = 0; i < 40; i++) {
            seen.add(BrawlMode.RANDOM.resolve(random));
        }
        assertEquals(EnumSet.of(BrawlMode.SWORD, BrawlMode.BOW), seen);
        assertEquals(BrawlMode.SWORD, BrawlMode.SWORD.resolve(random));
        assertEquals(BrawlMode.BOW, BrawlMode.BOW.resolve(random));
    }

    @Test
    void parseIgnoresCaseAndFallsBack() {
        assertEquals(BrawlMode.BOW, BrawlMode.parse(" Bow ", BrawlMode.RANDOM));
        assertEquals(BrawlMode.SWORD, BrawlMode.parse("sword", BrawlMode.RANDOM));
        assertEquals(BrawlMode.RANDOM, BrawlMode.parse("axe", BrawlMode.RANDOM));
        assertEquals(BrawlMode.RANDOM, BrawlMode.parse(null, BrawlMode.RANDOM));
    }

    @Test
    void theSwordKitStartsOverWithItsArrows() {
        assertEquals(6, BrawlMode.SWORD.arrowsOnRespawn(0, 6));
        assertEquals(6, BrawlMode.SWORD.arrowsOnRespawn(20, 6));
    }

    @Test
    void theBowKitKeepsArrowsButNeverNone() {
        assertEquals(1, BrawlMode.BOW.arrowsOnRespawn(0, 6));
        assertEquals(5, BrawlMode.BOW.arrowsOnRespawn(5, 6));
    }

    @Test
    void onlyABowMatchPaysArrowsForAKill() {
        assertEquals(2, BrawlMode.BOW.arrowsForKill(2));
        assertEquals(0, BrawlMode.SWORD.arrowsForKill(2));
        assertFalse(BrawlMode.valueOf("RANDOM") == BrawlMode.BOW);
    }
}
