package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * King of the Hill, the World Tree: one ancient tree stands in the sky, and the course winds one and a half turns up
 * its trunk, from a horseshoe isle between the roots to a glade where the trunk forks into the crown.
 *
 * <ol>
 * <li>bridge the moat, five blocks from each of the 16 launches, to the stump (65)</li>
 * <li>run up the surface root, or hop three toadstools and climb a vine, to its knee (72)</li>
 * <li>bridge 6 and 5 blocks over a piece of driftwood to the garden isle (76)</li>
 * <li>run once round the amber heart of the hollow trunk to the bracket fungus (87)</li>
 * <li>bridge the 7 block break in the snapped limb, or bounce off the slime cap under it, to the nest (92)</li>
 * <li>hop four toadstools to the torn half of a fallen limb (97)</li>
 * <li>climb one of two vines up its ringed face to the top (105)</li>
 * <li>bridge 6 and 6 blocks over a bough to the blossom bough (107)</li>
 * <li>run up the last bough to the north of the glade, or cut across to the vines on its west side (125)</li>
 * </ol>
 *
 * <p>The first 16 corridors are all the moat, one for each {@code spawn}; the others are the gaps of the climb.
 * {@code route} follows the safe line from the stump to the {@code hill}, the floor centre of the capture zone.
 */
public final class WorldTree {

    public static final String ID = "king_of_the_hill";
    public static final String TEMPLATE = "king_of_the_hill_arena";

    /** Walking level of the launch isle, of every checkpoint, of the glade and of the hill in it. */
    static final int START = 64;
    static final int STUMP = 65;
    static final int KNEE = 72;
    static final int GARDEN = 76;
    static final int SHELF = 87;
    static final int NEST = 92;
    static final int TONGUE = 97;
    static final int LIMB = 105;
    static final int BLOSSOM = 107;
    static final int GLADE = 125;
    static final int HILL = GLADE + 1;
    /** Falling below this is falling into the void: the lowest walkable ground is the root isle at 61. */
    static final int FALL = 54;

    private static final List<String> COLORS = List.of("red", "blue", "yellow", "lime", "orange", "light_blue",
            "magenta", "green", "pink", "cyan", "purple", "white", "brown", "light_gray", "gray", "black");

    private final Voxels v = new Voxels(-88, 22, -88, 88, 160, 88);
    private final List<Marker> markers = new ArrayList<>();
    /** Feet positions along every way up, which the leaves keep clear of. */
    private final List<P> lanes = new ArrayList<>();

    private WorldTree() {
    }

    /** A point in block coordinates; for a way its y is the level of the feet, for wood the middle. */
    private record P(double x, double y, double z) {
        double distance(P o) {
            return Math.sqrt((x - o.x) * (x - o.x) + (y - o.y) * (y - o.y) + (z - o.z) * (z - o.z));
        }
    }

    @FunctionalInterface
    private interface Column {
        /** {@code edge} runs from 0 in the middle to 1 at the rim. */
        void at(int x, int z, double edge);
    }

