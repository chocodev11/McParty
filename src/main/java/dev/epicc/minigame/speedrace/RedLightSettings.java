package dev.epicc.minigame.speedrace;

/**
 * Parsed {@code minigame.red_light} config; values are already clamped by {@code PluginConfig}.
 *
 * @param fakeGreenChance chance that a green is cut short to a flash of {@link LightSchedule#FAKE_MIN} to
 *                        {@link LightSchedule#FAKE_MAX} ticks
 * @param graceTicks      ticks a racer has after the light turns red before the spot they must keep is taken
 * @param tolerance       blocks on the ground plane a racer may drift from that spot before they are caught
 */
public record RedLightSettings(
        int durationSeconds,
        int greenMinTicks,
        int greenMaxTicks,
        double fakeGreenChance,
        int amberTicks,
        int redMinTicks,
        int redMaxTicks,
        int graceTicks,
        double tolerance
) {

    /** A slow connection gets one more tick of grace per this many milliseconds of ping, up to the cap. */
    private static final int PING_PER_TICK = 50;
    private static final int PING_GRACE_CAP = 6;
    /** A bot is caught only when its reaction lands this close to the end of the grace. */
    private static final int BOT_SLACK = 4;

    /** Grace of one racer: their own movement is still arriving when the light changes. */
    public int graceFor(int pingMillis) {
        return graceTicks + Math.clamp(pingMillis / PING_PER_TICK, 0, PING_GRACE_CAP);
    }

    public boolean moved(double fromX, double fromZ, double toX, double toZ) {
        return Math.hypot(toX - fromX, toZ - fromZ) > tolerance;
    }

    /** Most ticks after the amber starts that a bot waits before it stops; the last few of them get it caught. */
    public int slowestBotReaction() {
        return amberTicks + graceTicks + BOT_SLACK;
    }
}
