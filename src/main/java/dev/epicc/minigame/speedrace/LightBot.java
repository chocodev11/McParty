package dev.epicc.minigame.speedrace;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Runs the course until the light says stop. Each amber and each green rolls a reaction time of its own, so the
 * room of bots does not stop in step; one that reacts in the last ticks of the grace is caught.
 */
final class LightBot implements BotBrain {

    private static final int FASTEST_STOP = 3;
    private static final int FASTEST_GO = 3;
    private static final int SLOWEST_GO = 8;

    private final BotBrain course;
    private final LightRun light;
    private long seen = -1;
    private long stopAt;
    private long goAt;

    LightBot(BotBrain course, LightRun light) {
        this.course = course;
        this.light = light;
    }

    @Override
    public void tick(BotBody body) {
        long start = light.phaseStart();
        if (start != seen) {
            seen = start;
            ThreadLocalRandom random = ThreadLocalRandom.current();
            switch (light.phase()) {
                case AMBER -> stopAt = start + random.nextInt(FASTEST_STOP, light.settings().slowestBotReaction() + 1);
                case GREEN -> goAt = start + random.nextInt(FASTEST_GO, SLOWEST_GO + 1);
                case RED -> {
                }
            }
        }
        boolean run = switch (light.phase()) {
            case GREEN -> light.now() >= goAt;
            case AMBER, RED -> light.now() < stopAt;
        };
        if (run) {
            course.tick(body);
        } else {
            body.stop();
        }
    }
}
