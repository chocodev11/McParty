package dev.epicc.minigame.lasertag;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;

/** Laser Tag points of an arena: respawn spots with the yaw down their lane, and 2x2 jump pads facing their roof. */
public record LaserTagLayout(List<Marker> spawns, List<Marker> jumpPads) {

    public static Optional<LaserTagLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        if (spawns.size() < 2) {
            return Optional.empty();
        }
        return Optional.of(new LaserTagLayout(spawns, map.markers("jump_pad")));
    }
}
