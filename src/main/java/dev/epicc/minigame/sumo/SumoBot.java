package dev.epicc.minigame.sumo;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotMelee;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Keeps off the rim of the floor as it shrinks and sprints at the nearest rival to shove them, circling and swinging
 * through {@link BotMelee}. Near the rim it runs back to the middle first.
 */
final class SumoBot implements BotBrain {

    private static final double REACH = 3.0;
    /** A bot heads inwards once it stands this close to the rim of the floor. */
    private static final double RIM = 2.0;

    private final SumoLayout layout;
    private final Supplier<List<Player>> players;
    private final Predicate<UUID> alive;
    private final DoubleSupplier radius;
    private final BotMelee melee;

    SumoBot(SumoLayout layout, Supplier<List<Player>> players, Predicate<UUID> alive, DoubleSupplier radius,
            int swingTicks) {
        this.layout = layout;
        this.players = players;
        this.alive = alive;
        this.radius = radius;
        this.melee = new BotMelee(swingTicks);
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        double safe = Math.max(1.0, radius.getAsDouble() - RIM);
        if (layout.distanceSquared(me.getX(), me.getZ()) > safe * safe) {
            body.walkTo(layout.center().x(), layout.center().z(), true);
            return;
        }
        Player target = nearest(me);
        if (target == null) {
            body.walkTo(layout.center().x(), layout.center().z(), false);
            return;
        }
        if (!melee.fight(body, target, REACH)) {
            // A rival on the rim is met on the safe side of it, not followed over it
            double scale = Math.min(1.0, safe / Math.sqrt(layout.distanceSquared(target.getX(), target.getZ())));
            body.walkTo(layout.center().x() + (target.getX() - layout.center().x()) * scale,
                    layout.center().z() + (target.getZ() - layout.center().z()) * scale, true);
        }
    }

    private Player nearest(Player me) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player other : players.get()) {
            double distance = other.getLocation().distanceSquared(me.getLocation());
            if (other != me && alive.test(other.getUniqueId()) && distance < best) {
                best = distance;
                nearest = other;
            }
        }
        return nearest;
    }
}
