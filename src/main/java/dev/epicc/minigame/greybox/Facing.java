package dev.epicc.minigame.greybox;

import java.util.Locale;

/** Horizontal directions in clockwise order seen from above: north is -Z, east is +X. */
public enum Facing {
    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    private final int dx;
    private final int dz;

    Facing(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public int dx() {
        return dx;
    }

    public int dz() {
        return dz;
    }

    /** Clockwise quarter turns; negative values turn the other way. */
    public Facing turn(int quarters) {
        return values()[Math.floorMod(ordinal() + quarters, 4)];
    }

    public Facing opposite() {
        return turn(2);
    }

    /** Block state property value. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
