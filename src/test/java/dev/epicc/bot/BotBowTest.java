package dev.epicc.bot;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BotBowTest {

    private final Vector eye = new Vector(0, 65, 0);

    @Test
    void aStandingTargetIsAimedAboveForTheDrop() {
        Vector target = new Vector(30, 65, 0);
        Vector aim = BotBow.lead(eye, target, target);
        assertEquals(30.0, aim.getX(), 1e-9);
        assertEquals(0.0, aim.getZ(), 1e-9);
        assertEquals(2.5, aim.getY() - 65.0, 1e-9); // ten ticks of flight
    }

    @Test
    void aNearTargetNeedsAlmostNoDrop() {
        Vector target = new Vector(3, 65, 0);
        assertEquals(65.0, BotBow.lead(eye, target, target).getY(), 0.05);
    }

    @Test
    void aMovingTargetIsLedAlongItsStep() {
        Vector last = new Vector(20, 65, -1);
        Vector now = new Vector(20, 65, 0);
        Vector aim = BotBow.lead(eye, now, last);
        assertTrue(aim.getZ() > 0.0, "leads toward +z");
        assertEquals(20.0, aim.getX(), 1e-9);
    }
}
