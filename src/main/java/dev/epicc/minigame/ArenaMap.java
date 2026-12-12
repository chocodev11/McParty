package dev.epicc.minigame;

import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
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

    /** A map to be marked in {@code setupWorld}, without spawn, boundary or markers yet. */
    public static ArenaMap empty(String id, String setupWorld, String template) {
        return new ArenaMap(id, setupWorld, new MinigameArenaSpec(template, Double.NaN, Double.NaN, Double.NaN, 0.0f,
                0.0f, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
                Integer.MIN_VALUE), List.of());
    }

    public ArenaMap withSpawn(double x, double y, double z, float yaw, float pitch) {
        return new ArenaMap(id, setupWorld, new MinigameArenaSpec(arena.template(), x, y, z, yaw, pitch,
                arena.minX(), arena.minY(), arena.minZ(), arena.maxX(), arena.maxY(), arena.maxZ()), markers);
    }

    /** From any two opposite corners. */
    public ArenaMap withBoundary(int x1, int y1, int z1, int x2, int y2, int z2) {
        return new ArenaMap(id, setupWorld, new MinigameArenaSpec(arena.template(),
                arena.spawnX(), arena.spawnY(), arena.spawnZ(), arena.spawnYaw(), arena.spawnPitch(),
                Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2)), markers);
    }

    public ArenaMap withMarker(Marker marker) {
        List<Marker> updated = new ArrayList<>(markers);
        updated.add(marker);
        return new ArenaMap(id, setupWorld, arena, updated);
    }

    /** Without the newest marker of {@code kind}, or of any kind when it is null. */
    public ArenaMap withoutLast(String kind) {
        List<Marker> updated = new ArrayList<>(markers);
        for (int i = updated.size() - 1; i >= 0; i--) {
            if (kind == null || updated.get(i).kind().equals(kind)) {
                updated.remove(i);
                break;
            }
        }
        return new ArenaMap(id, setupWorld, arena, updated);
    }

    public List<Marker> markers(String kind) {
        return markers.stream().filter(marker -> marker.kind().equals(kind)).toList();
    }
}
