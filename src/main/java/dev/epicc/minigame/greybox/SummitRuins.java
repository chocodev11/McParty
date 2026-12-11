package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * King of the Hill stand-in: a meadow in the sky, where the hill stands inside a giant open crown, a palisade of
 * leaning timber boards tied by dark rails and hung with leaves. Twelve 5x5 launch lawns arc round two mirrored gate
 * islands (the first checkpoint), whose boardwalks face a middle island; from there the course climbs north over two
 * more islands to a 15x15 summit with a 5x5 hill. Every route crosses five flat gaps of 6, 6, 5, 5 and 5 blocks, each
 * with a sawn log stub two blocks under it that takes one placed block to climb out of. The shared islands rise by a
 * stair down their middle and stay flat at the sides, so no corridor passes next to higher ground. A yellow flag
 * flies over every checkpoint. Every island is grass on sandstone that steps in, terrace by terrace, to a blunt
 * bottom; bare olive culms zigzag up from the lawns, and beyond the arena wall islets of their own kind drift at every
 * depth. Inside the arena textures are read off the distance from the mirror line, so the two halves match.
 *
 * <p>Markers: {@code spawn} i stands on its own wool colour and builds in corridor i; corridors 12 and 13 leave the
 * west and east gate, 14 to 16 climb the middle. {@code corridor_min} and {@code corridor_max} are inclusive block
 * corners of boxes nine wide and eight high. A launch corridor ends at its bridge row, with its log stub inside,
 * so nobody can pillar past a gate; the others start two under their bridge and reach five above it.
 * {@code checkpoint} are respawn poses: west gate, east gate, then the three islands of the climb. Both gate poses
 * are the first checkpoint, so rank progress by a pose's height, never by its place in the list. {@code hill} is the
 * floor centre of the 5x5x3 capture zone.
 */
public final class SummitRuins {

    public static final String ID = "king_of_the_hill";
    public static final String TEMPLATE = "king_of_the_hill_arena";
    /** Falling below this is falling into the void: eight under the lowest rock, the base of a gate. */
    public static final int VOID_Y = 48;

    /** Walking level of the launch islands and gate rims, then of each flat bridge further up. */
    private static final int START = 64;
    private static final int GATE_TOP = START + 3;
    private static final int MIDDLE_TOP = GATE_TOP + 4;
    private static final int UPPER_TOP = MIDDLE_TOP + 5;
    private static final int SUMMIT = UPPER_TOP + 4;
    private static final int SUMMIT_Z = -46;
    /** Distance of the gate islands from the mirror line. */
    private static final int GATE_X = 14;
    /** Half width and the north and south ends of the arena box. */
    private static final int ARENA_X = 36;
    private static final int ARENA_NORTH = -62;
    private static final int ARENA_SOUTH = 22;
    /** The crown's boards stand this far from the beam at the summit floor and lean out one block every five up. */
    private static final double CROWN_R = 12.6;
    private static final double LEAN = 0.2;
    /** Boards round the crown, two wide with a gap between; half of them stand east of the mirror line. */
    private static final int BOARDS = 28;
    /** The rail under the summit rim, the hoop the curtains hang from, the top rail and the tallest board top. */
    private static final int CELLAR = SUMMIT - 5;
    private static final int HOOP = SUMMIT + 11;
    private static final int TIPS = SUMMIT + 24;
    private static final int TOP_RAIL = TIPS - 7;
    private static final String RAIL = "stripped_dark_oak_log";
    private static final String LEAVES = "azalea_leaves[persistent=true]";
    private static final String BLOSSOM = "flowering_azalea_leaves[persistent=true]";
    private static final String POST = "stripped_spruce_log[axis=y]";
    private static final List<String> COLORS = List.of("red", "blue", "yellow", "lime", "orange", "light_blue",
            "magenta", "green", "pink", "cyan", "purple", "white");

    private SummitRuins() {
    }

    private enum Face { SOUTH, OUTER, NORTH }

    /**
     * One launch island and its leg into a gate. {@code along} runs beside the gate face, {@code out} counts
     * blocks away from it, and {@code lateral} is the island's middle; {@code side} is -1 west, 1 east.
     */
    private record Lane(int side, Face face, int lateral) {
        int x(int along, int out) {
            return side * (GATE_X - (face == Face.OUTER ? -4 - out : along));
        }

        int z(int along, int out) {
            return switch (face) {
                case SOUTH -> 3 + out;
                case NORTH -> -4 - out;
                case OUTER -> along;
            };
        }

