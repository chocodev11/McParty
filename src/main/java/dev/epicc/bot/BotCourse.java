package dev.epicc.bot;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToIntFunction;

/** Runs a course point by point; whenever it stops getting anywhere it backs off, hops and tries a side step. */
public final class BotCourse implements BotBrain {

    private static final int STUCK_TICKS = 12;
    private static final int BACK_OFF_TICKS = 10;
    private static final double STUCK_STEP = 0.02;

    private final List<Vector> points;
    private final ToIntFunction<UUID> next;
    private final boolean sprint;
    private final BotPath path = new BotPath();
    private double lastX = Double.NaN;
    private double lastZ;
    private int stuck;
    private int backOff;
    private boolean strafeLeft;

    /** @param next index of the point to reach next; past the end the bot stands still */
    public BotCourse(List<Vector> points, ToIntFunction<UUID> next, boolean sprint) {
        this.points = points;
        this.next = next;
        this.sprint = sprint;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        int index = next.applyAsInt(me.getUniqueId());
        if (index >= points.size()) {
            body.stop();
            return;
        }
        Vector point = points.get(index);
        if (backOff > 0) {
            backOff--;
            body.face(point.getX(), me.getEyeLocation().getY(), point.getZ());
            body.keys(false, true, strafeLeft, !strafeLeft, true, false);
            return;
        }
        path.follow(body, point.getX(), point.getY(), point.getZ(), sprint, false);
        if (Math.hypot(me.getX() - lastX, me.getZ() - lastZ) < STUCK_STEP) {
            if (++stuck >= STUCK_TICKS) {
                stuck = 0;
                backOff = BACK_OFF_TICKS;
                strafeLeft = ThreadLocalRandom.current().nextBoolean();
            }
        } else {
            stuck = 0;
        }
        lastX = me.getX();
        lastZ = me.getZ();
    }
}
