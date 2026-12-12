package dev.epicc.minigame.shootingrange;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.function.Supplier;

/** Draws the bow on the nearest target it can see and leads it, as a moving target outruns a straight shot. */
final class ShootingRangeBot implements BotBrain {

    private static final int DRAW_TICKS = 22;
    private static final int REST_TICKS = 8;
    private static final double ARROW_SPEED = 3.0;
    private static final double ARROW_GRAVITY = 0.05;

    private final Supplier<List<Mob>> targets;
    private Mob target;
    private Vector lastPosition;
    private int drawn = -1;
    private int rest;

    ShootingRangeBot(Supplier<List<Mob>> targets) {
        this.targets = targets;
    }

    @Override
    public void tick(BotBody body) {
        if (drawn >= 0) {
            aimAhead(body);
            if (++drawn >= DRAW_TICKS) {
                body.release();
                drawn = -1;
                rest = REST_TICKS;
            }
            return;
        }
        if (rest-- > 0) {
            return;
        }
        Player me = body.player();
        target = null;
        double best = Double.MAX_VALUE;
        for (Mob mob : targets.get()) {
            double distance = mob.getLocation().distanceSquared(me.getLocation());
            if (distance < best && me.hasLineOfSight(mob)) {
                best = distance;
                target = mob;
            }
        }
        if (target != null) {
            lastPosition = target.getBoundingBox().getCenter();
            body.use();
            drawn = 0;
        }
    }

    private void aimAhead(BotBody body) {
        if (!target.isValid()) {
            return;
        }
        Vector now = target.getBoundingBox().getCenter();
        Vector velocity = now.clone().subtract(lastPosition);
        lastPosition = now.clone();
        double flight = body.player().getEyeLocation().toVector().distance(now) / ARROW_SPEED;
        Vector aim = now.add(velocity.multiply(flight)).add(new Vector(0, 0.5 * ARROW_GRAVITY * flight * flight, 0));
        body.face(aim.getX(), aim.getY(), aim.getZ());
    }
}
