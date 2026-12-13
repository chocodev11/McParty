package dev.epicc.minigame.kingofthehill;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * King of the Hill points read from an {@link ArenaMap}: {@code spawn} launch spots, {@code corridor_min} and
 * {@code corridor_max} build boxes (the first ones belong to the launch with the same number, the rest to everyone),
 * {@code checkpoint} poses, the {@code hill} zone's floor centre, the {@code fall} height and optionally the
 * {@code route} bots climb, waypoint by waypoint from the launch to the hill.
 *
 * @param checkpoints lowest first; poses of equal height are the same stage of the climb
 */
public record HillLayout(List<Marker> spawns, List<Box> corridors, List<Checkpoint> checkpoints, Marker hill,
                         double fallY, List<Marker> route) {

    /** Half width and height of the capture zone, and half width of the summit around it. */
    private static final double ZONE = 2.5;
    private static final double ZONE_HEIGHT = 3.0;
    private static final double SUMMIT = 11.5;
    /** A player this close to a pose, and no lower than it, has reached the island. */
    private static final double CHECKPOINT_RADIUS = 3.0;

    /** Inclusive block corners. */
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

        boolean contains(int x, int y, int z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
    }

    /** @param stage 1 for the lowest island */
    public record Checkpoint(Marker pose, int stage) {

        boolean reached(double x, double y, double z) {
            return Math.abs(x - pose.x()) <= CHECKPOINT_RADIUS && Math.abs(z - pose.z()) <= CHECKPOINT_RADIUS
                    && y >= pose.y() - 0.5 && y <= pose.y() + 3.0;
        }
    }

    public static Optional<HillLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> low = map.markers("corridor_min");
        List<Marker> high = map.markers("corridor_max");
        List<Marker> poses = map.markers("checkpoint").stream().sorted(Comparator.comparingDouble(Marker::y)).toList();
        List<Marker> hills = map.markers("hill");
        List<Marker> falls = map.markers("fall");
        if (spawns.size() < 2 || low.size() != high.size() || low.size() < spawns.size() || poses.isEmpty()
                || hills.size() != 1 || falls.size() != 1) {
            return Optional.empty();
        }
        List<Box> corridors = new ArrayList<>();
        for (int i = 0; i < low.size(); i++) {
            Marker a = low.get(i);
            Marker b = high.get(i);
            corridors.add(new Box(cell(a.x()), cell(a.y()), cell(a.z()), cell(b.x()), cell(b.y()), cell(b.z())));
        }
        List<Checkpoint> checkpoints = new ArrayList<>();
        int stage = 0;
        double height = Double.NEGATIVE_INFINITY;
        for (Marker pose : poses) {
            if (pose.y() > height) {
                stage++;
                height = pose.y();
            }
            checkpoints.add(new Checkpoint(pose, stage));
        }
        return Optional.of(new HillLayout(spawns, List.copyOf(corridors), List.copyOf(checkpoints), hills.getFirst(),
                falls.getFirst().y(), map.markers("route")));
    }

    /** Stages of the climb below the summit. */
    public int stages() {
        return checkpoints.getLast().stage();
    }

    /** Whether the player launched from spawn {@code launch} may build on this block. */
    public boolean buildable(int launch, int x, int y, int z) {
        if (corridors.get(launch).contains(x, y, z)) {
            return true;
        }
        for (int i = spawns.size(); i < corridors.size(); i++) {
            if (corridors.get(i).contains(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    public boolean onHill(double x, double y, double z) {
        return Math.abs(x - hill.x()) <= ZONE && Math.abs(z - hill.z()) <= ZONE
                && y >= hill.y() - 0.1 && y <= hill.y() + ZONE_HEIGHT;
    }

    public boolean onSummit(double x, double y, double z) {
        return Math.abs(x - hill.x()) <= SUMMIT && Math.abs(z - hill.z()) <= SUMMIT && y >= hill.y() - 2.5;
    }

    private static int cell(double value) {
        return (int) Math.floor(value);
    }
}
