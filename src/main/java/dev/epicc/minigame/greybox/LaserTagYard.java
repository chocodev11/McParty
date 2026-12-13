package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Laser Tag stand-in, a neon city district at night, 80x80 and played on two levels. A pinwheel plan: a round plaza in
 * the middle, four L-shaped podiums round it with an alley between each two, and a ten wide main street round those
 * that jogs inwards on every side, so no street runs the length of the map. Each jog leaves room for an outer hall: a
 * car park, an amusement arcade, a market and a metro station. Podiums and halls share one roof level at +5, joined by
 * twelve bridges into an inner loop and four outer ones; eight stairs and eight jump pads lead up there.
 * <p>
 * One quarter is drawn four times, each with its own {@link Theme}: facades, neon colours, hall and skyline. Towers close
 * the streets off, and a twisted skyscraper behind the north-west corner shows the way from everywhere.
 */
public final class LaserTagYard {

    public static final String ID = "laser_tag";
    public static final String TEMPLATE = "laser_tag_arena";

    /** Walking level of the streets; the floor is the block below. */
    static final int GROUND = 64;
    /** Walking level of the podium roofs, terraces and bridges. */
    static final int ROOF = GROUND + 5;
    /** Playable cells run from LOW to HIGH on both axes. */
    static final int LOW = -40;
    static final int HIGH = 39;

    /** Block row of the roofs, which is the fascia row of every low facade. */
    private static final int DECK = ROOF - 1;
    /** The plaza reaches from -PLAZA to PLAZA - 1. */
    private static final int PLAZA = 10;
    /** Back row of the buildings that close the streets off. */
    private static final int BACK = LOW - 7;
    private static final int SKY = GROUND + 108;
    /** Middle of the skyscraper, on the diagonal behind the north-west corner. */
    private static final int LANDMARK = -62;

    private static final String DARK = "black_concrete";
    private static final String FRAME = "polished_deepslate";
    private static final String WHITE = "sea_lantern";
    private static final String WARM = "ochre_froglight";
    private static final String GLASS = "gray_stained_glass";
    private static final String PANE = "gray_stained_glass_pane";
    private static final String KERB = "polished_andesite";
    private static final String PAINT = "white_concrete";
    private static final String QUARTZ_SLAB = "smooth_quartz_slab";
    private static final String CORBEL = "polished_deepslate_stairs";

    /** How a facade is cut: framed windows, window bands, glass between upright fins, or holes in a solid wall. */
    private enum Cut { GRID, RIBBON, FINS, PUNCHED }

    /** A facade family. {@code bay} is the pier spacing, {@code storey} the floor height. */
    private record Style(Cut cut, String[] wall, String pier, String trim, String sill, String glass, int bay,
                         int storey) {
    }

    private static final Style SLATE = new Style(Cut.FINS, new String[]{"polished_deepslate", "polished_deepslate",
            "deepslate_tiles"}, "polished_deepslate", "deepslate_tiles", "deepslate_tile_slab",
            "light_blue_stained_glass", 3, 5);
    private static final Style BRICK = new Style(Cut.PUNCHED, new String[]{"bricks", "bricks", "granite"},
            "polished_granite", "stone_bricks", "brick_slab", GLASS, 5, 5);
    private static final Style CHALK = new Style(Cut.RIBBON, new String[]{"smooth_quartz", "white_concrete", "calcite"},
            "smooth_quartz", "light_gray_concrete", QUARTZ_SLAB, GLASS, 6, 5);
    private static final Style TUFF = new Style(Cut.GRID, new String[]{"tuff_bricks", "tuff_bricks", "polished_tuff"},
            "polished_tuff", "waxed_oxidized_cut_copper", "tuff_brick_slab", GLASS, 4, 5);
    private static final Style STONE = new Style(Cut.GRID, new String[]{"stone", "andesite"}, "stone_bricks",
            "smooth_stone", "smooth_stone_slab", GLASS, 5, 4);
    private static final Style SAND = new Style(Cut.PUNCHED, new String[]{"smooth_sandstone", "smooth_sandstone",
            "cut_sandstone"}, "cut_sandstone", "brown_terracotta", "smooth_sandstone_slab", GLASS, 4, 4);
    private static final Style NIGHT = new Style(Cut.RIBBON, new String[]{"cyan_terracotta", "gray_concrete"},
            "cyan_terracotta", "polished_basalt", "polished_blackstone_slab", GLASS, 7, 4);

    /**
     * The look of one quarter. {@code neon} glass shines in front of a {@code core} light, {@code paint} is the same
     * colour on the road. {@code tops} are the heights of the arcade houses west and east, the two towers over the
     * hall, the house at the end of the street and the tower on the podium.
     */
    private record Theme(Style podium, Style tower, Style[] houses, String neon, String core, String paint,
                         String second, String[] roof, String[] floor, String leaves, int[] tops) {
    }

