package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;

/** Steers the glide at the next ring, never diving or climbing harder than a glider can hold. */
final class ElytraBot implements BotBrain {

    private static final double MAX_CLIMB = 0.6;
    private static final double MAX_DIVE = 1.0;

    private final List<ElytraGate> gates;
    private final ToIntFunction<UUID> progress;
    private final LongSupplier clock;

    ElytraBot(List<ElytraGate> gates, ToIntFunction<UUID> progress, LongSupplier clock) {
        this.gates = gates;
        this.progress = progress;
        this.clock = clock;
    }

    @Override
    public void tick(BotBody body) {
        ElytraRing ring = gates.get(progress.applyAsInt(body.player().getUniqueId())).at(clock.getAsLong());
        Location eye = body.player().getEyeLocation();
        Vector wanted = new Vector(ring.x() - eye.getX(), ring.y() - eye.getY(), ring.z() - eye.getZ()).normalize();
        // The flight lags behind the look, so look past the ring by as much as the flight is off
        Vector flight = body.player().getVelocity();
        Vector look = flight.isZero() ? wanted : wanted.multiply(2.0).subtract(flight.normalize());
        double ahead = Math.max(0.1, Math.hypot(look.getX(), look.getZ()));
        double rise = Math.clamp(look.getY(), -ahead * MAX_DIVE, ahead * MAX_CLIMB);
        body.face(eye.getX() + look.getX(), eye.getY() + rise, eye.getZ() + look.getZ());
    }
}
