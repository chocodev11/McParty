package dev.epicc.board.spotlight;

/**
 * Camera poses of the spotlight shots, Bukkit-free. Yaw follows Minecraft: 0 faces +Z, 90 faces −X;
 * a positive pitch looks down. An {@code angle} is the yaw a player standing at the focus would face
 * to look straight at the camera.
 */
public final class ShotPath {

    public record Pose(double x, double y, double z, float yaw, float pitch) {
    }

    private ShotPath() {
    }

    /** Camera at (x, y, z) looking at (tx, ty, tz). */
    public static Pose lookAt(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new Pose(x, y, z, yaw, pitch);
    }

    /** Camera {@code distance} blocks from the focus toward {@code angle}, {@code height} above it. */
    public static Pose orbit(double fx, double fy, double fz, double angle, double distance, double height,
                             double lookHeight) {
        double radians = Math.toRadians(angle);
        return lookAt(fx - Math.sin(radians) * distance, fy + height, fz + Math.cos(radians) * distance,
                fx, fy + lookHeight, fz);
    }

    /** A player on their pad: a slow arc that pushes in while their space resolves, {@code progress} 0..1. */
    public static Pose beat(double fx, double fy, double fz, double startAngle, double progress) {
        double p = ease(progress);
        return orbit(fx, fy, fz, startAngle + 28.0 * p, lerp(7.5, 4.6, p), lerp(3.0, 1.9, p), 1.1);
    }

    /** Hop take-off: low beside the start pad, looking up at the rising player at (px, py, pz). */
    public static Pose rise(double padX, double padY, double padZ, double angle, double px, double py, double pz) {
        double radians = Math.toRadians(angle);
        return lookAt(padX - Math.sin(radians) * 5.5, padY + 0.6, padZ + Math.cos(radians) * 5.5,
                px, py + 1.0, pz);
    }

    /** Hop landing: high over the target pad, looking down at the falling player; pushes in, {@code progress} 0..1. */
    public static Pose fall(double padX, double padY, double padZ, double angle, double px, double py, double pz,
                            double progress) {
        double p = ease(progress);
        double radians = Math.toRadians(angle);
        double distance = lerp(7.0, 5.5, p);
        return lookAt(padX - Math.sin(radians) * distance, padY + lerp(6.0, 4.0, p),
                padZ + Math.cos(radians) * distance, px, py + 0.9, pz);
    }

    /** Smoothstep of {@code t} clamped to 0..1, so a shot starts and ends without a jolt. */
    static double ease(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }
}
