package dev.epicc.minigame.blockjump;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Waits for the next block to form, creeps to the back edge of its own block for the longest run-up the block
 * allows, then sprints and jumps for the next one.
 */
final class BlockJumpBot implements BotBrain {

    /** One jump: the block stood on, the block aimed at (both top centres) and the half width of the one stood on. */
    record Leg(Vector from, Vector goal, double half) {
    }

    /** How far inside the back edge of its block the bot's centre waits. */
    private static final double EDGE_INSET = 0.3;
    /** The takeoff point varies by this much inside the front edge, so a jump that keeps failing is tried differently. */
    private static final double TAKEOFF_SPREAD = 0.3;

    private final Function<UUID, Leg> leg;
    private boolean running;
    private double takeoffInset;

    /** @param leg the jump to make once the next block can be landed on, else null */
    BlockJumpBot(Function<UUID, Leg> leg) {
        this.leg = leg;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        Leg jump = leg.apply(me.getUniqueId());
        if (jump == null) {
            body.stop();
            return;
        }
        Vector goal = jump.goal();
        // Eyes on the landing block, as people look where they jump
        body.face(goal.getX(), goal.getY(), goal.getZ());
        if (!body.onGround()) {
            running = false;
            body.keys(true, false, false, false, false, false);
            return;
        }
        Vector heading = goal.clone().subtract(jump.from()).setY(0).normalize();
        double along = (me.getX() - jump.from().getX()) * heading.getX() + (me.getZ() - jump.from().getZ()) * heading.getZ();
        if (!running && along > -(jump.half() + 0.5 - EDGE_INSET)) {
            body.sprint(false);
            body.keys(false, true, false, false, false, true);
            return;
        }
        if (!running) {
            running = true;
            takeoffInset = ThreadLocalRandom.current().nextDouble(TAKEOFF_SPREAD);
        }
        body.sprint(true);
        body.keys(true, false, false, false, along >= jump.half() + 0.5 - takeoffInset, false);
    }
}
