package dev.epicc.bot;

import org.bukkit.Location;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Walks a bot to a goal along a planned route. It plans again only when it must: the goal moved, the bot strayed
 * from the route, the route ran out or grew old. Along the route it heads for the farthest cell it can reach in a
 * straight line, so it does not zigzag from cell centre to cell centre.
 */
public final class BotPath {

    private static final int REPLAN_TICKS = 20;
    private static final int STALE_TICKS = 60;
    private static final double GOAL_MOVED = 1.5;
    private static final double OFF_ROUTE = 2.5;
    /** A route cell this close is behind the bot already. */
    private static final double REACHED = 1.0;
    private static final int LOOK_AHEAD = 6;
    /** Cells this close to the straight line to a later cell can be cut across without brushing a wall. */
    private static final double CORRIDOR = 0.25;
    /** A straight this long leaves room for a sprint jump. */
    private static final double HOP_ROOM = 4.0;
    /** Cells closer than this to the world border are out of reach: the bot's side would touch it. */
    private static final double BORDER_MARGIN = 0.5;

    private final boolean level;
    private List<Vector> route = List.of();
    /** First cell of the route not passed yet; the bot never walks back to one it has passed. */
    private int next;
    private int age;
    private boolean planned;
    private double goalX;
    private double goalY;
    private double goalZ;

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
        boolean due = !planned || ++age >= REPLAN_TICKS && replanDue(me, x, y, z);
        if (due && !plan(body, x, y, z) && !planned) {
            // Nothing planned yet and no planning left this tick: stand and think
            body.stop();
            return true;
        }
        trimAtBorder(me);
        while (next < route.size() && reached(me, route.get(next))) {
            next++;
        }
        if (next == route.size()) {
            return false;
        }
        int far = lookAhead(me);
        Vector cell = route.get(far);
        double straight = body.walkTo(cell.getX(), cell.getZ(), sprint, sneak, false);
        if (straight >= HOP_ROOM) {
            body.hop();
        }
        return true;
    }

    /**
     * Ends the route where it leaves the world border. The pathfinder does not know the border, and a bot walking
     * into it would hop on the spot forever; a closing border cuts more off every tick.
     */
    private void trimAtBorder(Player me) {
        WorldBorder border = me.getWorld().getWorldBorder();
        Location centre = border.getCenter();
        double half = border.getSize() / 2 - BORDER_MARGIN;
        for (int k = next; k < route.size(); k++) {
            Vector cell = route.get(k);
            if (Math.abs(cell.getX() - centre.getX()) > half || Math.abs(cell.getZ() - centre.getZ()) > half) {
                route = route.subList(0, k);
                return;
            }
        }
    }

    private boolean replanDue(Player me, double x, double y, double z) {
        if (next >= route.size() || age >= STALE_TICKS) {
            return true;
        }
        Vector cell = route.get(next);
        return Math.abs(x - goalX) + Math.abs(y - goalY) + Math.abs(z - goalZ) > GOAL_MOVED
                || Math.hypot(cell.getX() - me.getX(), cell.getZ() - me.getZ()) > OFF_ROUTE;
    }

    private boolean plan(BotBody body, double x, double y, double z) {
        List<Vector> cells = body.route(x, y, z);
        if (cells == null) {
            return false;
        }
        Player me = body.player();
        route = level ? cells.stream().takeWhile(cell -> cell.getY() > me.getY() - 1.5).toList() : cells;
        next = 0;
        // A little spread, so bots that planned together do not keep planning together
        age = -ThreadLocalRandom.current().nextInt(5);
        planned = true;
        goalX = x;
        goalY = y;
        goalZ = z;
        return true;
    }

    /** The farthest of the next few cells on one level whose way there passes over every cell before it. */
    private int lookAhead(Player me) {
        int far = next;
        double floor = route.get(next).getY();
        for (int k = next + 1; k < route.size() && k <= next + LOOK_AHEAD && route.get(k).getY() == floor; k++) {
            Vector end = route.get(k);
            boolean straight = true;
            for (int j = next; j < k && straight; j++) {
                straight = offLine(me.getX(), me.getZ(), end.getX(), end.getZ(), route.get(j)) <= CORRIDOR;
            }
            if (!straight) {
                break;
            }
            far = k;
        }
        return far;
    }

    /** Distance of a cell from the segment between two points, on the ground plane. */
    static double offLine(double ax, double az, double bx, double bz, Vector cell) {
        double dx = bx - ax;
        double dz = bz - az;
        double length2 = dx * dx + dz * dz;
        double t = length2 == 0 ? 0 : Math.clamp(((cell.getX() - ax) * dx + (cell.getZ() - az) * dz) / length2, 0, 1);
        return Math.hypot(cell.getX() - (ax + t * dx), cell.getZ() - (az + t * dz));
    }
}
