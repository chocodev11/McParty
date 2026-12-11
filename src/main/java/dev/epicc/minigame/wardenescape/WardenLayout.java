package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CheckpointGate;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Warden Escape points read from an {@link ArenaMap}: {@code spawn}, {@code checkpoint} arches in running order,
 * the {@code finish}, {@code coin} shards, {@code shrieker} blocks, the {@code fall} height and the {@code warden}
 * spawns, the n-th of which walks {@code patrol_a}, {@code patrol_b}, ...
 *
 * @param gates one plane per checkpoint, the finish last
 * @param poses where the gates are, the finish last; the checkpoints double as respawn points
 * @param lairs in the order the Wardens are added
 */
public record WardenLayout(List<Marker> spawns, List<CheckpointGate> gates, List<Marker> poses, List<Marker> coins,
                           List<Marker> shriekers, List<Lair> lairs, double fallY) {

    /** Half width of a gate: wider than the arches, whose islands end at the posts. */
    private static final double GATE_HALF = 6.0;
    private static final double GATE_HEIGHT = 10.0;

    public record Lair(Marker spawn, List<Marker> patrol) {
    }

    public static Optional<WardenLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> finish = map.markers("finish");
        List<Marker> falls = map.markers("fall");
        List<Marker> poses = new ArrayList<>(map.markers("checkpoint"));
        List<Marker> wardens = map.markers("warden");
        if (spawns.size() < 2 || finish.size() != 1 || falls.size() != 1 || poses.isEmpty() || wardens.isEmpty()) {
            return Optional.empty();
        }
        poses.add(finish.getFirst());
        List<Lair> lairs = new ArrayList<>();
        for (int i = 0; i < wardens.size(); i++) {
            List<Marker> patrol = map.markers("patrol_" + (char) ('a' + i));
            if (patrol.isEmpty()) {
                return Optional.empty();
            }
            lairs.add(new Lair(wardens.get(i), patrol));
        }
        return Optional.of(new WardenLayout(spawns, poses.stream().map(WardenLayout::gate).toList(),
                List.copyOf(poses), map.markers("coin"), map.markers("shrieker"), List.copyOf(lairs),
                falls.getFirst().y()));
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
