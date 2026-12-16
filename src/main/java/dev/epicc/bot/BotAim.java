package dev.epicc.bot;

import java.util.random.RandomGenerator;

/**
 * Turns a bot's head the way a hand moves a mouse. A large turn is one quick bell-shaped flick that may land a
 * little short, long or aside, then a pause before a smaller correction; a small error is tracked smoothly; a held
 * camera mostly does not move at all and now and then shifts by a fraction of a degree. Turn durations, misses,
 * pauses and the shifts of a held camera are drawn from {@link BotMotion}.
 */
final class BotAim {

    /** From this error on, the head flicks instead of tracking. */
    private static final double FLICK_MIN = 3.0;
    /** Below this error the camera is held. */
    private static final double HOLD = 1.0;
    /** Share of the error a smooth track closes each tick. */
    private static final double PURSUIT = 0.45;
    private static final int[] BINS = {3, 10, 25, 50, 100};

    private final BotMotion motion;
    private final BotStyle style;
    private final RandomGenerator random;
    private final double yawShifts;
    private final double pitchShifts;
    private final double sameSign;
    private float yaw;
    private float pitch;
    private float goalYaw;
    private float goalPitch;
    private int flickTick;
    private int flickLength;
    private float fromYaw;
    private float fromPitch;
    private float turnYaw;
    private float turnPitch;
    private float startGoalYaw;
    private float startGoalPitch;
    private int pause;
    private int shiftSign = 1;

    BotAim(BotMotion motion, BotStyle style, RandomGenerator random) {
        this.motion = motion;
        this.style = style;
        this.random = random;
        this.yawShifts = motion.value("rest.yaw-moving");
        this.pitchShifts = motion.value("rest.pitch-moving");
        this.sameSign = motion.value("rest.same-sign");
    }

    /** Something else turned the head (a teleport, a spawn facing): carry on from there and drop the old goal. */
    void reset(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.goalYaw = yaw;
        this.goalPitch = pitch;
        flickLength = 0;
        pause = 0;
    }

    void goal(float yaw, float pitch) {
        goalYaw = yaw;
        goalPitch = Math.clamp(pitch, -90F, 90F);
    }

    float yaw() {
        return yaw;
    }

    float pitch() {
        return pitch;
    }

    /** Degrees between where the head points and the goal. */
    double error() {
        return Math.hypot(wrap(goalYaw - yaw), goalPitch - pitch);
    }

    void step() {
        if (flickLength > 0) {
            flick();
            return;
        }
        float dyaw = wrap(goalYaw - yaw);
        float dpitch = goalPitch - pitch;
        double error = Math.hypot(dyaw, dpitch);
        if (pause > 0) {
            pause--;
            hold();
        } else if (error >= FLICK_MIN) {
            plan(dyaw, dpitch, error);
            flick();
        } else if (error >= HOLD) {
            yaw = wrap(yaw + (float) (dyaw * PURSUIT));
            pitch = Math.clamp(pitch + (float) (dpitch * PURSUIT), -90F, 90F);
        } else {
            hold();
        }
    }

    private void plan(float dyaw, float dpitch, double error) {
        double ux = dyaw / error;
        double uy = dpitch / error;
        // Measured as the correction that followed a flick: positive went on the same way, so the flick fell short
        double along = 1.0 - motion.sample("flick.correction", random) * style.aimError();
        double aside = motion.sample("flick.side", random) * style.aimError();
        turnYaw = (float) (error * (ux * along + uy * aside));
        turnPitch = (float) (error * (uy * along - ux * aside));
        int bin = BINS[0];
        for (int floor : BINS) {
            if (error >= floor) {
                bin = floor;
            }
        }
        flickLength = Math.max(1, (int) Math.round(motion.sample("flick.ticks." + bin, random) * style.aimSpeed()));
        flickTick = 0;
        fromYaw = yaw;
        fromPitch = pitch;
        startGoalYaw = goalYaw;
        startGoalPitch = goalPitch;
    }

    private void flick() {
        double t = (double) ++flickTick / flickLength;
        double s = t * t * t * (10.0 - 15.0 * t + 6.0 * t * t);
        // A goal that moves during the turn drags the landing point along, as an eye following a target does
        float movedYaw = wrap(goalYaw - startGoalYaw);
        float movedPitch = goalPitch - startGoalPitch;
        yaw = wrap(fromYaw + (float) ((turnYaw + movedYaw) * s));
        pitch = Math.clamp(fromPitch + (float) ((turnPitch + movedPitch) * s), -90F, 90F);
        if (flickTick >= flickLength) {
            flickLength = 0;
            pause = (int) Math.round(motion.sample("flick.gap", random));
        }
    }

    private void hold() {
        if (random.nextDouble() < yawShifts) {
            if (random.nextDouble() >= sameSign) {
                shiftSign = -shiftSign;
            }
            yaw = wrap(yaw + shiftSign * (float) motion.sample("rest.yaw", random));
        }
        if (random.nextDouble() < pitchShifts) {
            float shift = (float) motion.sample("rest.pitch", random);
            pitch = Math.clamp(pitch + (random.nextBoolean() ? shift : -shift), -90F, 90F);
        }
    }

    static float wrap(float degrees) {
        float wrapped = degrees % 360F;
        if (wrapped >= 180F) {
            wrapped -= 360F;
        } else if (wrapped < -180F) {
            wrapped += 360F;
        }
        return wrapped;
    }
}
