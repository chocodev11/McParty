package dev.epicc.minigame.chairs;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;

/**
 * Musical Chairs points of an arena: the {@code seat} spots on the floor with the yaw the sitter faces, some
 * {@code spawn}s to start on, and the height under which a player fell out of the hall. A round puts a chair on
 * only some of the seats, so a map needs more of them than it has players.
 *
 * @param fallY below this a player is brought back; {@link Double#NEGATIVE_INFINITY} when the map has none
 */
public record ChairsLayout(List<Marker> seats, List<Marker> spawns, double fallY) {

    public static Optional<ChairsLayout> parse(ArenaMap map) {
        List<Marker> seats = map.markers("seat");
        List<Marker> falls = map.markers("fall");
        if (seats.size() < 2 || falls.size() > 1) {
            return Optional.empty();
        }
        double fallY = falls.isEmpty() ? Double.NEGATIVE_INFINITY : falls.getFirst().y();
        return Optional.of(new ChairsLayout(seats, map.markers("spawn"), fallY));
    }
}
