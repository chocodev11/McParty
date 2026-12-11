package dev.epicc.minigame.antwar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GearTest {

    @Test
    void ironClimbsToTheShieldAndDiamondOutranksIt() {
        Gear gear = Gear.NONE;
        assertEquals(0, gear.swordTier());
        gear = gear.addIron();
        assertEquals(1, gear.swordTier());
        assertEquals(0, gear.chestplateTier());
        for (int i = 0; i < 10; i++) {
            gear = gear.addIron();
        }
        assertEquals(Gear.IRON_STEPS, gear.iron());
        assertTrue(gear.helmet() && gear.shield());
        assertEquals(1, gear.pickaxeEfficiency());
        gear = gear.addDiamond().addDiamond().addDiamond().addDiamond();
        assertEquals(new Gear(Gear.IRON_STEPS, Gear.DIAMOND_STEPS), gear);
        assertEquals(2, gear.swordTier());
        assertEquals(2, gear.chestplateTier());
        assertEquals(2, gear.pickaxeEfficiency());
    }

    @Test
    void aDeathCostsTheBestPieceOnly() {
        Gear gear = new Gear(3, 1).loseTop();
        assertEquals(new Gear(3, 0), gear);
        gear = gear.loseTop();
        assertFalse(gear.leggings());
        assertEquals(1, gear.chestplateTier());
        assertEquals(Gear.NONE, Gear.NONE.loseTop());
    }
}
