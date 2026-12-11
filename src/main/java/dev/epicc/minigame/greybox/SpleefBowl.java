package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.SpleefPlatform;
import dev.epicc.minigame.SpleefSettings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scenery around the Spleef layers: a wide frozen lake just under the bottom layer in a bowl of steep grey rock, open
 * to the sky. The rock is a crowd of prisms, each a few blocks across, standing round the lake at staggered depths:
 * every prism has one head height, rounded over its last rows, and dark slots part it from its neighbours. A face line
 * wanders round the lake, bulging and pushing fingers in; behind it the prisms climb steeply to the rim, some short
 * ones standing proud of the face under mushroom caps of snow. Behind the rim prisms rise into massifs and drop into
 * saddles, with snow on the broader heads, two thin spires and a lower one tower over everything, and the rock steps
 * down at its outer edge to a closed foot. Thin frozen falls pour from the saddles straight down slots in the face to
 * the lake, a few dark green streaks hang beside them, stubby prisms cluster at the foot of the rock, spruces stand in
 * clumps on the tops and a few small wooden huts sit on the flatter spots. Everything but the lake is outside the
 * arena box, so nobody can land on it, dig it or blow it up. The layers themselves stay with {@link SpleefPlatform};
 * invisible lights between them keep the lower ones readable.
 */
public final class SpleefBowl {

    private static final String SNOW = "snow_block";
    private static final String CAP_SHADE = "white_wool";
    private static final String LAKE = "packed_ice";
    private static final String SHORE = "blue_ice";
    private static final String FALL = "blue_ice";
    private static final String ANDESITE = "andesite";
    private static final String STONE = "stone";
    private static final String DARK = "polished_basalt";
    private static final String MOSS = "dark_prismarine";
    private static final String LOG = "spruce_log";
    private static final String LEAVES = "spruce_leaves[persistent=true]";
    private static final String PLANKS = "spruce_planks";
    private static final String STAIRS = "spruce_stairs";
    private static final String RIDGE = Blocks.slab("spruce_slab", false);
    private static final String LIGHT = "light[level=15]";

    /** How far the front stands inside the smallest circle round the square the arena keeps clear. */
    private static final int FRONT_IN = 3;
    /** The face line bulges by up to this many blocks either way over long stretches of the shore. */
    private static final double BULGE = 6.0;
    private static final int BULGE_SIZE = 17;
    /**
     * The face pushes in as fingers of rock about this many blocks apart, their tips rounded and the gaps between them
     * cut up to {@code FINGER} blocks back to a sharp edge.
     */
    private static final int FINGER_SIZE = 5;
    private static final double FINGER = 9.0;
    /**
     * Prisms stand about this many blocks apart round the bowl and this many apart outwards, each anywhere in its
     * cell, so from above they radiate from the lake.
     */
    private static final double PRISM_WIDTH = 4.0;
    private static final double PRISM_DEPTH = 7.0;
    /** A column closer than this to the border of its prism stands in the slot between two prisms. */
    private static final double SLOT_EDGE = 0.55;
    /**
     * A slot sinks this far under the lower of its two prisms, plus up to {@code SLOT_RANGE}; between two prisms
     * within {@code FRONT_DEPTH} of the face this share of the slots runs back from the lake as a crevice.
     */
    private static final int SLOT = 2;
    private static final int SLOT_RANGE = 4;
    /** The dark of a slot starts this many rows under its top, so from above the slots do not outline every prism. */
    private static final int SLOT_LIP = 2;
    private static final double FRONT_DEPTH = 5.0;
    private static final double CREVICE_SHARE = 0.4;
    /** A head drops this many rows towards its border, plus up to {@code ROUND_RANGE}, over this many blocks. */
    private static final int ROUND = 1;
    private static final int ROUND_RANGE = 2;
    private static final double ROUND_SPAN = 1.3;
    /**
     * A prism at the face stands this high over the lake plus up to {@code START_RANGE}; further back the prisms climb
     * this many blocks for every block of depth, plus up to {@code CLIMB_RANGE}.
     */
    private static final double START = 1.0;
    private static final double START_RANGE = 12.0;
    private static final double CLIMB = 3.5;
    private static final double CLIMB_RANGE = 4.0;
    /**
     * Every prism stands up to this much higher or lower than the climb puts it; within {@code SHORT_DEPTH} of the
     * face this share stands {@code SHORT} lower again, plus up to {@code SHORT_RANGE}.
     */
    private static final double OFFSET = 4.0;
    private static final double SHORT_DEPTH = 10.0;
    private static final double SHORT_SHARE = 0.35;
    private static final double SHORT = 6.0;
    private static final double SHORT_RANGE = 10.0;
    /**
     * The rim stands this high over the top layer plus up to {@code RIM_RANGE}; massifs rise up to {@code MASSIF} more,
     * heads of this size up to {@code BUMP} and the fingers run on over the tops as spines up to {@code SPINE} high.
     * Prisms within {@code TOPS} of the rim count as the tops.
     */
    private static final double RIM = 12.0;
    private static final double RIM_RANGE = 14.0;
    private static final double MASSIF = 36.0;
    private static final double BUMP = 7.0;
    private static final double SPINE = 5.0;
    private static final double TOPS = 4.0;
    /**
     * The rock ends this far past the front, wavering by up to {@code EDGE}, and over the last {@code FADE} blocks
     * steps down to its foot.
     */
    private static final int OUTER = 40;
    private static final double EDGE = 8.0;
    private static final double FADE = 12.0;
    /** Spires: turn from their direction in degrees, depth past the front, radius and height over the top layer. */
    private static final double SPIRE_DIRECTION = 205.0;
    private static final double[][] SPIRES = {{0.0, 15.0, 2.4, 61.0}, {10.0, 19.0, 1.5, 51.0}, {-9.0, 12.0, 2.0, 38.0}};
    /**
     * A spire's edge columns stop this much under its core, its head of this many rows is paler, and the rock round it
     * rises up to {@code SPIRE_FOOT} within {@code SPIRE_SPREAD}.
     */
    private static final double SPIRE_DROP = 3.0;
    private static final int SPIRE_HEAD = 4;
    private static final double SPIRE_FOOT = 6.0;
    private static final double SPIRE_SPREAD = 7.0;
    /**
     * Stubs of two by two stand on the shore in a grid this wide, up to {@code STUB_REACH} before the face where their
     * cluster noise passes {@code STUB_CUT}, this high over the lake plus up to {@code STUB_RANGE}.
     */
    private static final int STUB_GRID = 3;
    private static final double STUB_REACH = 5.0;
    private static final double STUB_CUT = 0.5;
    private static final int STUB = 3;
    private static final int STUB_RANGE = 3;
    /**
     * This share of the prisms that stand at least {@code CAP_CLEAR} under one behind them and have a head of at least
     * {@code CAP_CORE} columns carry a cap of snow, from {@code CAP_MIN} to {@code CAP_MAX} across the middle.
     */
    private static final double CAP_SHARE = 0.5;
    private static final int CAP_CLEAR = 3;
    private static final int CAP_CORE = 6;
    private static final double CAP_MIN = 2.0;
    private static final double CAP_MAX = 3.5;
    /** The middle of a head: its columns stand this far inside the border of their prism. */
    private static final double CORE_EDGE = 1.0;
    /**
     * Snow lies on whole heads in patches this wide over this share of the tops, plus up to {@code SADDLE_SNOW} in
     * the saddles.
     */
    private static final int SNOW_PATCH = 11;
    private static final double TOP_SNOW = 0.2;
    private static final double SADDLE_SNOW = 0.4;
    /**
     * One fall about every this many blocks round the front, give or take {@code FALL_SPREAD} of that, pouring down
     * the steepest climb within {@code SADDLE} blocks to either side; it may cut {@code FALL_CUT} blocks into the foot.
     */
    private static final double FALL_SPACING = 9.0;
    private static final double FALL_SPREAD = 0.6;
    private static final double SADDLE = 5.0;
    private static final int FALL_CUT = 3;
    /**
     * A fall steps a block back at most every {@code FALL_STEP} rows, plus up to {@code FALL_STEP_RANGE}, cutting its
     * slot into shallower rock; it pours from a notch this deep in the saddle.
     */
    private static final int FALL_STEP = 4;
    private static final int FALL_STEP_RANGE = 2;
    private static final int FALL_NOTCH = 2;
    /** Beside the slot a fall cuts, the rock stands at most this much over the ice. */
    private static final int GROOVE = 3;
    /**
     * One green streak every this many blocks round the front, this wide, and this tall plus up to
     * {@code STREAK_RANGE}.
     */
    private static final double STREAK_SPACING = 30.0;
    private static final double STREAK_WIDTH = 2.0;
    private static final int STREAK = 10;
    private static final int STREAK_RANGE = 15;
    /** The settling of a streak looks this far to either side for the ray furthest back. */
    private static final double SETTLE = 3.0;
    /** The dark ice at the foot of the rock reaches out this far, plus up to {@code SHORE_RANGE}. */
    private static final double SHORE_WIDTH = 2.0;
    private static final double SHORE_RANGE = 4.0;
    /** The open lake turns to the darker ice in broad patches where their noise passes this. */
    private static final int MOTTLE_SIZE = 9;
    private static final double MOTTLE = 0.72;
    /** Rock this low over the lake stays the darker stone; textures change in streaks this many rows tall. */
    private static final int FOOT = 4;
    private static final int STREAK_ROWS = 4;
    /** Spruces try a spot every this many cells; where the clump noise passes {@code CLUMP} this share takes one. */
    private static final int TREE_STEP = 4;
    private static final double CLUMP = 0.5;
    private static final double TREES = 0.75;
    private static final int[] SPRUCES = {7, 9, 8, 10, 6};
    /** How far a spruce's lowest boughs reach out from the trunk. */
    private static final int CROWN = 3;
    /** Directions of the huts, clockwise from east, and how far their walls stand from the middle. */
    private static final double[] HUTS = {35.0, 165.0, 285.0};
    private static final double[] HUT_TURNS = {0.0, 8.0, -8.0, 16.0, -16.0, 24.0, -24.0};
    private static final int HUT = 2;
    /** Tops this close in height count as flat enough for a spruce; a hut's stone footing evens out {@code HUT_FLAT}. */
    private static final int FLAT = 3;
    private static final int HUT_FLAT = 6;
    /**
     * Lights hang halfway between two layers but at least this far over the lower one, so the two cells a pickup needs
     * stay air, in a grid this wide.
     */
    private static final int LIGHT_CLEARANCE = 3;
    private static final int LIGHT_SPACING = 3;

