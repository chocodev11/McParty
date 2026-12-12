package dev.epicc.bot;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Runs a course point by point; whenever it stops getting anywhere it backs off, hops and tries a side step. */
public final class BotCourse implements BotBrain {

    private static final int STUCK_TICKS = 12;
    private static final int BACK_OFF_TICKS = 10;
    private static final int SNEAK_CHECK_TICKS = 10;
    private static final double STUCK_STEP = 0.02;

    private final List<Vector> points;
    private final ToIntFunction<UUID> next;
    private final boolean sprint;
    private final Predicate<Player> sneak;
    private final BotPath path = new BotPath();
    private double lastX = Double.NaN;
    private double lastZ;
    private int stuck;
    private int backOff;
    private boolean strafeLeft;
    private int tick;
    private boolean sneaking;

    /**
     * @param next  index of the point to reach next; past the end the bot stands still
     * @param sneak when true for the bot, it sneaks instead of sprinting; may be null
     */
    public BotCourse(List<Vector> points, ToIntFunction<UUID> next, boolean sprint, Predicate<Player> sneak) {
        this.points = points;
        this.next = next;
        this.sprint = sprint;
        this.sneak = sneak;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        int index = next.applyAsInt(me.getUniqueId());
        if (index >= points.size()) {
            body.stop();
            return;
        }
        if (sneak != null && tick++ % SNEAK_CHECK_TICKS == 0) {
            sneaking = sneak.test(me);
        }
        Vector point = points.get(index);
        if (backOff > 0) {
            backOff--;
            body.face(point.getX(), me.getEyeLocation().getY(), point.getZ());
            body.keys(false, true, strafeLeft, !strafeLeft, true, false);
            return;
        }
        path.follow(body, point.getX(), point.getY(), point.getZ(), sprint && !sneaking, sneaking);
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
