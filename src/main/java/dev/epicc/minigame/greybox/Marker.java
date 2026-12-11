package dev.epicc.minigame.greybox;

/** A named point the future game reads from the map: a spawn, a checkpoint, a target spot. World coordinates. */
public record Marker(String kind, double x, double y, double z, float yaw) {

    public static Marker at(String kind, double x, double y, double z) {
        return new Marker(kind, x, y, z, 0.0f);
    }
}