    /** The sides first, then the corners. */
    private static final int[][] AROUND = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /**
     * {@code keep}: nothing but the lake comes within this many cells of the center on either axis, which is the
     * arena box and one cell more. {@code front}: the circle the face line wanders round.
     */
    private record Bowl(int cx, int cz, int keep, double front, int lake, int topY) {

        /** Distance from the center to the edge of the clear square in that direction. */
        double clear(double degrees) {
            double radians = Math.toRadians(degrees);
            return keep / Math.max(Math.abs(Math.cos(radians)), Math.abs(Math.sin(radians)));
        }

        boolean outsideKeep(int dx, int dz) {
            return Math.max(Math.abs(dx), Math.abs(dz)) >= keep;
        }

        /**
         * Noise round the bowl in [0, 1): sampled where the ray in that direction crosses the front, so it holds along
         * the whole ray and changes over about {@code size} blocks of the front.
         */
        double around(double degrees, int size, int salt) {
            double radians = Math.toRadians(degrees);
            return Texture.noise((int) Math.round(front * Math.cos(radians)), 64 * salt,
                    (int) Math.round(front * Math.sin(radians)), size);
        }

        double wave(double degrees, int size, int salt) {
            return 2 * around(degrees, size, salt) - 1;
        }

        /** How far past the front the rock ends in that direction. */
        double outer(double degrees) {
            return front + OUTER - EDGE * around(degrees, 9, 10);
        }
    }

    private record Spire(double x, double z, double r, double lift) {
    }

    /**
     * One prism of rock round its seed, in grid cell {@code u} round the bowl and {@code w} outwards: where it stands
     * and the height of its head.
     */
    private record Prism(int u, int w, double x, double z, double radius, boolean rock, boolean front, boolean level,
                         int head, int round, double tone) {

        double roll(int salt) {
            return SpleefBowl.roll(u, w, salt);
        }

        /** A fixed roll for the border between this prism and {@code other}, the same from either side. */
        double roll(Prism other, int salt) {
            return SpleefBowl.roll(u + other.u, w + other.w, salt + 7 * Math.abs(u - other.u) + Math.abs(w - other.w));
        }
    }

    private enum Kind {
        OUTSIDE, LAKE, ROCK, STUB, FALL, MOSS;

        boolean rock() {
            return ordinal() >= ROCK.ordinal();
        }
    }

