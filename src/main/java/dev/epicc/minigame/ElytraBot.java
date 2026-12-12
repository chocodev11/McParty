package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import org.bukkit.Location;

import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** Steers the glide at the next ring, never diving or climbing harder than a glider can hold. */
final class ElytraBot implements BotBrain {

    private static final double MAX_CLIMB = 0.6;
    private static final double MAX_DIVE = 1.0;

    private final List<ElytraRing> rings;
    private final ToIntFunction<UUID> progress;

    ElytraBot(List<ElytraRing> rings, ToIntFunction<UUID> progress) {
        this.rings = rings;
        this.progress = progress;
    }

    @Override
    public void tick(BotBody body) {
        int next = progress.applyAsInt(body.player().getUniqueId());
        if (next >= rings.size()) {
            return;
        }
        ElytraRing ring = rings.get(next);
        Location eye = body.player().getEyeLocation();
        double ahead = Math.hypot(ring.x() - eye.getX(), ring.z() - eye.getZ());
        double rise = Math.clamp(ring.y() - eye.getY(), -ahead * MAX_DIVE, ahead * MAX_CLIMB);
        body.face(ring.x(), eye.getY() + rise, ring.z());
    }
}
