package dev.epicc.minigame;

import java.util.Arrays;
import java.util.Random;

/**
 * One Color Chaos floor: a square grid of colour indices. Pure and deterministic for a seed, so a
 * bad round can be replayed in a test.
 * <p>
 * Every design is ordered rather than random: a handful of colours repeat in a fixed order, in
 * bands, rings, spirals or mirrored tiles. All colours are equals — nothing in the floor favours
 * the one that will be called; {@link #call} just picks one afterwards. Fairness comes from the
 * repetition alone: with few colours per floor, each one comes round again every few blocks.
 */
public final class ColorChaosPattern {

    /** Colour of a cell as an unbounded index; the caller wraps it onto the palette. */
    private interface Design {
        int at(int x, int z);
    }

    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};
    private static final double TURN = 2.0 * Math.PI;

    private final int size;
    private final int[] hues;
    private final byte[] cells;

    private ColorChaosPattern(int size, int[] hues, byte[] cells) {
        this.size = size;
        this.hues = hues;
        this.cells = cells;
    }

    /**
     * @param palette hues available, in colour-wheel order
     * @param colors  how many of them this floor uses; more colours leave less of each
     * @param scale   width of a band or tile in blocks; smaller means a busier, harder floor
     */
    public static ColorChaosPattern generate(long seed, int size, int palette, int colors, int scale) {
        Random random = new Random(seed);
        colors = Math.clamp(colors, 2, palette);
        // Spread evenly around the wheel, so the floor's colours are easy to tell apart
        int[] hues = new int[colors];
        int first = random.nextInt(palette);
        for (int i = 0; i < colors; i++) {
            hues[i] = (first + i * palette / colors) % palette;
        }
        Design design = design(random, size, colors, Math.max(2, scale));
        int phase = random.nextInt(colors);
        // Running the order backwards doubles the variety for free
        int direction = random.nextBoolean() ? 1 : -1;
        byte[] cells = new byte[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                cells[z * size + x] = (byte) hues[Math.floorMod(design.at(x, z) * direction + phase, colors)];
            }
        }
        return new ColorChaosPattern(size, hues, cells);
    }

    public int size() {
        return size;
    }

    /** The palette indices this floor uses. A fresh copy. */
    public int[] hues() {
        return hues.clone();
    }

    /** Colour index per cell, row-major ({@code z * size + x}). A fresh copy. */
    public byte[] cells() {
        return cells.clone();
    }

    public int count(int color) {
        int count = 0;
        for (byte cell : cells) {
            if (cell == color) {
                count++;
            }
        }
        return count;
    }

    /**
     * The colour to call, picked at random among the floor's colours that have room for everyone
     * and can be reached in time from anywhere. The floor itself is never changed to suit it.
     * When no colour qualifies, the one that is easiest to reach is called.
     *
     * @param minCells cells a colour needs so every player fits on it
     * @param maxSteps most steps a player can be expected to cover during the call
     */
    public int call(Random random, int minCells, int maxSteps) {
        boolean[] playable = new boolean[hues.length];
        int choices = 0;
        int easiest = 0;
        int easiestSteps = Integer.MAX_VALUE;
        for (int i = 0; i < hues.length; i++) {
            int farthest = 0;
            for (int steps : distances(hues[i])) {
                farthest = Math.max(farthest, steps);
            }
            if (farthest < easiestSteps) {
                easiestSteps = farthest;
                easiest = i;
            }
            playable[i] = farthest <= maxSteps && count(hues[i]) >= minCells;
            if (playable[i]) {
                choices++;
            }
        }
        if (choices == 0) {
            return hues[easiest];
        }
        int skip = random.nextInt(choices);
        for (int i = 0; i < hues.length; i++) {
            if (playable[i] && skip-- == 0) {
                return hues[i];
            }
        }
        return hues[easiest];
    }

    /** Steps (4-neighbour) from every cell to the nearest cell of {@code color}. */
    public int[] distances(int color) {
        int[] distance = new int[cells.length];
        Arrays.fill(distance, Integer.MAX_VALUE / 2);
        int[] queue = new int[cells.length];
        int tail = 0;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == color) {
                distance[i] = 0;
                queue[tail++] = i;
            }
        }
        int head = 0;
        while (head < tail) {
            int index = queue[head++];
            int x = index % size;
            int z = index / size;
            for (int side = 0; side < 4; side++) {
                int nx = x + DX[side];
                int nz = z + DZ[side];
                if (nx < 0 || nz < 0 || nx >= size || nz >= size) {
                    continue;
                }
                int next = nz * size + nx;
                // Breadth-first with unit steps: the first value a cell gets is final
                if (distance[next] > distance[index] + 1) {
                    distance[next] = distance[index] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return distance;
    }

    // ---- designs ----

    private static Design design(Random random, int size, int colors, int scale) {
        int roll = random.nextInt(100);
        if (roll < 30) {
            return bands(random, size, scale);
        }
        if (roll < 40) {
            return waves(random, scale);
        }
        if (roll < 50) {
            return flower(random, size, scale);
        }
        if (roll < 62) {
            return spiral(random, size, colors, scale);
        }
        if (roll < 76) {
            return mosaic(random, colors, scale);
        }
        if (roll < 88) {
            return quilt(random, size, colors, scale);
        }
        return plasma(random, size, colors, scale);
    }

    /** Straight bands of a simple distance: stripes, diagonals, chevrons, diamonds, squares, rings. */
    private static Design bands(Random random, int size, int scale) {
        int kind = random.nextInt(6);
        boolean turned = random.nextBoolean();
        double mid = (size - 1) / 2.0;
        return (x, z) -> {
            double dx = Math.abs((turned ? z : x) - mid);
            double dz = Math.abs((turned ? x : z) - mid);
            int along = turned ? z : x;
            int across = turned ? x : z;
            double field = switch (kind) {
                case 0 -> along;
                case 1 -> turned ? along + across : along - across + size;
                case 2 -> across + dx;
                case 3 -> dx + dz;
                case 4 -> Math.max(dx, dz);
                default -> Math.sqrt(dx * dx + dz * dz);
            };
            return (int) Math.floor(field / scale);
        };
    }

    /** Stripes that sway from side to side. */
    private static Design waves(Random random, int scale) {
        boolean turned = random.nextBoolean();
        double length = scale * (4 + random.nextInt(3));
        double height = scale * 1.2;
        return (x, z) -> {
            int along = turned ? z : x;
            int across = turned ? x : z;
            return (int) Math.floor((across + height * Math.sin(TURN * along / length)) / scale);
        };
    }

    /** Rings pulled into petals. */
    private static Design flower(Random random, int size, int scale) {
        int petals = 4 + random.nextInt(5);
        double mid = (size - 1) / 2.0;
        return (x, z) -> {
            double dx = x - mid;
            double dz = z - mid;
            double radius = Math.sqrt(dx * dx + dz * dz) * (1.0 + 0.22 * Math.cos(petals * Math.atan2(dz, dx)));
            return (int) Math.floor(radius / scale);
        };
    }

    /** Arms winding out from the center; every arm steps through the whole palette. */
    private static Design spiral(Random random, int size, int colors, int scale) {
        int arms = 1 + random.nextInt(2);
        double mid = (size - 1) / 2.0;
        return (x, z) -> {
            double dx = x - mid;
            double dz = z - mid;
            double turn = (Math.atan2(dz, dx) + Math.PI) / TURN;
            return (int) Math.floor(Math.sqrt(dx * dx + dz * dz) / scale + turn * colors * arms);
        };
    }

    /** Square tiles coloured by a fixed step per column and per row, so no two neighbours match. */
    private static Design mosaic(Random random, int colors, int scale) {
        int edge = scale + 1;
        int rowStep = 1 + random.nextInt(colors - 1);
        int offsetX = random.nextInt(edge);
        int offsetZ = random.nextInt(edge);
        return (x, z) -> (x + offsetX) / edge + (z + offsetZ) / edge * rowStep;
    }

    /** Random tiles, mirrored into all four quarters so the floor still reads as a design. */
    private static Design quilt(Random random, int size, int colors, int scale) {
        int edge = scale + 1;
        boolean eightfold = random.nextBoolean();
        int perRow = size / edge + 1;
        int[] tiles = new int[perRow * perRow];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = random.nextInt(colors);
        }
        return (x, z) -> {
            int fx = Math.min(x, size - 1 - x);
            int fz = Math.min(z, size - 1 - z);
            if (eightfold && fx < fz) {
                int swap = fx;
                fx = fz;
                fz = swap;
            }
            return tiles[(fz / edge) * perRow + fx / edge];
        };
    }

    /** Soft contour bands of a few overlapping waves, mirrored into a mandala. */
    private static Design plasma(Random random, int size, int colors, int scale) {
        // Contours thinner than three blocks break up into noise
        int wave = Math.max(3, scale);
        double a = TURN / (wave * (5 + random.nextInt(4)));
        double b = TURN / (wave * (5 + random.nextInt(4)));
        double c = TURN / (wave * (7 + random.nextInt(4)));
        double p1 = random.nextDouble() * TURN;
        double p2 = random.nextDouble() * TURN;
        double p3 = random.nextDouble() * TURN;
        boolean mirrored = random.nextBoolean();
        int repeats = 1 + random.nextInt(2);
        return (x, z) -> {
            int fx = mirrored ? Math.min(x, size - 1 - x) : x;
            int fz = mirrored ? Math.min(z, size - 1 - z) : z;
            double value = Math.sin(fx * a + p1) + Math.sin(fz * b + p2) + Math.sin((fx + fz) * c + p3);
            return (int) Math.floor((value + 3.0) / 6.0 * colors * repeats);
        };
    }
}
