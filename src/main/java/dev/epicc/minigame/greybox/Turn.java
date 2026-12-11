package dev.epicc.minigame.greybox;

/** One quarter-turn copy of a drawing, handed out by {@link Voxels#quarters}. Turns clockwise seen from above. */
public final class Turn {

    private final Voxels voxels;
    private final int quarters;
    private final int cx2;
    private final int cz2;

    Turn(Voxels voxels, int quarters, int cx2, int cz2) {
        this.voxels = voxels;
        this.quarters = quarters;
        this.cx2 = cx2;
        this.cz2 = cz2;
    }

    public int quarters() {
        return quarters;
    }

    public int x(int x, int z) {
        int rx = x;
        int rz = z;
        for (int i = 0; i < quarters; i++) {
            int next = (cx2 + cz2) / 2 - rz;
            rz = (cz2 - cx2) / 2 + rx;
            rx = next;
        }
        return rx;
    }

    public int z(int x, int z) {
        int rx = x;
        int rz = z;
        for (int i = 0; i < quarters; i++) {
            int next = (cx2 + cz2) / 2 - rz;
            rz = (cz2 - cx2) / 2 + rx;
            rx = next;
        }
        return rz;
    }

    public Facing face(Facing facing) {
        return facing.turn(quarters);
    }

    /** A log or pillar lying along X lies along Z after an odd number of quarter turns. */
    public char axis(char axis) {
        if (quarters % 2 == 0 || axis == 'y') {
            return axis;
        }
        return axis == 'x' ? 'z' : 'x';
    }

    public void set(int x, int y, int z, String block) {
        voxels.set(x(x, z), y, z(x, z), block);
    }

    /** A turned box is still a box, so two corners are enough. */
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        voxels.fill(x(x0, z0), y0, z(x0, z0), x(x1, z1), y1, z(x1, z1), block);
    }

    public void clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y0, z0, x1, y1, z1, Voxels.AIR);
    }

    /** World-space point turned about the same centre; the yaw turns with it. */
    public Marker marker(String kind, double x, double y, double z, float yaw) {
        double cx = cx2 / 2.0 + 0.5;
        double cz = cz2 / 2.0 + 0.5;
        double px = x;
        double pz = z;
        for (int i = 0; i < quarters; i++) {
            double next = cx - (pz - cz);
            pz = cz + (px - cx);
            px = next;
        }
        return new Marker(kind, px, y, pz, (yaw + 90.0f * quarters) % 360.0f);
    }
}
