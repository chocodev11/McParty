package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.List;

/**
 * One generated stand-in arena: the blocks, the containment contract the game will read, and the points it
 * will mark by hand later. {@code voxels} may reach beyond {@code arena} for scenery the players never enter.
 */
public record GreyboxMap(String id, String name, MinigameArenaSpec arena, Voxels voxels, List<Marker> markers) {

    public String template() {
        return arena.template();
    }

    public List<Marker> markers(String kind) {
        return markers.stream().filter(marker -> marker.kind().equals(kind)).toList();
    }
}