        float yaw() {
            return switch (face) {
                case SOUTH -> 180.0f;
                case NORTH -> 0.0f;
                case OUTER -> side < 0 ? 270.0f : 90.0f;
            };
        }
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-66, 26, -92, 66, 118, 56);
        List<Marker> markers = new ArrayList<>();
        launches(v, markers);
        gate(v, -1, markers);
        gate(v, 1, markers);
        climb(v, markers);
        summit(v, markers);
        crown(v);
        horizon(v);
        bloom(v);
        markers.add(Marker.at("fall", 0.5, VOID_Y, 0.5));
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, GATE_TOP, 0.5, 180.0f, 0.0f,
                -ARENA_X, 32, ARENA_NORTH, ARENA_X, 110, ARENA_SOUTH);
        return new GreyboxMap(ID, "King of the Hill", arena, v, markers);
    }

    /** Listed in mirrored west/east pairs, the south and outer faces first, so small parties stay balanced. */
    private static void launches(Voxels v, List<Marker> markers) {
        Face[] faces = {Face.SOUTH, Face.SOUTH, Face.OUTER, Face.OUTER, Face.NORTH, Face.NORTH};
        int[] laterals = {4, -5, 4, -5, -5, 4};
        for (int i = 0; i < faces.length; i++) {
            for (int side : new int[]{-1, 1}) {
                Lane lane = new Lane(side, faces[i], laterals[i]);
                launch(v, lane, COLORS.get(i * 2 + (side < 0 ? 0 : 1)), markers);
            }
        }
    }

    private static void launch(Voxels v, Lane lane, String color, List<Marker> markers) {
        int mid = lane.lateral();
        int inward = mid < 0 ? 1 : -1;
        for (int a = -2; a <= 2; a++) {
            for (int out = 7; out <= 11; out++) {
                boolean spawn = a == inward && out == 9;
                v.set(lane.x(mid + a, out), START - 1, lane.z(mid + a, out), spawn ? color + "_wool" : "grass_block");
            }
        }
        underside(v, lane.x(mid - 2, 7), lane.z(mid - 2, 7), lane.x(mid + 2, 11), lane.z(mid + 2, 11), START - 1);
        int rotation = Math.round(lane.yaw() / 22.5f) % 16;
        for (int a : new int[]{-2, 2}) {
            v.set(lane.x(mid + a, 11), START, lane.z(mid + a, 11), color + "_banner[rotation=" + rotation + "]");
        }
        // the spawn sits one inside the middle, so a bridge straight ahead of it meets the gate
        int line = mid + inward;
        markers.add(new Marker("spawn", lane.x(line, 9) + 0.5, START, lane.z(line, 9) + 0.5, lane.yaw()));
        stump(v, lane.x(line, 3), lane.z(line, 3), lane.x(line + inward, 4), lane.z(line + inward, 4), START);
        // A launch corridor stops at the bridge row, so nobody can pillar up here and jump past a gate. Next to the
        // causeway face it also leans away from it, out of jumping range of the gate leg's stepping stone.
        int from = line - (lane.face() != Face.OUTER && mid > 0 ? 7 : 4);
        corridor(markers, lane.x(from, 1), lane.z(from, 1), lane.x(from + 8, 6), lane.z(from + 8, 6), START - 8);
    }

    /**
     * An 8x8 plinth, stepped on its three launch sides with a sunken lawn on the fourth: land on the rim, climb to
     * the middle and leave along the boardwalk under the gateway. Only the boardwalk stands above the lawn, so that
     * is the one way out and every launch walks the same way up. {@code u} counts towards the middle of the map.
     */
    private static void gate(Voxels v, int side, List<Marker> markers) {
        Facing course = side < 0 ? Facing.EAST : Facing.WEST;
        String beam = Blocks.axis("stripped_spruce_log", 'x');
        for (int u = -4; u <= 3; u++) {
            for (int w = -4; w <= 3; w++) {
                int x = side * (GATE_X - u);
                int du = Math.abs(2 * u + 1);
                int dw = Math.abs(2 * w + 1);
                int ring = (Math.max(du, dw) - 1) / 2;
                boolean causeway = u >= 1 && (w == -1 || w == 0);
                int level = GATE_TOP - ring;
                String surface;
                if (causeway) {
                    level = GATE_TOP;
                    surface = "spruce_planks";
                } else if (u >= 1 && ring < 3) {
                    level = START;
                    surface = "grass_block";
                } else if (ring == 3 || du == dw) {
                    surface = "grass_block";
                } else if (ring == 0) {
                    surface = "spruce_planks";
                } else {
                    Facing ascent = du > dw
                            ? (u < 0 ? course : course.opposite())
                            : (w < 0 ? Facing.SOUTH : Facing.NORTH);
                    surface = Blocks.stairs("spruce_stairs", ascent, false);
                }
                for (int y = START - 1; y < level - 1; y++) {
                    v.set(x, y, w, causeway ? beam : sand(x, y, w));
                }
                v.set(x, level - 1, w, surface);
            }
        }
        underside(v, side * (GATE_X + 4), -4, side * (GATE_X - 3), 3, START - 1);
        // a timber gateway over the boardwalk, a flag on each post facing the runners on the plinth
        int arch = side * (GATE_X - 1);
        for (int w : new int[]{-2, 1}) {
            v.fill(arch, START, w, arch, GATE_TOP + 6, w, POST);
            flag(v, arch, GATE_TOP + 7, w, course.opposite());
        }
        v.fill(arch, GATE_TOP + 5, -1, arch, GATE_TOP + 5, 0, Blocks.axis("stripped_spruce_log", 'z'));
        v.fill(arch, GATE_TOP + 6, -1, arch, GATE_TOP + 6, 0, BLOSSOM);
        for (Facing end : new Facing[]{Facing.NORTH, Facing.SOUTH}) {
            int w = end == Facing.NORTH ? -3 : 2;
            v.set(arch, GATE_TOP + 5, w, Blocks.stairs("spruce_stairs", end.opposite(), true));
            v.set(arch, GATE_TOP + 6, w, "lantern");
            v.fill(arch, GATE_TOP + (end == Facing.NORTH ? 2 : 3), w, arch, GATE_TOP + 4, w, LEAVES);
        }

        markers.add(new Marker("checkpoint", side < 0 ? -GATE_X : GATE_X + 1, GATE_TOP, 0.0,
                side < 0 ? 270.0f : 90.0f));
        // four out from the gate: any closer and its lower rim could jump straight on, past the climb and causeway
        stump(v, side * (GATE_X - 8), -1, side * (GATE_X - 8), 0, GATE_TOP);
        corridor(markers, side * (GATE_X - 4), -5, side * (GATE_X - 9), 3, GATE_TOP - 2);
    }

    /** The three islands both gates share, each climbing north by its own stair. */
    private static void climb(Voxels v, List<Marker> markers) {
        // both gates arrive on the middle island's flanks
        island(v, 4, 2, 1, 9, GATE_TOP, MIDDLE_TOP - GATE_TOP, 3);
        for (int x : new int[]{-4, 4}) {
            column(v, x, GATE_TOP, 1, 3);
            // with its flag no taller than the stair top, or a jump off it carries to the next island without a block
            column(v, x, GATE_TOP, -7, MIDDLE_TOP - GATE_TOP - 1);
            flag(v, x, MIDDLE_TOP - 1, -7, Facing.SOUTH);
            v.set(x, GATE_TOP, -6, BLOSSOM);
        }
        markers.add(new Marker("checkpoint", 0.5, MIDDLE_TOP, -5.5, 180.0f));
        stump(v, 0, -10, 0, -10, MIDDLE_TOP);
        corridor(markers, -4, -12, 4, -8, MIDDLE_TOP - 2);

        island(v, 4, 2, -13, 9, MIDDLE_TOP, UPPER_TOP - MIDDLE_TOP, 2);
        // a timber frame over the stair, flying the flag from both posts
        for (int x : new int[]{-3, 3}) {
            column(v, x, MIDDLE_TOP, -17, 7);
            v.fill(x, MIDDLE_TOP + 7, -17, x * 2 / 3, MIDDLE_TOP + 7, -17, Blocks.axis("stripped_spruce_log", 'x'));
            flag(v, x, MIDDLE_TOP + 8, -17, Facing.SOUTH);
            v.fill(x, MIDDLE_TOP, -21, x * 4 / 3, MIDDLE_TOP, -21, LEAVES);
        }
        stalk(v, 1, 4, MIDDLE_TOP, -15, 1, 2, 10);
        stalk(v, -1, 4, MIDDLE_TOP, -15, 1, 2, 10);
        markers.add(new Marker("checkpoint", 0.5, UPPER_TOP, -19.5, 180.0f));
        stump(v, 0, -24, 0, -24, UPPER_TOP);
        corridor(markers, -4, -26, 4, -22, UPPER_TOP - 2);

        // one landing row, so the top keeps two flat rows for the respawn pose and the last run-up
        island(v, 3, 1, -27, 7, UPPER_TOP, SUMMIT - UPPER_TOP, 1);
        for (int x : new int[]{-3, 3}) {
            column(v, x, UPPER_TOP, -33, 3);
            flag(v, x, UPPER_TOP + 3, -33, Facing.SOUTH);
        }
        stalk(v, 1, 3, UPPER_TOP, -30, 1, 2, 7);
        stalk(v, -1, 3, UPPER_TOP, -30, 1, 2, 7);
        markers.add(new Marker("checkpoint", 0.5, SUMMIT, -31.5, 180.0f));
        stump(v, 0, -36, 0, -36, SUMMIT);
        corridor(markers, -4, -38, 4, -34, SUMMIT - 2);
    }

    /**
     * A climbing island {@code 2 * half + 1} wide. Its lawn flanks stay at {@code arrival}; the {@code 2 * stair + 1}
     * wide boardwalk in the middle starts {@code landing} rows in from the south edge and rises one step per row,
     * {@code rise} in all.
     */
    private static void island(Voxels v, int half, int stair, int south, int depth, int arrival, int rise,
                               int landing) {
        for (int row = 0; row < depth; row++) {
            int z = south - row;
            for (int x = -half; x <= half; x++) {
                boolean middle = Math.abs(x) <= stair;
                int level = !middle || row < landing ? arrival : Math.min(arrival + rise, arrival + row - landing + 1);
                for (int y = arrival - 1; y < level - 1; y++) {
                    v.set(x, y, z, sand(x, y, z));
                }
                String top;
                if (middle && row >= landing && row < landing + rise) {
                    // dark stringers frame the treads
                    top = Blocks.stairs(Math.abs(x) == stair ? "dark_oak_stairs" : "spruce_stairs", Facing.NORTH,
                            false);
                } else {
                    // plank grain runs along the boardwalk
                    top = middle ? Texture.mix(Math.abs(x), level, z / 3, 2, "spruce_planks", "spruce_planks",
                            "stripped_spruce_wood") : "grass_block";
                }
                v.set(x, level - 1, z, top);
            }
        }
        underside(v, -half, south - depth + 1, half, south, arrival - 1);
    }

    private static void summit(Voxels v, List<Marker> markers) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                // a paved square round the hill with a path out to every edge, lawn in the corners
                boolean path = Math.max(ax, az) <= 4 || Math.min(ax, az) <= 1;
                v.set(dx, SUMMIT - 1, SUMMIT_Z + dz, path
                        ? Texture.mix(ax, SUMMIT - 1, SUMMIT_Z + dz, 3, "smooth_sandstone", "cut_sandstone")
                        : "grass_block");
            }
        }
        underside(v, -7, SUMMIT_Z - 7, 7, SUMMIT_Z + 7, SUMMIT - 1);

        // the hill: two high, gold at its corners, a beacon under glass in the middle
        v.fill(-2, SUMMIT, SUMMIT_Z - 2, 2, SUMMIT, SUMMIT_Z + 2, "cut_sandstone");
        v.fill(-2, SUMMIT + 1, SUMMIT_Z - 2, 2, SUMMIT + 1, SUMMIT_Z + 2, "smooth_sandstone");
        v.fill(-1, SUMMIT + 1, SUMMIT_Z - 1, 1, SUMMIT + 1, SUMMIT_Z + 1, "chiseled_sandstone");
        v.fill(-1, SUMMIT - 1, SUMMIT_Z - 1, 1, SUMMIT - 1, SUMMIT_Z + 1, "gold_block");
        v.set(0, SUMMIT, SUMMIT_Z, "beacon");
        v.set(0, SUMMIT + 1, SUMMIT_Z, "yellow_stained_glass");
        v.quarters(0, 2 * SUMMIT_Z, SummitRuins::approach);
        markers.add(Marker.at("hill", 0.5, SUMMIT + 2, SUMMIT_Z + 0.5));
    }

    /** One side of the summit, drawn on the south and turned: the stair onto the hill and a hedge in the corner. */
    private static void approach(Turn turn) {
        String stair = Blocks.stairs("smooth_sandstone_stairs", turn.face(Facing.NORTH), false);
        turn.fill(-1, SUMMIT, SUMMIT_Z + 4, 1, SUMMIT, SUMMIT_Z + 4, stair);
        turn.fill(-1, SUMMIT, SUMMIT_Z + 3, 1, SUMMIT, SUMMIT_Z + 3, "cut_sandstone");
        turn.fill(-1, SUMMIT + 1, SUMMIT_Z + 3, 1, SUMMIT + 1, SUMMIT_Z + 3, stair);
        turn.set(2, SUMMIT + 1, SUMMIT_Z + 2, "gold_block");
        turn.fill(6, SUMMIT, SUMMIT_Z + 7, 7, SUMMIT, SUMMIT_Z + 7, BLOSSOM);
        turn.set(7, SUMMIT, SUMMIT_Z + 6, BLOSSOM);
    }

    /**
     * A palisade of timber boards round the summit, standing clear of its floor so the four ways onto the hill and
     * the edges to knock players off stay open. The boards hang from a rail under the summit rim and lean gently out
     * to rounded tops of uneven height; dark rails tie them at the hoop and near the top. Over the climb they only
     * start at the hoop or above, so the stair runs into an open gateway. Leaves drape from the hoop in curtains and
     * cling to the boards, and the beam stays clear.
     */
    private static void crown(Voxels v) {
        for (int i = 0; i < BOARDS / 2; i++) {
            double bearing = (i + 0.5) * 360.0 / BOARDS;
            int top = TIPS - (int) (Texture.noise(i, 0, 0, 1) * 4);
            int foot = bearing < 30 ? TOP_RAIL - 1
                    : bearing < 50 ? HOOP - 3
                    : CELLAR - 1 - (int) (Texture.noise(i, 1, 0, 1) * 2);
            board(v, bearing, foot, top);
        }
        rail(v, CELLAR, 50);
        rail(v, HOOP, 0);
        rail(v, TOP_RAIL, 0);
        // brackets carry the low rail back into the summit rock
        for (int d = 3; d < reach(CELLAR); d++) {
            if (v.isAir(d, CELLAR, SUMMIT_Z)) {
                pair(v, d, CELLAR, SUMMIT_Z, Blocks.axis(RAIL, 'x'));
            }
            if (v.isAir(0, CELLAR, SUMMIT_Z - d)) {
                v.set(0, CELLAR, SUMMIT_Z - d, Blocks.axis(RAIL, 'z'));
            }
        }
        curtains(v);
    }

    /**
     * One board two wide and one thick, tangent to the crown at {@code bearing} from the south, from {@code foot} to
     * {@code top} with both ends rounded by stairs. It leans straight out; where the lean carries it a block over, a
     * stair on either side of the joint turns the step into a slope.
     */
    private static void board(Voxels v, double bearing, int foot, int top) {
        double s = Math.sin(Math.toRadians(bearing));
        double c = Math.cos(Math.toRadians(bearing));
        boolean alongX = Math.abs(c) >= Math.abs(s);
        int out = (int) Math.signum(alongX ? c : s);
        Facing up = alongX ? Facing.EAST : Facing.SOUTH;
        Facing outward = alongX ? (out > 0 ? Facing.SOUTH : Facing.NORTH) : Facing.EAST;
        double hoop = reach(HOOP);
        int t = (int) Math.round((alongX ? hoop * s : SUMMIT_Z + hoop * c) - 0.5);
        for (int y = foot; y <= top; y++) {
            int n = across(alongX, s, c, y);
            boolean leansOn = y > foot && y < top && across(alongX, s, c, y + 1) != n;
            boolean leaned = y > foot && y < top && across(alongX, s, c, y - 1) != n;
            for (int k = 0; k < 2; k++) {
                Facing toward = k == 0 ? up : up.opposite();
                int a = t + k;
                pair(v, alongX ? a : n, y, alongX ? n : a, y == top ? Blocks.stairs("spruce_stairs", toward, false)
                        : y == foot ? Blocks.stairs("spruce_stairs", toward, true) : timber(n, y));
                if (leansOn) {
                    pair(v, alongX ? a : n + out, y, alongX ? n + out : a,
                            Blocks.stairs("spruce_stairs", outward.opposite(), true));
                }
                if (leaned) {
                    pair(v, alongX ? a : n - out, y, alongX ? n - out : a,
                            Blocks.stairs("spruce_stairs", outward, false));
                }
                if (y < SUMMIT + 2 || y >= top - 4) {
                    continue;
                }
                // leaves cling in clumps to the outer face and trail a little below
                int x = alongX ? a : n + out;
                int z = alongX ? n + out : a;
                double clump = Texture.noise(Math.abs(x), y, z, 3);
                for (int drop = 0; clump > 0.6 && drop <= (clump - 0.6) * 10; drop++) {
                    if (v.isAir(x, y - drop, z)) {
                        pair(v, x, y - drop, z, foliage(x, y - drop, z));
                    }
                }
            }
        }
    }

    /** The cell a board at this bearing stands in at height {@code y}, counted out from the beam. */
    private static int across(boolean alongX, double s, double c, int y) {
        return (int) Math.round(alongX ? SUMMIT_Z + reach(y) * c : reach(y) * s);
    }

    /** A dark rail ring through the boards at height {@code y}, from {@code from} degrees round, a light in every gap. */
    private static void rail(Voxels v, int y, double from) {
        double r = reach(y);
        for (int dx = 0; dx <= r + 1; dx++) {
            for (int dz = (int) -r - 1; dz <= r + 1; dz++) {
                double bearing = Math.toDegrees(Math.atan2(dx, dz));
                if (Math.abs(Math.hypot(dx, dz) - r) > 0.6 || bearing < from) {
                    continue;
                }
                // boards stand half a step off every multiple of the step, so every other multiple is a gap
                double step = 720.0 / BOARDS;
                boolean glow = Math.abs(bearing - step * Math.round(bearing / step)) < 3;
                pair(v, dx, y, SUMMIT_Z + dz, glow ? "shroomlight"
                        : Blocks.axis(RAIL, Math.abs(dx) > Math.abs(dz) ? 'z' : 'x'));
            }
        }
    }

    /**
     * Leaves along the outside of the hoop, hanging in curtains. A strand's length follows a broad noise, so
     * neighbours hang together, and a fine one, so the bottom edge is ragged; now and then a strand trails far.
     */
    private static void curtains(Voxels v) {
        double r = reach(HOOP) + 1;
        for (int dx = 0; dx <= r + 1; dx++) {
            for (int dz = (int) -r - 1; dz <= r + 1; dz++) {
                if (Math.abs(Math.hypot(dx, dz) - r) > 0.6) {
                    continue;
                }
                int z = SUMMIT_Z + dz;
                pair(v, dx, HOOP, z, foliage(dx, HOOP, z));
                int length = (int) (Texture.noise(dx, 0, dz, 3) * 9 + Texture.noise(dx, 1, dz, 1) * 5) - 3;
                if (Texture.noise(dx, 2, dz, 1) > 0.88) {
                    length += 6;
                }
                for (int k = 1; k <= length; k++) {
                    int y = HOOP - k;
                    // over the last leg the leaves stop above head height
                    if (dz > 7 && y <= SUMMIT + 6 || !v.isAir(dx, y, z)) {
                        break;
                    }
                    pair(v, dx, y, z, foliage(dx, y, z));
                }
            }
        }
    }

    /** Distance of the crown's boards from the beam at height {@code y}. */
    private static double reach(int y) {
        return CROWN_R + (y - SUMMIT) * LEAN;
    }

    /** Board timber, dark under the summit rim; {@code n} is the board's cell counted out from the beam. */
    private static String timber(int n, int y) {
        return y < SUMMIT - 1 + (int) (Texture.noise(Math.abs(n), 0, y / 8, 2) * 3) ? Blocks.axis(RAIL, 'y') : POST;
    }

    private static String foliage(int x, int y, int z) {
        return Texture.mix(Math.abs(x), y, z, 2, LEAVES, LEAVES, BLOSSOM);
    }

    /** Sets a block and its mirror image across the middle of the course, turning stairs to match. */
    private static void pair(Voxels v, int x, int y, int z, String block) {
        v.set(x, y, z, block);
        v.set(-x, y, z, block.contains("facing=east") ? block.replace("facing=east", "facing=west")
                : block.replace("facing=west", "facing=east"));
    }

    /**
     * Islets beyond the arena wall, each with its own job: two long meadows flank the course at its height, one
     * under a timber frame; a broad tree, lawns with bushes, and clumps of culms on only three, at every depth.
     */
    private static void horizon(Voxels v) {
        isle(v, -51, 65, -30, 8, 15);
        culms(v, -53, 66, -36, 5);
        bush(v, 1, -46, 66, -20, 3);
        bush(v, 1, -56, 66, -22, 2);

        isle(v, 52, 72, -12, 6, 12);
        frame(v, 1, 51, 73, -12);
        bush(v, 1, 54, 73, -1, 2);
        bush(v, 1, 49, 73, -22, 2);

        isle(v, 46, 58, 34, 7, 6);
        tree(v, 46, 59, 34);

        isle(v, -30, 96, -78, 8, 6);
        bush(v, 1, -33, 97, -77, 3);
        bush(v, 1, -25, 97, -80, 2);
        isle(v, 24, 100, -82, 5, 5);
        culms(v, 24, 101, -82, 4);

        isle(v, -26, 50, 40, 5, 4);
        bush(v, 1, -27, 51, 40, 2);
        isle(v, 10, 59, 46, 5, 4);
        culms(v, 10, 60, 46, 3);
        isle(v, -58, 84, 14, 4, 5);
        bush(v, 1, -58, 85, 15, 2);
        isle(v, 55, 52, -58, 6, 4);
        bush(v, 1, 53, 53, -58, 2);
    }

    /**
     * A lawn about {@code rx} by {@code rz} round its middle, its edge wandering, with broad patches of moss, on
     * stepped rock.
     */
    private static void isle(Voxels v, int cx, int top, int cz, int rx, int rz) {
        for (int dx = -rx - 2; dx <= rx + 2; dx++) {
            for (int dz = -rz - 2; dz <= rz + 2; dz++) {
                double edge = 1 + (Texture.noise(cx + dx, top, cz + dz, 4) - 0.5) * 3 / Math.min(rx, rz);
                double u = dx / (double) rx;
                double w = dz / (double) rz;
                if (u * u + w * w <= edge * edge) {
                    v.set(cx + dx, top, cz + dz,
                            Texture.noise(cx + dx, 1, cz + dz, 6) > 0.6 ? "moss_block" : "grass_block");
                }
            }
        }
        underside(v, cx - rx - 2, cz - rz - 2, cx + rx + 2, cz + rz + 2, top);
    }

    /** A clump of culms round {@code x, z} on the lawn under {@code y}: tallest first, never two alike. */
    private static void culms(Voxels v, int x, int y, int z, int count) {
        int[][] spots = {{0, 0}, {4, 1}, {-2, 4}, {2, -4}, {-4, -1}};
        int[] heights = {17, 10, 13, 7, 9};
        for (int i = 0; i < count; i++) {
            int width = i % 3 == 0 ? 3 : i % 3 == 1 ? 2 : 1;
            stalk(v, 1, x + spots[i][0], y, z + spots[i][1], width, width, heights[i]);
        }
    }

    /** A broad azalea tree on the lawn under {@code y}: a short dark trunk that forks under a wide, flat crown. */
    private static void tree(Voxels v, int x, int y, int z) {
        String log = Blocks.axis("dark_oak_log", 'y');
        v.fill(x, y, z, x + 1, y + 1, z + 1, log);
        v.fill(x, y + 2, z, x, y + 5, z, log);
        v.fill(x + 1, y + 2, z + 1, x + 1, y + 3, z + 1, log);
        v.fill(x - 1, y + 5, z, x - 2, y + 6, z, log);
        v.fill(x + 2, y + 4, z + 1, x + 3, y + 5, z + 1, log);
        v.fill(x, y + 6, z - 1, x, y + 7, z - 2, log);
        int[][] blobs = {{-2, 8, 0, 5}, {3, 7, 1, 4}, {0, 9, -2, 4}, {1, 8, 3, 3}};
        for (int[] blob : blobs) {
            int r = blob[3];
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        int cx = x + blob[0] + dx;
                        int cy = y + blob[1] + dy;
                        int cz = z + blob[2] + dz;
                        double size = (dx * dx + dz * dz) / (double) (r * r) + dy * dy / 4.0;
                        if (size <= 0.85 + Texture.noise(cx, cy, cz, 2) * 0.3 && v.isAir(cx, cy, cz)) {
                            v.set(cx, cy, cz, foliage(cx, cy, cz));
                        }
                    }
                }
            }
        }
    }

    /** A rounded azalea mound {@code r} across, standing on the lawn under {@code y}. */
    private static void bush(Voxels v, int side, int x, int y, int z, int r) {
        int cx = side * x;
        for (int dy = 0; dy < r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double size = (dx * dx + dz * dz) / (r * r + 0.5) + dy * dy / (double) (r * r);
                    if (size <= 1 && v.isAir(cx + dx, y + dy, z + dz) && !v.isAir(cx + dx, y + dy - 1, z + dz)) {
                        v.set(cx + dx, y + dy, z + dz, foliage(cx + dx, y + dy, z + dz));
                    }
                }
            }
        }
    }

    /** An open timber frame across the line of sight from the course, its beam hung with leaves and lanterns. */
    private static void frame(Voxels v, int side, int x, int y, int z) {
        int fx = side * x;
        for (int dz : new int[]{-4, 4}) {
            v.fill(fx, y, z + dz, fx, y + 8, z + dz, POST);
        }
        v.fill(fx, y + 9, z - 5, fx, y + 9, z + 5, Blocks.axis("stripped_spruce_log", 'z'));
        v.set(fx, y + 9, z - 6, Blocks.stairs("spruce_stairs", Facing.SOUTH, true));
        v.set(fx, y + 9, z + 6, Blocks.stairs("spruce_stairs", Facing.NORTH, true));
        v.fill(fx, y + 10, z - 1, fx, y + 10, z + 1, BLOSSOM);
        for (int dz = -5; dz <= 5; dz++) {
            int length = dz == -4 || dz == 4 ? 0 : 1 + (int) (Texture.noise(Math.abs(fx), y, z + dz, 2) * 6);
            for (int k = 1; k <= length; k++) {
                v.set(fx, y + 9 - k, z + dz, foliage(fx, y + 9 - k, z + dz));
            }
        }
        v.set(fx, y + 10, z - 6, "lantern");
        v.set(fx, y + 10, z + 6, "lantern");
    }

    /**
     * A bare olive culm {@code width} by {@code depth} standing on the block under {@code y}, its cells at
     * {@code side * (x + a)}: chunky segments two to four tall, each a block over from the last, a block thinner
     * over the upper half. A thick one now and then puts out an arm that turns up, like a cactus; one in four wears
     * a tuft of leaves.
     */
    private static void stalk(Voxels v, int side, int x, int y, int z, int width, int depth, int height) {
        int ox = 0;
        int oz = 0;
        int k = 0;
        for (int segment = 0; k < height; segment++) {
            // each segment steps over from the last, back and forth round the foot
            if (segment > 0 && Texture.noise(x, y + segment, z + 1, 1) < 0.5) {
                ox = 1 - ox;
            } else if (segment > 0) {
                oz = 1 - oz;
            }
            int run = 2 + (int) (Texture.noise(x, y + segment, z, 1) * 3);
            int thin = k * 5 > height * 3 ? 1 : 0;
            int w = Math.max(1, width - thin);
            int d = Math.max(1, depth - thin);
            for (int end = Math.min(height, k + run); k < end; k++) {
                for (int a = 0; a < w; a++) {
                    for (int b = 0; b < d; b++) {
                        int cx = side * (x + ox + a);
                        v.set(cx, y + k, z + oz + b, culm(cx, y + k, z + oz + b, y));
                    }
                }
            }
            double arm = Texture.noise(x, y + segment, z + 3, 1);
            if (width >= 2 && segment > 0 && k < height - 3 && arm > 0.6) {
                Facing f = Facing.values()[(int) (Texture.noise(x, y + segment, z + 4, 1) * 4)];
                int ax = f.dx() > 0 ? ox + w : f.dx() < 0 ? ox - 1 : ox;
                int az = f.dz() > 0 ? oz + d : f.dz() < 0 ? oz - 1 : oz;
                int rise = 2 + (int) (Texture.noise(x, y + segment, z + 5, 1) * 3);
                for (int j = 0; j < 2; j++) {
                    int cx = side * (x + ax + j * f.dx());
                    v.set(cx, y + k - 2, z + az + j * f.dz(), culm(cx, y + k - 2, z + az, y));
                }
                for (int j = 1; j <= rise; j++) {
                    int cx = side * (x + ax + f.dx());
                    v.set(cx, y + k - 2 + j, z + az + f.dz(), culm(cx, y + k - 2 + j, z + az, y));
                }
            }
        }
        if (Texture.noise(x, y, z + 2, 1) < 0.75) {
            return;
        }
        int tuft = y + height;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int cx = side * (x + ox + a);
                if (Math.abs(a) + Math.abs(b) < 2 && v.isAir(cx, tuft, z + oz + b)) {
                    v.set(cx, tuft, z + oz + b, foliage(cx, tuft, z + oz + b));
                }
            }
        }
    }

    /** Culm skin: moss at the foot, then olive with moss in patches stretched up the stem. */
    private static String culm(int x, int y, int z, int foot) {
        return y - foot < 2 ? "moss_block"
                : Texture.mix(Math.abs(x), y / 4, z, 2, "lime_terracotta", "lime_terracotta", "moss_block");
    }

    /** Flowers in clusters and tufts of grass over every open lawn. */
    private static void bloom(Voxels v) {
        List<int[]> lawns = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (state.equals("minecraft:grass_block") && v.isAir(x, y + 1, z)) {
                lawns.add(new int[]{x, y + 1, z});
            }
        });
        for (int[] at : lawns) {
            int ax = Math.abs(at[0]);
            double n = Texture.noise(ax, 0, at[2], 3);
            if (n < 0.54) {
                continue;
            }
            double pick = Texture.noise(ax, 1, at[2], 2);
            v.set(at[0], at[1], at[2], n < 0.66 ? "short_grass"
                    : pick < 0.2 ? "oxeye_daisy" : pick < 0.55 ? "cornflower" : "azure_bluet");
        }
    }

    /** A post of stripped spruce standing at walking level {@code level}, capped with bark. */
    private static void column(Voxels v, int x, int level, int z, int height) {
        v.fill(x, level, z, x, level + height - 2, z, POST);
        v.set(x, level + height - 1, z, "spruce_log");
    }

    /** The yellow checkpoint flag, standing on the block under {@code y} and facing {@code toward}. */
    private static void flag(Voxels v, int x, int y, int z, Facing toward) {
        v.set(x, y, z, "yellow_banner[rotation=" + (toward.ordinal() * 4 + 8) % 16 + "]");
    }

    /**
     * Stepping stone under a leg whose bridge is at {@code bridge}: a sawn log stub whose top is two lower, so a
     * runner can drop onto it for free but needs one block to climb back up. Two high steps cannot be jumped.
     */
    private static void stump(Voxels v, int x0, int z0, int x1, int z1, int bridge) {
        int top = bridge - 3;
        v.fill(x0, top, z0, x1, top, z1, "stripped_oak_log");
        v.fill(x0, top - 1, z0, x1, top - 2, z1, "oak_log");
        v.set(x0, top - 3, z0, "oak_fence");
    }

    /** The space a leg may be built in, eight high from {@code floor}. */
    private static void corridor(List<Marker> markers, int x0, int z0, int x1, int z1, int floor) {
        markers.add(Marker.at("corridor_min", Math.min(x0, x1), floor, Math.min(z0, z1)));
        markers.add(Marker.at("corridor_max", Math.max(x0, x1), floor + 7, Math.max(z0, z1)));
    }

    /**
     * Rock under the blocks of row {@code top} inside a box: a cliff two deep at the rim, then terraces stepping in
     * to a broad blunt bottom about as deep as the island is narrow, with lumps hanging under the bigger ones. Small
     * islands taper in sandstone alone; on the bigger ones it sits on a dark base whose edge wanders. In the arena
     * nothing reaches under {@code VOID_Y + 8}.
     */
    private static void underside(Voxels v, int xa, int za, int xb, int zb, int top) {
        int x0 = Math.min(xa, xb);
        int x1 = Math.max(xa, xb);
        int z0 = Math.min(za, zb);
        int z1 = Math.max(za, zb);
        int width = Math.min(x1 - x0, z1 - z0) + 1;
        // small islands use the depth they may have, so they taper instead of standing on a stem
        int cap = (int) Math.round(0.6 * width) + (width < 9 ? 4 : 2);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (v.isAir(x, top, z)) {
                    continue;
                }
                int ax = Math.abs(x);
                int edge = Math.min(Math.min(run(v, x, top, z, 1, 0, x1 - x), run(v, x, top, z, -1, 0, x - x0)),
                        Math.min(run(v, x, top, z, 0, 1, z1 - z), run(v, x, top, z, 0, -1, z - z0)));
                // two scales of wobble and a slope that changes round the island, so the terraces never ring it
                double jitter = (Texture.noise(ax, 0, z, 3) - 0.5) * 2.2 + (Texture.noise(ax, 1, z, 6) - 0.5) * 3;
                // a small island hangs as a chunk with a deeper rim, so it never narrows to a stem
                int rim = width < 9 ? 4 : 2;
                double half = Math.max(1.0, (width - 1) / 2 - (width < 9 ? 0.5 : 0));
                double slope = (cap - rim) / half * (0.75 + 0.5 * Texture.noise(ax, 2, z, 5));
                // the middle hangs to the full depth, so the bottom stays broad and blunt
                int depth = 2 * edge + 2 >= width ? cap : Math.min(cap, Math.max(1,
                        (int) Math.round(rim + slope * edge + Math.min(1.3, width / 8.0) * jitter)));
                double lump = Texture.noise(ax, 7, z, 3);
                if (width >= 12 && depth >= cap - 1 && lump > 0.8) {
                    depth += 2 + (int) ((lump - 0.8) * 10);
                }
                boolean inside = ax <= ARENA_X && z >= ARENA_NORTH && z <= ARENA_SOUTH;
                if (inside) {
                    depth = Math.min(depth, top - VOID_Y - 8);
                }
                for (int k = 1; k <= depth; k++) {
                    int y = top - k;
                    boolean base = width >= 12 && k > cap * 0.62 + (Texture.noise(ax, y, z, 3) - 0.5) * 2;
                    v.set(x, y, z, base ? Texture.mix(ax, y / 3, z, 3, "dripstone_block", "dripstone_block",
                            "packed_mud") : sand(x, y, z));
                }
            }
        }
    }

    /** How many blocks of row {@code y} follow this one in a direction, looking at most {@code limit} far. */
    private static int run(Voxels v, int x, int y, int z, int dx, int dz, int limit) {
        int k = 0;
        while (k < limit && !v.isAir(x + dx * (k + 1), y, z + dz * (k + 1))) {
            k++;
        }
        return k;
    }

    /** Sandstone in patches stretched three times taller than wide, so it reads as hanging rock. */
    private static String sand(int x, int y, int z) {
        return Texture.mix(Math.abs(x), y / 3, z, 3, "sandstone", "sandstone", "smooth_sandstone");
    }
}
