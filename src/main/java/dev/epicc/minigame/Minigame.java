package dev.epicc.minigame;

import java.util.List;
import java.util.Optional;

public interface Minigame {

    String id();

    /** Shown in reveal titles / chat. Defaults to {@link #id()}. */
    default String displayName() {
        return id();
    }

    /** Key of the map this definition plays on and of its records: {@link #id()}, or {@code <id>@<variant>}. */
    default String mapKey() {
        return id();
    }

    /** Shown after the game name; empty when the map has none. */
    default String mapName() {
        return "";
    }

    /** One definition per map of this game; a match plays one of them. */
    default List<Minigame> maps() {
        return List.of(this);
    }

    /** Optional isolated arena required by each session of this definition. */
    default Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.empty();
    }

    /**
     * Creates a fresh mutable session for one minigame run. Registered instances are definitions
     * only and must never be started directly.
     */
    MinigameSession createSession();
}

