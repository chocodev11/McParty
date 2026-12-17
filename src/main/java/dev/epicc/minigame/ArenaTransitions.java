package dev.epicc.minigame;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Controller-owned arena enter/exit operations for one runner invocation. Either may spread its teleports over
 * ticks; each runs the given callback once every player has moved.
 */
public record ArenaTransitions(BiConsumer<MinigameArena, Runnable> enter, Consumer<Runnable> exit) {
    public static ArenaTransitions none() { return new ArenaTransitions((arena, entered) -> entered.run(), Runnable::run); }
}
