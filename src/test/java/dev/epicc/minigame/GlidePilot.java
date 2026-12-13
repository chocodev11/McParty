package dev.epicc.minigame;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Flies one drawn line of the demo course: steers at the middle of the next ring under vanilla glide physics, with
 * the launch, the pushes and the retries of {@link ElytraMinigame} at their default settings.
 */
public final class GlidePilot {

    /** One flight. {@code path} holds the feet, one spot per tick; a retry jumps back in it. */
    public record Flight(int ticks, int retries, double topSpeed, List<double[]> path) {
        public boolean finished() {
            return ticks > 0;
        }
    }

    private static final ElytraCourse COURSE = ElytraDemoCourse.course();
    private static final double EYE = 0.4;
    private static final double RING_PADDING = 0.4;
    private static final double RING_PUSH = 0.2;
    private static final double CENTER_PUSH = 0.45;
    private static final double MAX_SPEED = 2.4;
    private static final double GRAVITY = 0.08;
    /** The floor of the gorge is about this far below the rings. */
    private static final double GROUND = 25.0;
    private static final int MAX_TICKS = 20 * 120;

    private GlidePilot() {
    }

    /**
     * @param line   seed of the drawn rings, as of {@link ElytraGate#draw}
     * @param offset blocks beside the spawn on the launch line
     * @param noise  aim error in degrees, added up and forgotten over about ten ticks
     */
    public static Flight fly(long line, double offset, double noise, Random random) {
        List<ElytraGate> gates = ElytraGate.draw(COURSE.rings(), new Random(line));
        double[] pos = {COURSE.arenaSpec().spawnX() + offset, COURSE.arenaSpec().spawnY(), COURSE.arenaSpec().spawnZ()};
        double[] vel = {0.0, 0.75, 0.65};
        double yawError = 0.0;
        double pitchError = 0.0;
        double topSpeed = 0.0;
        int retries = 0;
        int next = 0;
        List<double[]> path = new ArrayList<>();
        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            ElytraRing target = gates.get(next).at(tick);
            double dx = target.x() - pos[0];
            double dy = target.y() - pos[1] - EYE;
            double dz = target.z() - pos[2];
            yawError = 0.9 * yawError + random.nextGaussian() * noise;
            pitchError = 0.9 * pitchError + random.nextGaussian() * noise;
            // Where the glide really goes lags behind the look, so steer past the ring by as much as it is off
            double wantedYaw = Math.atan2(-dx, dz);
            double yaw = wantedYaw + turn(Math.atan2(-vel[0], vel[2]), wantedYaw) + Math.toRadians(yawError);
            double wantedPitch = Math.atan2(-dy, Math.hypot(dx, dz));
            double pitch = 2.0 * wantedPitch - Math.atan2(-vel[1], Math.hypot(vel[0], vel[2]))
                    + Math.toRadians(pitchError);
            pitch = Math.clamp(pitch, Math.toRadians(-45.0), Math.toRadians(65.0));

            Location from = new Location(null, pos[0], pos[1] + EYE, pos[2]);
            glide(vel, yaw, pitch);
            for (int axis = 0; axis < 3; axis++) {
                pos[axis] += vel[axis];
            }
            path.add(pos.clone());
            Location to = new Location(null, pos[0], pos[1] + EYE, pos[2]);

            ElytraRing ring = gates.get(next).at(tick - 2);
            var crossing = ring.collision(from, to, RING_PADDING);
            if (crossing.isPresent()) {
                if (++next == gates.size()) {
                    return new Flight(tick, retries, topSpeed, path);
                }
                double push = ring.centerHit(crossing.get().point()) ? CENTER_PUSH : RING_PUSH;
                Vector faster = new Vector(vel[0], vel[1], vel[2]).add(new Vector(-Math.sin(yaw) * Math.cos(pitch),
                        -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).multiply(push));
                if (faster.length() > MAX_SPEED) {
                    faster.normalize().multiply(MAX_SPEED);
                }
                vel = new double[]{faster.getX(), faster.getY(), faster.getZ()};
                topSpeed = Math.max(topSpeed, faster.length());
            } else if (ring.collision(from, to, Double.MAX_VALUE).isPresent() || pos[1] < target.y() - GROUND) {
                retries++;
                if (next == 0) {
                    pos = new double[]{COURSE.arenaSpec().spawnX() + offset, COURSE.arenaSpec().spawnY(),
                            COURSE.arenaSpec().spawnZ()};
                    vel = new double[]{0.0, 0.75, 0.65};
                    continue;
                }
                ElytraRing last = gates.get(next - 1).at(tick);
                ElytraRing ahead = gates.get(next).at(tick);
                Vector way = new Vector(ahead.x() - last.x(), ahead.y() - last.y(), ahead.z() - last.z()).normalize();
                pos = new double[]{last.x() - 3 * way.getX(), last.y() - EYE - 3 * way.getY(), last.z() - 3 * way.getZ()};
                vel = new double[]{1.2 * way.getX(), 1.2 * way.getY(), 1.2 * way.getZ()};
            }
        }
        return new Flight(-1, retries, topSpeed, path);
    }

    private static double turn(double from, double to) {
        return Math.IEEEremainder(to - from, 2.0 * Math.PI);
    }

    /** LivingEntity#updateFallFlyingMovement (26.1.2). Pitch is positive looking down, like the game's xRot. */
    private static void glide(double[] vel, double yaw, double pitch) {
        double lookX = -Math.sin(yaw) * Math.cos(pitch);
        double lookZ = Math.cos(yaw) * Math.cos(pitch);
        double lookHorizontal = Math.hypot(lookX, lookZ);
        double speedHorizontal = Math.hypot(vel[0], vel[2]);
        double lift = Math.cos(pitch) * Math.cos(pitch);
        vel[1] += GRAVITY * (-1.0 + lift * 0.75);
        if (vel[1] < 0.0) {
            double convert = vel[1] * -0.1 * lift;
            vel[0] += lookX * convert / lookHorizontal;
            vel[1] += convert;
            vel[2] += lookZ * convert / lookHorizontal;
        }
        if (pitch < 0.0) {
            double convert = speedHorizontal * -Math.sin(pitch) * 0.04;
            vel[0] -= lookX * convert / lookHorizontal;
            vel[1] += convert * 3.2;
            vel[2] -= lookZ * convert / lookHorizontal;
        }
        vel[0] += (lookX / lookHorizontal * speedHorizontal - vel[0]) * 0.1;
        vel[2] += (lookZ / lookHorizontal * speedHorizontal - vel[2]) * 0.1;
        vel[0] *= 0.99;
        vel[1] *= 0.98;
        vel[2] *= 0.99;
    }
}
