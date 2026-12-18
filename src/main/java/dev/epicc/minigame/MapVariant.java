package dev.epicc.minigame;

import java.util.Optional;

/** A game built from one stored map, keyed and named after that map. */
public record MapVariant(Minigame game, ArenaMap map) implements Minigame {

    @Override
    public String id() {
        return game.id();
    }

    @Override
    public String displayName() {
        return game.displayName();
    }

    @Override
    public String mapKey() {
        return map.id();
    }

    @Override
    public String mapName() {
        return map.name();
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return game.arenaSpec();
    }

    @Override
    public MinigameSession createSession() {
        return game.createSession();
    }
}
