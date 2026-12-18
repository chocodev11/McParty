package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class KillCreditTest {

    private final UUID victim = UUID.randomUUID();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();

    @Test
    void theLastHitWithinTheWindowTakesTheKill() {
        KillCredit credit = new KillCredit(120);
        assertTrue(credit.killer(victim, 0).isEmpty());
        credit.hit(victim, first, 10);
        credit.hit(victim, second, 50);
        assertEquals(Optional.of(second), credit.killer(victim, 170));
        assertTrue(credit.killer(victim, 171).isEmpty());
    }
}
