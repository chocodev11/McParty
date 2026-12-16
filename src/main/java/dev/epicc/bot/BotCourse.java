package dev.epicc.bot;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToIntFunction;

/**
 * Runs a course point by point, looking down a straight stretch rather than at the very next point; whenever it
 * stops getting anywhere it backs off, hops and tries a side step.
 */
public final class BotCourse implements BotBrain {

    private static final int STUCK_TICKS = 12;
    private static final int BACK_OFF_TICKS = 10;
    private static final double STUCK_STEP = 0.02;
    private static final int LOOK_AHEAD = 8;
    private static final double SIGHT = 6.0;
    /** Points this close to the straight line to a later point are passed on the way to it. */
    private static final double CORRIDOR = 0.4;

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
        Vector point = points.get(ahead(me, index));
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

    /** The farthest of the next points in sight on one level whose way there passes by every point before it. */
    private int ahead(Player me, int index) {
        Vector from = points.get(index);
        int far = index;
        for (int k = index + 1; k < points.size() && k <= index + LOOK_AHEAD; k++) {
            Vector end = points.get(k);
            if (Math.abs(end.getY() - from.getY()) > 0.5 || Math.hypot(end.getX() - me.getX(), end.getZ() - me.getZ()) > SIGHT) {
                break;
            }
            for (int j = index; j < k; j++) {
                if (BotPath.offLine(me.getX(), me.getZ(), end.getX(), end.getZ(), points.get(j)) > CORRIDOR) {
                    return far;
                }
            }
            far = k;
        }
        return far;
    }
}
