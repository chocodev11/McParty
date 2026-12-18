package dev.epicc.bot;

import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.function.Supplier;

/**
 * Draws the bow in hand on a target and leads it, as a moving target outruns a straight shot. A draw runs on to its
 * release whatever happens to the target, then the bow rests a moment. The caller holds the bow and the arrows.
 */
public final class BotBow {

    private static final int DRAW_TICKS = 22;
    private static final int REST_TICKS = 8;
    private static final double ARROW_SPEED = 3.0;
    private static final double ARROW_GRAVITY = 0.05;

    private Entity target;
    private Vector lastPosition;
    private int drawn = -1;
    private int rest;

    /** Whether the string is drawn: the bow has to stay in hand until the shot is out. */
    public boolean drawing() {
        return drawn >= 0;
    }

    /** Whether a draw may start now: the string is slack and the rest after the last shot is over. */
    public boolean ready() {
        return drawn < 0 && rest <= 0;
    }

    /**
     * One tick: carries on a draw, rests after a shot, or else draws on what {@code pick} names, which is asked only
     * when the bow is {@link #ready()} and may be null. Call it every tick, or the rest never runs out.
     */
    public void tick(BotBody body, Supplier<? extends Entity> pick) {
        if (drawn >= 0) {
            aimAhead(body);
            if (++drawn >= DRAW_TICKS) {
                body.release();
                drawn = -1;
                rest = REST_TICKS;
            }
            return;
        }
        if (rest > 0) {
            rest--;
            return;
        }
        target = pick.get();
        if (target == null) {
            return;
        }
        lastPosition = target.getBoundingBox().getCenter();
        body.use();
        drawn = 0;
    }

    private void aimAhead(BotBody body) {
        if (!target.isValid()) {
            return;
        }
        Vector now = target.getBoundingBox().getCenter();
        Vector aim = lead(body.player().getEyeLocation().toVector(), now, lastPosition);
        lastPosition = now;
        body.face(aim.getX(), aim.getY(), aim.getZ());
    }

    /** Where to aim: the target moved on by the arrow's flight time at its last step, and up by the arrow's drop. */
    static Vector lead(Vector eye, Vector now, Vector last) {
        Vector velocity = now.clone().subtract(last);
        double flight = eye.distance(now) / ARROW_SPEED;
        return now.clone().add(velocity.multiply(flight)).add(new Vector(0, 0.5 * ARROW_GRAVITY * flight * flight, 0));
    }
}
