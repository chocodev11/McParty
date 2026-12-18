package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Laser Tag on the roofs of a city block by day, 72x72. Nine flat roofs stand at three heights: the base level
 * {@link #R0}, {@link #R1} four higher and {@link #R2} four above that. Alleys five wide run between them, their floor
 * {@link #ALLEY} four below the lowest roof, so a fall costs time and never a life: every alley has two flights of
 * stairs back up and most have a jump pad.
 * <p>
 * The three base roofs form a valley through the middle (A2, B2, C2); the taller roofs flank it, so the long views are
 * across the valley and over the alleys. West of the valley the roofs are cut by alleys and joined by plank and steel
 * bridges (flat between equal roofs, a ramp where they differ by four). East of it the roofs touch and climb in
 * terraces: stairs and jump pads lead up the walls between them.
 * <p>
 * The buildings wear three facades, light stone brick, red brick and sandstone (and a pale concrete for the towers
 * outside), cut with pilasters, recessed windows over slab sills, shop awnings and a stair cornice under the roofline.
 * Red is the one accent: the dashes along every roof edge, the awnings, the rails of the bridges and the signs. Roofs
 * are furnished with air handlers, vent stacks, brick chimneys, crates, stair huts, skylights, billboards and water
 * tanks on legs (a ladder on the tank stops under a hood, so no lid can be climbed), plus low pieces two high that give
 * every roof something to peek round; the edges of the highest roofs that look down on a lower one carry a few of the
 * low walls as a lip. Every roof carries at least eight pieces, kept three blocks apart (two for the lips) and off the
 * lanes and mouths reserved for bridges, flights and jump pads, so every way stays three wide. The rims are parapets
 * that no roof beside them can climb, and a ring of towers that step in as they rise closes the city outside the box.
 * The inside of every building is hollow behind a shell three blocks thick, so the template stays light.
 * <p>
 * Markers: 17 {@code spawn}s, at least four on every height, listed spot by spot so the first n keep a small party
 * apart, and eight {@code jump_pad}s, each a 2x2 copper slab (the marker is its centre, half a block up) that throws a
 * runner onto the roof across the alley or up the wall in front of it.
 */
public final class LaserTagRooftops {

    public static final String ID = "laser_tag@rooftops";
    public static final String TEMPLATE = "laser_tag_rooftops";

    /** Walking level of the alleys; the floor is the block below. */
    static final int ALLEY = 60;
    /** Walking levels of the roofs. */
    static final int R0 = ALLEY + 4;
    static final int R1 = ALLEY + 8;
    static final int R2 = ALLEY + 12;
    /** Playable cells run from LOW to HIGH on both axes; the parapets stand on the rim just outside. */
    static final int LOW = -36;
    static final int HIGH = 35;

    private static final int RIM_LOW = LOW - 1;
    private static final int RIM_HIGH = HIGH + 1;
    private static final int FLOOR = ALLEY - 1;
    private static final int BASE = ALLEY - 2;
    private static final int SPAN = 58;
    private static final int SKY = ALLEY + 60;
    private static final int ALLEY_WIDTH = 5;

    /** Solid stand-in for what is inside a building; {@link #hollow} empties what nobody sees and repaints the rest. */
    private static final String FILL = "cobblestone";
    private static final String LIGHT = "ochre_froglight";
    private static final String ACCENT = "red_concrete";
    private static final String ACCENT_STEPS = "red_nether_brick_stairs";
    private static final String PALE_STEPS = "smooth_quartz_stairs";
    private static final String COPPER = "oxidized_cut_copper";
    private static final String STEPS = "stone_brick_stairs";
    private static final String STEP_BLOCK = "smooth_stone";
    /** What shows behind the glass of a window. */
    private static final String BACKING = "gray_concrete";

    /** How a facade is cut: windows between piers, continuous ribbons, or single openings in a solid wall. */
    private enum Cut { GRID, RIBBON, PUNCHED }

    /**
     * {@code roof} is the surface of a tower top: blocks of one tone with the walls, so the tops read calm.
     * {@code cornice} is the stair that runs under the roofline and {@code sill} the slab under a window.
     */
    private record Style(Cut cut, String[] wall, String pier, String trim, String band, int bay, String[] roof,
                         String cornice, String sill) {
    }

    private static final Style STONE = new Style(Cut.GRID, new String[]{"stone_bricks", "andesite", "stone_bricks"},
            "polished_andesite", "smooth_stone", "smooth_stone", 4, new String[]{"stone", "andesite", "polished_andesite"},
            "polished_andesite_stairs", "smooth_stone_slab");
    private static final Style BRICK = new Style(Cut.PUNCHED, new String[]{"bricks", "bricks", "mud_bricks"},
            "bricks", "stone_bricks", "mud_bricks", 4, new String[]{"stone", "andesite", "stone"},
            "brick_stairs", "brick_slab");
    private static final Style SAND = new Style(Cut.GRID, new String[]{"cut_sandstone", "cut_sandstone", "sandstone",
            "smooth_sandstone"}, "stripped_birch_log", "smooth_sandstone", "smooth_sandstone", 5,
            new String[]{"smooth_sandstone", "sandstone", "cut_sandstone"}, "sandstone_stairs", "cut_sandstone_slab");
    private static final Style CONCRETE = new Style(Cut.RIBBON,
            new String[]{"light_gray_concrete", "light_gray_concrete", "white_concrete"}, "smooth_stone", "smooth_stone",
            "gray_concrete", 6, new String[]{"light_gray_concrete", "andesite", "stone"}, "polished_andesite_stairs",
            "smooth_stone_slab");

    private record Roof(int x0, int z0, int x1, int z1, int level, Style style) {
        int deck() {
            return level - 1;
        }
    }

    private static final Roof A1 = new Roof(RIM_LOW, RIM_LOW, -16, -17, R1, STONE);
    private static final Roof A2 = new Roof(-10, RIM_LOW, 9, -17, R0, BRICK);
    private static final Roof A3 = new Roof(10, RIM_LOW, RIM_HIGH, -17, R2, SAND);
    private static final Roof B1 = new Roof(RIM_LOW, -11, -22, 10, R1, BRICK);
    private static final Roof B2 = new Roof(-16, -11, 5, 10, R0, SAND);
    private static final Roof B3 = new Roof(6, -16, RIM_HIGH, 10, R1, STONE);
    private static final Roof C1 = new Roof(RIM_LOW, 16, -23, RIM_HIGH, R2, SAND);
    private static final Roof C2 = new Roof(-17, 16, 5, RIM_HIGH, R0, STONE);
    private static final Roof C3 = new Roof(6, 16, RIM_HIGH, RIM_HIGH, R1, BRICK);
    static final List<Roof> ROOFS = List.of(A1, A2, A3, B1, B2, B3, C1, C2, C3);

    /** The roofs as {x0, z0, x1, z1, walking level}, the parapet rim included. */
    static List<int[]> roofs() {
        return ROOFS.stream().map(r -> new int[]{r.x0(), r.z0(), r.x1(), r.z1(), r.level()}).toList();
    }

    /** The alleys as cell rectangles {x0, z0, x1, z1}, which the test walks. */
    static final int[][] ALLEYS = {
            {-15, LOW, -11, -17},
            {LOW, -16, 5, -12},
            {-21, -11, -17, 10},
            {LOW, 11, HIGH, 15},
            {-22, 16, -18, HIGH}};

    /** Spawn spots as {x, z, walking level, x and z of the spot it looks at}. */
    private static final int[][] SPOTS = {
            {25, -32, R2, 17, -24}, {-28, 28, R2, -28, 20}, {-34, -31, R1, -34, -23}, {33, 25, R1, 25, 25},
            {-14, -2, R0, -6, -2}, {-4, -29, R0, -4, -21}, {-1, 29, R0, 3, 22}, {12, -2, R1, 20, -2},
            {-32, 0, R1, -26, 0}, {30, 7, R1, 30, -1}, {16, 30, R1, 16, 22}, {-2, 8, R0, -10, 8},
            {-15, 33, R0, -7, 33}, {29, -19, R2, 21, -19}, {7, -32, R0, 7, -22}, {-34, 19, R2, -34, 27}};

    /** Steps, deck and beam of a bridge. */
    private record Deck(String[] plate, String edge, String steps, String edgeSteps, String beam) {
    }

    /** Dark plates over the taller roofs, whose decks are light. */
    private static final Deck STEEL = new Deck(new String[]{"polished_deepslate", "deepslate_tiles"}, ACCENT,
            "polished_deepslate_stairs", ACCENT_STEPS, "polished_deepslate");
    /** Light plates over the base roofs, whose decks are dark. */
    private static final Deck GRATE = new Deck(new String[]{"polished_andesite", "polished_andesite", "andesite"}, ACCENT,
            "polished_andesite_stairs", ACCENT_STEPS, "polished_deepslate");

    /** A block set next to a wall once everything else stands. */
    private record Bit(int x, int y, int z, String block) {
    }

    @FunctionalInterface
    private interface FaceCell {
        void at(int x, int y, int z, Facing out, int u, int length);
    }

    private final Voxels v;
    private final List<Marker> markers = new ArrayList<>();
    /** Cells that furniture must leave alone: bridge mouths and the lanes in which jump pads throw runners. */
    private final Set<Long> reserved = new HashSet<>();
    private final List<int[]> placed = new ArrayList<>();
    /** Cells within three of a flight: a piece there would leave a way of one or two cells beside the steps. */
    private final Set<Long> keepOff = new HashSet<>();
    /** The lanes in front of the jump pads, where a throw lands and nothing may stand. */
    private final Set<Long> lanes = new HashSet<>();
    /** The flights cut into a roof, as {x0, z0, x1, z1, ex, ez, direction, roof}, to be lined with walls once the roof is furnished. */
    private final List<int[]> cuts = new ArrayList<>();
    /** The bridges and terrace flights that climb, as {x0, z0, x1, z1, level at the high end}: platforms above the lower roof beside them. */
    private final List<int[]> ramps = new ArrayList<>();

    private LaserTagRooftops(Voxels v) {
        this.v = v;
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-SPAN, BASE, -SPAN, SPAN - 1, SKY, SPAN - 1);
        LaserTagRooftops map = new LaserTagRooftops(v);
        map.draw();
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, -5.5, R0, 0.5, 180.0f, 0.0f,
                RIM_LOW, ALLEY - 2, RIM_LOW, RIM_HIGH, R2 + 12, RIM_HIGH);
        return new GreyboxMap(ID, "Sân Thượng", arena, v, map.markers);
    }

    private void draw() {
        base();
        for (Roof r : ROOFS) {
            v.fill(r.x0(), FLOOR, r.z0(), r.x1(), r.deck() - 1, r.z1(), FILL);
        }
        for (Roof r : ROOFS) {
            deck(r);
        }
        caps();
        for (Roof r : ROOFS) {
            facades(r, ALLEY);
        }
        connectors();
        pads();
        alleys();
        furniture();
        for (int[] s : SPOTS) {
            reserve(s[0] - 2, s[1] - 2, s[0] + 2, s[1] + 2);
        }
        for (Roof r : ROOFS) {
            scatter(r, 10, 17 + r.x0() * 31L + r.z0());
        }
        for (int[] cut : cuts) {
            rails(ROOFS.get(cut[7]), Facing.values()[cut[6]], cut[0], cut[1], cut[2], cut[3], cut[4], cut[5]);
        }
        rims();
        for (Roof r : ROOFS) {
            relief(r, ALLEY, false);
        }
        spawns();
        scenery();
        hollow();
    }

    // ---- ground and walls ----

    private static boolean inArena(int x, int z) {
        return x >= RIM_LOW && x <= RIM_HIGH && z >= RIM_LOW && z <= RIM_HIGH;
    }

    /** The ground is two thick where players walk and one thick in the city round the arena, which nobody reaches. */
    private void base() {
        for (int x = -SPAN; x < SPAN; x++) {
            for (int z = -SPAN; z < SPAN; z++) {
                if (inArena(x, z)) {
                    v.fill(x, BASE, z, x, FLOOR - 1, z, FILL);
                }
                v.set(x, FLOOR, z, Texture.mix(x, 0, z, 4, "gray_concrete", "gray_concrete", "polished_blackstone",
                        "blackstone"));
            }
        }
    }

    /** Roofs get lighter with height: slate on the valley floor, stone on the middle roofs, pale stone on the tops. */
    private static String deckBlock(int level, int x, int z) {
        return switch (level) {
            case R0 -> Texture.mix(x, 0, z, 5, "deepslate_tiles", "polished_deepslate", "deepslate_tiles", "cobbled_deepslate");
            case R1 -> Texture.mix(x, 0, z, 5, "stone", "andesite", "polished_andesite", "stone");
            default -> Texture.mix(x, 0, z, 5, "smooth_stone", "light_gray_concrete", "polished_andesite");
        };
    }

    /** Roof surface; the edge row, with its red dashes, belongs to the facade. */
    private void deck(Roof r) {
        for (int x = r.x0(); x <= r.x1(); x++) {
            for (int z = r.z0(); z <= r.z1(); z++) {
                v.set(x, r.deck(), z, deckBlock(r.level(), x, z));
            }
        }
    }

    /**
     * Highest walking level of the roofs, other than {@code own}, within a jump of a rim cell. A parapet or wall stands
     * three above it, so nobody on a roof can hop up onto the rim and leave the box.
     */
    private static int nearestTop(int x, int z, Roof own) {
        int top = R0;
        for (Roof o : ROOFS) {
            if (o != own && x >= o.x0() - 4 && x <= o.x1() + 4 && z >= o.z0() - 4 && z <= o.z1() + 4) {
                top = Math.max(top, o.level());
            }
        }
        return top;
    }

    /** The ends of the alleys at the edge of the block are closed by a wall that no roof beside them can climb. */
    private void caps() {
        for (int[] end : new int[][]{{-15, RIM_LOW, -11, RIM_LOW}, {RIM_LOW, -16, RIM_LOW, -12},
                {RIM_LOW, 11, RIM_LOW, 15}, {RIM_HIGH, 11, RIM_HIGH, 15}, {-22, RIM_HIGH, -18, RIM_HIGH}}) {
            for (int x = end[0]; x <= end[2]; x++) {
                for (int z = end[1]; z <= end[3]; z++) {
                    for (int y = FLOOR; y <= nearestTop(x, z, null) + 2; y++) {
                        v.set(x, y, z, Texture.mix(x, y, z, 4, STONE.wall()));
                    }
                }
            }
        }
    }

    private void eachFace(Roof r, int from, FaceCell cell) {
        for (Facing out : Facing.values()) {
            boolean alongX = out.dx() == 0;
            int length = alongX ? r.x1() - r.x0() : r.z1() - r.z0();
            for (int u = 0; u <= length; u++) {
                int x = alongX ? r.x0() + u : out.dx() > 0 ? r.x1() : r.x0();
                int z = alongX ? out.dz() > 0 ? r.z1() : r.z0() : r.z0() + u;
                for (int y = from; y <= r.deck(); y++) {
                    if (v.isAir(x + out.dx(), y, z + out.dz())) {
                        cell.at(x, y, z, out, u, length);
                    }
                }
            }
        }
    }

    /** The facades of a roof's walls from the row {@code from} up, which a tier that steps in starts above its base. */
    private void facades(Roof r, int from) {
        eachFace(r, from, (x, y, z, out, u, length) -> facade(r, x, y, z, out, u, length));
    }

    private static String pier(Style s) {
        return s.pier().contains("log") ? Blocks.axis(s.pier(), 'y') : s.pier();
    }

    /** The first free row above whatever stands under the cell. */
    private int feetOut(int x, int y, int z) {
        for (int yy = y - 1; yy >= BASE; yy--) {
            if (!v.isAir(x, yy, z)) {
                return yy + 1;
            }
        }
        return BASE;
    }

    /**
     * One cell of a facade; {@code u} runs along it to {@code length}. Four rows to a storey: sill course, two of
     * window, band. The top storey gives its upper window row to the frieze under the cornice. A window whose sill is
     * two or more above what stands outside is set back, glass one deep with a slab sill in the opening; lower ones are
     * flush, because nobody may stand in a niche.
     */
    private void facade(Roof r, int x, int y, int z, Facing out, int u, int length) {
        Style s = r.style();
        int top = r.deck() - y;
        if (top == 0) {
            v.set(x, y, z, (x + z & 7) < 2 ? ACCENT : s.trim());
            return;
        }
        int h = y - ALLEY;
        int row = h & 3;
        int m = Math.floorMod(u - length % s.bay() / 2, s.bay());
        if (u == 0 || u == length || m == 0 && s.cut() != Cut.PUNCHED) {
            v.set(x, y, z, pier(s));
            return;
        }
        boolean glassRow = row == 1 || row == 2 && top != 1;
        if (!glassRow || s.cut() == Cut.PUNCHED && m != 1 && m != 2) {
            boolean band = row == 3 || top == 1 || row == 0 && (h == 0 || s.cut() == Cut.RIBBON);
            v.set(x, y, z, band ? s.band() : Texture.mix(x, y, z, 4, s.wall()));
            return;
        }
        int bay = Math.floorDiv(u - length % s.bay() / 2, s.bay());
        boolean pale = Texture.noise(bay * 5 + r.x0() * 3, h / 4 * 3 + out.ordinal() * 11, r.z0(), 1) < 0.3;
        String glass = pale ? "white_stained_glass" : "light_blue_stained_glass";
        int bottom = row == 1 ? y : y - 1;
        if (bottom - feetOut(x + out.dx(), y, z + out.dz()) >= 2) {
            v.set(x, y, z, row == 1 ? Blocks.slab(s.sill(), false) : Voxels.AIR);
            v.set(x - out.dx(), y, z - out.dz(), glass);
            v.set(x - 2 * out.dx(), y, z - 2 * out.dz(), BACKING);
            return;
        }
        v.set(x, y, z, glass);
        v.set(x - out.dx(), y, z - out.dz(), BACKING);
    }

    /**
     * Pilasters, the cornice, shop awnings and, on the towers, a string course in the cells next to the facades.
     * Nothing stands where a flight, a bridge or a pad needs room. On the alley faces of the block a pilaster keeps off
     * the corners, so the alley never has a slot of one or two cells beside it, and the cornice is dropped where it
     * would run for fewer than three cells (the ledge it makes is reached by dropping off the roof above it and is
     * counted with the steps). Walls that a roof stands beside get none of it: any ledge there could be stood on.
     */
    private void relief(Roof r, int from, boolean towers) {
        Style s = r.style();
        List<Bit> bits = new ArrayList<>();
        Map<Integer, Bit> cornice = new TreeMap<>();
        eachFace(r, from, (x, y, z, out, u, length) -> {
            int ox = x + out.dx();
            int oz = z + out.dz();
            int top = r.deck() - y;
            if (top == 0 || !v.contains(ox, y, oz)) {
                return;
            }
            boolean free = towers || ox < RIM_LOW || ox > RIM_HIGH || oz < RIM_LOW || oz > RIM_HIGH;
            int feet = feetOut(ox, y, oz);
            if (!free && (feet != ALLEY || reserved.contains(key(ox, oz)))) {
                return;
            }
            int m = Math.floorMod(u - length % s.bay() / 2, s.bay());
            boolean pilaster = free ? u == 0 || u == length || m == 0
                    : m == 0 && u >= 3 && u <= length - 3 && roomBeside(ox, oz, out);
            if (top == 1) {
                cornice.put(out.ordinal() * 10_000 + u, new Bit(ox, y, oz, Blocks.stairs(s.cornice(), out, true)));
            } else if (pilaster) {
                bits.add(new Bit(ox, y, oz, pier(s)));
            } else if (y == ALLEY + 2 && feet == ALLEY && !(u == 0 || u == length)) {
                bits.add(new Bit(ox, y, oz, Blocks.stairs((u & 1) == 0 ? ACCENT_STEPS : PALE_STEPS, out.opposite(), false)));
            } else if (towers && (y - ALLEY & 3) == 0 && y > ALLEY) {
                bits.add(new Bit(ox, y, oz, Blocks.slab(s.sill(), false)));
            }
        });
        for (int id : cornice.keySet()) {
            int run = 1;
            for (int k = id - 1; cornice.containsKey(k); k--) {
                run++;
            }
            for (int k = id + 1; cornice.containsKey(k); k++) {
                run++;
            }
            if (run >= 3) {
                bits.add(cornice.get(id));
            }
        }
        for (Bit bit : bits) {
            if (v.isAir(bit.x(), bit.y(), bit.z())) {
                v.set(bit.x(), bit.y(), bit.z(), bit.block());
            }
        }
    }

    /** Whether three cells of floor stand free on both sides of a pilaster, so no slot is left between it and a dumpster. */
    private boolean roomBeside(int x, int z, Facing out) {
        int ax = Math.abs(out.dz());
        int az = Math.abs(out.dx());
        for (int k = 1; k <= 3; k++) {
            for (int y = ALLEY; y <= ALLEY + 1; y++) {
                if (!v.isAir(x + k * ax, y, z + k * az) || !v.isAir(x - k * ax, y, z - k * az)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The parapets on the rim, three high above the walking level. */
    private void rims() {
        for (Roof r : ROOFS) {
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    if (x != RIM_LOW && x != RIM_HIGH && z != RIM_LOW && z != RIM_HIGH) {
                        continue;
                    }
                    int top = Math.max(r.level(), nearestTop(x, z, r)) + 3;
                    for (int y = r.level(); y < top; y++) {
                        boolean lamp = y == r.level() + 1 && Math.floorMod(x + z, 9) == 4;
                        boolean coping = y == top - 1;
                        v.set(x, y, z, lamp ? LIGHT : coping ? r.style().trim() : Texture.mix(x, y, z, 4, r.style().wall()));
                    }
                }
            }
        }
    }

    // ---- connectors ----

    private void connectors() {
        // alleys back up: four steps into a base roof, eight into a roof one level higher
        flight(-10, -33, -10, -31, Facing.EAST, ALLEY, 4, A2);
        flight(-10, -23, -10, -20, Facing.EAST, ALLEY, 4, A2);
        flight(-16, -8, -16, -5, Facing.EAST, ALLEY, 4, B2);
        flight(-16, 4, -16, 7, Facing.EAST, ALLEY, 4, B2);
        flight(-17, 19, -17, 22, Facing.EAST, ALLEY, 4, C2);
        flight(-17, 26, -17, 29, Facing.EAST, ALLEY, 4, C2);
        flight(-2, -17, 1, -17, Facing.NORTH, ALLEY, 4, A2);
        flight(-36, -11, -33, -11, Facing.SOUTH, ALLEY, 8, B1);
        flight(2, 10, 5, 10, Facing.NORTH, ALLEY, 4, B2);
        flight(-28, 10, -25, 10, Facing.NORTH, ALLEY, 8, B1);
        flight(2, 16, 5, 16, Facing.SOUTH, ALLEY, 4, C2);
        flight(24, 10, 27, 10, Facing.NORTH, ALLEY, 8, B3);
        flight(10, 16, 13, 16, Facing.SOUTH, ALLEY, 8, C3);
        // terraces in the east: steps on the lower roof against the wall of the higher
        flight(2, -8, 2, -5, Facing.EAST, R0, 4, null);
        flight(2, 29, 2, 32, Facing.EAST, R0, 4, null);
        flight(6, -20, 9, -20, Facing.SOUTH, R0, 4, null);
        flight(14, -13, 17, -13, Facing.NORTH, R1, 4, null);
        flight(28, -13, 31, -13, Facing.NORTH, R1, 4, null);

        bridge(-11, -27, -11, -24, Facing.WEST, R0, R1);
        bridge(-17, -4, -17, -1, Facing.WEST, R0, R1);
        bridge(-29, -16, -26, -16, Facing.SOUTH, R1, R1);
        bridge(-6, -16, -3, -16, Facing.SOUTH, R0, R0);
        bridge(-4, 11, -1, 11, Facing.SOUTH, R0, R0);
        bridge(-33, 11, -30, 11, Facing.SOUTH, R1, R2);
        bridge(17, 11, 20, 11, Facing.SOUTH, R1, R1);
    }

    /**
     * A flight of {@code rise} steps, three or four wide; {@code first} is the row of cells at its foot, {@code from}
     * the walking level there. Inside a building ({@code roof} given) it is carved into it, with the walls of the cut
     * in the building's own stone; otherwise it stands on the lower roof against a higher wall.
     */
    private void flight(int xa, int za, int xb, int zb, Facing up, int from, int rise, Roof roof) {
        int x0 = Math.min(xa, xb);
        int x1 = Math.max(xa, xb);
        int z0 = Math.min(za, zb);
        int z1 = Math.max(za, zb);
        // the flight, its top and the three rows before its foot
        int ex = up.dx() * (rise - 1);
        int ez = up.dz() * (rise - 1);
        int ax = -3 * up.dx();
        int az = -3 * up.dz();
        // the rail of a cut takes one more cell beside it
        int mx = up.dx() == 0 && roof != null ? 4 : 3;
        int mz = up.dz() == 0 && roof != null ? 4 : 3;
        for (int x = Math.min(x0, x0 + ex) - mx; x <= Math.max(x1, x1 + ex) + mx; x++) {
            for (int z = Math.min(z0, z0 + ez) - mz; z <= Math.max(z1, z1 + ez) + mz; z++) {
                keepOff.add(key(x, z));
            }
        }
        if (roof == null) {
            ramps.add(new int[]{Math.min(x0, x0 + ex), Math.min(z0, z0 + ez), Math.max(x1, x1 + ex), Math.max(z1, z1 + ez),
                    from + rise});
        }
        reserve(Math.min(x0 + ax, x0 + ex) - 1, Math.min(z0 + az, z0 + ez) - 1, Math.max(x1 + ax, x1 + ex) + 1,
                Math.max(z1 + az, z1 + ez) + 1);
        for (int k = 0; k < rise; k++) {
            int stand = from + 1 + k;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int cx = x + up.dx() * k;
                    int cz = z + up.dz() * k;
                    if (stand - 2 >= from) {
                        v.fill(cx, from, cz, cx, stand - 2, cz, STEP_BLOCK);
                    }
                    if (roof != null) {
                        v.clear(cx, stand, cz, cx, roof.deck(), cz);
                    }
                    v.set(cx, stand - 1, cz, Blocks.stairs(STEPS, up, false));
                }
            }
            if (k == rise - 1) {
                // the three rows beyond the top step stay free
                for (int r = 1; r <= 3; r++) {
                    reserve(x0 + up.dx() * (k + r) - Math.abs(up.dz()), z0 + up.dz() * (k + r) - Math.abs(up.dx()),
                            x1 + up.dx() * (k + r) + Math.abs(up.dz()), z1 + up.dz() * (k + r) + Math.abs(up.dx()));
                }
            }
            if (roof == null) {
                continue;
            }
            // the cut shows its own wall rather than the stone of the fill
            boolean alongX = up.dx() == 0;
            for (int y = stand; y < roof.deck(); y++) {
                for (int side : new int[]{-1, 1}) {
                    int cx = (alongX ? side < 0 ? x0 - 1 : x1 + 1 : x0) + up.dx() * k;
                    int cz = (alongX ? z0 : side < 0 ? z0 - 1 : z1 + 1) + up.dz() * k;
                    v.set(cx, y, cz, Texture.mix(cx, y, cz, 4, roof.style().wall()));
                }
            }
        }
        if (roof != null) {
            cuts.add(new int[]{x0, z0, x1, z1, ex, ez, up.ordinal(), ROOFS.indexOf(roof)});
        }
        if (from == ALLEY) {
            // a light let into the floor at each end of the foot row, so the way up shows at night
            int fx = up.dx() > 0 ? x0 - 1 : up.dx() < 0 ? x1 + 1 : 0;
            int fz = up.dz() > 0 ? z0 - 1 : up.dz() < 0 ? z1 + 1 : 0;
            boolean alongZ = up.dx() != 0;
            v.set(alongZ ? fx : x0, FLOOR, alongZ ? z0 : fz, LIGHT);
            v.set(alongZ ? fx : x1, FLOOR, alongZ ? z1 : fz, LIGHT);
        }
    }

    /**
     * A stretch of the building's own wall along each side of a cut, two high under a slab: it closes the stair well
     * and is cover. It is left out where a taller platform could drop onto it or where something else stands.
     */
    private void rails(Roof roof, Facing up, int x0, int z0, int x1, int z1, int ex, int ez) {
        boolean lateralX = up.dx() == 0;
        for (int side : new int[]{-1, 1}) {
            int rx0 = lateralX ? side < 0 ? x0 - 1 : x1 + 1 : Math.min(x0, x0 + ex);
            int rx1 = lateralX ? rx0 : Math.max(x1, x1 + ex);
            int rz0 = lateralX ? Math.min(z0, z0 + ez) : side < 0 ? z0 - 1 : z1 + 1;
            int rz1 = lateralX ? Math.max(z1, z1 + ez) : rz0;
            int level = roof.level();
            // a strip of one or two cells between the wall and an edge of the roof is closed by running the wall on to the edge
            int minX = Math.max(roof.x0(), LOW);
            int maxX = Math.min(roof.x1(), HIGH);
            int minZ = Math.max(roof.z0(), LOW);
            int maxZ = Math.min(roof.z1(), HIGH);
            rx0 = rx0 - minX < 3 ? minX : rx0;
            rx1 = maxX - rx1 < 3 ? maxX : rx1;
            rz0 = rz0 - minZ < 3 ? minZ : rz0;
            rz1 = maxZ - rz1 < 3 ? maxZ : rz1;
            if (rx0 < LOW || rx1 > HIGH || rz0 < LOW || rz1 > HIGH) {
                continue;
            }
            if (!fits(level, rx0, rz0, rx1, rz1, 3, 3, true) || leavesStrip(roof, rx0, rz0, rx1, rz1)
                    || overlooked(roof, rx0, rz0, rx1, rz1, 3) || inLane(rx0, rz0, rx1, rz1)) {
                continue;
            }
            placed.add(new int[]{rx0, rz0, rx1, rz1, level, 3});
            for (int x = rx0; x <= rx1; x++) {
                for (int z = rz0; z <= rz1; z++) {
                    v.set(x, level, z, Texture.mix(x, level, z, 3, roof.style().wall()));
                    v.set(x, level + 1, z, Texture.mix(x, level + 1, z, 3, roof.style().wall()));
                    v.set(x, level + 2, z, Blocks.slab(roof.style().sill(), false));
                }
            }
        }
    }

    /**
     * A deck over an alley, {@code ALLEY_WIDTH} long from the foot row {@code first} in direction {@code dir}, from the
     * walking level {@code low} to {@code high}: flat where they match, else steps up that rise one a cell from the
     * low roof and then flat. No rail, so it can be shot and jumped from; the plates are light over a dark base roof and
     * dark over a taller one, so a bridge shows from the roof it starts on.
     */
    private void bridge(int xa, int za, int xb, int zb, Facing dir, int low, int high) {
        Deck deck = low == R0 ? GRATE : STEEL;
        int x0 = Math.min(xa, xb);
        int x1 = Math.max(xa, xb);
        int z0 = Math.min(za, zb);
        int z1 = Math.max(za, zb);
        boolean alongX = dir.dx() != 0;
        if (low != high) {
            int reach = dir.dx() * (ALLEY_WIDTH - 1);
            int depth = dir.dz() * (ALLEY_WIDTH - 1);
            ramps.add(new int[]{Math.min(x0, x0 + reach), Math.min(z0, z0 + depth), Math.max(x1, x1 + reach),
                    Math.max(z1, z1 + depth), high});
        }
        for (int k = 0; k < ALLEY_WIDTH; k++) {
            boolean step = low != high && low + 1 + k <= high;
            int stand = low == high ? low : Math.min(high, low + 1 + k);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int cx = x + dir.dx() * k;
                    int cz = z + dir.dz() * k;
                    boolean edge = alongX ? z == z0 || z == z1 : x == x0 || x == x1;
                    String block = step ? Blocks.stairs(edge ? deck.edgeSteps() : deck.steps(), dir, false)
                            : edge ? deck.edge()
                            : Texture.mix(cx, 0, cz, 2, deck.plate());
                    v.set(cx, stand - 1, cz, block);
                    if (edge) {
                        v.set(cx, stand - 2, cz, deck.beam());
                    }
                }
            }
        }
        // both mouths stay free of furniture
        int ex = dir.dx() * (ALLEY_WIDTH - 1);
        int ez = dir.dz() * (ALLEY_WIDTH - 1);
        reserve(Math.min(x0, x0 + ex) - 3 * Math.abs(dir.dx()) - 1, Math.min(z0, z0 + ez) - 3 * Math.abs(dir.dz()) - 1,
                Math.max(x1, x1 + ex) + 3 * Math.abs(dir.dx()) + 1, Math.max(z1, z1 + ez) + 3 * Math.abs(dir.dz()) + 1);
    }

    // ---- jump pads ----

    private void pads() {
        pad(-15, -30, Facing.EAST, ALLEY);
        pad(-21, 1, Facing.EAST, ALLEY);
        pad(-22, 23, Facing.EAST, ALLEY);
        pad(-10, -16, Facing.SOUTH, ALLEY);
        pad(-8, 11, Facing.SOUTH, ALLEY);
        pad(1, -1, Facing.EAST, R0);
        pad(1, 24, Facing.EAST, R0);
        pad(21, -13, Facing.NORTH, R1);
    }

    /**
     * A 2x2 copper slab, half a block up so that a runner steps onto it, with copper marks and a light where the
     * runner takes off. The lane in front of it is reserved: it is where the throw lands.
     */
    private void pad(int x, int z, Facing dir, int stand) {
        v.fill(x, stand, z, x + 1, stand, z + 1, Blocks.slab("oxidized_cut_copper_slab", false));
        float yaw = switch (dir) {
            case SOUTH -> 0.0f;
            case WEST -> 90.0f;
            case NORTH -> 180.0f;
            case EAST -> -90.0f;
        };
        markers.add(new Marker("jump_pad", x + 1.0, stand + 0.5, z + 1.0, yaw));
        boolean alongX = dir.dx() != 0;
        for (int k = 1; k <= 3; k += 2) {
            for (int w = 0; w < 2; w++) {
                int cx = alongX ? dir.dx() > 0 ? x + 1 + k : x - k : x + w;
                int cz = alongX ? z + w : dir.dz() > 0 ? z + 1 + k : z - k;
                v.set(cx, stand - 1, cz, COPPER);
            }
        }
        int sx = alongX ? x : x - 1;
        int sz = alongX ? z - 1 : z;
        int ex = alongX ? x : x + 2;
        int ez = alongX ? z + 2 : z;
        v.set(sx, stand - 1, sz, LIGHT);
        v.set(ex, stand - 1, ez, LIGHT);
        int fx0 = alongX ? dir.dx() > 0 ? x + 2 : x - 10 : x - 1;
        int fx1 = alongX ? dir.dx() > 0 ? x + 11 : x - 1 : x + 2;
        int fz0 = alongX ? z - 1 : dir.dz() > 0 ? z + 2 : z - 10;
        int fz1 = alongX ? z + 2 : dir.dz() > 0 ? z + 11 : z - 1;
        reserve(fx0, fz0, fx1, fz1);
        for (int lx = fx0; lx <= fx1; lx++) {
            for (int lz = fz0; lz <= fz1; lz++) {
                lanes.add(key(lx, lz));
            }
        }
        for (int[] a : ALLEYS) {
            if (stand == ALLEY && x >= a[0] && x <= a[2] && z >= a[1] && z <= a[3]) {
                // no dumpster within three of the slab, so the way past it stays three wide
                reserve(Math.max(a[0], x - 3), Math.max(a[1], z - 3), Math.min(a[2], x + 4), Math.min(a[3], z + 4));
            }
        }
    }

    // ---- alleys ----

    private static boolean isAlleyFloor(String floor) {
        return floor.endsWith("gray_concrete") || floor.endsWith("blackstone");
    }

    /**
     * White kerbs along both walls and dashes down the middle of the alleys, and dumpsters and crates against the
     * walls, one deep so that four stay free.
     */
    private void alleys() {
        int index = 0;
        for (int[] a : ALLEYS) {
            boolean northSouth = a[3] - a[1] > a[2] - a[0];
            int lo = northSouth ? a[1] : a[0];
            int hi = northSouth ? a[3] : a[2];
            int centre = northSouth ? (a[0] + a[2]) / 2 : (a[1] + a[3]) / 2;
            for (int u = lo; u <= hi; u++) {
                int x = northSouth ? centre : u;
                int z = northSouth ? u : centre;
                if (Math.floorMod(u, 6) < 3 && isAlleyFloor(v.get(x, FLOOR, z)) && v.isAir(x, ALLEY, z)) {
                    v.set(x, FLOOR, z, "light_gray_concrete");
                }
            }
            for (int side = 0; side < 2; side++) {
                int wall = northSouth ? side == 0 ? a[0] : a[2] : side == 0 ? a[1] : a[3];
                for (int u = lo; u <= hi; u++) {
                    int x = northSouth ? wall : u;
                    int z = northSouth ? u : wall;
                    if (isAlleyFloor(v.get(x, FLOOR, z)) && v.isAir(x, ALLEY, z)) {
                        v.set(x, FLOOR, z, "light_gray_concrete");
                    }
                }
            }
            for (int side = 0; side < 2; side++) {
                int wall = northSouth ? side == 0 ? a[0] : a[2] : side == 0 ? a[1] : a[3];
                for (int u = lo + 3 + (index + side * 4) % 9; u + 2 <= hi - 2; u += 10) {
                    prop(northSouth, wall, u, index++ % 2 == 0);
                }
            }
        }
    }

    /** A dumpster or a stack of crates, three long against a wall, where the floor is bare and nothing is reserved. */
    private void prop(boolean northSouth, int wall, int u, boolean dumpster) {
        for (int i = -1; i <= 3; i++) {
            int x = northSouth ? wall : u + i;
            int z = northSouth ? u + i : wall;
            if (reserved.contains(key(x, z)) || !isAlleyFloor(v.get(x, FLOOR, z))
                    || !v.isAir(x, ALLEY, z) || !v.isAir(x, ALLEY + 1, z)) {
                return;
            }
        }
        for (int i = 0; i < 3; i++) {
            int x = northSouth ? wall : u + i;
            int z = northSouth ? u + i : wall;
            if (dumpster) {
                v.set(x, ALLEY, z, "green_concrete");
                v.set(x, ALLEY + 1, z, Blocks.slab("dark_oak_slab", false));
            } else {
                v.set(x, ALLEY, z, "spruce_planks");
                v.set(x, ALLEY + 1, z, i == 1 ? "stripped_spruce_log[axis=y]" : "spruce_planks");
            }
        }
    }

    // ---- roof furniture ----

    /**
     * Whether a footprint is bare roof, clear of reserved cells and at least {@code gap} cells from every earlier
     * piece, so that the ways between the pieces stay three wide.
     */
    private boolean fits(int level, int x0, int z0, int x1, int z1, int height, int gap, boolean onReserved) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                String below = v.get(x, level - 1, z);
                if (!onReserved && reserved.contains(key(x, z)) || v.isAir(x, level - 1, z) || below.contains("stairs")
                        || below.contains("slab")) {
                    return false;
                }
                for (int y = level; y < level + height; y++) {
                    if (!v.isAir(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        for (int[] other : placed) {
            int apart = Math.min(gap, other[5]);
            if (other[4] == level && x0 - apart <= other[2] && x1 + apart >= other[0] && z0 - apart <= other[3] && z1 + apart >= other[1]) {
                return false;
            }
        }
        return true;
    }

    private void claim(int level, int x0, int z0, int x1, int z1, int height, int gap) {
        if (!fits(level, x0, z0, x1, z1, height, gap, false)) {
            throw new IllegalStateException("no room at " + x0 + " " + z0 + " level " + level);
        }
        placed.add(new int[]{x0, z0, x1, z1, level, gap});
    }

    private int pieces(Roof r) {
        int count = 0;
        for (int[] p : placed) {
            if (p[4] == r.level() && p[0] >= r.x0() && p[2] <= r.x1() && p[1] >= r.z0() && p[3] <= r.z1()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Whether a footprint stands within a sprint-jump (four cells) of a taller roof whose edge is at most four above
     * the top of the piece, or one below: a runner could drop or hop from there onto the piece.
     */
    private boolean overlooked(Roof r, int x0, int z0, int x1, int z1, int height) {
        List<int[]> platforms = new ArrayList<>(ramps);
        for (Roof o : ROOFS) {
            platforms.add(new int[]{o.x0(), o.z0(), o.x1(), o.z1(), o.level()});
        }
        for (int[] o : platforms) {
            int drop = o[4] - (r.level() + height);
            if (drop < -1 || drop > 4 || o[4] <= r.level()) {
                continue;
            }
            int dx = Math.max(0, Math.max(o[0] - x1, x0 - o[2]));
            int dz = Math.max(0, Math.max(o[1] - z1, z0 - o[3]));
            if (Math.hypot(dx, dz) < 5) {
                return true;
            }
        }
        return false;
    }

    /** Whether a footprint leaves a strip of one or two cells between itself and an edge of the roof. */
    private static boolean leavesStrip(Roof r, int x0, int z0, int x1, int z1) {
        int[] gaps = {x0 - Math.max(r.x0(), LOW), Math.min(r.x1(), HIGH) - x1, z0 - Math.max(r.z0(), LOW),
                Math.min(r.z1(), HIGH) - z1};
        for (int gap : gaps) {
            if (gap > 0 && gap < 3) {
                return true;
            }
        }
        return false;
    }

    private boolean inLane(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (lanes.contains(key(x, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean nearCut(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (keepOff.contains(key(x, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether a footprint stands at least three from every edge of the roof, so nothing narrow is left round it. */
    private static boolean clearOfEdges(Roof r, int x0, int z0, int x1, int z1) {
        return x0 - Math.max(r.x0(), LOW) >= 3 && Math.min(r.x1(), HIGH) - x1 >= 3 && z0 - Math.max(r.z0(), LOW) >= 3
                && Math.min(r.z1(), HIGH) - z1 >= 3;
    }

    /**
     * Fills a roof with air handlers, vents, crates, chimneys, ducts and wall pieces at seeded spots until it carries
     * {@code target} pieces. A piece stands against the edge of the roof or at least three from it, so no strip of
     * one or two cells is left beside it.
     */
    private void scatter(Roof r, int target, long seed) {
        Random random = new Random(seed);
        int minX = Math.max(r.x0(), LOW);
        int maxX = Math.min(r.x1(), HIGH);
        int minZ = Math.max(r.z0(), LOW);
        int maxZ = Math.min(r.z1(), HIGH);
        int[] height = {3, 3, 3, 6, 3, 3, 2, 2};
        for (int attempt = 0; attempt < 2000 && pieces(r) < target; attempt++) {
            int pick = random.nextInt(10);
            int kind = pick < 6 ? pick : pick < 8 ? 6 : 7;
            boolean alongX = random.nextBoolean();
            int w = switch (kind) {
                case 0 -> alongX ? 3 : 2;
                case 4, 5 -> alongX ? 3 : 1;
                case 6 -> alongX ? 2 : 1;
                case 7 -> 1;
                default -> 2;
            };
            int d = switch (kind) {
                case 0 -> alongX ? 2 : 3;
                case 4, 5 -> alongX ? 1 : 3;
                case 6 -> alongX ? 1 : 2;
                case 7 -> 1;
                default -> 2;
            };
            int x = minX + random.nextInt(maxX - minX - w + 2);
            int z = minZ + random.nextInt(maxZ - minZ - d + 2);
            if (leavesStrip(r, x, z, x + w - 1, z + d - 1) || nearCut(x, z, x + w - 1, z + d - 1)
                    || overlooked(r, x, z, x + w - 1, z + d - 1, height[kind])
                    || !fits(r.level(), x, z, x + w - 1, z + d - 1, height[kind], 3, false)) {
                continue;
            }
            switch (kind) {
                case 0 -> aircon(x, z, r.level(), alongX);
                case 1 -> crates(x, z, r.level());
                case 2 -> vent(x, z, r.level());
                case 3 -> chimney(x, z, r.level(), 5);
                case 4 -> duct(x, z, r.level(), alongX);
                case 6 -> crateRow(x, z, r.level(), alongX);
                case 7 -> crateStack(x, z, r.level());
                default -> wall(x, z, r.level(), alongX, r.style());
            }
        }
    }

    private void furniture() {
        // the tanks first on the roofs that are full of other pieces: each takes the side of its ladder that suits it
        tank(-30, -31, R1);
        tank(3, -31, R0);
        // A1, the corner roof one level up
        chimney(-17, -36, R1, 5);
        hut(-24, -33, -21, -30, R1, Facing.SOUTH, A1.style());
        skylight(-24, -25, -20, -22, R1);
        aircon(-36, -22, R1, true);
        // A2, the base roof
        // A3, the highest roof
        chimney(27, -21, R2, 5);
        billboard(19, -35, 8, true, Facing.SOUTH, R2, 0);
        mast(30, -33, R2);
        hut(32, -26, 35, -23, R2, Facing.WEST, A3.style());
        aircon(24, -28, R2, true);
        // B1
        crateStack(-28, -7, R1);
        crateStack(-28, -3, R1);
        crateStack(-36, 3, R1);
        crateStack(-36, 7, R1);
        // B2, the valley
        skylight(-4, 3, -1, 5, R0);
        crates(-9, 1, R0);
        chimney(-9, 6, R0, 5);
        aircon(-5, -5, R0, true);
        // B3
        chimney(31, 3, R1, 5);
        hut(10, 3, 13, 6, R1, Facing.WEST, B3.style());
        aircon(18, 2, R1, false);
        billboard(34, -9, 7, false, Facing.WEST, R1, 1);
        crates(17, -8, R1);
        // C1
        hut(-25, 19, -23, 22, R2, Facing.SOUTH, C1.style());
        chimney(-32, 23, R2, 5);
        billboard(-33, 31, 6, true, Facing.NORTH, R2, 2);
        aircon(-25, 26, R2, true);
        // C2
        aircon(-3, 21, R0, true);
        crates(-12, 31, R0);
        // C3
        hut(18, 20, 21, 23, R1, Facing.WEST, C3.style());
        billboard(14, 34, 7, true, Facing.NORTH, R1, 0);
        aircon(22, 27, R1, true);
        hut(29, 19, 32, 22, R1, Facing.WEST, C3.style());
        cover();
        // the tanks of the roofs with room to spare: each takes the side of its ladder that the other pieces leave free
        tank(15, -29, R2);
        tank(28, -6, R1);
        tank(30, 31, R1);
    }

    /** Low cover, two high, three long: something to peek round on the roofs that were bare, and a lip on the high edges. */
    private void cover() {
        // A1
        duct(-16, -22, R1, false);
        wall(-24, -17, R1, true, A1.style());
        // A2
        wall(-5, -36, R0, true, A2.style());
        duct(9, -28, R0, false);
        duct(9, -36, R0, false);
        // A3: a lip along the edges that look down on the lower roofs
        lip(24, -17, R2, true, A3.style());
        lip(33, -17, R2, true, A3.style());
        lip(10, -27, R2, false, A3.style());
        lip(10, -36, R2, false, A3.style());
        // B1
        duct(-22, -11, R1, false);
        lip(-33, 2, R1, true, B1.style());
        // B3
        duct(9, -8, R1, true);
        wall(33, 10, R1, true, B3.style());
        // C1: a lip along the edges that look down on the lower roofs
        lip(-23, 33, R2, false, C1.style());
        // C2
        duct(-12, 16, R0, true);
        // C3
        duct(23, 16, R1, true);
    }

    /** A vent duct: pale concrete with a steel outlet in the middle. */
    private void duct(int x, int z, int level, boolean alongX) {
        int x1 = x + (alongX ? 2 : 0);
        int z1 = z + (alongX ? 0 : 2);
        claim(level, x, z, x1, z1, 3, 3);
        for (int cx = x; cx <= x1; cx++) {
            for (int cz = z; cz <= z1; cz++) {
                boolean middle = cx == (x + x1) / 2 && cz == (z + z1) / 2;
                v.set(cx, level, cz, "light_gray_concrete");
                v.set(cx, level + 1, cz, middle ? "iron_block" : "polished_andesite");
            }
        }
    }

    /** A stretch of the building's own wall left standing, two high under a slab. */
    private void wall(int x, int z, int level, boolean alongX, Style style) {
        wall(x, z, level, alongX, style, 3);
    }

    /** A wall piece on the edge of a high roof, which may stand two cells from the furniture beside it. */
    private void lip(int x, int z, int level, boolean alongX, Style style) {
        wall(x, z, level, alongX, style, 2);
    }

    private void wall(int x, int z, int level, boolean alongX, Style style, int gap) {
        int x1 = x + (alongX ? 2 : 0);
        int z1 = z + (alongX ? 0 : 2);
        claim(level, x, z, x1, z1, 3, gap);
        for (int cx = x; cx <= x1; cx++) {
            for (int cz = z; cz <= z1; cz++) {
                v.set(cx, level, cz, Texture.mix(cx, level, cz, 3, style.wall()));
                v.set(cx, level + 1, cz, Texture.mix(cx, level + 1, cz, 3, style.wall()));
                v.set(cx, level + 2, cz, Blocks.slab(style.sill(), false));
            }
        }
    }

    /** A brick chimney with a dark cap. */
    private void chimney(int x, int z, int level, int height) {
        claim(level, x, z, x + 1, z + 1, height + 1, 3);
        v.fill(x, level, z, x + 1, level + height - 2, z + 1, "bricks");
        v.fill(x, level + height - 1, z, x + 1, level + height - 1, z + 1, "polished_blackstone_bricks");
        v.fill(x, level + height, z, x + 1, level + height, z + 1, Blocks.slab("polished_blackstone_brick_slab", false));
    }

    /** An air handler: a steel box on a plinth with two fan grilles on top. */
    private void aircon(int x, int z, int level, boolean alongX) {
        int x1 = x + (alongX ? 2 : 1);
        int z1 = z + (alongX ? 1 : 2);
        claim(level, x, z, x1, z1, 3, 3);
        v.fill(x, level, z, x1, level, z1, "polished_andesite");
        v.fill(x, level + 1, z, x1, level + 1, z1, "iron_block");
        for (int cx = x; cx <= x1; cx++) {
            for (int cz = z; cz <= z1; cz++) {
                boolean fan = (cx - x + cz - z) % 2 == 0;
                v.set(cx, level + 2, cz, fan ? "iron_trapdoor[half=bottom,open=false]" : "gray_concrete");
            }
        }
    }

    /** A vent stack: a two-by-two housing with grilles on top and a taller stack on one corner. */
    private void vent(int x, int z, int level) {
        claim(level, x, z, x + 1, z + 1, 4, 3);
        v.fill(x, level, z, x + 1, level, z + 1, "light_gray_concrete");
        v.fill(x, level + 1, z, x + 1, level + 1, z + 1, "iron_block");
        v.set(x, level + 2, z, "iron_block");
        v.set(x, level + 3, z, "iron_trapdoor[half=bottom,open=false]");
        v.set(x + 1, level + 2, z, "iron_trapdoor[half=bottom,open=false]");
        v.set(x, level + 2, z + 1, "iron_trapdoor[half=bottom,open=false]");
        v.set(x + 1, level + 2, z + 1, "gray_concrete");
    }

    /** Two crates side by side, two high: cover that takes little room. */
    private void crateRow(int x, int z, int level, boolean alongX) {
        int x1 = x + (alongX ? 1 : 0);
        int z1 = z + (alongX ? 0 : 1);
        claim(level, x, z, x1, z1, 2, 3);
        for (int cx = x; cx <= x1; cx++) {
            for (int cz = z; cz <= z1; cz++) {
                v.set(cx, level, cz, "spruce_planks");
                v.set(cx, level + 1, cz, cx == x && cz == z ? "stripped_spruce_log[axis=y]" : "spruce_planks");
            }
        }
    }

    /** One crate on another: the smallest cover, for roofs with little room. */
    private void crateStack(int x, int z, int level) {
        claim(level, x, z, x, z, 2, 3);
        v.set(x, level, z, "spruce_planks");
        v.set(x, level + 1, z, "stripped_spruce_log[axis=y]");
    }

    private void crates(int x, int z, int level) {
        claim(level, x, z, x + 1, z + 1, 3, 3);
        for (int cx = x; cx <= x + 1; cx++) {
            for (int cz = z; cz <= z + 1; cz++) {
                v.set(cx, level, cz, "spruce_planks");
                v.set(cx, level + 1, cz, "stripped_spruce_log[axis=y]");
            }
        }
        v.set(x, level + 2, z, Math.floorMod(x + z, 3) == 0 ? ACCENT : "spruce_planks");
    }

    /**
     * A round wooden tank under a conical lid on steel legs, with a ladder on the side that stops under a hood. It
     * takes the spot asked for, or the nearest one around it where the ladder fits on some side.
     */
    private void tank(int cx, int cz, int level) {
        Roof r = ROOFS.stream().filter(o -> o.level() == level && cx >= o.x0() && cx <= o.x1() && cz >= o.z0()
                && cz <= o.z1()).findFirst().orElseThrow();
        for (int radius = 0; radius <= 10; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (Facing ladder : new Facing[]{Facing.SOUTH, Facing.NORTH, Facing.EAST, Facing.WEST}) {
                        int x0 = cx + dx - 2 + 2 * Math.min(0, ladder.dx());
                        int x1 = cx + dx + 2 + 2 * Math.max(0, ladder.dx());
                        int z0 = cz + dz - 2 + 2 * Math.min(0, ladder.dz());
                        int z1 = cz + dz + 2 + 2 * Math.max(0, ladder.dz());
                        if (clearOfEdges(r, x0, z0, x1, z1) && !nearCut(x0, z0, x1, z1) && !overlooked(r, x0, z0, x1, z1, 7)
                                && fits(level, x0, z0, x1, z1, 10, 3, false)) {
                            claim(level, x0, z0, x1, z1, 10, 3);
                            drawTank(cx + dx, cz + dz, level, ladder);
                            return;
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no room for a tank at " + cx + " " + cz);
    }

    private void drawTank(int cx, int cz, int level, Facing ladder) {
        for (int[] leg : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            v.fill(cx + leg[0], level, cz + leg[1], cx + leg[0], level + 2, cz + leg[1], "polished_deepslate");
        }
        // bars between the legs close the space under the tank
        for (Facing side : Facing.values()) {
            v.fill(cx + side.dx(), level, cz + side.dz(), cx + side.dx(), level + 2, cz + side.dz(), "iron_bars");
        }
        // a buttress under the ladder side, and the ladder up its face inside a cage of bars with a hood on top: a
        // runner cannot get into the shaft, so the ladder is a detail and the lid stays out of reach
        int sx = Math.abs(ladder.dz());
        int sz = Math.abs(ladder.dx());
        int px = cx + 2 * ladder.dx();
        int pz = cz + 2 * ladder.dz();
        v.fill(px - sx, level, pz - sz, px + sx, level + 2, pz + sz, "polished_deepslate");
        int lx = cx + 3 * ladder.dx();
        int lz = cz + 3 * ladder.dz();
        v.fill(lx, level, lz, lx, level + 4, lz, Blocks.ladder(ladder));
        v.set(lx, level + 5, lz, "polished_deepslate");
        int fx = lx + ladder.dx();
        int fz = lz + ladder.dz();
        v.fill(fx - sx, level, fz - sz, fx + sx, level + 5, fz + sz, "iron_bars");
        v.fill(lx - sx, level, lz - sz, lx - sx, level + 5, lz - sz, "iron_bars");
        v.fill(lx + sx, level, lz + sz, lx + sx, level + 5, lz + sz, "iron_bars");
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int d = dx * dx + dz * dz;
                if (d > 6) {
                    continue;
                }
                v.set(cx + dx, level + 3, cz + dz, "polished_deepslate");
                v.set(cx + dx, level + 4, cz + dz, "oak_planks");
                v.set(cx + dx, level + 5, cz + dz, "polished_deepslate");
                v.set(cx + dx, level + 6, cz + dz, d <= 2 ? "light_gray_concrete" : Blocks.slab("smooth_stone_slab", false));
                if (d <= 1) {
                    v.set(cx + dx, level + 7, cz + dz, d == 0 ? "light_gray_concrete" : Blocks.slab("smooth_stone_slab", false));
                }
            }
        }
        v.set(cx, level + 8, cz, "lightning_rod[facing=up]");
    }

    /** A stair hut: a box with an iron door, a light over it and an aerial. */
    private void hut(int x0, int z0, int x1, int z1, int level, Facing door, Style style) {
        claim(level, x0, z0, x1, z1, 5, 3);
        drawHut(x0, z0, x1, z1, level, door, style);
    }

    private void drawHut(int x0, int z0, int x1, int z1, int level, Facing door, Style style) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = level; y <= level + 2; y++) {
                    v.set(x, y, z, Texture.mix(x, y, z, 3, style.wall()));
                }
                v.set(x, level + 3, z, style.trim());
            }
        }
        int mx = door.dx() == 0 ? (x0 + x1) / 2 : door.dx() > 0 ? x1 : x0;
        int mz = door.dz() == 0 ? (z0 + z1) / 2 : door.dz() > 0 ? z1 : z0;
        String facing = "facing=" + door.id() + ",hinge=left,open=false,powered=false";
        v.set(mx, level, mz, "iron_door[" + facing + ",half=lower]");
        v.set(mx, level + 1, mz, "iron_door[" + facing + ",half=upper]");
        v.set(mx, level + 2, mz, LIGHT);
        v.set((x0 + x1) / 2, level + 4, (z0 + z1) / 2, "lightning_rod[facing=up]");
    }

    /** A low glass roof over a lit room: walls two high and a warm glow under the panes. */
    private void skylight(int x0, int z0, int x1, int z1, int level) {
        claim(level, x0, z0, x1, z1, 3, 3);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                v.set(x, level, z, rim ? "polished_andesite" : LIGHT);
                v.set(x, level + 1, z, rim ? "polished_andesite" : "light_blue_stained_glass");
            }
        }
    }

    /** A lit board on posts, one block off the roof, {@code face} the way it shows its picture. */
    private void billboard(int x, int z, int length, boolean alongX, Facing face, int level, int shape) {
        int x1 = alongX ? x + length - 1 : x;
        int z1 = alongX ? z : z + length - 1;
        int bx0 = Math.min(x, x - face.dx());
        int bz0 = Math.min(z, z - face.dz());
        claim(level, Math.min(x, bx0), Math.min(z, bz0), Math.max(x1, x1 - face.dx()), Math.max(z1, z1 - face.dz()), 6, 3);
        String[] picture = SIGNS[shape];
        for (int i = 0; i < length; i++) {
            int cx = alongX ? x + i : x;
            int cz = alongX ? z : z + i;
            boolean post = i == 0 || i == length - 1;
            for (int y = level; y <= level + 5; y++) {
                int row = level + 5 - y;
                if (post) {
                    v.set(cx - face.dx(), y, cz - face.dz(), "polished_deepslate");
                    v.set(cx, y, cz, "polished_deepslate");
                    continue;
                }
                if (y == level) {
                    continue;
                }
                char c = row < picture.length && i - 1 < picture[row].length() ? picture[row].charAt(i - 1) : '.';
                v.set(cx, y, cz, c == '#' ? LIGHT : c == 'o' ? ACCENT : "black_concrete");
                v.set(cx - face.dx(), y, cz - face.dz(), "polished_deepslate");
            }
        }
    }

    private static final String[][] SIGNS = {
            {"........", ".######.", ".#.oo.#.", ".######.", "........"},
            {"#..#..#.", ".#..#..#", "..#..#..", ".#..#..#", "#..#..#."},
            {"o.o.o.o.", "########", "..#..#..", "..#..#..", ".######."}};

    /** A radio mast on a service cabinet, the landmark of the highest roof. */
    private void mast(int x, int z, int level) {
        claim(level, x, z, x + 2, z + 2, 16, 3);
        v.fill(x, level, z, x + 2, level + 1, z + 2, "light_gray_concrete");
        v.fill(x + 1, level + 2, z + 1, x + 1, level + 13, z + 1, "iron_bars");
        v.fill(x, level + 8, z + 1, x + 2, level + 8, z + 1, "iron_bars");
        v.fill(x + 1, level + 10, z, x + 1, level + 10, z + 2, "iron_bars");
        v.set(x + 1, level + 14, z + 1, "redstone_block");
    }

    // ---- spawns ----

    /** Spots from the corners inwards and opposite ones first, so a small party starts apart on different heights. */
    private void spawns() {
        for (int[] s : SPOTS) {
            double yaw = Math.toDegrees(Math.atan2(-(s[3] - s[0]), s[4] - s[1]));
            markers.add(new Marker("spawn", s[0] + 0.5, s[2], s[1] + 0.5, (float) yaw));
        }
    }

    // ---- the city round the block ----

    private void scenery() {
        int far = SPAN - 2;
        int near = HIGH + 5;
        Random random = new Random(72);
        Style[] styles = {STONE, BRICK, SAND, CONCRETE, STONE, SAND};
        for (Facing out : Facing.values()) {
            boolean alongX = out.dx() == 0;
            boolean positive = out.dx() + out.dz() > 0;
            // the north and south strips run the whole width, the others fit between them
            int from = alongX ? -far : -near + 1;
            int to = alongX ? far : near - 1;
            for (int u = from; u + 8 <= to; ) {
                int width = Math.min(9 + random.nextInt(8), to - u + 1);
                int depth = 12 + random.nextInt(4);
                // the face of a tower towards the arena stands on the ring street
                int inner = positive ? near : -near - depth;
                int x0 = alongX ? u : inner;
                int z0 = alongX ? inner : u;
                int x1 = alongX ? u + width - 1 : inner + depth - 1;
                int z1 = alongX ? inner + depth - 1 : u + width - 1;
                // tall towards the north-east and south-west, low towards the corners the renders look from
                double tall = Math.max(0.0, 1.0 - Math.abs((x0 + x1) / 2.0 + (z0 + z1) / 2.0) / 70.0);
                int storeys = 1 + (int) Math.round(tall * 7) + (tall > 0.35 ? random.nextInt(2) : 0);
                tower(x0, z0, Math.min(x1, far), Math.min(z1, far), storeys, styles[random.nextInt(styles.length)], random);
                u += width + 4;
            }
        }
        // street lamps on the far kerb of the ring street
        for (int c = -near + 1; c < near; c += 8) {
            lamp(near - 1, c);
            lamp(-near, c);
            lamp(c, near - 1);
            lamp(c, -near);
        }
    }

    /**
     * A tower of the city: a block of stone cut like the roofs below it. Tall ones step in once or twice, the short ones
     * stand a cell or two off the storey grid, and every top carries a hut, a tank or (on the highest) an aerial.
     */
    private void tower(int x0, int z0, int x1, int z1, int storeys, Style style, Random random) {
        int setbacks = storeys >= 7 && x1 - x0 >= 12 && z1 - z0 >= 12 ? 2 : storeys >= 4 && x1 - x0 >= 9 && z1 - z0 >= 9 ? 1 : 0;
        int upper = Math.max(1, storeys / (3 + setbacks));
        int level = ALLEY + 4 * (storeys - upper * setbacks) - (storeys <= 3 ? random.nextInt(3) : 0);
        tier(new Roof(x0, z0, x1, z1, level, style), ALLEY);
        for (int step = 1; step <= setbacks; step++) {
            int below = level;
            x0 += 2 + random.nextInt(2);
            x1 -= 2 + random.nextInt(2);
            z0 += 2 + random.nextInt(2);
            z1 -= 2 + random.nextInt(2);
            level += 4 * upper;
            tier(new Roof(x0, z0, x1, z1, level, style), below);
        }
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        if (level >= ALLEY + 32) {
            v.fill(cx, level, cz, cx, level + 7, cz, "iron_bars");
            v.set(cx, level + 8, cz, "redstone_block");
            return;
        }
        int prop = random.nextInt(4);
        Facing door = Facing.values()[random.nextInt(4)];
        if (prop == 0 && x1 - x0 >= 8 && z1 - z0 >= 8) {
            drawTank(x0 + 4 + random.nextInt(x1 - x0 - 7), z0 + 4 + random.nextInt(z1 - z0 - 7), level, door);
        } else if (prop <= 2 && x1 - x0 >= 6 && z1 - z0 >= 6) {
            int hx = x0 + 2 + random.nextInt(x1 - x0 - 5);
            int hz = z0 + 2 + random.nextInt(z1 - z0 - 5);
            drawHut(hx, hz, hx + 2, hz + 2, level, door, style);
        }
    }

    /** One storey block of a tower from the row {@code bottom} to its roof, with a red-dashed edge. */
    private void tier(Roof r, int bottom) {
        v.fill(r.x0(), bottom, r.z0(), r.x1(), r.deck() - 1, r.z1(), FILL);
        facades(r, bottom);
        for (int x = r.x0(); x <= r.x1(); x++) {
            for (int z = r.z0(); z <= r.z1(); z++) {
                boolean edge = x == r.x0() || x == r.x1() || z == r.z0() || z == r.z1();
                v.set(x, r.deck(), z, edge ? r.style().trim() : Texture.mix(x, 0, z, 5, r.style().roof()));
                if (edge) {
                    v.set(x, r.level(), z, (x + z & 7) < 2 ? ACCENT : r.style().trim());
                }
            }
        }
        relief(r, bottom, true);
    }

    private void lamp(int x, int z) {
        v.fill(x, ALLEY, z, x, ALLEY + 3, z, "polished_blackstone_wall");
        v.set(x, ALLEY + 4, z, LIGHT);
    }

    // ---- weight ----

    /**
     * Empties the fill nobody sees: in the arena a cell stays only within two of a block that is not fill (air, a
     * facade, a deck, a step), so every wall, ceiling and floor is three thick; in the city round it, which nobody
     * enters, within one. The template ends at the lowest row, so what lies under it counts as fill. What is left is
     * repainted as plain stone.
     */
    private void hollow() {
        String fill = "minecraft:" + FILL;
        List<int[]> hidden = new ArrayList<>();
        for (int y = v.minY(); y <= v.maxY(); y++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int x = v.minX(); x <= v.maxX(); x++) {
                    if (fill.equals(v.get(x, y, z)) && buried(x, y, z, fill, inArena(x, z) ? 2 : 1)) {
                        hidden.add(new int[]{x, y, z});
                    }
                }
            }
        }
        for (int[] at : hidden) {
            v.set(at[0], at[1], at[2], Voxels.AIR);
        }
        v.retexture(FILL, (x, y, z) -> "stone");
    }

    private boolean buried(int x, int y, int z, String fill, int radius) {
        for (int dy = -radius; dy <= radius; dy++) {
            if (y + dy < v.minY()) {
                continue;
            }
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (!fill.equals(v.get(x + dx, y + dy, z + dz))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private void reserve(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                reserved.add(key(x, z));
            }
        }
    }
}
