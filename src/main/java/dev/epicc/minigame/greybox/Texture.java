package dev.epicc.minigame.greybox;

/**
 * Block mixing for surfaces that read as flat in a single block. A choice depends only on the position, so a blueprint
 * stays reproducible, and it holds for a whole patch, so a mix never turns into static. Mix blocks of one tone.
 */
public final class Texture {

    private Texture() {
    }

    /**
     * One of {@code blocks}, the same one over a patch of about {@code patch} blocks. Repeat a block to give it a
     * larger share of the surface.
     */
    public static String mix(int x, int y, int z, int patch, String... blocks) {
        int cellX = Math.floorDiv(x, patch);
        int cellY = Math.floorDiv(y, patch);
        int cellZ = Math.floorDiv(z, patch);
        long nearest = Long.MAX_VALUE;
        int winner = 0;
        // each cell holds one point at a hashed spot; a block takes the choice of the point closest to it
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int hash = hash(cellX + dx, cellY + dy, cellZ + dz);
                    // in half blocks, so that block centres and points compare as integers
                    long px = (cellX + dx) * patch * 2L + Math.floorMod(hash, patch * 2) - (x * 2L + 1);
                    long py = (cellY + dy) * patch * 2L + Math.floorMod(hash >>> 10, patch * 2) - (y * 2L + 1);
                    long pz = (cellZ + dz) * patch * 2L + Math.floorMod(hash >>> 20, patch * 2) - (z * 2L + 1);
                    long distance = px * px + py * py + pz * pz;
                    if (distance < nearest) {
                        nearest = distance;
                        winner = hash;
                    }
                }
            }
        }
        return blocks[Math.floorMod(hash(winner, patch, blocks.length), blocks.length)];
    }

    /**
     * Bands of {@code blocks} from height {@code bottom} to {@code top}, the first block lowest. The edges between
     * bands wander by up to half a band, so they never draw a ruler line.
     */
    public static String gradient(int x, int y, int z, int bottom, int top, String... blocks) {
        double band = (y + 0.5 - bottom) / Math.max(1, top - bottom + 1) * blocks.length + noise(x, y, z, 3) - 0.5;
        return blocks[Math.clamp((int) Math.floor(band), 0, blocks.length - 1)];
    }

    /** Smooth noise in [0, 1) that changes over about {@code size} blocks, for wavy edges and uneven heights. */
    public static double noise(int x, int y, int z, int size) {
        int cellX = Math.floorDiv(x, size);
        int cellY = Math.floorDiv(y, size);
        int cellZ = Math.floorDiv(z, size);
        double tx = ease(Math.floorMod(x, size) / (double) size);
        double ty = ease(Math.floorMod(y, size) / (double) size);
        double tz = ease(Math.floorMod(z, size) / (double) size);
        double sum = 0;
        for (int corner = 0; corner < 8; corner++) {
            int dx = corner & 1;
            int dy = corner >> 1 & 1;
            int dz = corner >> 2;
            double weight = (dx == 0 ? 1 - tx : tx) * (dy == 0 ? 1 - ty : ty) * (dz == 0 ? 1 - tz : tz);
            sum += weight * (hash(cellX + dx, cellY + dy, cellZ + dz) >>> 1) / 0x80000000L;
        }
        return sum;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return h ^ h >>> 16;
    }
}
