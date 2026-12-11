package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Mini Skywars stand-in, crystal isles: slabs of a desert geode adrift over the void. Eight 7x7 player islands on
 * a ring of radius 28, four 5x5 satellites at radius 16 on the axes and a 15x15 heart with a two level crystal
 * forge: the ground holds four tier 2 chests at the feet of four shards that lean out of its corners, the upper
 * platform (+4) the enchanting table in a pavilion of eight bookshelves, and the tier 3 supply chest hangs from
 * the pavilion roof above the table. Every island is a sandstone crust over a clay body that darkens towards its
 * keel, where an amethyst root breaks out, with a crystal cluster on its outer corner. Edge to edge it is 7.8 from
 * an island to its satellite, 6 from there to the heart and 13 or 14 to the two neighbouring islands, and nothing
 * stands in those lanes. Outside the border smaller isles of the same rock drift at three heights. One island is
 * drawn and then mirrored and turned, so all eight see the same map.
 *
 * <p>A spawn is a glass cage the game removes at GO: the four blocks beside the player at feet and head height
 * and the one overhead. The n-th {@code chest} marker is the n-th spawn's chest, and chest and enchant markers
 * name the block itself. The height cap is {@link #GROUND} + 18 and the world border is centred on 0.5, 0.5.
 */
public final class SkywarsCrystalIsles {

    public static final String ID = "mini_skywars";
    public static final String TEMPLATE = "mini_skywars_arena";

    /** Walking level of every island; their surface is the block below. */
    static final int GROUND = 64;
    /** Walking level of the forge's upper platform. */
    static final int UPPER = GROUND + 4;
    private static final int SURFACE = GROUND - 1;
    /** Highest block a player may place, and the tip of the forge's spire. */
    private static final int CAP = GROUND + 18;
    /** Half width of the boundary box. The drifting isles lie beyond it and the world border, where nobody builds. */
    private static final int BORDER = 48;
    private static final int EDGE = 84;
    /** Middle of the player island that is drawn, and the satellite's distance along its axis. */
    private static final int ISLAND_X = 26;
    private static final int ISLAND_Z = 10;
    private static final int SATELLITE = 16;
    private static final int CENTER_HALF = 7;
    private static final int PLATFORM_HALF = 3;

    /** Walking floors; sand drifts into them wherever the rock below holds it. */
    private static final String TOP = "smooth_sandstone";
    private static final String SAND = "sand";
    /** The crust round every top, its layered side showing over the edge. */
    private static final String RIM = "sandstone";
    private static final String CUT = "cut_sandstone";
    private static final String CARVED = "chiseled_sandstone";
    /** Clay trim of the forge. */
    private static final String TRIM = "polished_granite";
    private static final String AMETHYST = "amethyst_block";
    private static final String GLOW = "shroomlight";
    private static final String CRYSTAL = "amethyst_cluster[facing=up]";
    private static final String HANGING_CRYSTAL = "amethyst_cluster[facing=down]";
    /** Island rock under the crust, and towards the keel. */
    private static final String[] CLAY = {"terracotta", "granite"};
    private static final String[] KEEL = {"dripstone_block", "dripstone_block", "granite"};

    private static final Crystal ISLAND_SPIRE = new Crystal(Section.SQUARE, 5, 10, 1, 1, 2);
    private static final Crystal ISLAND_SHOOT_OUT = new Crystal(Section.COLUMN, 5, 5, 1, 0, 2);
    private static final Crystal ISLAND_SHOOT_SIDE = new Crystal(Section.COLUMN, 4, 4, 0, 1, 2);
    /** Upright: leaning out it would shorten the gap to the player islands. */
    private static final Crystal SATELLITE_SHOOT = new Crystal(Section.COLUMN, 3, 3, 0, 0, 1);
    private static final Crystal CORNER_SHARD = new Crystal(Section.SQUARE, 6, 11, 1, 1, 2);
    /** On the pavilion roof, its tip right at the height cap. */
    private static final Crystal SPIRE = new Crystal(Section.PLUS, 4, CAP - UPPER - 5, 0, 0, 1);
    private static final Crystal ISLE_SPIRE = new Crystal(Section.SQUARE, 4, 8, 1, 0, 2);
    private static final Crystal ISLE_SHOOT = new Crystal(Section.COLUMN, 3, 4, 0, 1, 2);
    private static final Crystal ISLE_DRUSE = new Crystal(Section.SQUARE, 3, 6, 0, 0, 1);

    /** In spawn order: two players face each other, four sit a quarter turn apart. */
    private static final List<Pose> SEATS = List.of(
            new Pose(false, 0), new Pose(false, 2), new Pose(false, 1), new Pose(false, 3),
            new Pose(true, 0), new Pose(true, 2), new Pose(true, 1), new Pose(true, 3));
    private static final List<Pose> QUARTERS = SEATS.subList(0, 4);
    private static final Pose SAME = SEATS.get(0);

    private SkywarsCrystalIsles() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, 50, -EDGE, EDGE, 90, EDGE);
        List<Marker> markers = new ArrayList<>();
        SEATS.forEach(pose -> playerIsland(v, pose, markers));
        QUARTERS.forEach(pose -> satellite(v, pose, markers));
        centerIsland(v);
        QUARTERS.forEach(pose -> centerCorner(v, pose, markers));
        forge(v, markers);
        SEATS.forEach(pose -> drift(v, pose));
        // sand only lies on rock, so the drifts keep off overhanging rims and the forge's deck
        v.retexture(TOP, (x, y, z) -> v.isAir(x, y - 1, z) ? TOP
                : Texture.mix(outer(x, z), y, inner(x, z), 3, TOP, TOP, SAND));
        // ten under the deepest keel, still above the boundary floor that would otherwise hold a faller
        markers.add(Marker.at("fall", 0.5, GROUND - 20, 0.5));
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, GROUND, 7.5, 180.0f, 0.0f,
                -BORDER, 40, -BORDER, BORDER, 160, BORDER);
        return new GreyboxMap(ID, "Mini Skywars", arena, v, markers);
    }

    private static void playerIsland(Voxels v, Pose pose, List<Marker> markers) {
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                if (top(i, j)) {
                    pose.set(v, ISLAND_X + i, SURFACE, ISLAND_Z + j, slice(i, j));
                }
            }
        }
        rock(v, pose, ISLAND_X, SURFACE, ISLAND_Z, 3.6, 4, 1);
        for (Facing side : Facing.values()) {
            int x = ISLAND_X + side.dx();
            int z = ISLAND_Z + side.dz();
            pose.set(v, x, GROUND, z, "glass");
            pose.set(v, x, GROUND + 1, z, "glass");
        }
        pose.set(v, ISLAND_X, GROUND + 2, ISLAND_Z, "purple_stained_glass");

        pose.set(v, ISLAND_X + 2, GROUND, ISLAND_Z, Blocks.chest(pose.face(Facing.WEST)));
        // the crystals and the lamp take the outer corners, out of the way of every bridge
        ISLAND_SPIRE.grow(v, pose, ISLAND_X + 2, GROUND, ISLAND_Z + 2);
        ISLAND_SHOOT_OUT.grow(v, pose, ISLAND_X + 3, GROUND, ISLAND_Z + 1);
        ISLAND_SHOOT_SIDE.grow(v, pose, ISLAND_X + 1, GROUND, ISLAND_Z + 3);
        pose.set(v, ISLAND_X + 2, GROUND, ISLAND_Z - 2, "sandstone_wall");
        pose.set(v, ISLAND_X + 2, GROUND + 1, ISLAND_Z - 2, "lantern");

        double x = pose.x(ISLAND_X, ISLAND_Z) + 0.5;
        double z = pose.z(ISLAND_X, ISLAND_Z) + 0.5;
        markers.add(new Marker("spawn", x, GROUND, z, yawToward(x, z, 0.5, 0.5)));
        markers.add(pose.block("chest", ISLAND_X + 2, GROUND, ISLAND_Z));
    }

    /** The 7x7 top without its corners; the corner facing the satellite is bevelled once more to hold the gap. */
    private static boolean top(int i, int j) {
        return Math.abs(i) <= 3 && Math.abs(j) <= 3 && Math.abs(i) + Math.abs(j) < 6 && i + j != -5;
    }

    /** Crust where the top ends, sand floor inside it and a carved stone under the spawn. */
    private static String slice(int i, int j) {
        if (!(top(i - 1, j) && top(i + 1, j) && top(i, j - 1) && top(i, j + 1))) {
            return RIM;
        }
        return i == 0 && j == 0 ? CARVED : TOP;
    }

    /**
     * Rock hanging under the top at y round (x, z): {@code depth} deep in the middle and thinning out to nothing
     * at {@code radius}, ragged in between, so every layer lies inside the one above it. Its crust is thickest at
     * the rim, it darkens downwards and an amethyst root breaks out under the keel.
     */
    private static void rock(Voxels v, Pose pose, int x, int y, int z, double radius, int depth, int root) {
        int keel = y - depth;
        int reach = (int) radius;
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                if (v.isAir(pose.x(x + i, z + j), y, pose.z(x + i, z + j))) {
                    continue;
                }
                double fall = 1.0 - (i * i + j * j) / (radius * radius);
                int hang = (int) Math.ceil(depth * fall - 0.9 * noise(x + i, 0, z + j, 3));
                // the crust runs deeper towards the rim, so the sides read as a sandstone cliff over a clay belly
                int crust = y - 1 - (int) (2.0 * noise(x + i, 1, z + j, 3) + 1.5 * (1.0 - fall));
                for (int k = y - Math.min(hang, depth); k < y; k++) {
                    pose.set(v, x + i, k, z + j, earth(x + i, k, z + j, crust, keel + depth / 3));
                }
            }
        }
        root(v, pose, x, keel - 1, z, root);
    }

    /** Amethyst breaking out under a keel at y: a block per {@code length}, clusters round its tip and below it. */
    private static void root(Voxels v, Pose pose, int x, int y, int z, int length) {
        int tip = y - length + 1;
        for (int k = tip; k <= y; k++) {
            pose.set(v, x, k, z, AMETHYST);
        }
        pose.set(v, x, tip - 1, z, HANGING_CRYSTAL);
        for (Facing side : Facing.values()) {
            pose.set(v, x + side.dx(), tip, z + side.dz(), "amethyst_cluster[facing=" + pose.face(side).id() + "]");
        }
    }

    /**
     * The rock of an island body at y: sandstone crust down to {@code crust}, clay under it and dark rock at and
     * below {@code base}, textured the same on every island.
     */
    private static String earth(int x, int y, int z, int crust, int base) {
        if (y >= crust) {
            return RIM;
        }
        return Texture.mix(outer(x, z), y, inner(x, z), 3, y > base ? CLAY : KEEL);
    }

    private static double noise(int x, int y, int z, int size) {
        return Texture.noise(outer(x, z), y, inner(x, z), size);
    }

    /**
     * Coordinates that every turn and mirror of the map shares, so textures and ragged shapes repeat with the
     * islands, and a shape drawn across a mirror line comes out the same from both of its copies.
     */
    private static int outer(int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z));
    }

    private static int inner(int x, int z) {
        return Math.min(Math.abs(x), Math.abs(z));
    }

    private static void satellite(Voxels v, Pose pose, List<Marker> markers) {
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if (i * i + j * j <= 6) {
                    pose.set(v, SATELLITE + i, SURFACE, j, Math.max(Math.abs(i), Math.abs(j)) == 2 ? RIM : TOP);
                }
            }
        }
        rock(v, pose, SATELLITE, SURFACE, 0, 2.5, 3, 1);
        pose.set(v, SATELLITE, GROUND, 0, Blocks.chest(pose.face(Facing.WEST)));
        SATELLITE_SHOOT.grow(v, pose, SATELLITE + 2, GROUND, 0);
        markers.add(pose.block("chest_satellite", SATELLITE, GROUND, 0));
    }

    private static void centerIsland(Voxels v) {
        for (int x = -CENTER_HALF; x <= CENTER_HALF; x++) {
            for (int z = -CENTER_HALF; z <= CENTER_HALF; z++) {
                if (Math.abs(x) + Math.abs(z) <= 12) {
                    v.set(x, SURFACE, z, floor(Math.abs(x), Math.abs(z)));
                }
            }
        }
        rock(v, SAME, 0, SURFACE, 0, 9.0, 7, 2);
        for (Pose pose : QUARTERS) {
            int keel = SURFACE - 1;
            while (!v.isAir(pose.x(4, 0), keel - 1, pose.z(4, 0))) {
                keel--;
            }
            pose.set(v, 4, keel - 1, 0, HANGING_CRYSTAL);
        }
    }

    /**
     * Surface of the heart by distance from the middle lines: a crust with a carved landing on each axis where the
     * satellites' bridges arrive, and a clay frame round the forge with a path out to each tier 2 chest.
     */
    private static String floor(int a, int b) {
        int ring = Math.max(a, b);
        if (ring == CENTER_HALF && Math.min(a, b) <= 1) {
            return CARVED;
        }
        if (ring == CENTER_HALF || a + b == 12) {
            return RIM;
        }
        if (ring == 4 || a == b && ring > 4) {
            return TRIM;
        }
        return TOP;
    }

    /** A tier 2 chest in each corner of the heart, at the foot of a shard leaning out over the void. */
    private static void centerCorner(Voxels v, Pose pose, List<Marker> markers) {
        pose.set(v, 5, GROUND, 5, Blocks.chest(pose.face(Facing.NORTH)));
        CORNER_SHARD.grow(v, pose, 6, GROUND, 6);
        markers.add(pose.block("chest_t2", 5, GROUND, 5));
    }

    /**
     * The landmark: a glowing core and four pylons carry the upper platform, one stair flight climbs to it from
     * each side, and four pillars hold the pavilion roof, from which the supply chest hangs and on which a
     * crystal druse stands.
     */
    private static void forge(Voxels v, List<Marker> markers) {
        v.set(0, GROUND, 0, AMETHYST);
        v.set(0, GROUND + 1, 0, GLOW);
        v.set(0, GROUND + 2, 0, AMETHYST);
        for (int x = -PLATFORM_HALF; x <= PLATFORM_HALF; x++) {
            for (int z = -PLATFORM_HALF; z <= PLATFORM_HALF; z++) {
                v.set(x, UPPER - 1, z, deck(Math.abs(x), Math.abs(z)));
            }
        }
        for (Pose pose : QUARTERS) {
            pose.column(v, PLATFORM_HALF, PLATFORM_HALF, GROUND, UPPER - 2, CUT);
            stairs(v, pose);
            pose.column(v, 2, 2, UPPER, UPPER + 2, CUT);
            pose.set(v, 2, UPPER + 3, 2, CARVED);
            // eaves round the roof
            String eave = Blocks.stairs("granite_stairs", pose.face(Facing.NORTH), true);
            for (int x = -2; x <= 2; x++) {
                pose.set(v, x, UPPER + 4, PLATFORM_HALF, eave);
            }
            pose.set(v, PLATFORM_HALF, UPPER + 4, PLATFORM_HALF, TRIM);
            // a lamp over each doorway of the pavilion
            pose.set(v, 2, UPPER + 3, 0, Blocks.hanging("lantern"));
            pose.set(v, 1, UPPER + 5, 1, CRYSTAL);
        }
        // two blocks from the table with air between, so all eight count
        SEATS.forEach(pose -> pose.set(v, 2, UPPER, 1, "bookshelf"));
        v.set(0, UPPER, 0, "enchanting_table");

        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                v.set(x, UPPER + 4, z, Math.max(Math.abs(x), Math.abs(z)) == 2 ? TRIM : AMETHYST);
            }
        }
        v.set(0, UPPER + 2, 0, Blocks.chest(Facing.SOUTH));
        v.set(0, UPPER + 3, 0, "iron_chain");
        SPIRE.grow(v, SAME, 0, UPPER + 5, 0);
        markers.add(Marker.at("chest_t3", 0.5, UPPER + 2.0, 0.5));
        markers.add(Marker.at("enchant", 0.5, UPPER, 0.5));
    }

    private static String deck(int a, int b) {
        if (a == 0 && b == 0) {
            return AMETHYST;
        }
        return Math.max(a, b) == PLATFORM_HALF ? TRIM : TOP;
    }

    /** Three wide, four steps from the ground to the platform's edge, climbing towards the middle. */
    private static void stairs(Voxels v, Pose pose) {
        String step = Blocks.stairs("smooth_sandstone_stairs", pose.face(Facing.NORTH), false);
        for (int x = -1; x <= 1; x++) {
            for (int rise = 0; rise < 4; rise++) {
                int z = PLATFORM_HALF + 3 - rise;
                if (z > PLATFORM_HALF) {
                    for (int y = GROUND; y < GROUND + rise; y++) {
                        pose.set(v, x, y, z, CUT);
                    }
                }
                pose.set(v, x, GROUND + rise, z, step);
            }
        }
    }

    /**
     * Outside the border, isles of the islands' rock crowned with crystals: a broad one a little below the play
     * level behind every player island, a high one over every corner and a middle one beyond every satellite.
     * Drawn with every island, so the corner and satellite isles come out of two copies each.
     */
    private static void drift(Voxels v, Pose pose) {
        isle(v, pose, 62, 24, 60, 8, 7);
        ISLE_SPIRE.grow(v, pose, 63, 61, 25);
        ISLE_SHOOT.grow(v, pose, 61, 61, 27);
        isle(v, pose, 58, 58, 76, 5, 6);
        // on the corner's mirror line, so its two copies coincide
        ISLE_DRUSE.grow(v, pose, 58, 77, 58);
        isle(v, pose, 74, 0, 68, 6, 6);
        ISLE_SHOOT.grow(v, pose, 75, 69, 2);
    }

    /** A floating isle with its top at y round (x, z), ragged round about {@code radius}, its rock {@code depth} deep. */
    private static void isle(Voxels v, Pose pose, int x, int z, int y, int radius, int depth) {
        for (int i = -radius - 2; i <= radius + 2; i++) {
            for (int j = -radius - 2; j <= radius + 2; j++) {
                double d = Math.hypot(i, j) / (radius * (0.8 + 0.4 * noise(x + i, 0, z + j, 4)));
                if (d <= 1.0) {
                    pose.set(v, x + i, y, z + j, d > 0.8 ? RIM : TOP);
                }
            }
        }
        rock(v, pose, x, y, z, radius + 1.5, depth, 2);
    }

    /** Minecraft yaw that looks from (x, z) towards (tx, tz). */
    private static float yawToward(double x, double z, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    /**
     * An amethyst crystal: {@code section} leans one block along (dx, dz) every {@code every} layers for its
     * {@code body} lowest layers, its first cell alone goes on up to {@code height} layers as a needle, and
     * clusters sit on the shoulders where the body ends and on the tip.
     */
    private record Crystal(Section section, int body, int height, int dx, int dz, int every) {

        void grow(Voxels v, Pose pose, int x, int y, int z) {
            int[][] cells = section.cells;
            for (int k = 0; k <= height; k++) {
                int lean = Math.min(k, body - 1) / every;
                for (int c = 0; c < cells.length; c++) {
                    if (c > 0 && k > body) {
                        break;
                    }
                    boolean solid = c == 0 ? k < height : k < body;
                    pose.set(v, x + dx * lean + cells[c][0], y + k, z + dz * lean + cells[c][1],
                            solid ? AMETHYST : CRYSTAL);
                }
            }
        }
    }

    /** Cross-sections of a crystal; the first cell goes on alone to the tip, on the side the crystal leans to. */
    private enum Section {
        SQUARE(new int[][] {{1, 1}, {0, 0}, {1, 0}, {0, 1}}),
        PLUS(new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}),
        COLUMN(new int[][] {{0, 0}});

        private final int[][] cells;

        Section(int[][] cells) {
            this.cells = cells;
        }
    }

    /** One of the eight symmetries about the middle block: mirrored north to south first, then turned clockwise. */
    private record Pose(boolean mirrored, int quarters) {

        int x(int x, int z) {
            int flipped = mirrored ? -z : z;
            return switch (quarters) {
                case 0 -> x;
                case 1 -> -flipped;
                case 2 -> -x;
                default -> flipped;
            };
        }

        int z(int x, int z) {
            int flipped = mirrored ? -z : z;
            return switch (quarters) {
                case 0 -> flipped;
                case 1 -> x;
                case 2 -> -flipped;
                default -> -x;
            };
        }

        Facing face(Facing facing) {
            return (mirrored && facing.dz() != 0 ? facing.opposite() : facing).turn(quarters);
        }

        void set(Voxels v, int x, int y, int z, String block) {
            v.set(x(x, z), y, z(x, z), block);
        }

        void column(Voxels v, int x, int z, int y0, int y1, String block) {
            v.fill(x(x, z), y0, z(x, z), x(x, z), y1, z(x, z), block);
        }

        Marker block(String kind, int x, int y, int z) {
            return Marker.at(kind, x(x, z) + 0.5, y, z(x, z) + 0.5);
        }
    }
}
