package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.greybox.Marker;

import java.util.List;

/** The racing line as a path measured in blocks from the Warden's den, for how far everyone has come. */
public final class ChaseLine {

    /** A spot on the line: feet height, and the level direction of running. */
    public record Spot(double x, double y, double z, double dirX, double dirZ) {
    }

    private final List<Marker> points;
    /** Distance from the first point to each point. */
    private final double[] reached;

    public ChaseLine(List<Marker> points) {
        this.points = List.copyOf(points);
        this.reached = new double[points.size()];
        for (int i = 1; i < reached.length; i++) {
            Marker from = points.get(i - 1);
            Marker to = points.get(i);
            reached[i] = reached[i - 1] + Math.hypot(Math.hypot(to.x() - from.x(), to.z() - from.z()), to.y() - from.y());
        }
    }

    public List<Marker> points() {
        return points;
    }

    public double length() {
        return reached[reached.length - 1];
    }

    public Spot at(double distance) {
        int leg = 1;
        while (leg < reached.length - 1 && reached[leg] < distance) {
            leg++;
        }
        Marker from = points.get(leg - 1);
        Marker to = points.get(leg);
        double t = Math.clamp((distance - reached[leg - 1]) / (reached[leg] - reached[leg - 1]), 0.0, 1.0);
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        double flat = Math.max(1.0E-6, Math.hypot(dx, dz));
        return new Spot(from.x() + dx * t, from.y() + (to.y() - from.y()) * t, from.z() + dz * t,
                dx / flat, dz / flat);
    }

    /** How far along the line the closest spot to this place is. */
    public double progress(double x, double y, double z) {
        double best = Double.MAX_VALUE;
        double progress = 0.0;
        for (int i = 1; i < reached.length; i++) {
            Marker from = points.get(i - 1);
            double dx = points.get(i).x() - from.x();
            double dy = points.get(i).y() - from.y();
            double dz = points.get(i).z() - from.z();
            double length = dx * dx + dy * dy + dz * dz;
            double t = Math.clamp(((x - from.x()) * dx + (y - from.y()) * dy + (z - from.z()) * dz) / length, 0.0, 1.0);
            double offX = from.x() + dx * t - x;
            double offY = from.y() + dy * t - y;
            double offZ = from.z() + dz * t - z;
            double off = offX * offX + offY * offY + offZ * offZ;
            if (off < best) {
                best = off;
                progress = reached[i - 1] + (reached[i] - reached[i - 1]) * t;
            }
        }
        return progress;
    }

    /** The first point further along than {@code progress}; past the end once there is none. */
    public int next(double progress) {
        int index = 0;
        while (index < reached.length && reached[index] <= progress) {
            index++;
        }
        return index;
    }
}
