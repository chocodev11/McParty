package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CheckpointGate;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Warden Escape points read from an {@link ArenaMap}: {@code spawn}, the {@code den} behind them where the Warden
 * climbs out, the {@code route} of the racing line up to the {@code finish}, {@code coin} shards, {@code shrieker}
 * blocks and the {@code fall} height.
 *
 * @param line   from the den over the route to the finish
 * @param finish the plane across the track through the finish
 */
public record WardenLayout(List<Marker> spawns, ChaseLine line, CheckpointGate finish, List<Marker> coins,
                           List<Marker> shriekers, double fallY) {

    /** Half width of the finish: wider than the portal, whose island ends at its posts. */
    private static final double GATE_HALF = 6.0;
    private static final double GATE_HEIGHT = 10.0;

    public static Optional<WardenLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> dens = map.markers("den");
        List<Marker> route = map.markers("route");
        List<Marker> finishes = map.markers("finish");
        List<Marker> falls = map.markers("fall");
        if (spawns.size() < 2 || dens.size() != 1 || route.size() < 2 || finishes.size() != 1 || falls.size() != 1) {
            return Optional.empty();
        }
        List<Marker> line = new ArrayList<>(dens);
        line.addAll(route);
        line.add(finishes.getFirst());
        return Optional.of(new WardenLayout(spawns, new ChaseLine(line), gate(finishes.getFirst()),
                map.markers("coin"), map.markers("shrieker"), falls.getFirst().y()));
    }

    /** The plane across the track through a pose, which looks along the track. */
    private static CheckpointGate gate(Marker pose) {
        boolean alongX = Math.floorMod(Math.round(pose.yaw() / 90.0f), 2) == 1;
        double dx = alongX ? 0.0 : GATE_HALF;
        double dz = alongX ? GATE_HALF : 0.0;
        return CheckpointGate.of(
                new Marker(pose.kind(), pose.x() - dx, pose.y() - 2.0, pose.z() - dz, pose.yaw()),
                new Marker(pose.kind(), pose.x() + dx, pose.y() + GATE_HEIGHT, pose.z() + dz, pose.yaw()));
    }
}
