package dev.epicc.minigame;

import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;

/**
 * One minigame's arena as stored in {@code minigame-maps.yml}: the template, its spawn and boundary, and the
 * gameplay markers the game reads. Coordinates are template-relative, so a clone uses them as they are.
 */
public record ArenaMap(String id, String setupWorld, MinigameArenaSpec arena, List<Marker> markers) {

    public ArenaMap {
        markers = List.copyOf(markers);
    }

    public static ArenaMap of(GreyboxMap map) {
        return new ArenaMap(map.id(), map.template(), map.arena(), map.markers());
    }

    public List<Marker> markers(String kind) {
        return markers.stream().filter(marker -> marker.kind().equals(kind)).toList();
    }
}
