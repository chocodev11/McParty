package dev.epicc.bot;

/** What a bot does in one tick of a match; a game gives each of its bots one and takes it away when the match ends. */
@FunctionalInterface
public interface BotBrain {

    void tick(BotBody body);
}
