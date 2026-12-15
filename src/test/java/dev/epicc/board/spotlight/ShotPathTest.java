package dev.epicc.board.spotlight;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ShotPathTest {

    private static final double EPSILON = 1.0e-4;

    @Test
    void lookAtUsesMinecraftYawAndPitch() {
        // South of the target looking north (−Z) is yaw ±180; west of it looking east (+X) is −90
        assertEquals(180.0, Math.abs(ShotPath.lookAt(0, 0, 5, 0, 0, 0).yaw()), EPSILON);
        assertEquals(-90.0, ShotPath.lookAt(-5, 0, 0, 0, 0, 0).yaw(), EPSILON);
        assertEquals(0.0, ShotPath.lookAt(0, 0, -5, 0, 0, 0).yaw(), EPSILON);
        // A target below is a positive pitch (looking down)
        assertEquals(45.0, ShotPath.lookAt(0, 5, -5, 0, 0, 0).pitch(), EPSILON);
        assertEquals(-45.0, ShotPath.lookAt(0, 0, -5, 0, 5, 0).pitch(), EPSILON);
    }

    @Test
    void orbitSitsAtTheAngleAPlayerAtTheFocusWouldFace() {
        // Yaw 0 faces +Z, so the camera is south of the focus and looks back north at it
        ShotPath.Pose pose = ShotPath.orbit(10, 64, 10, 0, 6, 2, 1);
        assertEquals(10.0, pose.x(), EPSILON);
        assertEquals(16.0, pose.z(), EPSILON);
        assertEquals(66.0, pose.y(), EPSILON);
        assertEquals(180.0, Math.abs(pose.yaw()), EPSILON);

        // Yaw 90 faces −X: the camera is west of the focus and looks east
        ShotPath.Pose west = ShotPath.orbit(10, 64, 10, 90, 6, 0, 0);
        assertEquals(4.0, west.x(), EPSILON);
        assertEquals(10.0, west.z(), EPSILON);
        assertEquals(-90.0, west.yaw(), EPSILON);
    }

    @Test
    void beatPushesInAndKeepsTheFocusCentred() {
        ShotPath.Pose start = ShotPath.beat(0, 64, 0, 30, 0);
        ShotPath.Pose end = ShotPath.beat(0, 64, 0, 30, 1);
        assertTrue(horizontal(end) < horizontal(start));
        assertTrue(end.y() < start.y());
        // Progress outside 0..1 holds the first and last frame
        assertEquals(start, ShotPath.beat(0, 64, 0, 30, -1));
        assertEquals(end, ShotPath.beat(0, 64, 0, 30, 2));
        // The camera always faces the focus: its yaw points from the camera back to (0, 0)
        double expected = Math.toDegrees(Math.atan2(end.x(), -end.z()));
        assertEquals(0.0, angleDifference(expected, end.yaw()), EPSILON);
    }

    @Test
    void easeIsSmoothAndClamped() {
        assertEquals(0.0, ShotPath.ease(0), EPSILON);
        assertEquals(0.5, ShotPath.ease(0.5), EPSILON);
        assertEquals(1.0, ShotPath.ease(1), EPSILON);
        assertTrue(ShotPath.ease(0.1) < 0.1);
        assertTrue(ShotPath.ease(0.9) > 0.9);
    }

    private static double horizontal(ShotPath.Pose pose) {
        return Math.sqrt(pose.x() * pose.x() + pose.z() * pose.z());
    }

    private static double angleDifference(double a, double b) {
        double d = (a - b) % 360.0;
        if (d > 180.0) {
            d -= 360.0;
        } else if (d < -180.0) {
            d += 360.0;
        }
        return d;
    }
}
