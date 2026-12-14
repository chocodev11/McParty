package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Warden Escape points read from an {@link ArenaMap}: {@code spawn}, the {@code den} behind them where the Warden
 * climbs out, the {@code route} of the racing line to the last platform, {@code coin} shards, {@code shrieker}
 * blocks and the {@code fall} height. The course has no finish: the Warden catches everyone in the end.
 *
 * @param line from the den over the route to the end of the course
 */
public record WardenLayout(List<Marker> spawns, ChaseLine line, List<Marker> coins, List<Marker> shriekers,
                           double fallY) {

    public static Optional<WardenLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> dens = map.markers("den");
        List<Marker> route = map.markers("route");
        List<Marker> falls = map.markers("fall");
        if (spawns.size() < 2 || dens.size() != 1 || route.size() < 2 || falls.size() != 1) {
            return Optional.empty();
        }
        List<Marker> line = new ArrayList<>(dens);
        line.addAll(route);
        return Optional.of(new WardenLayout(spawns, new ChaseLine(line), map.markers("coin"), map.markers("shrieker"),
                falls.getFirst().y()));
    }
}
