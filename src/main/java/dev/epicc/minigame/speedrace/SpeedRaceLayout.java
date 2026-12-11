package dev.epicc.minigame.speedrace;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CheckpointGate;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Speed Race points read from an {@link ArenaMap}: {@code spawn} grid, {@code gate} barrier blocks, {@code checkpoint}
 * and {@code finish} respawn poses with two {@code plane} corners each, {@code kill} fall heights after 0, 1, ...
 * checkpoints, {@code trampoline}, {@code boost}, {@code fan}/{@code fan_top} and {@code coin}.
 *
 * @param spawns closest to the first checkpoint first
 * @param poses  respawn poses in track order, the finish last
 * @param gates  the plane of each pose
 */
public record SpeedRaceLayout(
        List<Marker> spawns,
        List<Marker> barrier,
        List<Marker> poses,
        List<CheckpointGate> gates,
        List<Double> kill,
        List<Pad> trampolines,
        List<Pad> boosts,
        List<Fan> fans,
        List<Marker> coins
) {

    /** A player half as wide as this still stands on the edge of a pad. */
    private static final double EDGE = 0.3;

    /** A rectangle on the floor that pushes along its marker's yaw. */
    public record Pad(double x, double y, double z, double dirX, double dirZ, double halfAlong, double halfAcross) {

        static Pad of(Marker marker, double halfAlong, double halfAcross) {
            double yaw = Math.toRadians(marker.yaw());
            return new Pad(marker.x(), marker.y(), marker.z(), -Math.sin(yaw), Math.cos(yaw), halfAlong, halfAcross);
        }

        /** Feet on the pad, or at most {@code above} blocks over it. */
        boolean contains(double px, double py, double pz, double above) {
            double dx = px - x;
            double dz = pz - z;
            return py >= y - 0.1 && py <= y + above
                    && Math.abs(dx * dirX + dz * dirZ) <= halfAlong + EDGE
                    && Math.abs(dx * dirZ - dz * dirX) <= halfAcross + EDGE;
        }
    }

    /** A 3x3 updraft. */
    public record Fan(double x, double z, double bottom, double top) {

        boolean contains(double px, double py, double pz) {
            return Math.abs(px - x) <= 1.5 && Math.abs(pz - z) <= 1.5 && py >= bottom - 0.1 && py < top;
        }
    }

    public static Optional<SpeedRaceLayout> parse(ArenaMap map) {
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        List<Marker> finish = map.markers("finish");
        poses.addAll(finish);
        List<Marker> corners = map.markers("plane");
        List<Marker> kill = map.markers("kill");
        List<Marker> fanTops = map.markers("fan_top");
        List<Marker> fanFeet = map.markers("fan");
        List<Marker> spawns = new ArrayList<>(map.markers("spawn"));
        if (spawns.isEmpty() || finish.size() != 1 || poses.size() < 2 || corners.size() != poses.size() * 2
                || kill.size() != poses.size() || fanTops.size() != fanFeet.size()) {
            return Optional.empty();
        }
        Marker first = poses.getFirst();
        spawns.sort(Comparator.comparingDouble(spawn ->
                (spawn.x() - first.x()) * (spawn.x() - first.x()) + (spawn.z() - first.z()) * (spawn.z() - first.z())));
        List<CheckpointGate> gates = new ArrayList<>();
        for (int i = 0; i < poses.size(); i++) {
            gates.add(CheckpointGate.of(corners.get(2 * i), corners.get(2 * i + 1)));
        }
        List<Fan> fans = new ArrayList<>();
        for (int i = 0; i < fanFeet.size(); i++) {
            Marker foot = fanFeet.get(i);
            fans.add(new Fan(foot.x(), foot.z(), foot.y(), fanTops.get(i).y()));
        }
        return Optional.of(new SpeedRaceLayout(
                List.copyOf(spawns),
                map.markers("gate"),
                List.copyOf(poses),
                List.copyOf(gates),
                kill.stream().map(Marker::y).toList(),
                map.markers("trampoline").stream().map(marker -> Pad.of(marker, 2.5, 1.5)).toList(),
                map.markers("boost").stream().map(marker -> Pad.of(marker, 1.5, 1.5)).toList(),
                List.copyOf(fans),
                map.markers("coin")));
    }
}
