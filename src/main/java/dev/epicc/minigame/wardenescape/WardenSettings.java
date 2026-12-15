package dev.epicc.minigame.wardenescape;

public record WardenSettings(
        int timeoutSeconds,
        int headStartTicks,
        /** Blocks per second along the course, right after the head start and at full speed. */
        double startSpeed,
        double topSpeed,
        int speedUpSeconds,
        /** The Warden hurries while the last runner is further ahead than this. */
        double leash,
        int surgeTicks,
        int boostCooldownTicks,
        int boostTicks,
        double boostPush,
        int shardCoins,
        int shardCap,
        int firecrackers,
        int stunTicks,
        /** A firecracker bursting this close to the Warden stops it. */
        double stunRadius
) {

    private static final double HURRY = 1.4;

    /** Blocks the Warden covers in a tick. */
    public double step(long chaseTicks, double lead, boolean surging) {
        double speed = startSpeed + (topSpeed - startSpeed) * Math.min(1.0, chaseTicks / (speedUpSeconds * 20.0));
        return (surging || lead > leash ? speed * HURRY : speed) / 20.0;
    }
}
