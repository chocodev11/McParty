package dev.epicc.minigame.skywars;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Mini Skywars points read from an {@link ArenaMap}: {@code spawn} cages, the {@code chest} of each island,
 * {@code chest_satellite} and {@code chest_t2} for the middle tier, {@code chest_t3} supplies and the {@code fall}
 * height. The border closes around the middle of the spawns.
 */
public record SkywarsLayout(List<Marker> spawns, List<Marker> islandChests, List<Marker> middleChests,
                            List<Marker> supplyChests, double centerX, double centerZ, double fallY) {

    public static Optional<SkywarsLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> chests = map.markers("chest");
        List<Marker> middle = Stream.concat(map.markers("chest_satellite").stream(), map.markers("chest_t2").stream())
                .toList();
        List<Marker> falls = map.markers("fall");
        if (spawns.size() < 2 || chests.size() < spawns.size() || falls.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(new SkywarsLayout(spawns, chests, middle, map.markers("chest_t3"),
                spawns.stream().mapToDouble(Marker::x).average().orElseThrow(),
                spawns.stream().mapToDouble(Marker::z).average().orElseThrow(),
                falls.getFirst().y()));
    }

    /** Walking level of the spawns, which the height cap counts from. */
    public int groundY() {
        return (int) spawns.getFirst().y();
    }
}