    private static final List<Theme> THEMES = List.of(
            new Theme(STONE, SLATE, new Style[]{CHALK, NIGHT, SLATE, TUFF, SAND}, "cyan_stained_glass", WHITE,
                    "light_blue_concrete", "blue_stained_glass",
                    new String[]{"polished_andesite", "andesite", "stone"},
                    new String[]{"gray_concrete", "gray_concrete", "gray_concrete_powder"}, "azalea_leaves",
                    new int[]{22, 31, 26, 17, 24, 27}),
            new Theme(BRICK, BRICK, new Style[]{STONE, BRICK, CHALK, NIGHT, TUFF}, "magenta_stained_glass",
                    "pearlescent_froglight", "magenta_concrete", "purple_stained_glass",
                    new String[]{"spruce_planks", "spruce_planks", "stripped_spruce_wood"},
                    new String[]{"gray_terracotta", "gray_terracotta", "black_terracotta"}, "cherry_leaves",
                    new int[]{18, 25, 16, 23, 28, 21}),
            new Theme(CHALK, CHALK, new Style[]{TUFF, SAND, NIGHT, CHALK, BRICK}, "orange_stained_glass", WARM,
                    "orange_concrete", "red_stained_glass", new String[]{"calcite", "calcite", "smooth_quartz"},
                    new String[]{"polished_diorite", "polished_diorite", "calcite"}, "oak_leaves",
                    new int[]{25, 17, 20, 29, 19, 24}),
            new Theme(TUFF, TUFF, new Style[]{NIGHT, STONE, SAND, BRICK, CHALK}, "lime_stained_glass",
                    "verdant_froglight", "lime_concrete", "yellow_stained_glass",
                    new String[]{"polished_tuff", "tuff", "tuff_bricks"},
                    new String[]{"polished_tuff", "polished_tuff", "tuff_bricks"}, "flowering_azalea_leaves",
                    new int[]{19, 27, 24, 18, 22, 30}));

    /** Abstract neon shapes: {@code #} in the quarter's colour, {@code o} in its second one. */
    private static final String[][] SIGNS = {
            {".......", ".#####.", "#.....#", "#.ooo.#", "#.ooo.#", "#.....#", ".#####.", "......."},
            {".........", ".#..#..#.", "..#..#..#", "...#..#..", "..o..o..o", ".o..o..o.", "........."},
            {".........", ".......#.", "..o....#.", "..o..#.#.", ".#o..#.#.", ".#o#.#o#.", ".#o#.#o#.", "........."},
            {"........", "....##..", "...##...", "..#####.", "....oo..", "...oo...", "..oo....", "........"}};

    private final Voxels v;
    private final Turn turn;
    private final Theme theme;

