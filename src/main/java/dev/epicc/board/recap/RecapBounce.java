package dev.epicc.board.recap;

/**
 * How a token hops along the recap road: one hop per space, touching down on each, a short hop when the move is
 * long so no move drags. A pixel face must never be squashed or stretched, so the bounce lives in the motion alone:
 * the arc, the shadow (drawn by the scene) and one pixel the token sinks for {@link #DIP} ticks after it lands.
 * Bukkit-free. Ticks count from the start of the scene.
 */
public final class RecapBounce {

    /** Where a token is: {@code position} spaces along the road, {@code lift} art pixels above it, sunk {@code dip}. */
    public record Pose(double position, double lift, int dip, boolean moving) {
    }

    /** Ticks a token stays one pixel down after landing. */
    public static final int DIP = 2;

    private RecapBounce() {
    }

    /** Ticks per hop: four for a short move, fewer as it gets longer. */
    static int hopTicks(int spaces) {
        int n = Math.abs(spaces);
        return n <= 6 ? 4 : n <= 12 ? 3 : 2;
    }

    /** Art pixels a hop rises at its top. */
    static double height(int spaces) {
        return hopTicks(spaces) + 2.0;
    }

    /** Ticks from the first hop to the landing. */
    public static int length(int spaces) {
        return Math.abs(spaces) * hopTicks(spaces);
    }

    /** The pose at {@code tick} of a token moving {@code from} → {@code to} whose first hop starts at {@code start}. */
    public static Pose at(int from, int to, int start, int tick) {
        int spaces = to - from;
        int elapsed = tick - start;
        if (spaces == 0 || elapsed <= 0) {
            return new Pose(from, 0.0, 0, false);
        }
        int per = hopTicks(spaces);
        int total = Math.abs(spaces) * per;
        if (elapsed >= total) {
            return new Pose(to, 0.0, elapsed - total < DIP ? 1 : 0, false);
        }
        int hop = elapsed / per;
        double f = (double) (elapsed % per) / per;
        double lift = 4.0 * height(spaces) * f * (1.0 - f);
        return new Pose(from + Integer.signum(spaces) * (hop + f), lift, 0, true);
    }
}
