package dev.epicc.bot;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/** Walks a bot to a goal along a planned route, which it plans again every second. */
public final class BotPath {

    private static final int REPLAN_TICKS = 20;
    /** A route cell this close is behind the bot already. */
    private static final double REACHED = 1.0;

    private final boolean level;
    private List<Vector> route = List.of();
    /** First cell of the route not passed yet; the bot never walks back to one it has passed. */
    private int next;
    private int age = REPLAN_TICKS;

    public BotPath() {
        this(false);
    }

    /** @param level whether the route stops where it would drop more than a block, which a bridging bot must not do */
    public BotPath(boolean level) {
        this.level = level;
    }

    /**
     * Where the walkable route ends, the bot leaps straight at the goal, which crosses a gap the pathfinder will not.
     *
     * @return the straight distance left to the goal
     */
    public double follow(BotBody body, double x, double y, double z, boolean sprint, boolean sneak) {
        if (advance(body, x, y, z, sprint, sneak)) {
            Player me = body.player();
            return Math.hypot(x - me.getX(), z - me.getZ());
        }
        return body.walkTo(x, z, sprint, sneak, true);
    }



    /** Near enough, and not still below it: a stair cell is only passed once climbed. */
    private static boolean reached(Player me, Vector cell) {
        return Math.hypot(cell.getX() - me.getX(), cell.getZ() - me.getZ()) <= REACHED && me.getY() >= cell.getY() - 0.5;
    }

    /** One step along the route; false once the route is spent, with the bot standing where it ends. */
    public boolean advance(BotBody body, double x, double y, double z, boolean sprint, boolean sneak) {
        Player me = body.player();
        if (age++ >= REPLAN_TICKS) {
            route = body.route(x, y, z);
            if (level) {
                route = route.stream().takeWhile(cell -> cell.getY() > me.getY() - 1.5).toList();
            }
            next = 0;
            age = 0;
        }
        while (next < route.size() && reached(me, route.get(next))) {
            next++;
        }
        if (next == route.size()) {
            return false;
        }
        Vector cell = route.get(next);
        body.walkTo(cell.getX(), cell.getZ(), sprint, sneak, false);
        return true;
    }
}
