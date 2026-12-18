package dev.epicc.minigame.sumo;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;

/**
 * Sumo points read from an {@link ArenaMap}: the {@code center} of the floor on its surface, one {@code edge} on its
 * rim (its distance to the centre is the radius the floor starts at), the {@code fall} height under the floor below
 * which a player is out, and optional {@code spawn} points.
 */
public record SumoLayout(Marker center, double edgeRadius, double fallY, List<Marker> spawns) {

    /** A floor smaller than this has no room for a ring of players. */
    private static final double MIN_EDGE = 3.0;

    public static Optional<SumoLayout> parse(ArenaMap map) {
        List<Marker> centers = map.markers("center");
        List<Marker> edges = map.markers("edge");
        List<Marker> falls = map.markers("fall");
        if (centers.size() != 1 || edges.size() != 1 || falls.size() != 1) {
            return Optional.empty();
        }
        Marker center = centers.getFirst();
        double fallY = falls.getFirst().y();
        // At or above the floor everyone is out at once; at or below the boundary the clamp holds a faller up for good
        if (fallY >= center.y() || fallY <= map.arena().minY()) {
            return Optional.empty();
        }
        double edgeRadius = Math.hypot(edges.getFirst().x() - center.x(), edges.getFirst().z() - center.z());
        if (edgeRadius < MIN_EDGE) {
            return Optional.empty();
        }
        return Optional.of(new SumoLayout(center, edgeRadius, fallY, map.markers("spawn")));
    }

    /** Squared horizontal distance from the centre. */
    public double distanceSquared(double x, double z) {
        double dx = x - center.x();
        double dz = z - center.z();
        return dx * dx + dz * dz;
    }

    /** Spawns that stand on a floor of this radius, in marker order. */
    public List<Marker> spawnsWithin(double radius) {
        return spawns.stream().filter(spawn -> distanceSquared(spawn.x(), spawn.z()) <= radius * radius).toList();
    }
}