    private LaserTagYard(Voxels v, Turn turn) {
        this.v = v;
        this.turn = turn;
        this.theme = THEMES.get(turn.quarters());
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(LANDMARK - 13, GROUND - 3, LANDMARK - 13, -BACK + 2, SKY, -BACK + 2);
        List<LaserTagYard> quarters = new ArrayList<>();
        v.quarters(-1, -1, turn -> quarters.add(new LaserTagYard(v, turn)));
        quarters.forEach(LaserTagYard::buildings);
        ground(v);
        quarters.forEach(LaserTagYard::street);
        quarters.forEach(LaserTagYard::hall);
        quarters.forEach(LaserTagYard::roofs);
        plaza(v);
        landmark(v);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.0, GROUND, 8.0, 180.0f, -10.0f,
                LOW - 1, GROUND - 2, LOW - 1, HIGH + 1, GROUND + 18, HIGH + 1);
        return new GreyboxMap(ID, "Laser Tag", arena, v, markers(quarters));
    }

    /** Spots from the middle outwards and opposite quarters first, so a small party starts apart but not at the far ends. */
    private static List<Marker> markers(List<LaserTagYard> quarters) {
        List<Marker> markers = new ArrayList<>();
        for (int[] spot : new int[][]{{-10, -14, 0}, {8, -34, 90}, {-16, -38, 270}, {-38, -34, 270}}) {
            for (int quarter : new int[]{0, 2, 1, 3}) {
                markers.add(quarters.get(quarter).turn.marker("spawn", spot[0] + 0.5, GROUND, spot[1] + 0.5, spot[2]));
            }
        }
        for (LaserTagYard quarter : quarters) {
            // on their plinths, two blocks before the edge of the roof they face
            markers.add(quarter.turn.marker("jump_pad", 11.0, GROUND + 1, -26.0, 180.0f));
            markers.add(quarter.turn.marker("jump_pad", -2.0, GROUND + 1, -20.0, 0.0f));
        }
        return markers;
    }

    private void set(int x, int y, int z, String block) {
        turn.set(x, y, z, block);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        turn.fill(x0, y0, z0, x1, y1, z1, block);
    }

    private boolean isAir(int x, int y, int z) {
        return v.isAir(turn.x(x, z), y, turn.z(x, z));
    }

    private String stairs(String id, Facing ascent, boolean upsideDown) {
        return Blocks.stairs(id, turn.face(ascent), upsideDown);
    }

    // ---- buildings ----

    private void buildings() {
        int[] tops = theme.tops();
        Style[] houses = theme.houses();
        // the hall with its terrace, under two towers
        podium(2, LOW, 27, -29);
        tower(2, BACK, 27, LOW - 1, GROUND, DECK, theme.podium());
        tower(2, BACK, 13, -35, ROOF, GROUND + tops[2], houses[2]);
        tower(14, BACK, 27, -35, ROOF, GROUND + tops[3], houses[3]);
        // two houses on the arcade of the outer street, and the one the street ends on
        tower(LOW, BACK, 1, LOW - 1, GROUND, DECK, STONE);
        tower(LOW, BACK, -20, -37, ROOF, GROUND + tops[0], houses[0]);
        tower(-19, BACK, 1, -37, ROOF, GROUND + tops[1], houses[1]);
        arcade();
        tower(BACK, BACK, LOW - 1, -29, GROUND, GROUND + tops[4], houses[4]);
        // the L-shaped podium, its passage and its tower
        podium(-18, -28, -9, -19);
        podium(-18, -18, 3, -11);
        passage();
        tower(-13, -23, -9, -16, ROOF, GROUND + tops[5], theme.tower());
        stairs();
        bridge(4, -16, 9, -13, true);
        bridge(20, -28, 23, -19, false);
        skewBridge();
    }

    /** A one-storey block with a walkable roof: shop windows between piers under a lit fascia. */
    private void podium(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                set(x, GROUND - 1, z, Texture.mix(x, 0, z, 3, theme.floor()));
                boolean strip = x == x0 + 1 || x == x1 - 1 || z == z0 + 1 || z == z1 - 1;
                // lights behind the glass edge, in dashes so they do not outshine it
                set(x, DECK, z, rim ? theme.neon() : strip && Math.floorMod(x + z, 4) < 2 ? theme.core() : roof(x, z));
                if (!rim) {
                    continue;
                }
                int along = z == z0 || z == z1 ? x - x0 : z - z0;
                int length = z == z0 || z == z1 ? x1 - x0 : z1 - z0;
                boolean pier = along % 5 == 0 || along == length;
                for (int y = GROUND; y < DECK; y++) {
                    int h = y - GROUND;
                    set(x, y, z, pier ? theme.podium().pier() : h == 0 ? wall(theme.podium(), x, y, z)
                            : h == 3 ? theme.podium().trim() : PANE);
                }
            }
        }
    }

    private String roof(int x, int z) {
        return Texture.mix(x, 0, z, 3, theme.roof());
    }

    private static String wall(Style style, int x, int y, int z) {
        return Texture.mix(x, y, z, 4, style.wall());
    }

    /** Clears a doorway four high in one wall row and frames it. */
    private void doorway(int x0, int z0, int x1, int z1) {
        boolean alongX = z0 == z1;
        fill(x0 - (alongX ? 1 : 0), GROUND, z0 - (alongX ? 0 : 1), x1 + (alongX ? 1 : 0), DECK - 1,
                z1 + (alongX ? 0 : 1), theme.podium().trim());
        turn.clear(x0, GROUND, z0, x1, DECK - 1, z1);
    }

    /** A solid block one storey high with a band of neon round it. */
    private void lightBox(int x0, int z0, int x1, int z1, String glass) {
        fill(x0, GROUND, z0, x1, DECK - 1, z1, FRAME);
        fill(x0, GROUND + 1, z0, x1, GROUND + 2, z1, glass);
        fill(x0 + 1, GROUND + 1, z0 + 1, x1 - 1, GROUND + 2, z1 - 1, theme.core());
    }

    /** The way through the podium, round the foot of its tower: four doorways, four wide inside. */
    private void passage() {
        turn.clear(-17, GROUND, -27, -10, DECK - 1, -12);
        turn.clear(-9, GROUND, -15, -8, DECK - 1, -12);
        lightBox(-13, -23, -9, -16, theme.neon());
        // the rest of the ground floor is a shop nobody can enter, lit behind its panes
        fill(-7, GROUND, -17, 2, DECK - 1, -12, DARK);
        for (int x = -7; x <= 2; x++) {
            fill(x, GROUND + 1, -17, x, GROUND + 2, -17, x % 3 == 0 ? DARK : theme.core());
            fill(x, GROUND + 1, -12, x, GROUND + 2, -12, x % 3 == 0 ? DARK : theme.core());
        }
        doorway(-16, -28, -13, -28);
        doorway(-18, -25, -18, -22);
        doorway(-16, -11, -13, -11);
        doorway(-10, -11, -8, -11);
        for (int[] lamp : new int[][]{{-15, -26}, {-11, -26}, {-15, -20}, {-15, -14}, {-11, -14}}) {
            fill(lamp[0], DECK, lamp[1], lamp[0] + 1, DECK, lamp[1], WHITE);
        }
    }

    /** A wide flight out of the plaza onto the podium, and one beside the hall up to its terrace. */
    private void stairs() {
        // the shop must not show in the side walls of the cut
        fill(-7, GROUND, -15, -2, DECK - 1, -13, theme.podium().trim());
        for (int step = 0; step < 5; step++) {
            int y = GROUND + step;
            int z = -11 - step;
            fill(-6, GROUND, z, -3, y, z, "smooth_stone");
            turn.clear(-6, y + 1, z, -3, ROOF, z);
            fill(-6, y, z, -3, y, z, stairs("stone_brick_stairs", Facing.NORTH, false));
            int hall = -36 + step;
            fill(28, GROUND, hall, 30, y, hall, "smooth_stone");
            fill(28, y, hall, 30, y, hall, stairs("stone_brick_stairs", Facing.SOUTH, false));
        }
        lightBox(28, -31, 30, -29, theme.second());
        bridge(28, -31, 30, -29, true);
    }

    /** A deck at roof level with lit edges along its run and no rail, so it can be shot and jumped from. */
    private void bridge(int x0, int z0, int x1, int z1, boolean alongX) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = alongX ? z == z0 || z == z1 : x == x0 || x == x1;
                set(x, DECK, z, rim ? theme.neon() : "smooth_stone");
            }
        }
    }

    /**
     * From the terrace across the crossing to the corner of the podium, which lies five rows further south. Its pier
     * stands where the street jogs, so nobody looks from one half of the street down the other.
     */
    private void skewBridge() {
        lightBox(-5, -31, -2, -26, theme.neon());
        for (int x = -8; x <= 1; x++) {
            int z = -33 + Math.round((1 - x) * 5 / 9.0f);
            bridge(x, z, x, z + 3, true);
        }
    }

    /**
     * A building with a facade on every side and something on its roof. The first rows over a walkable roof stay flush,
     * so there is no sill to hop onto.
     */
    private void tower(int x0, int z0, int x1, int z1, int y0, int y1, Style style) {
        for (Facing side : Facing.values()) {
            boolean alongX = side.dx() == 0;
            int length = alongX ? x1 - x0 : z1 - z0;
            for (int u = 0; u <= length; u++) {
                int x = alongX ? x0 + u : side.dx() > 0 ? x1 : x0;
                int z = alongX ? side.dz() > 0 ? z1 : z0 : z0 + u;
                for (int y = y0; y < y1; y++) {
                    facade(x, y, z, side, u, length, y - y0, y1 - y0, style);
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                set(x, y1, z, rim ? style.trim() : Texture.mix(x, 0, z, 3, "gray_concrete", "gray_concrete", "gray_wool"));
                if (rim) {
                    set(x, y1 + 1, z, Blocks.slab(style.sill(), false));
                }
            }
        }
        if (x1 - x0 > 12 && y1 - y0 > 15) {
            // the big ones step back once more
            tower(x0 + 4, z0 + 2, x1 - 3, z1 - 3, y1 + 1, y1 + 6, style);
        } else {
            plant((x0 + x1) / 2, y1 + 1, (z0 + z1) / 2, x1 - x0 < 6 ? 2 : Math.floorMod(x0 + y1, 3));
        }
    }

    /** One cell of a facade; {@code u} runs along it to {@code length}, {@code h} up it to {@code height}. */
    private void facade(int x, int y, int z, Facing out, int u, int length, int h, int height, Style style) {
        int m = Math.floorMod(u - length % style.bay() / 2, style.bay());
        int row = h % style.storey();
        boolean edge = u == 0 || u == length;
        boolean last = h >= height - 1;
        boolean pier = edge || m == 0 && style.cut() != Cut.PUNCHED && style.cut() != Cut.RIBBON;
        boolean window = !last && !pier && switch (style.cut()) {
            case GRID, FINS -> row > 0;
            case RIBBON -> row > 1;
            case PUNCHED -> row > 0 && row < style.storey() - 1 && m >= 2;
        };
        if (pier) {
            set(x, y, z, style.pier());
            return;
        }
        boolean flush = h < 3;
        int px = x - out.dx();
        int pz = z - out.dz();
        if (!window) {
            boolean spandrel = style.cut() == Cut.FINS && !last && !flush;
            set(spandrel ? px : x, y, spandrel ? pz : z,
                    last || row == 0 && style.cut() != Cut.PUNCHED ? style.trim() : wall(style, x, y, z));
            return;
        }
        int bay = Math.floorDiv(u - length % style.bay() / 2, style.bay());
        boolean lit = Texture.noise(bay * 5 + length * 3, h / style.storey() * 3, out.ordinal() * 7 + height, 1) < 0.35;
        boolean mullion = style.cut() == Cut.RIBBON && m == 0;
        int depth = flush ? 0 : 1;
        set(x - out.dx() * depth, y, z - out.dz() * depth, mullion ? style.pier()
                : lit ? "white_stained_glass" : style.glass());
        if (!flush && row == (style.cut() == Cut.RIBBON ? 2 : 1) && style.cut() != Cut.FINS) {
            set(x, y, z, Blocks.slab(style.sill(), false));
        }
        int bx = x - out.dx() * (depth + 1);
        int bz = z - out.dz() * (depth + 1);
        if (isAir(bx, y, bz)) {
            set(bx, y, bz, lit ? WARM : DARK);
        }
    }

    /** What stands on a roof: air handling units, a garden or a mast. */
    private void plant(int x, int y, int z, int kind) {
        if (kind == 0) {
            for (int dx = -4; dx <= 2; dx += 3) {
                vent(x + dx, y, z, 2);
            }
        } else if (kind == 1) {
            fill(x - 3, y, z - 1, x + 3, y, z + 1, "moss_block");
            tree(x - 1, y, z, 2, 1.9);
        } else {
            fill(x, y, z, x + 1, y + 1, z + 1, FRAME);
            fill(x, y + 2, z, x, y + 7, z, "iron_bars");
            set(x, y + 8, z, theme.core());
        }
    }

    /** The covered walk of the outer street, three deep behind its columns, with lit shops along the back. */
    private void arcade() {
        for (int x = LOW; x <= 1; x++) {
            int m = Math.floorMod(x - LOW, 6);
            boolean column = m == 3;
            for (int z = LOW; z <= -37; z++) {
                set(x, GROUND - 1, z, z == -37 ? KERB
                        : Texture.mix(x, 0, z, 2, "polished_tuff", "polished_tuff", "stone_bricks"));
                set(x, DECK, z, z == -37 ? theme.neon() : m == 0 && z == -39 ? WHITE : "smooth_stone");
            }
            set(x, DECK, -38, theme.core());
            for (int y = GROUND; y <= DECK; y++) {
                int h = y - GROUND;
                boolean shop = !column && h > 0 && h < 3;
                set(x, y, LOW - 1, column ? "stone_bricks" : shop ? GLASS : h == 3 ? FRAME : "polished_deepslate");
                set(x, y, LOW - 2, shop && Math.floorMod(Math.floorDiv(x - LOW - 3, 6), 3) != 1 ? WARM : DARK);
            }
        }
    }

    // ---- ground ----

    /** Pavement and kerb follow the buildings; what is further out is road. */
    private static void ground(Voxels v) {
        for (int x = BACK; x < -BACK; x++) {
            for (int z = BACK; z < -BACK; z++) {
                v.set(x, GROUND - 2, z, "stone");
                if (!v.isAir(x, GROUND - 1, z)) {
                    continue;
                }
                boolean plaza = Math.max(Math.abs(x + 0.5), Math.abs(z + 0.5)) < PLAZA;
                v.set(x, GROUND - 1, z, plaza ? flag(x, z)
                        : wallWithin(v, x, z, 1) ? Texture.mix(x, 0, z, 3, "smooth_stone", "stone", "andesite")
                        : wallWithin(v, x, z, 2) ? KERB
                        : Texture.mix(x, 0, z, 4, "gray_concrete", "gray_concrete", "gray_concrete_powder"));
            }
        }
    }

    private static boolean wallWithin(Voxels v, int x, int z, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!v.isAir(x + dx, GROUND, z + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Rings of pale and dark flags round the middle of the plaza. */
    private static String flag(int x, int z) {
        double r = Math.hypot(x + 0.5, z + 0.5);
        if (r > 9.0 && r < 10.0 || r > 5.0 && r < 5.9) {
            return "polished_deepslate";
        }
        return Texture.mix(x, 0, z, 2, r < 9.5 ? new String[]{"smooth_stone", "polished_andesite", "smooth_stone"}
                : new String[]{"stone_bricks", "andesite"});
    }

    // ---- street furniture ----

    private void street() {
        alley();
        for (int x = LOW + 3; x <= 1; x += 6) {
            fill(x, GROUND, -37, x, DECK - 1, -37, FRAME);
            set(x, DECK - 1, -38, stairs(CORBEL, Facing.SOUTH, true));
        }
        for (int x = -27; x < 35; x += 5) {
            fill(x, GROUND - 1, x < 2 ? -33 : -24, x + 2, GROUND - 1, x < 2 ? -33 : -24, PAINT);
        }
        for (int z = -26; z <= -21; z += 2) {
            fill(4, GROUND - 1, z, 8, GROUND - 1, z, PAINT);
        }
        pad(11, -26, -1);
        pad(-2, -20, 1);
        lamp(-11, -29, Facing.NORTH);
        lamp(-19, -27, Facing.WEST);
        lamp(14, -19, Facing.NORTH);
        lamp(26, -19, Facing.NORTH);
        adColumn(-27, -33);
        adColumn(-11, -33);
        vehicle(13, -24, 10, true, theme.paint());
        vehicle(-21, -36, 6, false, "white_concrete");
        tree(26, GROUND, -26, 8, 3.2);
        tree(3, GROUND, -24, 8, 3.2);
        sign(-30, GROUND + 8, -37, Facing.SOUTH, 0);
        sign(-9, GROUND + 9, -37, Facing.SOUTH, 1);
        sign(8, GROUND + 9, -35, Facing.SOUTH, 2);
        sign(LOW - 1, GROUND + 6, -35, Facing.EAST, 3);
    }

    /** Dark paving with a light line down the middle: the short way from the street to the plaza. */
    private void alley() {
        for (int x = 4; x <= 9; x++) {
            for (int z = -18; z <= -11; z++) {
                boolean line = x == 6 || x == 7;
                set(x, GROUND - 1, z, line && Math.floorMod(z, 4) != 0 ? theme.neon()
                        : Texture.mix(x, 0, z, 2, "polished_deepslate", "deepslate_tiles"));
                if (line) {
                    set(x, GROUND - 2, z, theme.core());
                }
            }
        }
    }

    /** A 2x2 jump pad on a plinth: the block it stands higher gets players onto the roof with room to spare. */
    private void pad(int x, int z, int toRoof) {
        fill(x - 2, GROUND, z - 2, x + 1, GROUND, z + 1, Blocks.slab("smooth_stone_slab", false));
        fill(x - 1, GROUND, z - 1, x, GROUND, z, WHITE);
        // a painted run-up on the road
        int near = toRoof < 0 ? z + 2 : z - 3;
        fill(x - 1, GROUND - 1, near, x, GROUND - 1, near - 2 * toRoof, theme.paint());
    }

    /** A lamp post close to the wall, whose arm reaches over the road. */
    private void lamp(int x, int z, Facing arm) {
        fill(x, GROUND, z, x, GROUND + 5, z, "polished_deepslate_wall");
        set(x, GROUND + 6, z, FRAME);
        set(x + arm.dx(), GROUND + 6, z + arm.dz(), Blocks.slab("polished_deepslate_slab", true));
        set(x + 2 * arm.dx(), GROUND + 6, z + 2 * arm.dz(), WHITE);
    }

    /** A round pillar with lit posters, tall enough to stand behind. */
    private void adColumn(int x, int z) {
        for (int y = GROUND; y <= GROUND + 6; y++) {
            boolean band = (y - GROUND) % 3 == 0;
            fill(x - 1, y, z, x + 1, y, z, band ? FRAME : theme.neon());
            fill(x, y, z - 1, x, y, z + 1, band ? FRAME : theme.second());
            set(x, y, z, band ? FRAME : theme.core());
        }
    }

    /**
     * A car three wide, its nose to the west; as a coach, which is a bus or a railway carriage, it has two rows of
     * lit windows over its whole length.
     */
    private void vehicle(int x, int z, int length, boolean coach, String body) {
        for (int i = 0; i < length; i++) {
            for (int j = 0; j < 3; j++) {
                int cx = x + i;
                int cz = z + j;
                boolean side = j != 1;
                boolean end = i == 0 || i == length - 1;
                boolean wheel = i == 1 || i == length - 2;
                set(cx, GROUND, cz, !side ? body : wheel ? DARK : i == 0 ? WHITE : end ? "red_concrete" : body);
                if (coach) {
                    fill(cx, GROUND + 1, cz, cx, GROUND + 2, cz, side && i % 3 == 0 && !end ? "smooth_quartz"
                            : side || end ? GLASS : WARM);
                } else if (!end) {
                    set(cx, GROUND + 1, cz, "tinted_glass");
                }
                if (coach || !end && !wheel) {
                    set(cx, GROUND + (coach ? 3 : 2), cz, Blocks.slab(QUARTZ_SLAB, false));
                }
            }
        }
    }

    private void tree(int x, int y, int z, int height, double radius) {
        fill(x, y, z, x, y + height - 1, z, "spruce_log");
        crown(v, turn.x(x, z), y + height, turn.z(x, z), radius, theme.leaves());
    }

    /** A lumpy ball of leaves. */
    private static void crown(Voxels v, int cx, int cy, int cz, double radius, String leaves) {
        int reach = (int) Math.ceil(radius) + 1;
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int y = cy - reach + 1; y <= cy + reach; y++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double lump = Texture.noise(x, y, z, 2) * 1.6 - 0.8;
                    if (Math.hypot(Math.hypot(x - cx, z - cz), (y - cy) * 1.3) < radius + lump && v.isAir(x, y, z)) {
                        v.set(x, y, z, leaves + "[persistent=true]");
                    }
                }
            }
        }
    }

    /** A dark board with a neon shape, set into a facade; x or z is its middle, y its lowest row. */
    private void sign(int x, int y, int z, Facing out, int shape) {
        String[] rows = SIGNS[shape];
        int width = rows[0].length();
        for (int row = 0; row < rows.length; row++) {
            for (int i = 0; i < width; i++) {
                char c = rows[rows.length - 1 - row].charAt(i);
                int sx = x + (out.dx() == 0 ? i - width / 2 : 0);
                int sz = z + (out.dx() == 0 ? 0 : width / 2 - i);
                set(sx, y + row, sz, c == '.' ? DARK : c == '#' ? theme.neon() : theme.second());
                set(sx - out.dx(), y + row, sz - out.dz(), c == '.' ? DARK : theme.core());
            }
        }
    }

    // ---- halls ----

    /**
     * The hall under the terrace, six doorways round a pillar that keeps the two end doors out of each other's sight.
     * What stands along the back wall tells the four apart.
     */
    private void hall() {
        turn.clear(3, GROUND, LOW + 1, 26, DECK - 1, -30);
        doorway(2, -34, 2, -30);
        doorway(27, -39, 27, -37);
        doorway(4, -29, 7, -29);
        doorway(15, -29, 19, -29);
        doorway(22, -29, 25, -29);
        lightBox(12, -36, 14, -34, theme.second());
        for (int x = 4; x <= 25; x += 3) {
            fill(x, DECK, -38, x + 1, DECK, -38, WHITE);
            fill(x, DECK, -32, x + 1, DECK, -32, WHITE);
        }
        for (int x : new int[]{3, 18}) {
            switch (turn.quarters()) {
                case 0 -> vehicle(x, -39, 6, false, x == 3 ? "cyan_concrete" : "white_concrete");
                case 1 -> machines(x);
                case 2 -> stall(x);
                default -> vehicle(x, -39, 6, true, theme.paint());
            }
            // a parking bay, a shop front or a platform edge
            fill(x, GROUND - 1, -36, x + 5, GROUND - 1, -36, turn.quarters() == 3 ? "yellow_concrete" : theme.paint());
        }
    }

    /** Arcade machines along the wall and a dance floor of light. */
    private void machines(int x) {
        for (int i = 0; i < 6; i++) {
            String screen = i % 2 == 0 ? theme.neon() : theme.second();
            set(x + i, GROUND, -39, DARK);
            set(x + i, GROUND + 1, -39, theme.core());
            set(x + i, GROUND + 2, -39, DARK);
            set(x + i, GROUND, -38, stairs(CORBEL, Facing.NORTH, true));
            set(x + i, GROUND + 1, -38, screen);
            set(x + i, GROUND + 2, -38, stairs(CORBEL, Facing.NORTH, false));
            for (int z = -33; z <= -31; z++) {
                set(x + i, GROUND - 2, z, theme.core());
                set(x + i, GROUND - 1, z, (x + i + z) % 2 == 0 ? theme.neon() : theme.second());
            }
        }
    }

    /** A market stall: crates of goods round a counter under a striped awning. */
    private void stall(int x) {
        String[] goods = {"pumpkin", "melon", "hay_block", "honeycomb_block", "red_mushroom_block", "melon"};
        for (int i = 0; i < 6; i++) {
            set(x + i, GROUND, -37, "barrel[facing=up]");
            set(x + i, GROUND, -39, "barrel[facing=up]");
            set(x + i, GROUND + 1, -39, goods[i]);
            for (int z = -39; z <= -37; z++) {
                set(x + i, DECK - 1, z, i % 2 == 0 ? "orange_wool" : "white_wool");
            }
        }
        fill(x, GROUND, -38, x, GROUND, -38, "barrel[facing=up]");
        for (int post : new int[]{x, x + 5}) {
            fill(post, GROUND + 1, -37, post, GROUND + 2, -37, "dark_oak_fence");
        }
    }

    // ---- roofs ----

    /** Waist-high and head-high pieces, staggered so that three blocks stay free beside each. */
    private void roofs() {
        planter(6, -34, 7, -32);
        planter(16, -31, 17, -29);
        planter(-12, -25, -11, -24);
        planter(-1, -12, 0, -11);
        vent(25, ROOF, -34, 1);
        vent(-15, ROOF, -20, 1);
        vent(-8, ROOF, -14, 1);
        board(0, -20, 10, -20, Facing.SOUTH);
        board(-8, -20, -6, -20, Facing.SOUTH);
        board(-20, -19, -20, -12, Facing.EAST);
        // a line of light up every side of the tower
        int top = GROUND + theme.tops()[5];
        for (int y = ROOF + 4; y < top; y++) {
            boolean gap = (y - ROOF) % 7 == 0;
            for (int[] line : new int[][]{{-11, -23, -11, -22}, {-11, -16, -11, -17}, {-13, -20, -12, -20},
                    {-9, -20, -10, -20}}) {
                set(line[0], y, line[1], gap ? FRAME : theme.neon());
                set(line[2], y, line[3], theme.core());
            }
        }
    }

    private void planter(int x0, int z0, int x1, int z1) {
        fill(x0, ROOF, z0, x1, ROOF, z1, "smooth_quartz");
        fill(x0, ROOF + 1, z0, x1, ROOF + 1, z1, theme.leaves() + "[persistent=true]");
        tree(x0, ROOF + 1, z1, 3, 1.9);
    }

    /**
     * A neon board hung in front of a roof edge, {@code back} its unlit side. It hides the plaza from the terrace
     * across the street, so nobody looks over the whole map, and leaves the roof its full width.
     */
    private void board(int x0, int z0, int x1, int z1, Facing back) {
        fill(x0, DECK, z0, x1 + back.dx(), ROOF + 4, z1 + back.dz(), FRAME);
        int length = Math.max(x1 - x0, z1 - z0);
        for (int u = 1; u < length; u++) {
            for (int h = 1; h <= 3; h++) {
                int x = x1 > x0 ? x0 + u : x0;
                int z = z1 > z0 ? z0 + u : z0;
                boolean arrow = Math.floorMod(u + Math.abs(h - 2), 4) < 2;
                set(x, ROOF + h, z, arrow ? theme.second() : DARK);
                set(x + back.dx(), ROOF + h, z + back.dz(), arrow ? theme.core() : FRAME);
            }
        }
    }

    private void vent(int x, int y, int z, int height) {
        fill(x, y, z, x + 1, y + height - 1, z + 1, "light_gray_concrete");
        fill(x, y + height, z, x + 1, y + height, z + 1, "iron_trapdoor");
    }

    // ---- plaza and landmark ----

    /** The globe on its pillar, two cherry trees and low walls between them, three blocks or more apart. */
    private static void plaza(Voxels v) {
        for (int x = -PLAZA; x < PLAZA; x++) {
            for (int z = -PLAZA; z < PLAZA; z++) {
                double px = x + 0.5;
                double pz = z + 0.5;
                double r = Math.hypot(px, pz);
                if (r < 2.2) {
                    v.fill(x, GROUND, z, x, GROUND + (r < 1 ? 3 : 0), z, "smooth_quartz");
                }
                // the low walls are arcs across the two other diagonals
                if (r > 6.4 && r < 7.5 && px * pz > 0 && Math.abs(Math.abs(px) - Math.abs(pz)) < 5) {
                    v.set(x, GROUND, z, "smooth_quartz");
                    if (Math.abs(Math.abs(px) - Math.abs(pz)) < 3) {
                        v.set(x, GROUND + 1, z, Blocks.slab(QUARTZ_SLAB, false));
                    }
                }
                for (int y = GROUND + 3; y <= GROUND + 12; y++) {
                    globe(v, x, y, z, px, y - GROUND - 6.5, pz);
                }
            }
        }
        for (int[] tree : new int[][]{{5, -5}, {-5, 5}}) {
            int cx = tree[0];
            int cz = tree[1];
            for (int x = cx - 2; x < cx + 2; x++) {
                for (int z = cz - 2; z < cz + 2; z++) {
                    if (Math.hypot(x + 0.5 - cx, z + 0.5 - cz) < 2) {
                        boolean inner = Math.hypot(x + 0.5 - cx, z + 0.5 - cz) < 1;
                        v.set(x, GROUND, z, inner ? "moss_block" : "smooth_quartz");
                    }
                }
            }
            v.fill(cx, GROUND + 1, cz, cx, GROUND + 7, cz, "cherry_log");
            crown(v, cx, GROUND + 8, cz, 3.6, "cherry_leaves");
        }
    }

    /** A hologram of a planet: pale continents on a blue ball, in a tilted ring. */
    private static void globe(Voxels v, int x, int y, int z, double px, double py, double pz) {
        double d = Math.hypot(Math.hypot(px, pz), py);
        double tilt = py * 0.94 - px * 0.34;
        if (d < 2.9) {
            v.set(x, y, z, WHITE);
        } else if (d < 4.1) {
            v.set(x, y, z, Texture.mix(x, y, z, 3, "blue_stained_glass", "light_blue_stained_glass",
                    "blue_stained_glass", "cyan_stained_glass"));
        } else if (d > 5.2 && d < 6.3 && Math.abs(tilt) < 0.55) {
            v.set(x, y, z, "pearlescent_froglight");
        }
    }

    /** A square tower that turns a quarter on its way up, with a seam of light on each corner. */
    private static void landmark(Voxels v) {
        v.cylinder(LANDMARK, GROUND - 1, GROUND - 1, LANDMARK, 13, "stone_bricks");
        int height = SKY - GROUND - 10;
        for (int h = 0; h <= height; h++) {
            double half = 8.5 - 3.5 * h / height;
            double angle = Math.PI / 2 * h / height;
            for (int x = LANDMARK - 12; x <= LANDMARK + 12; x++) {
                for (int z = LANDMARK - 12; z <= LANDMARK + 12; z++) {
                    double a = Math.abs((x - LANDMARK) * Math.cos(angle) + (z - LANDMARK) * Math.sin(angle));
                    double b = Math.abs((z - LANDMARK) * Math.cos(angle) - (x - LANDMARK) * Math.sin(angle));
                    double in = half - Math.max(a, b);
                    if (in < 0 || in > 2 && h < height) {
                        continue;
                    }
                    boolean seam = half - Math.min(a, b) < 2.4;
                    boolean lit = Texture.noise(x, h / 5 * 5, z, 3) > 0.62;
                    v.set(x, GROUND + h, z, seam ? in < 1 ? "light_blue_stained_glass" : WHITE
                            : h % 5 == 0 ? "light_gray_concrete" : in < 1 ? GLASS : lit ? WARM : DARK);
                }
            }
        }
        v.fill(LANDMARK, SKY - 9, LANDMARK, LANDMARK, SKY - 1, LANDMARK, "iron_bars");
        v.set(LANDMARK, SKY, LANDMARK, "redstone_block");
    }
}