    /** What stands on every cell of the grid, the center in the middle. */
    private static final class Field {
        private final int half;
        private final int size;
        private final Kind[] kind;
        private final int[] top;
        /** The prism a cell belongs to and how far it stands inside its border, for the rock and lake alike. */
        private final Prism[] prism;
        private final double[] edge;
        /** Whether snow lies on top. */
        private final boolean[] snowy;
        /** 0 in the open, 1 on the rounded edge of a head, 2 in a slot or a crevice. */
        private final byte[] shade;
        /** On the rim or a massif, where the climb has stopped. */
        private final boolean[] level;
        /** Part of a spire. */
        private final boolean[] spire;
        /** A fall's ice and a green streak run from {@code from} up to {@code upTo}. */
        private final int[] from;
        private final int[] upTo;

        Field(int half) {
            this.half = half;
            this.size = 2 * half + 1;
            this.kind = new Kind[size * size];
            this.top = new int[size * size];
            this.prism = new Prism[size * size];
            this.edge = new double[size * size];
            this.snowy = new boolean[size * size];
            this.shade = new byte[size * size];
            this.level = new boolean[size * size];
            this.spire = new boolean[size * size];
            this.from = new int[size * size];
            this.upTo = new int[size * size];
            Arrays.fill(kind, Kind.OUTSIDE);
        }

        boolean has(int dx, int dz) {
            return Math.abs(dx) <= half && Math.abs(dz) <= half;
        }

        int at(int dx, int dz) {
            return (dz + half) * size + dx + half;
        }

        Kind kind(int dx, int dz) {
            return has(dx, dz) ? kind[at(dx, dz)] : Kind.OUTSIDE;
        }
    }

    private SpleefBowl() {
    }

    public static Voxels build(SpleefSettings settings) {
        MinigameArenaSpec arena = settings.arena();
        SpleefPlatform platform = settings.platform();
        int cx = platform.centerX();
        int cz = platform.centerZ();
        int box = Math.max(Math.max(arena.maxX() - cx, cx - arena.minX()),
                Math.max(arena.maxZ() - cz, cz - arena.minZ()));
        int keep = box + 2;
        // the lake lies just under the fall line, so whoever lands on it is out
        Bowl bowl = new Bowl(cx, cz, keep, Math.ceil(keep * Math.sqrt(2.0)) - FRONT_IN,
                (int) Math.floor(settings.fallY()) - 1, platform.topY());
        List<Spire> spires = spires(bowl);
        int half = (int) Math.ceil(bowl.front()) + OUTER + 2;
        Field field = field(bowl, spires, half);
        int peak = Arrays.stream(field.top).max().orElseThrow();
        Voxels v = new Voxels(cx - half, bowl.lake(), cz - half, cx + half, peak + SPRUCES[3] + 1, cz + half);

        falls(bowl, field);
        streaks(bowl, field);
        snow(bowl, field, spires);
        lake(v, bowl, field);
        rock(v, bowl, field);
        caps(v, bowl, field);
        List<int[]> huts = huts(bowl, field);
        for (int[] hut : huts) {
            hut(v, bowl, field, hut[0], hut[1]);
        }
        spruces(v, bowl, field, huts, spires);
        lights(v, platform);
        return v;
    }

    private static List<Spire> spires(Bowl bowl) {
        List<Spire> spires = new ArrayList<>();
        for (double[] spire : SPIRES) {
            double radius = bowl.front() + spire[1];
            double radians = Math.toRadians(SPIRE_DIRECTION + spire[0]);
            spires.add(new Spire(bowl.cx() + 0.5 + radius * Math.cos(radians),
                    bowl.cz() + 0.5 + radius * Math.sin(radians), spire[2], spire[3]));
        }
        return spires;
    }

    /**
     * The height of every column. Each column belongs to the prism of the nearest seed: in front of the face line the
     * prisms are lake with stubs on it, behind it they are rock up to one head height, rounded towards their border,
     * with a slot along the border where two rock prisms meet.
     */
    private static Field field(Bowl bowl, List<Spire> spires, int half) {
        Field field = new Field(half - 1);
        Map<Long, Prism> prisms = new HashMap<>();
        for (int dz = -field.half; dz <= field.half; dz++) {
            for (int dx = -field.half; dx <= field.half; dx++) {
                int at = field.at(dx, dz);
                if (!bowl.outsideKeep(dx, dz)) {
                    field.kind[at] = Kind.LAKE;
                    continue;
                }
                double radius = Math.sqrt((double) dx * dx + dz * dz);
                double degrees = (Math.toDegrees(Math.atan2(dz, dx)) + 360.0) % 360.0;
                if (radius > bowl.outer(degrees)) {
                    continue;
                }
                // the nearest seed and the one after it, from the cells round this one
                int w0 = (int) Math.floor((radius - bowl.keep()) / PRISM_DEPTH);
                Prism nearest = null;
                Prism second = null;
                double first = Double.MAX_VALUE;
                double next = Double.MAX_VALUE;
                for (int w = Math.max(0, w0 - 2); w <= w0 + 2; w++) {
                    int around = around(bowl, w);
                    int u0 = (int) Math.floor(degrees / 360.0 * around);
                    for (int du = -2; du <= 2; du++) {
                        int u = Math.floorMod(u0 + du, around);
                        int ring = w;
                        Prism prism = prisms.computeIfAbsent((long) u << 32 | w,
                                key -> prism(bowl, spires, u, ring, around));
                        double distance = Math.hypot(dx - prism.x(), dz - prism.z());
                        if (distance < first) {
                            second = nearest;
                            next = first;
                            nearest = prism;
                            first = distance;
                        } else if (distance < next) {
                            second = prism;
                            next = distance;
                        }
                    }
                }
                double edge = (next - first) / 2;
                field.prism[at] = nearest;
                field.edge[at] = edge;
                if (!nearest.rock()) {
                    field.kind[at] = Kind.LAKE;
                    continue;
                }
                field.level[at] = nearest.level();
                if (edge < SLOT_EDGE && second.rock()) {
                    // a slot down to a lower prism belongs to the climb, not to the tops
                    field.level[at] = nearest.level() && second.level();
                    if (nearest.front() && second.front() && nearest.roll(second, 1) < CREVICE_SHARE) {
                        field.kind[at] = Kind.LAKE;
                        field.shade[at] = 2;
                        continue;
                    }
                    field.kind[at] = Kind.ROCK;
                    field.top[at] = Math.max(bowl.lake() + 1, Math.min(nearest.head(), second.head()) - SLOT
                            - (int) ((SLOT_RANGE + 1) * nearest.roll(second, 2)));
                    field.shade[at] = 2;
                    continue;
                }
                double fall = Math.max(0, 1 - (edge - SLOT_EDGE) / ROUND_SPAN);
                int drop = (int) Math.round(nearest.round() * fall * fall);
                field.kind[at] = Kind.ROCK;
                field.top[at] = Math.max(bowl.lake() + 1, nearest.head() - drop);
                field.shade[at] = (byte) (drop >= 2 ? 1 : 0);
            }
        }
        stubs(bowl, field);
        // a sliver of rock the slots and the clear square cut off goes back to the lake
        for (int at = 0; at < field.kind.length; at++) {
            int dx = at % field.size - field.half;
            int dz = at / field.size - field.half;
            int open = 0;
            for (int side = 0; side < 4; side++) {
                open += field.kind(dx + AROUND[side][0], dz + AROUND[side][1]) == Kind.LAKE ? 1 : 0;
            }
            if (field.kind[at] == Kind.ROCK && open >= 3) {
                field.kind[at] = Kind.LAKE;
                field.shade[at] = 2;
            }
        }
        spireColumns(bowl, field, spires);
        return field;
    }

