package dev.epicc.minigame;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElytraDemoCourseTest {

    private static final ElytraCourse COURSE = ElytraDemoCourse.course();
    private static final List<ElytraRing> RINGS = COURSE.rings();
    private static final double GRAVITY = 0.08;
    /** Same hitbox padding as ElytraMinigame. */
    private static final double RING_PADDING = 0.4;
    private static final int MAX_TICKS = 20 * 90;

    @Test
    void courseIsReadyAndInsideTheDesignContract() {
        assertTrue(COURSE.isReady());
        assertEquals(ElytraDemoCourse.RING_COUNT, RINGS.size());
        assertTrue(RINGS.size() >= 14 && RINGS.size() <= 20);

        ElytraRing last = RINGS.getLast();
        double length = last.z() - COURSE.arenaSpec().spawnZ();
        double drop = COURSE.arenaSpec().spawnY() - last.y();
        assertTrue(length >= 600.0 && length <= 900.0, "length " + length);
        assertTrue(drop >= 100.0 && drop <= 160.0, "drop " + drop);

        for (int i = 1; i < RINGS.size(); i++) {
            ElytraRing a = RINGS.get(i - 1);
            ElytraRing b = RINGS.get(i);
            double gap = Math.sqrt(sq(b.x() - a.x()) + sq(b.y() - a.y()) + sq(b.z() - a.z()));
            assertTrue(gap >= 25.0 && gap <= 60.0, "ring " + (i + 1) + " is " + gap + " from the one before");
            if (i >= 2) {
                ElytraRing before = RINGS.get(i - 2);
                double turn = Math.atan2(b.x() - a.x(), b.z() - a.z()) - Math.atan2(a.x() - before.x(), a.z() - before.z());
                assertTrue(Math.abs(Math.toDegrees(turn)) <= 60.0, "turn at ring " + i);
            }
        }
        for (ElytraRing ring : RINGS) {
            assertEquals(1.0, Math.sqrt(sq(ring.normalX()) + sq(ring.normalY()) + sq(ring.normalZ())), 1.0e-9);
        }
    }

    @Test
    void aPilotAimingAtEachRingFliesTheWholeCourse() {
        int ticks = fly(0.0, 0);
        assertTrue(ticks > 0, "the ideal pilot misses a ring");
        assertTrue(ticks < 20 * 45, "flight takes " + ticks / 20.0 + " s");
    }

    @Test
    void aSloppyPilotStillFinishesMostRuns() {
        int finished = 0;
        for (long seed = 0; seed < 20; seed++) {
            if (fly(1.5, seed) > 0) {
                finished++;
            }
        }
        assertTrue(finished >= 18, "only " + finished + " of 20 sloppy runs finish");
    }

    /**
     * Ticks to cross every ring flying at the next ring's centre with an aim error of {@code sigma}
     * degrees, or -1 when the run misses one. Glide step is LivingEntity#updateFallFlyingMovement
     * (26.1.2); the launch velocity is the one ElytraMinigame applies.
     */
    private static int fly(double sigma, long seed) {
        Random random = new Random(seed);
        double[] pos = {COURSE.arenaSpec().spawnX(), COURSE.arenaSpec().spawnY(), COURSE.arenaSpec().spawnZ()};
        double[] vel = {0.0, 0.75, 0.65};
        double yawError = 0.0;
        double pitchError = 0.0;
        int next = 0;
        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            ElytraRing target = RINGS.get(next);
            double dx = target.x() - pos[0];
            double dy = target.y() - pos[1];
            double dz = target.z() - pos[2];
            yawError = 0.9 * yawError + random.nextGaussian() * sigma;
            pitchError = 0.9 * pitchError + random.nextGaussian() * sigma;
            double yaw = Math.atan2(-dx, dz) + Math.toRadians(yawError);
            double pitch = Math.atan2(-dy, Math.hypot(dx, dz)) + Math.toRadians(pitchError);
            pitch = Math.max(Math.toRadians(-45.0), Math.min(Math.toRadians(65.0), pitch));

            Location from = new Location(null, pos[0], pos[1], pos[2]);
            glide(vel, yaw, pitch);
            pos[0] += vel[0];
            pos[1] += vel[1];
            pos[2] += vel[2];
            Location to = new Location(null, pos[0], pos[1], pos[2]);
            while (next < RINGS.size() && RINGS.get(next).collision(from, to, RING_PADDING).isPresent()) {
                next++;
            }
            if (next == RINGS.size()) {
                return tick;
            }
            if (pos[1] < RINGS.getLast().y() - 120.0) {
                return -1;
            }
        }
        return -1;
    }

    /** Pitch is positive looking down, like the game's xRot. */
    private static void glide(double[] vel, double yaw, double pitch) {
        double lookX = -Math.sin(yaw) * Math.cos(pitch);
        double lookZ = Math.cos(yaw) * Math.cos(pitch);
        double lookHorizontal = Math.hypot(lookX, lookZ);
        double speedHorizontal = Math.hypot(vel[0], vel[2]);
        double lift = sq(Math.cos(pitch));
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

    private static double sq(double value) {
        return value * value;
    }
}
