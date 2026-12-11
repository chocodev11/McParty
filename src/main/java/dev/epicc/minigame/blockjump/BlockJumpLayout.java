package dev.epicc.minigame.blockjump;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.blockjump.JumpGenerator.Cell;
import dev.epicc.minigame.blockjump.JumpGenerator.Wedge;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Block Jump points read from an {@link ArenaMap}: {@code spawn} spots listed round a circle about {@code center}.
 * The chains are generated above them, each in its own slice of the circle.
 */
public record BlockJumpLayout(List<Marker> spawns, Marker center, double maxRadius) {

    /** Chains keep this far from the arena walls and run at most this far inside the start circle. */
    private static final double WALL_MARGIN = 3.0;
    private static final double INWARD = 6.0;
    /** Widest slice, so chains of a small party stay as compact as those of a full one. */
    private static final double MAX_HALF_ANGLE = Math.PI / 4.0;

    /** Start pads and the slices around them for one match. */
    public record Field(List<Marker> spots, List<Cell> starts, List<Wedge> wedges) {
    }

    public static Optional<BlockJumpLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> centers = map.markers("center");
        if (spawns.size() < 2 || centers.size() != 1) {
            return Optional.empty();
        }
        Marker center = centers.getFirst();
        MinigameArenaSpec arena = map.arena();
        double toWall = Math.min(
                Math.min(center.x() - arena.minX(), arena.maxX() + 1 - center.x()),
                Math.min(center.z() - arena.minZ(), arena.maxZ() + 1 - center.z()));
        return Optional.of(new BlockJumpLayout(spawns, center, toWall - WALL_MARGIN));
    }

    /** Spreads the players round the circle; pads float {@code height} blocks over the spots. */
    public Field field(int players, int height) {
        List<Marker> spots = new ArrayList<>();
        for (int index : ArenaSpawns.spread(spawns.size(), players)) {
            spots.add(spawns.get(index));
        }
        double[] angles = spots.stream().mapToDouble(spot -> Math.atan2(spot.z() - center.z(), spot.x() - center.x()))
                .toArray();
        double halfAngle = MAX_HALF_ANGLE;
        for (int i = 0; i < angles.length; i++) {
            for (int j = 0; j < i; j++) {
                halfAngle = Math.min(halfAngle, Math.abs(Math.IEEEremainder(angles[i] - angles[j], Math.PI * 2.0)) / 2.0);
            }
        }
        List<Cell> starts = new ArrayList<>();
        List<Wedge> wedges = new ArrayList<>();
        for (int i = 0; i < angles.length; i++) {
            Marker spot = spots.get(i);
            double radius = Math.hypot(spot.x() - center.x(), spot.z() - center.z());
            starts.add(new Cell((int) Math.floor(spot.x()), (int) Math.floor(spot.y()) + height - 1,
                    (int) Math.floor(spot.z())));
            wedges.add(new Wedge(center.x(), center.z(), angles[i], halfAngle, radius - INWARD, maxRadius));
        }
        return new Field(spots, starts, wedges);
    }
}