    /** How many prisms stand round the bowl in ring {@code w} of the grid, so they keep their width further out. */
    private static int around(Bowl bowl, int w) {
        return (int) Math.round(2 * Math.PI * (bowl.keep() + (w + 0.5) * PRISM_DEPTH) / PRISM_WIDTH);
    }

    /** The prism of grid cell {@code u w}: its seed anywhere in the cell, and its head where the climb puts it. */
    private static Prism prism(Bowl bowl, List<Spire> spires, int u, int w, int around) {
        double degrees = (u + 0.1 + 0.8 * roll(u, w, 41)) * 360.0 / around;
        double radius = bowl.keep() + (w + 0.1 + 0.8 * roll(u, w, 42)) * PRISM_DEPTH;
        double x = radius * Math.cos(Math.toRadians(degrees));
        double z = radius * Math.sin(Math.toRadians(degrees));
        double behind = radius - face(bowl, degrees);
        double rim = rim(bowl, spires, bowl.cx() + (int) Math.round(x), bowl.cz() + (int) Math.round(z), degrees,
                radius);
        double rise = START + START_RANGE * bowl.around(degrees, 5, 5)
                + (CLIMB + CLIMB_RANGE * bowl.around(degrees, 7, 6)) * Math.max(0, behind)
                + OFFSET * (2 * roll(u, w, 43) - 1);
        if (behind < SHORT_DEPTH && roll(u, w, 44) < SHORT_SHARE) {
            rise -= SHORT + SHORT_RANGE * roll(u, w, 45);
        }
        return new Prism(u, w, x, z, radius, behind >= 0, behind < FRONT_DEPTH, rise >= rim - TOPS,
                bowl.lake() + (int) Math.max(STUB, Math.min(rise, rim)),
                ROUND + (int) ((ROUND_RANGE + 1) * roll(u, w, 46)), roll(u, w, 47));
    }

    /** Where the rock starts in that direction, never inside the clear square. */
    private static double face(Bowl bowl, double degrees) {
        return Math.max(bowl.clear(degrees) + 1, bowl.front() + BULGE * bowl.wave(degrees, BULGE_SIZE, 1)
                + FINGER * (gap(bowl, degrees) - 0.5));
    }

    /** 1 at the sharp back of the gap between two fingers, falling off to 0 at their rounded tips. */
    private static double gap(Bowl bowl, double degrees) {
        return 1 - Math.abs(bowl.wave(degrees, FINGER_SIZE, 2));
    }

    /**
     * How high the rock may stand over the lake round a spot: the rim, raised into massifs, heads and ridges, lifted
     * round the spires and dropping off over the outer edge.
     */
    private static double rim(Bowl bowl, List<Spire> spires, int x, int z, double degrees, double radius) {
        double rim = bowl.topY() - bowl.lake() + RIM + RIM_RANGE * Texture.noise(x, 20, z, 13)
                + MASSIF * Math.max(0, 2 * Texture.noise(x, 21, z, 19) - 1) + BUMP * Texture.noise(x, 22, z, 5)
                + SPINE * (1 - gap(bowl, degrees));
        for (Spire spire : spires) {
            double d = Math.hypot(x + 0.5 - spire.x(), z + 0.5 - spire.z());
            rim += SPIRE_FOOT * Math.max(0, 1 - d / SPIRE_SPREAD);
        }
        return rim * Math.clamp((bowl.outer(degrees) - radius) / FADE, 0, 1);
    }

    /** Stubby two by two prisms in clusters on the shore, close before the foot of the rock. */
    private static void stubs(Bowl bowl, Field field) {
        for (int gz = Math.floorDiv(-field.half, STUB_GRID); gz * STUB_GRID < field.half; gz++) {
            for (int gx = Math.floorDiv(-field.half, STUB_GRID); gx * STUB_GRID < field.half; gx++) {
                int ox = gx * STUB_GRID + (int) ((STUB_GRID - 1) * roll(gx, gz, 12));
                int oz = gz * STUB_GRID + (int) ((STUB_GRID - 1) * roll(gx, gz, 13));
                if (Texture.noise(bowl.cx() + ox, 14, bowl.cz() + oz, 4) < STUB_CUT || !shore(bowl, field, ox, oz)) {
                    continue;
                }
                int top = bowl.lake() + STUB + (int) ((STUB_RANGE + 1) * roll(gx, gz, 14));
                for (int corner = 0; corner < 4; corner++) {
                    int at = field.at(ox + (corner & 1), oz + (corner >> 1));
                    field.kind[at] = Kind.STUB;
                    // one corner a row lower, so the head is not a flat box
                    field.top[at] = top - (corner == (int) (4 * roll(gx, gz, 15)) ? 1 : 0);
                }
            }
        }
    }

    /** Whether the two by two from {@code ox oz} lies on open lake, close enough before the face. */
    private static boolean shore(Bowl bowl, Field field, int ox, int oz) {
        for (int corner = 0; corner < 4; corner++) {
            int dx = ox + (corner & 1);
            int dz = oz + (corner >> 1);
            if (!field.has(dx, dz) || !bowl.outsideKeep(dx, dz) || field.kind[field.at(dx, dz)] != Kind.LAKE
                    || field.shade[field.at(dx, dz)] != 0) {
                return false;
            }
            double degrees = (Math.toDegrees(Math.atan2(dz, dx)) + 360.0) % 360.0;
            if (Math.sqrt((double) dx * dx + dz * dz) < face(bowl, degrees) - STUB_REACH * bowl.around(degrees, 4, 13)) {
                return false;
            }
        }
        return true;
    }

