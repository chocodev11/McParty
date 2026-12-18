package dev.epicc.minigame.speedrace;

import java.util.Random;

/**
 * The lights of one Red Light match as an endless sequence of spans: green, amber, red, green, ... The first green
 * is never a fake, and a red is always announced by an amber. Same settings and seed give the same match.
 */
public final class LightSchedule {

    public enum Phase { GREEN, AMBER, RED }

    /** @param fake a green that is cut short, to catch out whoever runs on it */
    public record Span(Phase phase, int ticks, boolean fake) {
    }

    public static final int FAKE_MIN = 12;
    public static final int FAKE_MAX = 20;

    private final RedLightSettings settings;
    private final Random random;
    private Phase last = Phase.RED;
    private boolean opening = true;

    public LightSchedule(RedLightSettings settings, long seed) {
        this.settings = settings;
        this.random = new Random(seed);
    }

    public Span next() {
        Span span = switch (last) {
            case GREEN -> new Span(Phase.AMBER, settings.amberTicks(), false);
            case AMBER -> new Span(Phase.RED, between(settings.redMinTicks(), settings.redMaxTicks()), false);
            case RED -> green();
        };
        last = span.phase();
        return span;
    }

    private Span green() {
        boolean fake = !opening && random.nextDouble() < settings.fakeGreenChance();
        opening = false;
        return fake
                ? new Span(Phase.GREEN, between(FAKE_MIN, FAKE_MAX), true)
                : new Span(Phase.GREEN, between(settings.greenMinTicks(), settings.greenMaxTicks()), false);
    }

    private int between(int min, int max) {
        return min + random.nextInt(max - min + 1);
    }
}
