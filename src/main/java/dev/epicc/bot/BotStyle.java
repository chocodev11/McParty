package dev.epicc.bot;

import java.util.random.RandomGenerator;

/**
 * The habits of one bot, rolled when it joins, so a room of bots does not move in step.
 *
 * @param walkPitch   degrees below the horizon it looks while walking (measured per player)
 * @param jumpChance  chance per grounded tick of a sprint jump on a clear straight (measured per player)
 * @param aimSpeed    scale of the measured turn durations: above 1 turns slower
 * @param aimError    scale of the measured overshoot and sideways miss of a turn
 * @param reaction    ticks between seeing something new and acting on it
 * @param clickJitter most ticks a swing waits past its weapon's cooldown
 * @param bridgePitch pitch of a backwards bridge, steep enough to aim at the side of the block under the feet
 * @param bridgeYaw   how far off straight back it faces while bridging
 */
public record BotStyle(double walkPitch, double jumpChance, double aimSpeed, double aimError, int reaction,
                       int clickJitter, double bridgePitch, double bridgeYaw) {

    public static BotStyle roll(BotMotion motion, RandomGenerator random) {
        return new BotStyle(
                motion.sample("walk.pitch", random),
                motion.sample("run.jumps", random) / 100.0,
                random.nextDouble(0.85, 1.25),
                random.nextDouble(0.7, 1.4),
                random.nextInt(4, 8),
                random.nextInt(1, 5),
                // Leaning out by at most 0.3 over the edge, a sneaking eye sees that face only between these
                Math.clamp(motion.sample("bridge.pitch", random), 77.0, 83.0),
                random.nextDouble(-2.0, 2.0));
    }
}