    /** The spires: round shafts with rounded heads, standing over the rock round them. */
    private static void spireColumns(Bowl bowl, Field field, List<Spire> spires) {
        for (Spire spire : spires) {
            int reach = (int) Math.ceil(spire.r()) + 1;
            int sx = (int) Math.floor(spire.x()) - bowl.cx();
            int sz = (int) Math.floor(spire.z()) - bowl.cz();
            for (int dz = sz - reach; dz <= sz + reach; dz++) {
                for (int dx = sx - reach; dx <= sx + reach; dx++) {
                    double d = Math.hypot(bowl.cx() + dx + 0.5 - spire.x(), bowl.cz() + dz + 0.5 - spire.z());
                    if (d > spire.r() + 0.3 || !field.has(dx, dz) || !field.kind[field.at(dx, dz)].rock()) {
                        continue;
                    }
                    int at = field.at(dx, dz);
                    double t = d / spire.r();
                    field.top[at] = Math.max(field.top[at],
                            bowl.topY() + (int) Math.round(spire.lift() - SPIRE_DROP * t * t * t * t));
                    field.level[at] = true;
                    field.spire[at] = true;
                    field.shade[at] = 0;
                }
            }
        }
    }

    /**
     * Thin falls spaced unevenly round the bowl, each from a notch in a saddle straight down to the lake: where the
     * rock climbs too gently it cuts a slot, so the ice steps back a block only every few rows. A fall that would cut
     * more than {@code FALL_CUT} blocks into the foot of the rock is left out.
     */
    private static void falls(Bowl bowl, Field field) {
        int count = (int) Math.round(2 * Math.PI * bowl.front() / FALL_SPACING);
        double turn = 360.0 * roll(0, 0, 30);
        for (int i = 0; i < count; i++) {
            List<Integer> cells = steepest(bowl, field, i,
                    turn + (i + FALL_SPREAD * (roll(i, 0, 31) - 0.5)) * 360.0 / count);
            if (cells.isEmpty()) {
                continue;
            }
            int[] tops = steps(field, cells, i);
            int first = cut(bowl, tops);
            if (first > FALL_CUT) {
                continue;
            }
            for (int at = 0; at < first; at++) {
                field.kind[cells.get(at)] = Kind.LAKE;
                field.shade[cells.get(at)] = 2;
            }
            // each step shows its ice over the top of the step before it
            int from = bowl.lake();
            for (int at = first; at < tops.length; at++) {
                int cell = cells.get(at);
                field.kind[cell] = Kind.FALL;
                field.top[cell] = tops[at];
                field.from[cell] = from;
                field.upTo[cell] = tops[at];
                from = tops[at] + 1;
            }
            // where the fall cut into the rock, the columns beside it fall away towards it, so it shows from aside
            for (int at = first; at < tops.length; at++) {
                int cell = cells.get(at);
                int dx = cell % field.size - field.half;
                int dz = cell / field.size - field.half;
                for (int side = 0; side < 4; side++) {
                    int nx = dx + AROUND[side][0];
                    int nz = dz + AROUND[side][1];
                    if (field.kind(nx, nz) == Kind.ROCK) {
                        int next = field.at(nx, nz);
                        field.top[next] = Math.min(field.top[next], tops[at] + GROOVE);
                    }
                }
            }
        }
    }

    /**
     * The climb within {@link #SADDLE} blocks to either side that a fall pours down with the shallowest cut at its
     * foot, from the lowest saddle among those; empty where no climb reaches the tops.
     */
    private static List<Integer> steepest(Bowl bowl, Field field, int fall, double degrees) {
        double step = Math.toDegrees(0.5 / bowl.front());
        double reach = Math.toDegrees(SADDLE / bowl.front());
        List<Integer> best = List.of();
        int fewest = Integer.MAX_VALUE;
        int low = Integer.MAX_VALUE;
        for (double turn = -reach; turn <= reach; turn += step) {
            List<Integer> cells = ray(bowl, field, degrees + turn);
            if (cells.size() < 2) {
                continue;
            }
            int cut = cut(bowl, steps(field, cells, fall));
            int top = field.top[cells.getLast()];
            if (cut < fewest || cut == fewest && top < low) {
                best = cells;
                fewest = cut;
                low = top;
            }
        }
        return best;
    }

    /** The tops along a fall once it has cut its slot: each at least a few rows under the one behind it. */
    private static int[] steps(Field field, List<Integer> cells, int fall) {
        int[] tops = new int[cells.size()];
        int last = tops.length - 1;
        tops[last] = field.top[cells.get(last)] - FALL_NOTCH;
        for (int at = last - 1; at >= 0; at--) {
            tops[at] = Math.min(field.top[cells.get(at)],
                    tops[at + 1] - FALL_STEP - (int) ((FALL_STEP_RANGE + 1) * roll(fall, at, 33)));
        }
        return tops;
    }

    /** How many cells at the foot of a fall its slot cuts down to the lake. */
    private static int cut(Bowl bowl, int[] tops) {
        int first = 0;
        while (first < tops.length - 1 && tops[first] <= bowl.lake() + 1) {
            first++;
        }
        return first;
    }

