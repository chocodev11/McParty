package dev.epicc.minigame.shootingrange;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBow;
import dev.epicc.bot.BotBrain;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Supplier;

/** Draws the bow on the nearest target it can see. */
final class ShootingRangeBot implements BotBrain {

    private final Supplier<List<Mob>> targets;
    private final BotBow bow = new BotBow();

    ShootingRangeBot(Supplier<List<Mob>> targets) {
        this.targets = targets;
    }

    @Override
    public void tick(BotBody body) {
        bow.tick(body, () -> nearestInSight(body.player()));
    }

    private Mob nearestInSight(Player me) {
        Mob nearest = null;
        double best = Double.MAX_VALUE;
        for (Mob mob : targets.get()) {
            double distance = mob.getLocation().distanceSquared(me.getLocation());
            if (distance < best && me.hasLineOfSight(mob)) {
                best = distance;
                nearest = mob;
            }
        }
        return nearest;
    }
}
