package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;

/**
 * An upright checkpoint plane across a track, aligned to a block axis and passed in one direction only.
 *
 * @param alongX true when racers pass it travelling along x, false along z
 * @param sign   +1 or -1: the direction of travel on that axis
 * @param at     position of the plane on that axis
 * @param from   lowest coordinate it covers on the other horizontal axis
 * @param to     highest coordinate it covers there
 */
public record CheckpointGate(boolean alongX, int sign, double at, double from, double to, double minY, double maxY) {

    /** From two opposite corners; the first one's yaw, to the nearest quarter turn, is the direction of travel. */
    public static CheckpointGate of(Marker a, Marker b) {
        double minY = Math.min(a.y(), b.y());
        double maxY = Math.max(a.y(), b.y());
        // 0 south, 1 west, 2 north, 3 east
        int quarter = Math.floorMod(Math.round(a.yaw() / 90.0f), 4);
        if (quarter % 2 == 0) {
            return new CheckpointGate(false, quarter == 0 ? 1 : -1, a.z(),
                    Math.min(a.x(), b.x()), Math.max(a.x(), b.x()), minY, maxY);
        }
        return new CheckpointGate(true, quarter == 3 ? 1 : -1, a.x(),
                Math.min(a.z(), b.z()), Math.max(a.z(), b.z()), minY, maxY);
    }

    /** Whether a move from the first point to the second goes forward through the plane inside its bounds. */
    public boolean crossed(double x0, double y0, double z0, double x1, double y1, double z1) {
        double before = sign * ((alongX ? x0 : z0) - at);
        double after = sign * ((alongX ? x1 : z1) - at);
        if (before >= 0.0 || after < 0.0) {
            return false;
        }
        double share = before / (before - after);
        double across = alongX ? z0 + (z1 - z0) * share : x0 + (x1 - x0) * share;
        double y = y0 + (y1 - y0) * share;
        return across >= from && across <= to && y >= minY && y <= maxY;
    }
}