    /**
     * The rock cells along a ray, joined side by side, from the first behind the lake up to the first on the tops:
     * the steps a fall pours down. Empty where rock of another kind cuts the climb short.
     */
    private static List<Integer> ray(Bowl bowl, Field field, double degrees) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        List<Integer> cells = new ArrayList<>();
        int lastX = 0;
        int lastZ = 0;
        for (double r = bowl.keep(); r < field.half; r += 0.25) {
            int dx = (int) Math.round(r * cos);
            int dz = (int) Math.round(r * sin);
            if (!cells.isEmpty() && dx == lastX && dz == lastZ) {
                continue;
            }
            Kind kind = field.kind(dx, dz);
            if (kind == Kind.LAKE || kind == Kind.STUB) {
                // still on the shore
                cells.clear();
                continue;
            }
            if (kind != Kind.ROCK || field.spire[field.at(dx, dz)]) {
                break;
            }
            if (!cells.isEmpty() && dx != lastX && dz != lastZ) {
                // a diagonal step goes round by a side cell, so the ice stays joined
                int side = field.at(dx, lastZ);
                if (field.kind[side] != Kind.ROCK) {
                    break;
                }
                cells.add(side);
            }
            int at = field.at(dx, dz);
            cells.add(at);
            lastX = dx;
            lastZ = dz;
            if (field.level[at]) {
                return cells;
            }
        }
        // the climb never reached the tops
        return List.of();
    }

    /** A few dark green streaks between the falls, two or three rays wide, on a ray set back. */
    private static void streaks(Bowl bowl, Field field) {
        int depth = bowl.topY() - bowl.lake();
        int count = (int) Math.round(2 * Math.PI * bowl.front() / STREAK_SPACING);
        double turn = 360.0 * roll(0, 1, 30) + 180.0 / count;
        double width = Math.toDegrees(STREAK_WIDTH / 2 / bowl.front());
        for (int i = 0; i < count; i++) {
            double degrees = settle(bowl, turn + (i + 0.4 * roll(i, 0, 32) - 0.2) * 360.0 / count);
            int from = bowl.lake() + 2 + (int) (depth * roll(i, 1, 32));
            int upTo = from + STREAK + (int) (STREAK_RANGE * roll(i, 2, 32));
            for (int dz = -field.half; dz <= field.half; dz++) {
                for (int dx = -field.half; dx <= field.half; dx++) {
                    int at = field.at(dx, dz);
                    double ray = (Math.toDegrees(Math.atan2(dz, dx)) + 360.0) % 360.0;
                    if (field.kind[at] == Kind.ROCK && !field.level[at] && apart(ray, degrees) <= width) {
                        // ragged ends
                        field.kind[at] = Kind.MOSS;
                        field.from[at] = from + (int) (4 * roll(dx, dz, 18));
                        field.upTo[at] = upTo - (int) (4 * roll(dx, dz, 19));
                    }
                }
            }
        }
    }

    /** The ray within reach whose face lies furthest back, in a gap between fingers. */
    private static double settle(Bowl bowl, double degrees) {
        double step = Math.toDegrees(0.5 / bowl.front());
        double reach = Math.toDegrees(SETTLE / bowl.front());
        double best = degrees;
        double back = Double.NEGATIVE_INFINITY;
        for (double turn = -reach; turn <= reach; turn += step) {
            double here = face(bowl, degrees + turn);
            if (here > back) {
                best = degrees + turn;
                back = here;
            }
        }
        return best;
    }

    /**
     * Snow over the middle of the broader heads on the tops, more of them in the saddles, and on the spire heads; the
     * edges and the slots stay bare.
     */
    private static void snow(Bowl bowl, Field field, List<Spire> spires) {
        for (int at = 0; at < field.kind.length; at++) {
            Prism prism = field.prism[at];
            if (field.kind[at] != Kind.ROCK || !field.level[at] || prism == null) {
                continue;
            }
            if (field.spire[at]) {
                int x = bowl.cx() + at % field.size - field.half;
                int z = bowl.cz() + at / field.size - field.half;
                field.snowy[at] = spires.stream().anyMatch(spire -> Math.hypot(x + 0.5 - spire.x(),
                        z + 0.5 - spire.z()) < 0.5 * spire.r());
                continue;
            }
            int x = bowl.cx() + (int) Math.round(prism.x());
            int z = bowl.cz() + (int) Math.round(prism.z());
            double share = TOP_SNOW + SADDLE_SNOW * (1 - Texture.noise(x, 20, z, 13));
            field.snowy[at] = field.shade[at] != 2 && Texture.noise(x, 31, z, SNOW_PATCH) < share;
        }
    }

    /** Pale ice in broad patches of a darker tone, with a ragged band of the darker ice hugging the foot of the rock. */
    private static void lake(Voxels v, Bowl bowl, Field field) {
        int band = (int) Math.ceil(SHORE_WIDTH + SHORE_RANGE + 1);
        for (int dz = -field.half; dz <= field.half; dz++) {
            for (int dx = -field.half; dx <= field.half; dx++) {
                if (field.kind[field.at(dx, dz)] != Kind.LAKE) {
                    continue;
                }
                int x = bowl.cx() + dx;
                int z = bowl.cz() + dz;
                double reach = SHORE_WIDTH + SHORE_RANGE * Texture.noise(x, 0, z, 4) + roll(x, z, 24);
                boolean shore = Texture.noise(x, 50, z, MOTTLE_SIZE) > MOTTLE;
                for (int oz = -band; oz <= band && !shore; oz++) {
                    for (int ox = -band; ox <= band && !shore; ox++) {
                        shore = field.kind(dx + ox, dz + oz).rock() && ox * ox + oz * oz <= reach * reach;
                    }
                }
                v.set(x, bowl.lake(), z, shore ? SHORE : LAKE);
            }
        }
    }

    /**
     * Every rock column from its top down to where its lowest neighbour's top hides it, so nobody in the bowl sees the
     * hollow inside, which a floor at lake level closes from below. Columns beside the lake and at the outer edge go
     * all the way down, so the rock stands on one foot all round; beside a fall a column goes down to the fall's ice,
     * so the ice never shows through the back.
     */
    private static void rock(Voxels v, Bowl bowl, Field field) {
        for (int dz = -field.half; dz <= field.half; dz++) {
            for (int dx = -field.half; dx <= field.half; dx++) {
                int at = field.at(dx, dz);
                Kind kind = field.kind[at];
                if (!kind.rock()) {
                    continue;
                }
                int top = field.top[at];
                int low = top;
                boolean open = false;
                int wet = top;
                // corners too: a slanting view slips between two blocks that only meet at an edge
                for (int[] side : AROUND) {
                    int nx = dx + side[0];
                    int nz = dz + side[1];
                    Kind beside = field.kind(nx, nz);
                    open |= beside == Kind.LAKE || beside == Kind.OUTSIDE;
                    if (beside == Kind.FALL) {
                        wet = Math.min(wet, field.from[field.at(nx, nz)]);
                    }
                    if (beside.rock()) {
                        low = Math.min(low, field.top[field.at(nx, nz)]);
                    }
                }
                int shell = open ? bowl.lake() : Math.max(bowl.lake(), Math.min(Math.min(low - 1, top), wet));
                int x = bowl.cx() + dx;
                int z = bowl.cz() + dz;
                Prism prism = field.prism[at];
                double tone = prism == null ? 0 : prism.tone();
                if (shell > bowl.lake()) {
                    v.set(x, bowl.lake(), z, STONE);
                }
                for (int y = shell; y <= top; y++) {
                    boolean wash = (kind == Kind.FALL || kind == Kind.MOSS)
                            && y >= field.from[at] && y <= field.upTo[at];
                    String block = wash ? kind == Kind.FALL ? FALL : MOSS
                            : field.spire[at] && y > top - SPIRE_HEAD ? ANDESITE
                            : rock(x, y, z, y > top - SLOT_LIP ? Math.min(field.shade[at], 1) : field.shade[at], tone,
                            bowl.lake());
                    v.set(x, y, z, y == top && field.snowy[at] ? SNOW : block);
                }
            }
        }
    }

    /**
     * Neutral grey rock in tall streaks a few blocks wide: each prism leans to the paler andesite or to stone, the foot
     * of the rock and the rounded edges of the heads keep to stone, and the slots and crevices are dark.
     */
    private static String rock(int x, int y, int z, int shade, double tone, int lake) {
        int streak = Math.floorDiv(y, STREAK_ROWS);
        if (shade == 2) {
            return DARK;
        }
        if (shade == 1 || y < lake + FOOT) {
            return Texture.mix(x, streak, z, 2, STONE, STONE, ANDESITE);
        }
        return tone < 0.5 ? Texture.mix(x, streak, z, 2, ANDESITE, ANDESITE, STONE)
                : Texture.mix(x, streak, z, 2, STONE, ANDESITE);
    }

    /**
     * Mushroom caps of snow on the prisms that stand clear of the rock behind them: a round disc over the middle of
     * the head, narrowing upwards, hanging a block past the head with a stepped, shaded underside.
     */
    private static void caps(Voxels v, Bowl bowl, Field field) {
        Map<Prism, List<Integer>> cores = new LinkedHashMap<>();
        Map<Prism, Integer> behind = new HashMap<>();
        for (int at = 0; at < field.kind.length; at++) {
            Prism prism = field.prism[at];
            if (field.kind[at] != Kind.ROCK || field.spire[at] || prism == null) {
                continue;
            }
            if (field.edge[at] >= CORE_EDGE && field.shade[at] == 0) {
                cores.computeIfAbsent(prism, key -> new ArrayList<>()).add(at);
            }
            int dx = at % field.size - field.half;
            int dz = at / field.size - field.half;
            for (int side = 0; side < 4; side++) {
                int nx = dx + AROUND[side][0];
                int nz = dz + AROUND[side][1];
                Prism next = field.has(nx, nz) ? field.prism[field.at(nx, nz)] : null;
                if (next != null && next != prism && next.rock() && next.radius() > prism.radius()) {
                    behind.merge(prism, next.head(), Math::max);
                }
            }
        }
        cores.forEach((prism, core) -> {
            if (prism.level() || core.size() < CAP_CORE || prism.roll(50) >= CAP_SHARE
                    || behind.getOrDefault(prism, 0) < prism.head() + CAP_CLEAR) {
                return;
            }
            double mx = core.stream().mapToDouble(at -> at % field.size - field.half).average().orElseThrow();
            double mz = core.stream().mapToDouble(at -> at / field.size - field.half).average().orElseThrow();
            int base = core.stream().mapToInt(at -> field.top[at]).max().orElseThrow();
            double r = Math.clamp(Math.sqrt(core.size() / Math.PI) + 1.0, CAP_MIN, CAP_MAX);
            // a cap never reaches over a fall or the clear square, so it never falls apart round a hole
            for (int dz = (int) Math.floor(mz - r - 1); dz <= Math.ceil(mz + r + 1); dz++) {
                for (int dx = (int) Math.floor(mx - r - 1); dx <= Math.ceil(mx + r + 1); dx++) {
                    if (Math.hypot(dx - mx, dz - mz) <= r + 0.5
                            && (!bowl.outsideKeep(dx, dz) || field.kind(dx, dz) == Kind.FALL)) {
                        return;
                    }
                }
            }
            for (int dz = (int) Math.floor(mz - r - 1); dz <= Math.ceil(mz + r + 1); dz++) {
                for (int dx = (int) Math.floor(mx - r - 1); dx <= Math.ceil(mx + r + 1); dx++) {
                    double d = Math.hypot(dx - mx, dz - mz);
                    int x = bowl.cx() + dx;
                    int z = bowl.cz() + dz;
                    int top = field.kind(dx, dz).rock() ? field.top[field.at(dx, dz)] : bowl.lake();
                    // from the top down, so the underside only hangs under snow of this cap
                    for (int y = base + 2; y >= base - 1; y--) {
                        double reach = switch (y - base) {
                            case -1 -> Texture.noise(x, y, z, 2) < 0.5 ? r + 0.5 : -1;
                            case 0 -> r + 0.5;
                            case 1 -> r;
                            default -> r - 1.0;
                        };
                        if (d > reach || !(v.isAir(x, y, z) || y == base && top == base)
                                || y < base && !v.get(x, base, z).endsWith(CAP_SHADE) && !v.get(x, base, z).endsWith(SNOW)) {
                            continue;
                        }
                        v.set(x, y, z, y > base ? SNOW : Texture.mix(x, y, z, 2, CAP_SHADE, CAP_SHADE, SNOW));
                    }
                }
            }
        });
    }

    /**
     * A flat enough spot on the tops near each hut direction, searched outwards and then a little to either side;
     * where there is none, no hut.
     */
    private static List<int[]> huts(Bowl bowl, Field field) {
        List<int[]> huts = new ArrayList<>();
        for (double degrees : HUTS) {
            search:
            for (double turn : HUT_TURNS) {
                for (int out = 10; out < OUTER - FADE; out++) {
                    double radians = Math.toRadians(degrees + turn);
                    int ox = (int) Math.round((bowl.front() + out) * Math.cos(radians));
                    int oz = (int) Math.round((bowl.front() + out) * Math.sin(radians));
                    if (flat(field, ox, oz, HUT + 1, HUT_FLAT)) {
                        huts.add(new int[]{ox, oz});
                        break search;
                    }
                }
            }
        }
        return huts;
    }

    /** Whether the tops within {@code reach} of a cell are rim or massif within {@code flat} of its top. */
    private static boolean flat(Field field, int ox, int oz, int reach, int flat) {
        if (!field.has(ox - reach, oz - reach) || !field.has(ox + reach, oz + reach)) {
            return false;
        }
        int top = field.top[field.at(ox, oz)];
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int at = field.at(ox + dx, oz + dz);
                if (field.kind[at] != Kind.ROCK || !field.level[at] || field.spire[at]
                        || Math.abs(field.top[at] - top) > flat) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A small spruce hut with a gable roof on a footing of stone, its door towards the lake. */
    private static void hut(Voxels v, Bowl bowl, Field field, int ox, int oz) {
        int x0 = bowl.cx() + ox;
        int z0 = bowl.cz() + oz;
        int base = 0;
        for (int dz = -HUT; dz <= HUT; dz++) {
            for (int dx = -HUT; dx <= HUT; dx++) {
                base = Math.max(base, field.top[field.at(ox + dx, oz + dz)] + 1);
            }
        }
        for (int dz = -HUT; dz <= HUT; dz++) {
            for (int dx = -HUT; dx <= HUT; dx++) {
                int ground = field.top[field.at(ox + dx, oz + dz)] + 1;
                v.fill(x0 + dx, ground, z0 + dz, x0 + dx, base - 1, z0 + dz, STONE);
            }
        }
        // the door faces the lake along whichever axis points at it more
        boolean alongX = Math.abs(ox) >= Math.abs(oz);
        int doorX = alongX ? -Integer.signum(ox) * HUT : 0;
        int doorZ = alongX ? 0 : -Integer.signum(oz) * HUT;
        for (int dz = -HUT; dz <= HUT; dz++) {
            for (int dx = -HUT; dx <= HUT; dx++) {
                boolean corner = Math.abs(dx) == HUT && Math.abs(dz) == HUT;
                boolean wall = Math.abs(dx) == HUT || Math.abs(dz) == HUT;
                for (int y = base; y < base + 3 && wall; y++) {
                    if (dx == doorX && dz == doorZ && y < base + 2) {
                        continue;
                    }
                    v.set(x0 + dx, y, z0 + dz, corner ? LOG : PLANKS);
                }
            }
        }
        // the ridge runs along x, the gable ends close the roof under it
        for (int step = 0; step <= HUT; step++) {
            int y = base + 3 + step;
            for (int dx = -HUT - 1; dx <= HUT + 1; dx++) {
                v.set(x0 + dx, y, z0 - HUT - 1 + step, Blocks.stairs(STAIRS, Facing.SOUTH, false));
                v.set(x0 + dx, y, z0 + HUT + 1 - step, Blocks.stairs(STAIRS, Facing.NORTH, false));
            }
            for (int dz = -HUT + step; dz <= HUT - step; dz++) {
                v.set(x0 - HUT, y, z0 + dz, PLANKS);
                v.set(x0 + HUT, y, z0 + dz, PLANKS);
            }
        }
        v.fill(x0 - HUT - 1, base + 4 + HUT, z0, x0 + HUT + 1, base + 4 + HUT, z0, RIDGE);
    }

    /** Spruces of different sizes in clumps on the flatter tops, never on a single column or a spire. */
    private static void spruces(Voxels v, Bowl bowl, Field field, List<int[]> huts, List<Spire> spires) {
        for (int dz = -field.half; dz <= field.half; dz += TREE_STEP) {
            for (int dx = -field.half; dx <= field.half; dx += TREE_STEP) {
                int tx = dx + (int) (TREE_STEP * roll(dx, dz, 8));
                int tz = dz + (int) (TREE_STEP * roll(dx, dz, 9));
                int x = bowl.cx() + tx;
                int z = bowl.cz() + tz;
                if (Texture.noise(x, 40, z, 11) < CLUMP || roll(tx, tz, 11) >= TREES || !flat(field, tx, tz, 1, FLAT)
                        || huts.stream().anyMatch(hut ->
                        Math.max(Math.abs(hut[0] - tx), Math.abs(hut[1] - tz)) <= HUT + CROWN + 1)
                        || spires.stream().anyMatch(spire ->
                        Math.hypot(x + 0.5 - spire.x(), z + 0.5 - spire.z()) <= spire.r() + CROWN)) {
                    continue;
                }
                int height = SPRUCES[(int) (SPRUCES.length * roll(tx, tz, 10))];
                spruce(v, bowl, x, field.top[field.at(tx, tz)] + 1, z, height);
            }
        }
    }

    /** A spruce whose crown would reach over the arena box is left out: a tight arena brings the wall close. */
    private static void spruce(Voxels v, Bowl bowl, int x, int y, int z, int height) {
        if (Math.max(Math.abs(x - bowl.cx()), Math.abs(z - bowl.cz())) < bowl.keep() + CROWN) {
            return;
        }
        v.fill(x, y, z, x, y + height - 2, z, LOG);
        // a cone of boughs from the tip down, every other layer drawn in by one
        for (int up = 2; up <= height; up++) {
            int fromTip = height - up;
            int cone = (int) Math.round(fromTip * (double) CROWN / (height - 2));
            boughs(v, x, y + up, z, Math.max(0, cone - (fromTip % 2 == 0 ? 1 : 0)));
        }
    }

    /** A rounded square of leaves that leaves the trunk and the rock as they are. */
    private static void boughs(Voxels v, int x, int y, int z, int spread) {
        for (int dx = -spread; dx <= spread; dx++) {
            for (int dz = -spread; dz <= spread; dz++) {
                if ((spread < 2 || Math.abs(dx) + Math.abs(dz) < 2 * spread) && v.isAir(x + dx, y, z + dz)) {
                    v.set(x + dx, y, z + dz, LEAVES);
                }
            }
        }
    }

    /**
     * A grid of invisible lights over every layer but the top one, halfway up to the next so floor and ceiling get
     * the same light, and high enough that the two cells a pickup needs over the floor stay air: the middle of the
     * lower layers is dark otherwise.
     */
    private static void lights(Voxels v, SpleefPlatform platform) {
        int reach = platform.radius() - 1;
        for (int layer = 0; layer + 1 < platform.layers(); layer++) {
            int y = platform.bottomY() + layer * platform.layerGap()
                    + Math.max(LIGHT_CLEARANCE, platform.layerGap() / 2);
            if (y >= platform.bottomY() + (layer + 1) * platform.layerGap()) {
                continue;
            }
            for (int dz = -reach / LIGHT_SPACING * LIGHT_SPACING; dz <= reach; dz += LIGHT_SPACING) {
                for (int dx = -reach / LIGHT_SPACING * LIGHT_SPACING; dx <= reach; dx += LIGHT_SPACING) {
                    if (dx * dx + dz * dz <= reach * reach) {
                        v.set(platform.centerX() + dx, y, platform.centerZ() + dz, LIGHT);
                    }
                }
            }
        }
    }

    /** A fixed roll in [0, 1) for {@code a} and {@code b}; {@code salt} keeps different uses of one pair apart. */
    private static double roll(int a, int b, int salt) {
        return Texture.noise(a, b, salt, 1);
    }

    /** Degrees between two directions, the short way round. */
    private static double apart(double a, double b) {
        double turned = ((a - b) % 360.0 + 360.0) % 360.0;
        return Math.min(turned, 360.0 - turned);
    }
}