    public static GreyboxMap build() {
        WorldTree tree = new WorldTree();
        tree.paint();
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, START, 48.5, 180.0f, 0.0f,
                -48, 42, -42, 46, 160, 66);
        return new GreyboxMap(ID, "King of the Hill", arena, tree.v, tree.markers);
    }

    private void paint() {
        trunk();
        roots();
        crownLimbs();
        launch();
        stump();
        rootRamp();
        driftwood();
        hollow();
        snappedLimb();
        toadstools();
        ringedLimb();
        boughs();
        lastBough();
        glade();
        crown();
        horizon();
        // holes between the limbs that a faller could get into but not out of
        for (int[] hole : new int[][]{{6, 73, 5}, {-3, 96, 5}, {-4, 97, 5}, {-9, 116, -10}, {-12, 125, 10},
                {12, 126, -10}, {12, 127, -10}}) {
            v.set(hole[0], hole[1], hole[2], "mangrove_wood");
        }
        dress();
        markers.add(Marker.at("fall", 0.5, FALL, 0.5));
    }

    // ---- shapes ----

    private static P p(double x, double y, double z) {
        return new P(x, y, z);
    }

    /** {@code angle} in degrees from east over south, the way the course climbs. */
    private static P polar(double angle, double r, double y) {
        return new P(r * Math.cos(Math.toRadians(angle)), y, r * Math.sin(Math.toRadians(angle)));
    }

    private static double noise(double x, double y, double z, int size) {
        return Texture.noise((int) Math.round(x), (int) Math.round(y), (int) Math.round(z), size);
    }

    /** Smooth line through all the points. */
    private static List<P> curve(double step, P... via) {
        List<P> line = new ArrayList<>();
        for (int i = 0; i + 1 < via.length; i++) {
            P a = via[Math.max(0, i - 1)];
            P b = via[i];
            P c = via[i + 1];
            P d = via[Math.min(via.length - 1, i + 2)];
            int steps = (int) Math.ceil(b.distance(c) / step);
            for (int k = 0; k < steps; k++) {
                double t = (double) k / steps;
                line.add(new P(spline(a.x, b.x, c.x, d.x, t), spline(a.y, b.y, c.y, d.y, t),
                        spline(a.z, b.z, c.z, d.z, t)));
            }
        }
        line.add(via[via.length - 1]);
        return line;
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return b + t / 2 * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }

    private static void blob(double cx, double cz, double rx, double rz, double wobble, Column column) {
        for (int x = (int) (cx - rx * 1.4); x <= cx + rx * 1.4; x++) {
            for (int z = (int) (cz - rz * 1.4); z <= cz + rz * 1.4; z++) {
                double rim = 1 + wobble * (2 * Texture.noise(x, 0, z, 4) - 1);
                double edge = Math.hypot((x - cx) / rx, (z - cz) / rz) / rim;
                if (edge <= 1) {
                    column.at(x, z, edge);
                }
            }
        }
    }

    private void fillAir(int x, int y, int z, String block) {
        if (v.isAir(x, y, z)) {
            v.set(x, y, z, block);
        }
    }

    /** Fills the air of one column from {@code top} down. */
    private void hang(int x, int top, int z, double depth, Voxels.Painter painter) {
        for (int y = top; y > top - depth; y--) {
            fillAir(x, y, z, painter.at(x, y, z));
        }
    }

    /** Round wood along a curve, its grain with it, {@code from} thick at the first point and {@code to} at the last. */
    private void tube(double from, double to, Voxels.Painter painter, P... via) {
        List<P> line = curve(0.6, via);
        for (int i = 0; i < line.size(); i++) {
            P at = line.get(i);
            P back = line.get(Math.max(0, i - 1));
            P on = line.get(Math.min(line.size() - 1, i + 1));
            double dx = Math.abs(on.x - back.x);
            double dz = Math.abs(on.z - back.z);
            char grain = Math.abs(on.y - back.y) > Math.max(dx, dz) ? 'y' : dx > dz ? 'x' : 'z';
            double r = (from + (to - from) * i / line.size()) * (0.85 + 0.3 * noise(at.x, at.y, at.z, 4));
            for (int x = (int) Math.ceil(at.x - r); x <= at.x + r; x++) {
                for (int y = (int) Math.ceil(at.y - r); y <= at.y + r; y++) {
                    for (int z = (int) Math.ceil(at.z - r); z <= at.z + r; z++) {
                        if (at.distance(p(x, y, z)) <= r) {
                            String block = painter.at(x, y, z);
                            fillAir(x, y, z, block.endsWith("_wood") ? Blocks.axis(block, grain) : block);
                        }
                    }
                }
            }
        }
    }

    /**
     * A worn way along a curve of feet positions, with a waypoint every four blocks or so: half steps of slab on its
     * slopes, a bark body {@code body} deep and four blocks of head room.
     */
    private void walk(double half, double body, P... via) {
        Map<List<Integer>, P> nearest = new HashMap<>();
        double reach = half + 0.6;
        for (P at : curve(0.3, via)) {
            blob(at.x, at.z, reach, reach, 0, (x, z, edge) -> {
                if (edge * reach <= half + 0.8 * Texture.noise(x, 0, z, 3) - 0.2) {
                    nearest.merge(List.of(x, z), at, (old, now) ->
                            Math.hypot(x - now.x, z - now.z) < Math.hypot(x - old.x, z - old.z) ? now : old);
                }
            });
        }
        nearest.forEach((column, at) -> {
            int x = column.get(0);
            int z = column.get(1);
            int halves = (int) Math.round(at.y * 2);
            int floor = Math.floorDiv(halves, 2) - 1;
            double edge = Math.hypot(x - at.x, z - at.z) / half;
            v.clear(x, floor + 1, z, x, floor + 5, z);
            v.set(x, floor, z, edge > 0.75 ? bark(x, floor, z) : worn(x, floor, z));
            if (halves % 2 != 0) {
                v.set(x, floor + 1, z, Blocks.slab(edge > 0.75 ? "dark_oak_slab" : "spruce_slab", false));
            }
            hang(x, floor - 1, z, body * (1.2 - edge * edge) - 1, WorldTree::bark);
        });
        lanes.addAll(curve(1.0, via));
        List<P> line = curve(0.5, via);
        for (int i = 0; i < line.size() - 4; i += 8) {
            waypoint(line.get(i));
        }
        waypoint(via[via.length - 1]);
    }

    private void waypoint(P at) {
        Marker marker = Marker.at("route", Math.floor(at.x + 0.5) + 0.5, Math.round(at.y * 2) / 2.0,
                Math.floor(at.z + 0.5) + 0.5);
        if (!markers.contains(marker)) {
            markers.add(marker);
        }
        lanes.add(at);
    }

    /** A respawn pose in a glowing ring, so every checkpoint reads the same from afar. */
    private void checkpoint(int x, int y, int z, float yaw) {
        for (Facing side : Facing.values()) {
            v.set(x + 2 * side.dx(), y - 1, z + 2 * side.dz(), "ochre_froglight");
        }
        markers.add(new Marker("checkpoint", x + 0.5, y, z + 0.5, yaw));
        waypoint(p(x, y, z));
    }

    private void corridor(int x0, int y0, int z0, int x1, int y1, int z1) {
        markers.add(Marker.at("corridor_min", x0, y0, z0));
        markers.add(Marker.at("corridor_max", x1, y1, z1));
    }

    // ---- materials ----

    private static String bark(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "mangrove_wood", "oak_wood", "mangrove_wood", "dark_oak_wood");
    }

    /** Where feet have rubbed the bark off. */
    private static String worn(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "stripped_spruce_wood", "spruce_planks", "stripped_spruce_wood", "oak_wood");
    }

    private static String cream(int x, int y, int z) {
        return Texture.mix(x, y, z, 2, "mushroom_stem", "bone_block", "mushroom_stem");
    }

    // ---- the tree ----

    /** Middle of the trunk, which sways a little but stands straight at the hollow and under the glade. */
    private static double sway(int y) {
        return 1.4 * Math.sin((y - 84) / 13.0);
    }

    /** Mean radius: wide at the foot, a burl round the hollow, slim above and opening like a goblet under the glade. */
    private static double girth(double y) {
        double goblet = y < 107 ? 0 : 5.2 * Math.pow((y - 107) / 17, 1.4);
        return 6.2 + 4.6 * Math.exp(-(y - 61) / 10) + 3.4 * Math.exp(-(y - 84) * (y - 84) / 120) + goblet;
    }

    /** Five ridges twist round the trunk, light on their backs and dark in the folds between. */
    private void trunk() {
        for (int y = 46; y < GLADE; y++) {
            double cx = sway(y);
            for (int x = -17; x <= 17; x++) {
                for (int z = -17; z <= 17; z++) {
                    double ridge = Math.cos(5 * Math.atan2(z, x - cx) - y * 0.09);
                    double r = girth(Math.max(y, 59)) * (1 + 0.1 * ridge) + 1.2 * Texture.noise(x, y, z, 4) - 0.6;
                    if (Math.hypot(x - cx, z) > r) {
                        continue;
                    }
                    double tone = ridge + 1.6 * Texture.noise(x, y, z, 3) - 0.8;
                    v.set(x, y, z, tone > 0.55 ? "oak_wood" : tone < -0.55 ? "dark_oak_wood"
                            : "mangrove_wood");
                }
            }
        }
    }

    private void roots() {
        // the isle the tree grips
        blob(0, 0, 18, 18, 0.22, (x, z, edge) -> {
            int top = 60 + (int) (3 * Texture.noise(x, 0, z, 6) * (1 - edge * edge) + 0.6);
            ground(x, z, top, 24, edge);
        });
        double[] bearings = {20, 68, 118, 165, 208, 252, 300, 342};
        for (int i = 0; i < bearings.length; i++) {
            double a = bearings[i];
            double reach = 15 + 7 * Texture.noise(i, 1, 0, 1);
            double drop = 8 + 16 * Texture.noise(i, 2, 0, 1);
            tube(3.4, 1.0, WorldTree::bark, polar(a - 12, 6, 70), polar(a - 4, 11, 65), polar(a + 4, reach, 60),
                    polar(a + 10, reach + 4, 60 - drop / 2), polar(a + 22, reach, 58 - drop));
        }
        // shelf fungi, each too high over the last to climb
        for (int[] shelf : new int[][]{{70, 71, 3}, {58, 75, 4}, {112, 78, 4}, {126, 82, 3}, {190, 96, 4},
                {176, 100, 3}, {330, 98, 4}, {345, 102, 3}, {20, 101, 4}}) {
            bracket(shelf[0], shelf[1], shelf[2], shelf[2] + 0.5);
        }
        // two run under the moat and hold the launch isle
        for (int side : new int[]{-1, 1}) {
            tube(2.6, 1.6, WorldTree::bark, p(side * 6, 58, 12), p(side * 9, 49, 22), p(side * 14, 48, 34),
                    p(side * 15, 56, 45));
        }
    }

    /** One column of an isle: turf, a wandering seam of soil, then rock that tapers to a ragged keel. */
    private void ground(int x, int z, int top, double keel, double edge) {
        fillAir(x, top, z, Texture.mix(x, 0, z, 4, "grass_block", "moss_block", "grass_block"));
        double soil = 1 + 3.5 * Texture.noise(x, 5, z, 3);
        double depth = 1 + keel * Math.pow(1 - edge, 0.8) * (0.25 + 1.1 * Texture.noise(x, 9, z, 5));
        for (int down = 1; down <= depth; down++) {
            fillAir(x, top - down, z, down < soil ? Texture.mix(x, top - down, z, 3, "dirt", "rooted_dirt",
                    "coarse_dirt") : Texture.gradient(x, top - down, z, (int) (top - keel), top, "deepslate", "tuff",
                    "andesite", "stone"));
        }
    }

    // ---- the course ----

    /** How far the shore of the moat wanders at a lane; both shores move together, so every lane stays as long. */
    private static int shore(int lane) {
        return (int) Math.round(3.2 * Texture.noise(Math.abs(lane), 5, 0, 3) - 1.6);
    }

    private void launch() {
        blob(0, 37, 24, 17, 0.12, (x, z, edge) -> {
            if (z < 27 || Math.abs(x) <= 11 + shore(z) && z <= 41 + shore(x)) {
                return;
            }
            ground(x, z, START - 1, 22, edge);
        });
        List<Marker> spots = new ArrayList<>();
        for (int lane = 28; lane <= 36; lane += 2) {
            spots.add(new Marker("spawn", -16 - shore(lane) + 0.5, START, lane + 0.5, 270.0f));
        }
        for (int lane = -5; lane <= 5; lane += 2) {
            spots.add(new Marker("spawn", lane + 0.5, START, 46 + shore(lane) + 0.5, 180.0f));
        }
        for (int lane = 36; lane >= 28; lane -= 2) {
            spots.add(new Marker("spawn", 16 + shore(lane) + 0.5, START, lane + 0.5, 90.0f));
        }
        for (int i = 0; i < spots.size(); i++) {
            // in bit-reversed order, so that a small party is spread over the whole shore
            Marker spot = spots.get(Integer.reverse(i) >>> 28);
            v.set((int) Math.floor(spot.x()), START - 1, (int) Math.floor(spot.z()), COLORS.get(i) + "_wool");
            markers.add(spot);
            lanes.add(p(spot.x(), START, spot.z()));
            corridor(-13, START - 3, 27, 13, START + 3, 43);
        }
        sapling(-19, START, 44, 6);
        sapling(17, START, 48, 6.5);
        sapling(21, START, 37, 4);
    }

    private void stump() {
        for (int x = -8; x <= 8; x++) {
            for (int z = 24; z <= 38; z++) {
                // the north side has no lane and is rounded off
                boolean inside = Math.abs(x) <= 6 + shore(z) && z <= 36 + shore(x)
                        && (z >= 29 || Math.hypot(x / 7.5, (z - 29) / 4.5) <= 1);
                if (!inside) {
                    continue;
                }
                double d = Math.hypot(x, z - 31) + 1.5 * Texture.noise(x, 3, z, 4);
                v.set(x, STUMP - 1, z, d > 6.2 ? bark(x, STUMP, z)
                        : (int) (d * 1.1) % 2 == 0 ? "stripped_spruce_log" : "stripped_oak_log");
                hang(x, STUMP - 2, z, 2 + 14 * (1 - d / 9) + 4 * Texture.noise(x, 4, z, 2), WorldTree::bark);
            }
        }
        checkpoint(0, STUMP, 31, 180.0f);
    }

    private void rootRamp() {
        tube(2.4, 3.4, WorldTree::bark, p(0, 61, 28), p(1, 62.5, 24), p(-2, 64, 17), p(-8, 65.5, 14), p(-15, 67.5, 13),
                p(-21, 68, 11), p(-27, 62, 7), p(-28, 52, 3));
        walk(1.9, 2, p(0, STUMP, 30), p(1, 66, 24), p(-2, 67.5, 17), p(-8, 69, 14), p(-15, 71, 13), p(-21, KNEE, 11));
        blob(-21, 11, 5.4, 5.2, 0.12, (x, z, edge) -> {
            v.clear(x, KNEE, z, x, KNEE + 5, z);
            v.set(x, KNEE - 1, z, edge > 0.8 ? bark(x, KNEE, z) : Texture.mix(x, 0, z, 3, "moss_block", "moss_block",
                    "oak_wood"));
            hang(x, KNEE - 2, z, 7 * (1.1 - edge * edge), WorldTree::bark);
        });
        checkpoint(-21, KNEE, 11, 180.0f);

        // the short way: three toadstools and a vine up the knee
        toadstool(-7, 66, 20, 2.3, p(-7, 60, 17));
        toadstool(-14, 67, 20, 2.3, p(-13, 58, 14));
        toadstool(-21, 68, 20, 2.3, p(-20, 60, 14));
        for (int x = -23; x <= -19; x++) {
            v.fill(x, KNEE - 5, 15, x, KNEE - 2, 16, "mangrove_wood");
            v.set(x, KNEE - 1, 16, "moss_block");
            v.fill(x, KNEE - 4, 17, x, KNEE - 1, 17, "vine[north=true]");
        }
        corridor(-23, 63, 17, -4, 72, 25);
    }

    /** A glowing cap to land on: a flat top {@code r} wide, a rim one lower and one wider, lamps among the gills. */
    private void toadstool(int x, int y, int z, double r, P foot) {
        blob(x, z, r + 1, r + 1, 0, (cx, cz, edge) -> {
            double d = edge * (r + 1);
            String skin = Texture.mix(cx, y, cz, 2, "warped_wart_block", "warped_wart_block", "cyan_wool");
            if (d <= r) {
                v.set(cx, y - 1, cz, skin);
            }
            v.set(cx, y - 2, cz, d > r - 0.4 ? skin : (cx + cz) % 2 == 0 && d > 1 ? "shroomlight" : "mushroom_stem");
        });
        tube(0.9, 1.2, WorldTree::cream, p(x, y - 3, z), p((x * 2 + foot.x) / 3, (y * 2 + foot.y) / 3 - 2, z), foot);
        lanes.add(p(x, y, z));
    }

    private void driftwood() {
        waypoint(p(-21, KNEE, 6));
        walk(2.2, 3, p(-21.5, KNEE, -3), p(-21.5, 73, -5), p(-21, 74.5, -7), p(-21, GARDEN - 1, -8));
        corridor(-25, KNEE - 3, -3, -17, KNEE + 4, 7);
        blob(-21, -21, 6, 5.6, 0.14, (x, z, edge) -> {
            ground(x, z, GARDEN - 1, 11, edge);
            v.clear(x, GARDEN, z, x, GARDEN + 4, z);
        });
        corridor(-25, GARDEN - 4, -18, -17, GARDEN + 4, -8);
        waypoint(p(-21, GARDEN, -17));
        checkpoint(-21, GARDEN, -21, 300.0f);
    }

    private void hollow() {
        for (int y = GARDEN - 1; y <= 94; y++) {
            double r = 6.6 * Math.min(1, Math.sqrt((95.0 - y) / 6));
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    double d = Math.hypot(x, z);
                    if (d < r) {
                        v.set(x, y, z, y >= GARDEN ? Voxels.AIR : Texture.mix(x, y, z, 3, "moss_block", "podzol"));
                    } else if (d < r + 1.2) {
                        v.set(x, y, z, Texture.mix(x, y / 2, z, 2, "stripped_spruce_wood", "stripped_dark_oak_wood",
                                "spruce_wood", "stripped_spruce_wood"));
                    }
                }
            }
        }
        knothole(222, GARDEN, 2.4, 3.4);
        knothole(300, SHELF, 2.4, 3.2);
        knothole(95, 82, 1.8, 2.4);
        knothole(10, 88, 1.5, 2.0);

        walk(1.9, 2.4, p(-18, GARDEN, -18.5), p(-12, GARDEN, -11.5), polar(222, 9, GARDEN), polar(232, 5.4, GARDEN),
                polar(255, 4.9, GARDEN));
        // split in two, because a way only knows one level per column
        for (int half = 0; half < 2; half++) {
            P[] turn = new P[8];
            for (int i = 0; i < turn.length; i++) {
                double t = (half * 7 + i) / 14.0;
                turn[i] = polar(255 + 385 * t, 4.9, GARDEN + (SHELF - GARDEN) * t);
            }
            walk(1.6, 1, turn);
        }
        walk(1.8, 1.4, polar(640, 4.9, SHELF), polar(655, 5.8, SHELF), polar(660, 9, SHELF), p(7, SHELF, -12));

        // the amber heart, hung in the middle by roots
        tube(0.9, 0.7, WorldTree::bark, p(0, 94, 0), p(0.6, 89, 0.3), p(0, 84, 0));
        tube(0.7, 1.4, WorldTree::bark, p(0, 82, 0), p(-0.5, 78, 0.4), p(0, 75, 0));
        for (int h = -3; h <= 3; h++) {
            int y = 83 + h;
            double r = Math.sqrt(5 * (1 - h * h / 9.5));
            blob(0, 0, r, r, 0, (x, z, edge) -> v.set(x, y, z, (x * x + z * z) / 5.0 + (y - 83) * (y - 83) / 9.5 < 0.35
                    ? "shroomlight" : "orange_stained_glass"));
        }
        for (int i = 0; i < 9; i++) {
            P lamp = polar(255 + i * 47, 7.2, 79 + i * 1.6);
            v.set((int) Math.round(lamp.x), (int) lamp.y, (int) Math.round(lamp.z), "shroomlight");
        }
    }

    /** An opening through the trunk wall with a swollen lip; {@code y} is its floor. */
    private void knothole(double angle, int y, double wide, double high) {
        double cos = Math.cos(Math.toRadians(angle));
        double sin = Math.sin(Math.toRadians(angle));
        for (int x = -13; x <= 13; x++) {
            for (int z = -13; z <= 13; z++) {
                double along = x * cos + z * sin;
                double across = z * cos - x * sin;
                for (int h = -1; along > 5 && h <= high * 2 + 1; h++) {
                    double e = Math.hypot(across / wide, (h - high * 0.55) / high);
                    if (e < 1 && h >= 0) {
                        v.set(x, y + h, z, Voxels.AIR);
                    } else if (e < 1.5 && along > 7 && Math.hypot(x, z) < girth(y + h) + 0.9) {
                        v.set(x, y + h, z, Texture.mix(x, y, z, 2, "stripped_spruce_wood", "oak_wood"));
                    }
                }
            }
        }
    }

    /** A shelf fungus on the trunk, banded like growth rings, its walking level at {@code y}. */
    private void bracket(double angle, int y, double reach, double wide) {
        double cos = Math.cos(Math.toRadians(angle));
        double sin = Math.sin(Math.toRadians(angle));
        double wall = girth(y) - 1;
        double cx = sway(y);
        for (int x = -26; x <= 26; x++) {
            for (int z = -26; z <= 26; z++) {
                double along = (x - cx) * cos + z * sin - wall;
                double across = z * cos - (x - cx) * sin;
                double edge = Math.hypot(along / reach, across / wide) / (0.94 + 0.16 * Texture.noise(x, y, z, 3));
                if (along < 0 || edge > 1) {
                    continue;
                }
                String band = edge > 0.86 ? "mushroom_stem" : edge > 0.66 ? "orange_terracotta"
                        : edge > 0.45 ? "terracotta" : edge > 0.3 ? "orange_terracotta" : "brown_terracotta";
                v.clear(x, y, z, x, y + 3, z);
                v.set(x, y - 1, z, band);
                hang(x, y - 2, z, 1.9 * (1 - edge) + reach / 12, WorldTree::cream);
            }
        }
    }

    private void snappedLimb() {
        bracket(300, SHELF, 9.5, 7);
        checkpoint(7, SHELF, -12, 285.0f);

        tube(3.2, 2.2, WorldTree::bark, p(5.5, 81, -8.5), p(9, 82, -11), p(14, 84.5, -15), p(19, 86, -14.5),
                p(23.5, 88, -11.5), p(25.6, 89.5, -8));
        walk(1.6, 2.4, p(10, SHELF, -13.5), p(14, 87.5, -15), p(19, 89, -14.5), p(23.5, 91, -11.5),
                p(25.8, 92.5, -8.5), p(26, NEST + 1, -6.5));

        // the break: seven to bridge, or bounce off the slime cap six under it
        corridor(22, NEST - 4, -7, 30, NEST + 5, 5);
        blob(26, 0, 2.9, 2.9, 0, (x, z, edge) -> {
            v.set(x, 86, z, "slime_block");
            v.set(x, 85, z, edge > 0.75 ? "lime_terracotta" : "mushroom_stem");
        });
        tube(1, 1.2, WorldTree::cream, p(26, 84, 0), p(25, 81, 0), p(22, 78, 1));
        tube(2.8, 1.4, WorldTree::bark, p(9.8, 74, 1), p(13, 75, 1), p(22, 77, 1), p(31, 82, 4));
        lanes.add(p(26, 87, 0));

        tube(2, 2.4, WorldTree::bark, p(26, 88.5, 6), p(26, 88, 9), p(24, 85, 14), p(14, 80, 12), p(7, 76, 7.5));
        waypoint(p(26, NEST - 1, 4));
        walk(1.8, 2.4, p(26, NEST - 1, 5), p(26, 91.5, 7), p(26, NEST, 9));
        nest();
    }

    /** A woven bowl with two eggs, open where the limb comes in and where the toadstools leave. */
    private void nest() {
        blob(26, 13, 5.9, 5.6, 0.06, (x, z, edge) -> {
            String stick = Texture.noise(x, 7, z, 2) > 0.5 ? "spruce_log[axis=x]" : "oak_log[axis=z]";
            v.clear(x, NEST, z, x, NEST + 4, z);
            v.set(x, NEST - 1, z, edge > 0.75 ? stick : Texture.mix(x, 0, z, 2, "hay_block", "stripped_oak_wood",
                    "hay_block"));
            hang(x, NEST - 2, z, 4 * (1.2 - edge * edge), (bx, by, bz) ->
                    Texture.noise(bx, by, bz, 2) > 0.5 ? "spruce_log[axis=z]" : "oak_log[axis=x]");
            if (edge > 0.8 && Math.abs(x - 26) > 2) {
                v.set(x, NEST, z, stick);
            }
        });
        for (int[] egg : new int[][]{{29, 11}, {22, 14}}) {
            for (int layer = 0; layer < 3; layer++) {
                int y = NEST + layer;
                double r = layer < 2 ? 1.5 : 1.2;
                blob(egg[0], egg[1], r, r, 0, (x, z, edge) -> v.set(x, y, z, "birch_wood"));
            }
        }
        checkpoint(26, NEST, 13, 0.0f);
    }

    private void toadstools() {
        tube(2.6, 1.0, WorldTree::bark, p(5, 77, 8.8), p(10, 79, 14), p(19, 82, 23), p(22, 84, 31), p(15, 87, 35),
                p(7, 89, 32));
        int[][] caps = {{26, 93, 23}, {24, 94, 31}, {16, 95, 34}, {10, 96, 29}};
        for (int[] cap : caps) {
            toadstool(cap[0], cap[1], cap[2], 2.3, p(cap[0] * 0.92, cap[1] - 10, cap[2] * 0.92));
            waypoint(p(cap[0], cap[1], cap[2]));
        }
        corridor(5, NEST - 1, 18, 28, TONGUE + 2, 36);
    }

    /** A giant limb snapped off in front of the trunk: its torn lower half juts out, the break shows the rings. */
    private void ringedLimb() {
        for (int z = 6; z <= 30; z++) {
            for (int x = -8; x <= 8; x++) {
                for (int y = 91; y < LIMB; y++) {
                    double d = Math.hypot(x, y - 98.5) + 0.9 * Texture.noise(x, y, z, 4) - 0.45;
                    boolean torn = z > 18 && (y >= TONGUE || z > 26 + 4 * Texture.noise(x, y, 0, 2) - Math.abs(x) / 3.0);
                    if (d > 6.7 || torn) {
                        continue;
                    }
                    int ring = (int) (d / 1.5);
                    String block = bark(x, y, z);
                    if (d < 5.9 && z == 18 && y >= TONGUE) {
                        block = ring % 2 == 0 ? "stripped_oak_wood" : "stripped_spruce_wood";
                    } else if (d < 5.9 && z > 18 && y == TONGUE - 1) {
                        block = Blocks.axis(Texture.mix(x, 0, z / 3, 2, "stripped_spruce_log", "stripped_oak_log",
                                "stripped_spruce_log"), 'z');
                    }
                    v.set(x, y, z, block);
                }
            }
        }
        blob(0, 12, 4.6, 6.4, 0.1, (x, z, edge) -> {
            if (!v.isAir(x, LIMB - 1, z)) {
                v.set(x, LIMB - 1, z, edge > 0.75 ? bark(x, LIMB, z) : Texture.mix(x, 0, z, 3, "moss_block", "oak_wood",
                        "moss_block"));
            }
        });
        for (int x = 2; x <= 4; x++) {
            v.fill(x, TONGUE, 19, x, LIMB - 1, 19, "vine[north=true]");
            v.fill(-x, TONGUE, 19, -x, LIMB - 1, 19, "vine[north=true]");
        }
        waypoint(p(4, TONGUE, 27));
        checkpoint(0, TONGUE, 23, 180.0f);
        waypoint(p(-3, TONGUE, 19));
        waypoint(p(-3, LIMB, 18));
        checkpoint(0, LIMB, 12, 90.0f);
    }

    private void boughs() {
        tube(2.6, 1.6, WorldTree::bark, p(-6.5, 96, 4.5), p(-9, 97, 7), p(-13, 101, 12));
        corridor(-13, LIMB - 3, 7, -3, LIMB + 5, 17);
        corridor(-28, BLOSSOM - 3, 8, -17, BLOSSOM + 3, 16);
        waypoint(p(-4, LIMB, 12));
        walk(2.4, 2.4, p(-13.4, LIMB, 12), p(-14.5, 105.5, 12), p(-16.4, 106.5, 12));
        waypoint(p(-18, 106.5, 12));

        tube(3.2, 2, WorldTree::bark, p(-10, 90, 2.5), p(-14, 91, 4), p(-26, 97, 10), p(-31, 103, 12));
        blob(-31, 12, 5.6, 5.4, 0.1, (x, z, edge) -> {
            v.clear(x, BLOSSOM, z, x, BLOSSOM + 4, z);
            v.set(x, BLOSSOM - 1, z, edge > 0.8 ? "flowering_azalea_leaves[persistent=true]"
                    : Texture.mix(x, 0, z, 3, "moss_block", "moss_block", "stripped_spruce_wood"));
            hang(x, BLOSSOM - 2, z, 3.5 * (1.2 - edge * edge), edge < 0.55 ? WorldTree::bark : (bx, by, bz) ->
                    Texture.mix(bx, by, bz, 2, "azalea_leaves[persistent=true]",
                            "flowering_azalea_leaves[persistent=true]"));
        });
        waypoint(p(-27, BLOSSOM, 12));
        checkpoint(-31, BLOSSOM, 12, 180.0f);
    }

    private void lastBough() {
        walk(1.9, 3, p(-31, BLOSSOM, 12), p(-31.5, 108.5, 5), p(-30, 111, -3), p(-26, 114, -11), p(-20, 117, -17.5),
                p(-12, 120, -21), p(-5, 122.5, -19.5), p(-1, 124.5, -15), p(0, GLADE, -10));

        // the cut: a toadstool wide of the trunk, then two vines up a side stem
        toadstool(-23, 111, -1, 2.3, p(-14, 102, 0));
        corridor(-29, 108, -5, -14, 116, 4);
        tube(4.2, 4.6, WorldTree::bark, p(-5, 100, 0), p(-8.5, 108, 0), p(-9, 116, 0), p(-9, 121, 0));
        // a flat face for the vines, whatever the noise did to the stem
        v.fill(-13, 109, -2, -12, GLADE - 1, 2, "mangrove_wood");
        blob(-16, 0, 2.8, 3.2, 0.05, (x, z, edge) -> v.set(x, 110, z, edge > 0.7 ? "mushroom_stem" : "orange_terracotta"));
        blob(-15.4, 1.6, 2.4, 2.6, 0, (x, z, edge) -> {
            if (x < -13) {
                v.set(x, 117, z, edge > 0.7 ? "mushroom_stem" : "orange_terracotta");
            }
        });
        v.fill(-14, 111, -2, -14, 117, -1, "vine[east=true]");
        v.fill(-14, 118, 1, -14, GLADE - 1, 2, "vine[east=true]");
        lanes.add(p(-16, 111, 0));
        lanes.add(p(-16, 118, 1));
        lanes.add(p(-15, GLADE, 1));
    }

    private void glade() {
        blob(0, 0, 11.6, 11.6, 0.1, (x, z, edge) -> {
            v.clear(x, GLADE, z, x, GLADE + 6, z);
            v.set(x, GLADE - 1, z, edge > 0.88 ? bark(x, GLADE, z) : Texture.mix(x, 0, z, 4, "moss_block",
                    "grass_block", "moss_block"));
            hang(x, GLADE - 2, z, 2, WorldTree::bark);
        });
        // roots to duck behind, knee high and off the four straight ways to the hill
        for (int bearing : new int[]{35, 62, 128, 152, 215, 240, 305, 330}) {
            double r = 6.4 + 2 * Texture.noise(bearing, 0, 0, 1);
            tube(0.8, 1.1, WorldTree::bark, polar(bearing, r - 0.8, GLADE - 0.2), polar(bearing + 8, r + 1, GLADE),
                    polar(bearing - 4, 11, GLADE - 0.6));
        }
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring == 3) {
                    v.set(x, GLADE, z, Blocks.slab("spruce_slab", false));
                    v.set(x, GLADE - 1, z, "stripped_spruce_wood");
                } else {
                    boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    v.set(x, GLADE, z, corner ? "ochre_froglight" : ring == 2 ? "stripped_oak_wood"
                            : ring == 1 ? "honeycomb_block" : "yellow_stained_glass");
                    v.set(x, GLADE - 2, z, ring < 2 ? "gold_block" : "stripped_oak_wood");
                }
            }
        }
        v.set(0, GLADE - 1, 0, "beacon");
        waypoint(p(0, GLADE, -5));
        waypoint(p(0, HILL, 0));
        markers.add(Marker.at("hill", 0.5, HILL, 0.5));
        lanes.add(p(0, GLADE, 0));
    }

    // ---- the crown ----

    /**
     * Leaf masses as angle, distance, height, width and half height. The four big ones stand on the diagonals, so the
     * glade looks out between them over the tops of the low ones.
     */
    private static final double[][] CLUMPS = {
            {42, 24, 136, 11, 7}, {134, 25, 137, 11, 7}, {222, 24, 138, 12, 7}, {314, 25, 135, 11, 7},
            {60, 15, 147, 8, 5}, {150, 16, 149, 8, 5}, {245, 15, 150, 8, 5}, {330, 16, 147, 8, 5},
            {18, 34, 122, 9, 5}, {64, 36, 119, 8, 5}, {290, 33, 121, 9, 5}, {342, 36, 115, 8, 5},
            {196, 39, 124, 8, 5}, {240, 36, 126, 7, 4}, {152, 37, 126, 7, 4}, {106, 36, 121, 7, 4},
    };

    private void crownLimbs() {
        for (double[] clump : CLUMPS) {
            double a = clump[0];
            P head = polar(a, clump[1], clump[2]);
            if (clump[2] < 127) {
                tube(2.2, 1.0, WorldTree::bark, polar(a - 8, 5, 108), polar(a - 6, 14, 114),
                        polar(a, clump[1] * 0.75, clump[2] - 5), head);
            } else {
                // straight up past the glade, so that nobody climbs out of it
                tube(2.9, 1.2, WorldTree::bark, polar(a - 8, 5, 110), polar(a - 5, 14.5, 117), polar(a - 2, 16, 125),
                        polar(a, 16, 133), head);
            }
        }
    }

    private void crown() {
        for (double[] clump : CLUMPS) {
            leaves(polar(clump[0], clump[1], clump[2]), clump[3], clump[4]);
        }
    }

    /** A leaf mass, full above and flat below, dark underneath and light on top. */
    private void leaves(P c, double r, double high) {
        blob(c.x, c.z, r, r, 0.2, (x, z, edge) -> {
            double dome = Math.sqrt(1 - edge * edge);
            int top = (int) (c.y + high * dome * (0.7 + 0.6 * Texture.noise(x, 1, z, 3)));
            int bottom = (int) (c.y - high * 0.6 * dome * (0.5 + Texture.noise(x, 2, z, 3)));
            for (int y = bottom; y <= top; y++) {
                if (v.isAir(x, y, z) && !lane(x, y, z)) {
                    v.set(x, y, z, leaf(x, y, z, (y - c.y) / high));
                }
            }
        });
    }

    private static String leaf(int x, int y, int z, double light) {
        double tone = 2.1 + 1.7 * light + 2.6 * (Texture.noise(x, y, z, 5) - 0.5);
        String[] tones = {"dark_oak_leaves", "oak_leaves", "jungle_leaves", "azalea_leaves",
                "flowering_azalea_leaves"};
        return tones[Math.clamp((int) tone, 0, tones.length - 1)] + "[persistent=true]";
    }

    /** Whether leaves here would hang into a way up or hide it. */
    private boolean lane(int x, int y, int z) {
        double room = 5 + 2.5 * Texture.noise(x, y, z, 4);
        for (P at : lanes) {
            if (y > at.y - 4 && y < at.y + 7 && Math.hypot(x - at.x, z - at.z) < room) {
                return true;
            }
        }
        // the glade stays open to the sky
        return y > GLADE - 4 && Math.hypot(x, z) < 11 + 4 * Texture.noise(x, y, z, 4);
    }

    // ---- scenery ----

    private void horizon() {
        double[][] isles = {{-70, 74, -30, 8}, {62, 52, -52, 10}, {72, 92, 30, 7}, {-64, 100, 48, 7}, {-40, 46, -72, 9},
                {34, 112, -74, 6}, {70, 60, 66, 8}, {-76, 48, 20, 6}};
        for (double[] isle : isles) {
            int top = (int) isle[1];
            double r = isle[3];
            blob(isle[0], isle[2], r, r * 0.85, 0.25, (x, z, edge) -> {
                int y = top + (int) (2.5 * Texture.noise(x, 0, z, 4) * (1 - edge));
                ground(x, z, y, r * 1.7, edge);
            });
            sapling(isle[0], top, isle[2], r);
        }
    }

    /** A crooked young tree {@code size * 1.5} high. */
    private void sapling(double x, int y, double z, double size) {
        double lean = size * 0.4 * (2 * noise(x, 0, z, 1) - 1);
        P head = p(x + lean, y + size * 1.5, z - lean);
        tube(size * 0.24, 0.8, WorldTree::bark, p(x, y - 1, z), p(x - lean / 2, y + size * 0.7, z), head);
        leaves(head, size * 0.75, size * 0.45);
    }

    /** Last pass over the finished build: moss on the backs of the wood, flora on the ground, strands under leaves. */
    private void dress() {
        for (int y = v.minY() + 1; y < v.maxY(); y++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int x = v.minX(); x <= v.maxX(); x++) {
                    String block = v.get(x, y, z);
                    if (block.equals(Voxels.AIR)) {
                        continue;
                    }
                    double roll = Texture.noise(x, y, z, 1);
                    boolean bare = v.isAir(x, y + 1, z);
                    if (bare && (block.endsWith("grass_block") || block.endsWith("moss_block"))) {
                        flora(x, y + 1, z, roll);
                    } else if (bare && bark(block) && Texture.noise(x, y, z, 5) > 0.55) {
                        v.set(x, y, z, "moss_block");
                    } else if (y > STUMP && bark(block) && roll < 0.05 && Texture.noise(x, y, z, 6) > 0.5) {
                        berries(x, y, z, 2 + (int) (roll * 100));
                    } else if (block.contains("_leaves") && v.isAir(x, y - 1, z)) {
                        strand(x, y, z, block, roll);
                    }
                }
            }
        }
    }

    private static boolean bark(String block) {
        return block.contains("_wood") && !block.contains("stripped") && !block.contains("birch");
    }

    /** Tall plants keep off the ways, so that nobody runs through a hedge. */
    private void flora(int x, int y, int z, double roll) {
        double patch = Texture.noise(x, y, z, 5);
        if (roll > 0.05 + 0.5 * patch) {
            return;
        }
        String plant = roll < 0.015 ? "azalea" : roll < 0.04 ? "firefly_bush" : roll < 0.1 ? "fern"
                : patch > 0.62 && roll < 0.2 ? "azure_bluet" : "short_grass";
        for (P at : lanes) {
            if (Math.abs(y - at.y) < 3 && Math.hypot(x - at.x, z - at.z) < 3.5) {
                plant = roll < 0.25 ? "moss_carpet" : Voxels.AIR;
                break;
            }
        }
        v.set(x, y, z, plant);
    }

    /** Glow berries under the wood, clear of every way. */
    private void berries(int x, int y, int z, int length) {
        for (int down = 1; down <= length + 3; down++) {
            if (!v.isAir(x, y - down, z) || lane(x, y - down, z)) {
                return;
            }
        }
        for (int down = 1; down < length; down++) {
            v.set(x, y - down, z, "cave_vines_plant[berries=" + (down % 2 == 0) + "]");
        }
        v.set(x, y - length, z, "cave_vines[age=25,berries=true]");
    }

    /** Leaves pour over the lower edges of a mass in strands of uneven length, with a lamp here and there. */
    private void strand(int x, int y, int z, String leaf, double roll) {
        if (roll < 0.012) {
            v.set(x, y, z, "shroomlight");
            return;
        }
        double fall = Texture.noise(x, 0, z, 3) + 0.4 * roll;
        int length = fall < 0.9 ? 0 : (int) (2 + 30 * (fall - 0.9));
        for (int down = 1; down <= length; down++) {
            if (!v.isAir(x, y - down, z) || !v.isAir(x, y - down - 2, z) || lane(x, y - down, z)) {
                return;
            }
            v.set(x, y - down, z, leaf);
        }
    }
}
