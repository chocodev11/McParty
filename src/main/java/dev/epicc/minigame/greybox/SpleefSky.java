package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spleef variant "Tầng Mây": three big snow floors hang in the open sky above a bank of cloud, stacked {@link #GAP}
 * apart like the layers of the first map. Each floor is one block of snow with the outline of a cumulus: a wide solid
 * core and a ring of lobes of different size bulging out of it, parted by cusps that are never narrower than three
 * blocks, with a smaller puff on the rim of each lobe. Every floor has a slightly wider core than the one over it, sits
 * off it by two or three blocks and has its lobes turned another way, so a lower lobe shows under the cusps of the
 * floor above and every side of the top floor has something beneath its rim. Digging a hole drops a player onto the
 * next floor, and past the last one towards the cloud, which lies well under the {@code fall} height, where the match
 * is lost. The top floor holds the arena spawn in its middle with a solid disc round it for the game's spawn ring.
 *
 * <p>The snow floors are the only snow in the template and nothing else stands in the arena box above the cloud: no
 * wall, no pillar, nothing to climb or to hide behind. The box ends {@link #BOX} blocks from the middle and the
 * scenery starts a block outside it. Under the arena the cloud is a shelf of billows a few blocks thick. Further out it
 * thins into separate banks with sky between them. Cumulus towers of different height rise out of the banks in a few
 * clusters, each a stack of rounded puffs that narrows as it climbs, and long streaks of small puffs and a few free
 * clouds drift between them. Three stretches of sky stay empty so the arena floats in the open instead of sitting in a
 * bowl. Clouds are white wool with calcite patches; only the lowest row under a puff turns soft light grey. Invisible
 * lights hang {@link #LIGHT_RISE} over the two lower floors, high enough to leave the two cells a pickup needs free:
 * the middle of a lower floor lies in the shade of the one above otherwise.
 *
 * <p>Markers: one {@code fall} height {@link #FALL_Y} (the match checks only its height) and one {@code floor} at the
 * block height of each snow floor, evenly spaced, which ranks the survivors by floor at the timeout. The players'
 * spawn ring comes from the game's {@code spawn-radius} round the arena spawn, so the map has no spawn markers.
 */
public final class SpleefSky {

    public static final String ID = "spleef@sky";
    public static final String TEMPLATE = "spleef_sky";

    /** Y of the lowest floor, the rise between two floors and how many there are. */
    static final int BOTTOM = 64;
    static final int GAP = 10;
    static final int LAYERS = 3;
    static final int TOP = BOTTOM + GAP * (LAYERS - 1);
    /** Four under the lowest floor: whoever stands at or under this height is out. */
    static final int FALL_Y = BOTTOM - 4;
    /** The box reaches this far from the middle on both axes, three past the furthest snow. */
    static final int BOX = 22;
    static final int BOX_MIN_Y = 48;
    static final int HEADROOM = 30;
    /** Where the cloud under the arena tops out: seven under the fall height, so a hole drops a long way. */
    static final int SEA_HIGH = FALL_Y - 7;
    /** The scenery keeps this many blocks clear of the middle on both axes, above the cloud. */
    static final int KEEP = BOX + 1;

    /** Furthest a floor block may stand from the spawn column. */
    static final double REACH = 19.0;
    /** The narrowest bay of a floor outline: a square of this many blocks fits in every concavity. */
    static final int BAY = 3;
    private static final int SPAN = 20;

    private static final String SNOW = "snow_block";
    private static final String CLOUD = "white_wool";
    private static final String SOFT = "calcite";
    private static final String SHADE = "light_gray_wool";
    private static final String LIGHT = "light[level=15]";
    private static final int LIGHT_RISE = 3;
    private static final int LIGHT_SPACING = 4;

    private static final int EDGE = 78;
    private static final int SEA_FLOOR = 38;
    private static final int CEILING = 128;
    /** The cloud under the arena covers everything this close to the middle; further out it breaks into banks. */
    private static final double SHELF = 32.0;
    private static final double SEA_RADIUS = 66.0;
    /** Spacing of the swells that make the tops of the cloud bed. */
    private static final double SWELL = 7.0;
    private static final int TOWERS = 10;
    private static final int DRIFTS = 9;
    private static final int WISPS = 8;
    /**
     * Stretches of sky that stay empty above the cloud, as a direction in degrees turned from +x towards +z and the
     * half width of the part no piece of scenery may touch.
     */
    private static final double[][] OPEN = {{40.0, 36.0}, {215.0, 28.0}, {300.0, 18.0}};

    /**
     * Offset of a floor's middle from the spawn column, the radius of the solid core round it, how many lobes ring the
     * core, the direction of the first lobe in radians and the seed of their sizes.
     */
    private record Floor(double dx, double dz, double core, int lobes, double turn, long seed) {
    }

    /**
     * The lowest floor first. Each floor is a little wider than the one over it and sits off it to another side, with
     * its lobes turned another way. Offsets, turns and seeds were picked so that every side of the top floor has a lower
     * floor under part of its rim and every floor stays a bold cloud shape; the test holds them to that.
     */
    private static final List<Floor> FLOORS = List.of(
            new Floor(2.51, -1.68, 8.79, 5, 2.67, 105L),
            new Floor(-3.12, 1.57, 8.33, 5, 5.22, 304L),
            new Floor(0.0, 0.0, 7.93, 5, 5.37, 580L));

    private SpleefSky() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, SEA_FLOOR, -EDGE, EDGE, CEILING, EDGE);
        List<boolean[][]> floors = new ArrayList<>();
        for (int layer = 0; layer < LAYERS; layer++) {
            floors.add(floor(FLOORS.get(layer), layer));
        }
        for (int layer = 0; layer < LAYERS; layer++) {
            snow(v, floors.get(layer), BOTTOM + layer * GAP);
        }
        for (int layer = 0; layer < LAYERS - 1; layer++) {
            lights(v, floors.get(layer), layer);
        }
        Random random = new Random(11L);
        sea(v, random);
        List<double[]> towers = towers(v, random);
        drifts(v, random, towers);
        wisps(v, random, towers);
        strays(v);
        v.retexture(CLOUD, (x, y, z) -> {
            // soft grey only on the lowest row under a puff, and on part of that row; a thin ledge shows its top
            if (v.isAir(x, y - 1, z)) {
                return v.isAir(x, y + 1, z) ? Texture.mix(x, y, z, 3, SOFT, CLOUD, CLOUD)
                        : Texture.mix(x, y, z, 3, SHADE, SOFT, SOFT, CLOUD);
            }
            if (v.isAir(x, y - 2, z)) {
                return Texture.mix(x, y, z, 3, SOFT, CLOUD, CLOUD);
            }
            // tops are patched over the plan so that the terraces of a swell draw no contour lines
            if (v.isAir(x, y + 1, z)) {
                return Texture.mix(x, 0, z, 5, CLOUD, CLOUD, CLOUD, CLOUD, SOFT);
            }
            return Texture.mix(x, y, z, 4, CLOUD, CLOUD, CLOUD, CLOUD, CLOUD, SOFT);
        });

        List<Marker> markers = new ArrayList<>();
        markers.add(Marker.at("fall", 0.5, FALL_Y, 0.5));
        for (int layer = 0; layer < LAYERS; layer++) {
            markers.add(Marker.at("floor", 0.5, BOTTOM + layer * GAP, 0.5));
        }
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, TOP + 1, 0.5, 0.0f, 0.0f,
                -BOX, BOX_MIN_Y, -BOX, BOX, TOP + HEADROOM, BOX);
        return new GreyboxMap(ID, "Tầng Mây", arena, v, markers);
    }

    /**
     * The columns of one floor, indexed {@code [z + SPAN][x + SPAN]}: the union of its puffs within {@link #REACH} of the
     * spawn column, their edges wobbled by noise, then cleaned of spurs and pits, its slits closed to {@link #BAY} wide
     * bays and cut down to the piece that holds the floor's middle.
     */
    private static boolean[][] floor(Floor floor, int layer) {
        List<double[]> puffs = puffs(floor);
        int size = 2 * SPAN + 1;
        boolean[][] in = new boolean[size][size];
        for (int z = -SPAN; z <= SPAN; z++) {
            for (int x = -SPAN; x <= SPAN; x++) {
                if (Math.hypot(x, z) > REACH) {
                    continue;
                }
                double wobble = Texture.noise(x, 100 + layer, z, 3) - 0.5;
                for (double[] puff : puffs) {
                    if (Math.hypot(x - puff[0], z - puff[1]) <= puff[2] + wobble) {
                        in[z + SPAN][x + SPAN] = true;
                        break;
                    }
                }
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            in = smooth(in);
        }
        return fill(piece(bays(in), (int) Math.round(floor.dx()), (int) Math.round(floor.dz())));
    }

    /**
     * The discs a floor is the union of, as middle x, middle z and radius: the core, a ring of lobes of different size
     * and reach that bulge out of it and are parted by cusps, and a smaller puff on the rim of every lobe. Nothing
     * reaches further than {@link #REACH} from the spawn column.
     */
    private static List<double[]> puffs(Floor floor) {
        Random random = new Random(floor.seed());
        List<double[]> puffs = new ArrayList<>();
        puffs.add(new double[]{floor.dx(), floor.dz(), floor.core()});
        double step = 2.0 * Math.PI / floor.lobes();
        for (int i = 0; i < floor.lobes(); i++) {
            double angle = floor.turn() + step * (i + 0.5 * (random.nextDouble() - 0.5));
            double radius = 4.4 + 3.4 * random.nextDouble();
            double out = floor.core() + 1.2 + 2.0 * random.nextDouble();
            add(puffs, floor, angle, out, radius);
            double side = angle + (random.nextBoolean() ? 1.0 : -1.0) * (0.25 + 0.1 * random.nextDouble());
            add(puffs, floor, side, out + 0.5 * radius, 2.8 + 0.8 * random.nextDouble());
        }
        return puffs;
    }

    /** A puff {@code out} from the middle of a floor in that direction, shrunk to stay within {@link #REACH}. */
    private static void add(List<double[]> puffs, Floor floor, double angle, double out, double radius) {
        double x = floor.dx() + out * Math.cos(angle);
        double z = floor.dz() + out * Math.sin(angle);
        puffs.add(new double[]{x, z, Math.min(radius, REACH - Math.hypot(x, z) + 0.3)});
    }

    /** Pits of one cell fill, spurs and single cells beside the rim go. */
    private static boolean[][] smooth(boolean[][] in) {
        int size = in.length;
        boolean[][] next = new boolean[size][];
        for (int z = 0; z < size; z++) {
            next[z] = in[z].clone();
        }
        for (int z = 1; z < size - 1; z++) {
            for (int x = 1; x < size - 1; x++) {
                int around = (in[z][x + 1] ? 1 : 0) + (in[z][x - 1] ? 1 : 0) + (in[z + 1][x] ? 1 : 0)
                        + (in[z - 1][x] ? 1 : 0);
                if (in[z][x] && around <= 1) {
                    next[z][x] = false;
                } else if (!in[z][x] && around >= 3) {
                    next[z][x] = true;
                }
            }
        }
        return next;
    }

    /**
     * Air that no square of {@link #BAY} blocks fits into, a slit between two lobes or a notch in the rim, becomes
     * floor: what is left of a concavity is at least {@code BAY} wide everywhere.
     */
    private static boolean[][] bays(boolean[][] in) {
        int size = in.length;
        boolean[][] closed = new boolean[size][size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                closed[z][x] = in[z][x] || !roomy(in, x, z);
            }
        }
        return closed;
    }

    /** Whether some square of {@link #BAY} blocks holding that cell is all air. */
    private static boolean roomy(boolean[][] in, int x, int z) {
        for (int z0 = z - BAY + 1; z0 <= z; z0++) {
            for (int x0 = x - BAY + 1; x0 <= x; x0++) {
                if (empty(in, x0, z0)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the square of {@link #BAY} blocks from this corner holds no floor, the grid's surroundings being air. */
    private static boolean empty(boolean[][] in, int x0, int z0) {
        for (int z = z0; z < z0 + BAY; z++) {
            for (int x = x0; x < x0 + BAY; x++) {
                if (z >= 0 && x >= 0 && z < in.length && x < in.length && in[z][x]) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Pockets of air shut in by the floor, which no bay of the outline opens to the sky, become floor. */
    private static boolean[][] fill(boolean[][] in) {
        int size = in.length;
        boolean[][] outside = new boolean[size][size];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{0, 0});
        outside[0][0] = true;
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = at[0] + side[0];
                int nz = at[1] + side[1];
                if (nx >= 0 && nz >= 0 && nx < size && nz < size && !in[nz][nx] && !outside[nz][nx]) {
                    outside[nz][nx] = true;
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        boolean[][] filled = new boolean[size][size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                filled[z][x] = !outside[z][x];
            }
        }
        return filled;
    }

    /** The cells joined side by side to the one at {@code x z}. */
    private static boolean[][] piece(boolean[][] in, int x, int z) {
        int size = in.length;
        boolean[][] kept = new boolean[size][size];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x + SPAN, z + SPAN});
        kept[z + SPAN][x + SPAN] = in[z + SPAN][x + SPAN];
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = at[0] + side[0];
                int nz = at[1] + side[1];
                if (nx >= 0 && nz >= 0 && nx < size && nz < size && in[nz][nx] && !kept[nz][nx]) {
                    kept[nz][nx] = true;
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        return kept;
    }

    private static void snow(Voxels v, boolean[][] floor, int y) {
        for (int z = -SPAN; z <= SPAN; z++) {
            for (int x = -SPAN; x <= SPAN; x++) {
                if (floor[z + SPAN][x + SPAN]) {
                    v.set(x, y, z, SNOW);
                }
            }
        }
    }

    /** A grid of lights over a lower floor, staggered from floor to floor. */
    private static void lights(Voxels v, boolean[][] floor, int layer) {
        int y = BOTTOM + layer * GAP + LIGHT_RISE;
        for (int z = -SPAN; z <= SPAN; z++) {
            for (int x = -SPAN; x <= SPAN; x++) {
                if (floor[z + SPAN][x + SPAN] && Math.floorMod(x + 2 * layer, LIGHT_SPACING) == 0
                        && Math.floorMod(z + layer, LIGHT_SPACING) == 0) {
                    v.set(x, y, z, LIGHT);
                }
            }
        }
    }

    /**
     * The cloud under the arena: a thin bed whose top rolls gently, covered by a field of rounded swells that are the
     * cloud tops. Swells overlap into one cover near the middle and stand in separate banks further out, fewer and
     * smaller the further they lie, so the valleys between them show the bed and the banks show sky.
     */
    private static void sea(Voxels v, Random random) {
        for (int z = -EDGE; z <= EDGE; z++) {
            for (int x = -EDGE; x <= EDGE; x++) {
                if (!covered(x, z) || !solid(x, z)) {
                    continue;
                }
                // ridges of the noise are the crests of the billows
                double crest = 1.0 - Math.abs(2.0 * Texture.noise(x, 201, z, 12) - 1.0);
                double billow = 0.6 * crest + 0.4 * Texture.noise(x, 202, z, 5);
                int top = (int) Math.floor(SEA_HIGH - 6.0 - 4.0 * (1.0 - billow));
                int bottom = top - 2 - (int) (3.0 * Texture.noise(x, 205, z, 13));
                for (int y = Math.max(bottom, SEA_FLOOR); y <= top; y++) {
                    put(v, x, y, z);
                }
            }
        }
        for (double gz = -SEA_RADIUS; gz <= SEA_RADIUS; gz += SWELL) {
            for (double gx = -SEA_RADIUS; gx <= SEA_RADIUS; gx += SWELL) {
                double x = gx + SWELL * (random.nextDouble() - 0.5) * 0.9;
                double z = gz + SWELL * (random.nextDouble() - 0.5) * 0.9;
                // the swells shrink and thin out towards the rim of the cloud, so sky shows between the banks
                double far = Math.clamp((Math.hypot(x, z) - SHELF) / (SEA_RADIUS - SHELF), 0.0, 1.0);
                double radius = (5.0 + 3.5 * random.nextDouble()) * (1.0 - 0.3 * far);
                double ry = radius * (0.4 + 0.25 * random.nextDouble());
                double base = SEA_HIGH - ry - 2.0 * random.nextDouble();
                double turn = random.nextDouble() * Math.PI;
                boolean skip = random.nextDouble() < 0.7 * far;
                if (!skip && covered((int) Math.round(x), (int) Math.round(z))) {
                    puff(v, x, z, base, radius, ry, radius * (0.8 + 0.4 * random.nextDouble()), turn);
                }
            }
        }
    }

    /** Whether at least five of the eight columns round this one are covered too, so no tail of the bed is a stub. */
    private static boolean solid(int x, int z) {
        int around = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                around += (dx != 0 || dz != 0) && covered(x + dx, z + dz) ? 1 : 0;
            }
        }
        return around >= 5;
    }

    /** Whether the cloud under the arena reaches this column: all of it near the middle, banks further out. */
    private static boolean covered(int x, int z) {
        double d = Math.hypot(x, z);
        if (d > SEA_RADIUS - 12.0 * Texture.noise(x, 200, z, 11)) {
            return false;
        }
        if (d <= SHELF) {
            return true;
        }
        double bank = 0.6 * Texture.noise(x, 204, z, 17) + 0.4 * Texture.noise(x, 206, z, 7);
        double need = 0.26 + 0.36 * Math.clamp((d - SHELF) / (SEA_RADIUS - SHELF), 0.0, 1.0);
        return bank >= need;
    }

    /**
     * Cumulus towers rising out of the open sky round the arena, apart from each other so sky shows between them: some
     * stay low, the tallest reach over the top floor.
     */
    private static List<double[]> towers(Voxels v, Random random) {
        List<double[]> placed = new ArrayList<>();
        for (int attempt = 0; attempt < 600 && placed.size() < TOWERS; attempt++) {
            double radius = 8.5 + 5.5 * random.nextDouble();
            double angle = random.nextDouble() * 2.0 * Math.PI;
            double[] at = clear(angle, 36.0 + 28.0 * random.nextDouble(), 1.8 * radius);
            if (inOpen(angle, Math.hypot(at[0], at[1]), 1.8 * radius)) {
                continue;
            }
            boolean apart = true;
            for (double[] other : placed) {
                apart &= Math.hypot(at[0] - other[0], at[1] - other[1]) >= 0.95 * (radius + other[2]);
            }
            if (!apart) {
                continue;
            }
            placed.add(new double[]{at[0], at[1], radius});
            tower(v, random, at[0], at[1], 48 + random.nextInt(6), radius, 28.0 + 40.0 * random.nextDouble());
        }
        return placed;
    }

    /** Whether a piece of scenery of that reach at that spot would run into one of the towers. */
    private static boolean touches(List<double[]> towers, double[] at, double reach) {
        for (double[] tower : towers) {
            if (Math.hypot(at[0] - tower[0], at[1] - tower[1]) < reach + 1.1 * tower[2]) {
                return true;
            }
        }
        return false;
    }

    /**
     * Tiers of rounded puffs, each narrower than the one under it and pushed to another side, with a few shoulders
     * round the foot of every tier, so the pile is a cauliflower and not a column.
     */
    private static void tower(Voxels v, Random random, double cx, double cz, int base, double radius, double height) {
        double lean = random.nextDouble() * 2.0 * Math.PI;
        double y = base;
        double r = radius;
        double x = cx;
        double z = cz;
        while (y < base + height) {
            double ry = r * (0.55 + 0.2 * random.nextDouble());
            puff(v, x, z, y, r, ry, r * (0.85 + 0.3 * random.nextDouble()), random.nextDouble() * Math.PI);
            int shoulders = 3 + random.nextInt(2);
            for (int i = 0; i < shoulders; i++) {
                double angle = random.nextDouble() * 2.0 * Math.PI;
                double out = r * (0.7 + 0.3 * random.nextDouble());
                double size = r * (0.45 + 0.25 * random.nextDouble());
                puff(v, x + out * Math.cos(angle), z + out * Math.sin(angle), y + 0.2 * ry * random.nextDouble(), size,
                        ry * (0.8 + 0.3 * random.nextDouble()), size, random.nextDouble() * Math.PI);
            }
            y += ry * 0.8;
            r *= 0.87 + 0.08 * random.nextDouble();
            lean += 2.0 * (random.nextDouble() - 0.5);
            x += 0.35 * r * Math.cos(lean);
            z += 0.35 * r * Math.sin(lean);
            if (r < 3.2) {
                break;
            }
        }
    }

    /** Small clouds hanging free at the height of the floors and over, each a body with a few smaller puffs on it. */
    private static void drifts(Voxels v, Random random, List<double[]> towers) {
        for (int placed = 0, attempt = 0; placed < DRIFTS && attempt < 80; attempt++) {
            double angle = random.nextDouble() * 2.0 * Math.PI;
            double rx = 4.5 + 4.0 * random.nextDouble();
            double rz = rx * (0.7 + 0.5 * random.nextDouble());
            double ry = Math.max(rx, rz) * (0.4 + 0.3 * random.nextDouble());
            double[] at = clear(angle, 34.0 + 26.0 * random.nextDouble(), 1.5 * Math.max(rx, rz));
            if (inOpen(angle, Math.hypot(at[0], at[1]), 1.5 * Math.max(rx, rz)) || touches(towers, at, 1.5 * Math.max(rx, rz))) {
                continue;
            }
            int base = 62 + random.nextInt(40);
            double turn = random.nextDouble() * Math.PI;
            puff(v, at[0], at[1], base, rx, ry, rz, turn);
            int puffs = 2 + random.nextInt(3);
            for (int k = 0; k < puffs; k++) {
                double side = random.nextDouble() * 2.0 * Math.PI;
                double out = (0.2 + 0.4 * random.nextDouble()) * Math.max(rx, rz);
                double scale = 0.45 + 0.25 * random.nextDouble();
                puff(v, at[0] + out * Math.cos(side), at[1] + out * Math.sin(side), base + random.nextInt(2), rx * scale,
                        ry * (0.9 + 0.4 * random.nextDouble()), rz * scale, turn);
            }
            placed++;
        }
    }

    /** Long ragged streaks lying roughly along the way round, between the towers. */
    private static void wisps(Voxels v, Random random, List<double[]> towers) {
        for (int placed = 0, attempt = 0; placed < WISPS && attempt < 80; attempt++) {
            double angle = random.nextDouble() * 2.0 * Math.PI;
            double length = 16.0 + 14.0 * random.nextDouble();
            double[] at = clear(angle, 38.0 + 26.0 * random.nextDouble(), 0.6 * length + 3.0);
            if (inOpen(angle, Math.hypot(at[0], at[1]), 0.6 * length + 3.0) || touches(towers, at, 0.6 * length + 3.0)) {
                continue;
            }
            wisp(v, random, at[0], at[1], 60 + random.nextInt(42), length, angle + Math.PI / 2 + random.nextDouble() - 0.5);
            placed++;
        }
    }

    /**
     * A streak of three to five puffs along one line, each its own size, height and turn, bigger in the middle, so the
     * edge of the streak is ragged and not one smooth prism.
     */
    private static void wisp(Voxels v, Random random, double cx, double cz, int base, double length, double axis) {
        int puffs = 3 + random.nextInt(3);
        double cos = Math.cos(axis);
        double sin = Math.sin(axis);
        for (int i = 0; i < puffs; i++) {
            double along = (i / (puffs - 1.0) - 0.5) * length;
            double aside = 3.0 * (random.nextDouble() - 0.5);
            double middle = 1.0 - 0.45 * Math.abs(2.0 * i / (puffs - 1.0) - 1.0);
            double rx = (2.8 + 2.4 * random.nextDouble()) * middle + 0.6 * length / puffs;
            double rz = rx * (0.4 + 0.25 * random.nextDouble());
            double ry = 1.2 + 1.5 * random.nextDouble();
            puff(v, cx + along * cos - aside * sin, cz + along * sin + aside * cos, base + random.nextInt(3) - 1, rx, ry,
                    rz, axis + 0.6 * (random.nextDouble() - 0.5));
        }
    }

    /** Whether a piece of scenery of that reach in that direction at that distance would stand in a stretch of open sky. */
    private static boolean inOpen(double angle, double dist, double reach) {
        double span = Math.atan2(reach, dist);
        for (double[] gap : OPEN) {
            double turn = angle - Math.toRadians(gap[0]);
            if (Math.abs(Math.atan2(Math.sin(turn), Math.cos(turn))) < Math.toRadians(gap[1]) + span) {
                return true;
            }
        }
        return false;
    }

    /** Where the ray at {@code angle} puts a cloud of that reach, at least {@code dist} out and clear of the scenery limit. */
    private static double[] clear(double angle, double dist, double reach) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double widest = Math.max(Math.abs(cos), Math.abs(sin));
        double out = Math.max(dist, (KEEP + reach + 1.0) / widest);
        return new double[]{out * cos, out * sin};
    }

    /** The upper half of an ellipsoid turned by {@code turn}, its edge roughened by noise. */
    private static void puff(Voxels v, double cx, double cz, double base, double rx, double ry, double rz, double turn) {
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double reach = Math.max(rx, rz) + 2.0;
        for (int z = (int) Math.floor(cz - reach); z <= cz + reach; z++) {
            for (int x = (int) Math.floor(cx - reach); x <= cx + reach; x++) {
                double dx = x - cx;
                double dz = z - cz;
                double u = (dx * cos + dz * sin) / rx;
                double w = (-dx * sin + dz * cos) / rz;
                double flat = u * u + w * w;
                if (flat > 1.4) {
                    continue;
                }
                for (int y = (int) Math.floor(base) - 1; y <= base + ry + 2; y++) {
                    double t = (y - base) / ry;
                    double rough = 0.3 * (Texture.noise(x, y, z, 4) - 0.5);
                    // one rounded row under the base, narrower than the body
                    boolean hanging = y < base;
                    if (hanging ? flat <= 0.5 + rough : flat + t * t <= 1.0 + rough) {
                        put(v, x, y, z);
                    }
                }
            }
        }
    }

    /** Single cloud blocks that the roughness of a puff left floating alone are removed. */
    private static void strays(Voxels v) {
        List<int[]> alone = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (state.endsWith(CLOUD) && v.isAir(x + 1, y, z) && v.isAir(x - 1, y, z) && v.isAir(x, y + 1, z)
                    && v.isAir(x, y - 1, z) && v.isAir(x, y, z + 1) && v.isAir(x, y, z - 1)) {
                alone.add(new int[]{x, y, z});
            }
        });
        for (int[] at : alone) {
            v.set(at[0], at[1], at[2], Voxels.AIR);
        }
    }

    /** Cloud scenery never stands in the arena box above the cloud under it. */
    private static void put(Voxels v, int x, int y, int z) {
        if (!v.contains(x, y, z) || y > SEA_HIGH && Math.max(Math.abs(x), Math.abs(z)) <= KEEP) {
            return;
        }
        v.set(x, y, z, CLOUD);
    }
}
