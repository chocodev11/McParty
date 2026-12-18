package dev.epicc.minigame;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Who hit each player last and when, so a fall or a death within a while of the hit goes to the attacker. */
public final class KillCredit {

    private record Hit(UUID attacker, long tick) {
    }

    private final Map<UUID, Hit> lastHits = new HashMap<>();
    private final long windowTicks;

    public KillCredit(long windowTicks) {
        this.windowTicks = windowTicks;
    }

    public void hit(UUID victim, UUID attacker, long tick) {
        lastHits.put(victim, new Hit(attacker, tick));
    }

    /** The victim's last attacker if that hit is at most the window old at {@code tick}. */
    public Optional<UUID> killer(UUID victim, long tick) {
        Hit hit = lastHits.get(victim);
        if (hit == null || tick - hit.tick() > windowTicks) {
            return Optional.empty();
        }
        return Optional.of(hit.attacker());
    }
}
