package dev.epicc.minigame.brawl;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;

/**
 * Brawl points of an arena: four or more {@code spawn}s (yaw toward the middle), at most one {@code pit} at the
 * middle of the hole worth bonus points, and at most one {@code fall} height under which a player counts as dead.
 */
public record BrawlLayout(List<Marker> spawns, Optional<Marker> pit, double fallY) {

    public static Optional<BrawlLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> pits = map.markers("pit");
        List<Marker> falls = map.markers("fall");
        if (spawns.size() < 4 || pits.size() > 1 || falls.size() > 1) {
            return Optional.empty();
        }
        return Optional.of(new BrawlLayout(spawns, pits.stream().findFirst(),
                falls.isEmpty() ? Double.NEGATIVE_INFINITY : falls.getFirst().y()));
    }

    /** Whether a point lies over the pit, within {@code radius} blocks of its marker on the ground plan. */
    public boolean inPit(double x, double z, double radius) {
        return pit.isPresent() && Math.hypot(x - pit.get().x(), z - pit.get().z()) <= radius;
    }
}
