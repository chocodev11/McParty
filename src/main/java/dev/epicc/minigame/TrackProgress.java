package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;

import java.util.List;

/** Remaining distance along the straight lines joining a track's checkpoints, the finish last. */
public final class TrackProgress {

    private final List<Marker> points;
    /** Length from each point to the finish. */
    private final double[] rest;

    public TrackProgress(List<Marker> points) {
        this.points = List.copyOf(points);
        this.rest = new double[points.size()];
        for (int i = points.size() - 2; i >= 0; i--) {
            Marker next = points.get(i + 1);
            rest[i] = rest[i + 1] + distance(points.get(i), next.x(), next.y(), next.z());
        }
    }

    /** @param next index of the point to reach next; past the last one nothing is left */
    public double remaining(int next, double x, double y, double z) {
        return next >= points.size() ? 0.0 : distance(points.get(next), x, y, z) + rest[next];
    }

    private static double distance(Marker from, double x, double y, double z) {
        double dx = from.x() - x;
        double dy = from.y() - y;
        double dz = from.z() - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
