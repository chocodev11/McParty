package dev.epicc.minigame;

import java.util.List;

/**
 * A game with several maps, registered as one entry so the no-repeat rotation counts the game, not each map.
 * {@link MinigameRunner} plays one of {@link #maps()}; the rotation itself never starts a session.
 */
public final class MapRotation implements Minigame {

    private final List<Minigame> maps;

    private MapRotation(List<Minigame> maps) {
        this.maps = maps;
    }

    /** The only map itself, or a rotation over all of them. Every map must belong to the same game. */
    public static Minigame of(List<Minigame> maps) {
        if (maps.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one map");
        }
        String id = maps.getFirst().id();
        if (maps.stream().anyMatch(map -> !map.id().equals(id))) {
            throw new IllegalArgumentException("Maps of different games: " + maps.stream().map(Minigame::mapKey).toList());
        }
        return maps.size() == 1 ? maps.getFirst() : new MapRotation(List.copyOf(maps));
    }

    @Override
    public String id() {
        return maps.getFirst().id();
    }

    @Override
    public String displayName() {
        return maps.getFirst().displayName();
    }

    @Override
    public List<Minigame> maps() {
        return maps;
    }

    @Override
    public MinigameSession createSession() {
        throw new UnsupportedOperationException("Pick one of the maps of '" + id() + "' first");
    }
}
