package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Laser Tag stand-in, a shipyard, 64x64 and played on two levels. A dry dock in the middle holds a half-built steel
 * hull, square at the stern in the north and pointed at the bow in the south. The dock floor (the ground) runs round it
 * and through it: under the deck lies a hall of engines and bulkheads that is open to the lanes where the plating is
 * not finished yet, its doorways lit by lamps. The quay is light stone with accent stripes: a hazard stripe round the
 * hull, a dashed kerb at the foot of every stack and a ring round each jump pad. The teak deck at +5 has a one-high
 * bulwark, so that a runner on the deck is exposed to the lanes and the lanes to him, with windows where the jump pads
 * land and the catwalks leave. It carries a white deckhouse with a funnel at the stern, a spine of containers with a mast
 * and four winch housings (the two at the bow and the two amidships are mirror images), so that its lanes are three and
 * four wide. It is reached by a flight of steps at the stern and at the bow, by six jump pads, and by two catwalks on
 * each flank that run out over the dock to the container yards.
 * <p>
 * Everything else is stacked containers, one to three high, in one rust family and one white, with iron-bar doors at
 * their ends, and the walls of stacks that close the yard. The corners and the stern and bow rows are only one or two
 * high so that the hull shows over them, and at the south-east and north-west corner the walls of the yard drop to one
 * container with two iron bars on top of the inner row, so that the ship shows from outside and nobody can climb out.
 * Each flank has a two-high run that is walkable on top (+6) and ends in a flight of steps at both ends; the runs are
 * offset, so the two flanks are not the same. A crane stands on the wall behind each run and their dark, thin girders
 * cross over the dock. Covers of one container sit staggered in the wide lanes, never side by side and never closer than
 * three blocks apart, so that no street runs straight for long and every way is three wide; the catwalks rest on the
 * covers below them. The plan is mirrored about {@code x = -0.5} apart from the tones of the containers, the runs and
 * the corner gaps. Light comes from orange lamps on poles, standing on roofs so that no lane has a pole in it, from
 * froglights in the hull, from the lit door slits of the containers, from the sea lanterns of the pads, and from hidden
 * light blocks laid on a loose grid over the walkable cells, so that no lane is dark.
 * <p>
 * Jump pads: each pad is flush with the floor, so walking over it launches. A flush pad throws a runner only 1.8 blocks
 * up in the first two ticks, so a flat stage in front of the window would be hit side-on. In front of each window are
 * three steps of dock stone, one block each, from two blocks over the floor to a notch in the rim of the hull one under
 * the deck. The flight clears the first step, and lands on one of them from every side offset and also with the keys
 * let go; he steps up the rest onto the deck. Nobody can walk up them, since the first is two blocks high.
 * <p>
 * Markers:
 * <ul>
 * <li>{@code spawn}: 16, each with its yaw down a lane. 12 are on the ground (the plazas at the stern and bow, the
 * corner yards, the lanes along the hull and the halls under the deck), 2 on the deck and 2 on the runs. The first two
 * are the far corners and each next one is the farthest from those before it, so a small party is spread out. Every
 * pair is at least 14 apart and out of sight of one another.</li>
 * <li>{@code jump_pad}: 6, at the corner of a 2x2 pad of sea lanterns flush with the floor. Four on the flanks
 * (amidships and by the stern, two to a side) throw a runner west or east over the steps onto the deck, two in the stern
 * plaza throw south onto the stern deck.</li>
 * </ul>
 */
public final class LaserTagShipyard {

    public static final String ID = "laser_tag@shipyard";
    public static final String TEMPLATE = "laser_tag_shipyard";

    /** Walking level of the dock floor and the lanes; the floor is the block below. */
    static final int GROUND = 64;
    /** Walking level of the hull deck, the bridges and the head of the stairs that reach the hull. */
    static final int DECK = GROUND + 5;
    /** Walking level on top of a two-high stack of containers. */
    static final int TOP = GROUND + 6;
    /** Playable cells run from LOW to HIGH on both axes. */
    static final int LOW = -32;
    static final int HIGH = 31;
    /** First and last row of the hull. */
    static final int STERN = -19;
    static final int BOW = 20;

    private static final int MARGIN = 16;
    /** Distance from the middle where the walls of the south-east and north-west corner drop to one container. */
    private static final int GAP = 10;
    private static final int SKY = GROUND + 36;
    /** Lowest row of the crane girders. */
    private static final int GIRDER = GROUND + 13;

    /** Teak-coloured deck planking, the one warm surface on a dark steel ship. */
    private static final String[] DECK_PLATE = {"spruce_planks", "spruce_planks", "stripped_spruce_wood",
            "dark_oak_planks"};
    private static final String[] HULL_PLATE = {"deepslate_tiles", "polished_deepslate", "deepslate_bricks"};
    private static final String[] BOOT_PLATE = {"red_nether_bricks", "nether_bricks"};
    private static final String RIB = "polished_andesite";
    private static final String STEEL = "light_gray_concrete";
    /** The deckhouse is the one white block on the dark ship. */
    private static final String HOUSE = "calcite";
    private static final String DARK = "black_concrete";
    private static final String LIGHT = "shroomlight";
    private static final String HULL_LIGHT = "ochre_froglight";
    private static final String PAD = "sea_lantern";
    /** The one accent of the map: stripes, stencils, trims and lamps. */
    private static final String ACCENT = "orange_concrete";

    /** Body blocks of one hue, then the frame and the stencil that tell containers of one colour apart. */
    private record Tone(String[] body, String frame, String stencil) {
    }

    /** One rust family and one light neutral: the containers read as bold shapes against the dark ship. */
    private static final Tone[] TONES = {
            new Tone(new String[]{"orange_terracotta", "orange_terracotta", "orange_terracotta", "red_terracotta"},
                    "brown_terracotta", "calcite"),
            new Tone(new String[]{"calcite", "calcite", "calcite", "smooth_quartz"}, "polished_andesite",
                    ACCENT)};

    private final Voxels v;
    /** Walking level the containers of the next {@link #stack} stand on. */
    private int base = GROUND;
    /** Cells of the floor that a container stands on, for the curb stripes round them. */
    private final Set<Long> footprint = new HashSet<>();

    private LaserTagShipyard(Voxels v) {
        this.v = v;
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(LOW - MARGIN, GROUND - 3, LOW - MARGIN, HIGH + MARGIN, SKY, HIGH + MARGIN);
        LaserTagShipyard yard = new LaserTagShipyard(v);
        yard.floor();
        yard.walls();
        yard.yards();
        yard.hull();
        yard.dockEdge();
        yard.curbs();
        yard.props();
        yard.deck();
        yard.bridges();
        yard.stairs();
        yard.stages();
        yard.pads();
        yard.gantries();
        yard.lamps();
        yard.skyline();
        yard.glow(GROUND + 1, 4);
        yard.glow(DECK + 1, 3);
        yard.glow(TOP + 1, 3);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, -0.5, GROUND, -27.5, 0.0f, 0.0f,
                LOW - 1, GROUND - 2, LOW - 1, HIGH + 1, GROUND + 16, HIGH + 1);
        return new GreyboxMap(ID, "Xưởng Tàu", arena, v, markers());
    }

    private static List<Marker> markers() {
        List<Marker> markers = new ArrayList<>();
        // x, y, z, yaw: the first two are the far corners, then each one the farthest from those before it
        for (double[] s : new double[][]{
                {22.5, GROUND, -24.5, 90}, {-23.5, GROUND, 24.5, 270}, {-23.5, GROUND, -18.5, 270},
                {23.5, GROUND, 17.5, 90}, {4.5, DECK, -3.5, 0}, {-1.5, GROUND, 12.5, 270},
                {5.5, GROUND, -20.5, 180}, {24.5, TOP, 0.5, 180}, {-9.5, GROUND, -27.5, 0},
                {8.5, GROUND, 24.5, 180}, {16.5, GROUND, -11.5, 180}, {12.5, DECK, 8.5, 90},
                {-18.5, GROUND, -3.5, 180}, {-7.5, GROUND, -13.5, 0}, {-22.5, TOP, 10.5, 180},
                {-9.5, GROUND, 24.5, 180}}) {
            markers.add(new Marker("spawn", s[0], s[1], s[2], (float) s[3]));
        }
        for (int[] pad : new int[][]{{15, 2, 90}, {15, -17, 90}, {-15, 1, 270}, {-15, -17, 270}, {7, -24, 0},
                {-7, -24, 0}}) {
            markers.add(new Marker("jump_pad", pad[0], GROUND, pad[1], pad[2]));
        }
        return markers;
    }

    /** Mirror about x = -0.5, the middle of the playable cells. */
    private static int m(int x) {
        return -1 - x;
    }

    /** Distance from the middle in cells: 0 for the two columns next to it. */
    private static int ax(int x) {
        return x >= 0 ? x : -1 - x;
    }

    private static long spot(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private static int hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1103515245;
        return h ^ h >>> 16;
    }

    // ---- ground ----

    private void floor() {
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                v.set(x, GROUND - 3, z, "stone");
                v.set(x, GROUND - 2, z, "stone");
                boolean dock = ax(x) <= 18 && z >= LOW && z <= HIGH;
                v.set(x, GROUND - 1, z, dock
                        ? Texture.mix(x, 0, z, 5, "smooth_stone", "polished_diorite", "polished_diorite", "diorite")
                        : Texture.mix(x, 0, z, 7, "smooth_stone", "smooth_stone", "polished_diorite", "stone"));
            }
        }
    }

    // ---- containers ----

    /** One container, 3 wide, with its first cell at {@code (x0, z0)}; {@code tiers} of them are stacked. */
    private void container(int x0, int z0, boolean alongX, int length, int tiers, Tone tone, int id) {
        int sx = alongX ? length : 3;
        int sz = alongX ? 3 : length;
        for (int t = 0; t < tiers; t++) {
            for (int dx = 0; dx < sx; dx++) {
                for (int dz = 0; dz < sz; dz++) {
                    int u = alongX ? dx : dz;
                    int w = alongX ? dz : dx;
                    if (t == 0 && base == GROUND) {
                        footprint.add(spot(x0 + dx, z0 + dz));
                    }
                    for (int r = 0; r < 3; r++) {
                        int x = x0 + dx;
                        int y = base + 3 * t + r;
                        int z = z0 + dz;
                        v.set(x, y, z, containerCell(tone, x, y, z, u, w, r, length, t, t == tiers - 1, id));
                    }
                }
            }
        }
    }

    private String containerCell(Tone tone, int x, int y, int z, int u, int w, int r, int length, int tier,
                                 boolean top, int id) {
        boolean end = u == 0 || u == length - 1;
        boolean side = w != 1;
        if (r == 2) {
            if (end) {
                return tone.frame();
            }
            if (top) {
                return Texture.mix(x, 0, z, 3, tone.body()[0], tone.body()[0], tone.body()[1]);
            }
            return side ? tone.frame() : tone.body()[0];
        }
        if (end) {
            return "iron_bars";
        }
        if (!side) {
            // behind the bars, the door shows dark; on the ground some of them glow, which lights the lanes low down
            boolean door = u == 1 || u == length - 2;
            return door && r == 1 && tier == 0 && Math.floorMod(hash(id, u), 5) < 2 ? LIGHT : door ? DARK : tone.body()[0];
        }
        if (r == 0 && tier == 0) {
            return tone.frame();
        }
        boolean mark = w == 0 && r == 1 && u >= 2 && u <= 3 && Math.floorMod(hash(id, 7), 5) < 2;
        return mark ? tone.stencil() : Texture.mix(x, y, z, 4, tone.body());
    }

    /**
     * A field of containers: they lie along the longer side of the rectangle, three wide, in rows, each at most twelve
     * long, one to three high between {@code lo} and {@code hi}.
     */
    private void stack(int x0, int z0, int x1, int z1, int lo, int hi) {
        int w = x1 - x0 + 1;
        int d = z1 - z0 + 1;
        boolean alongX = w >= d;
        int along = alongX ? w : d;
        int across = alongX ? d : w;
        int pieces = (along + 11) / 12;
        for (int row = 0; row < across / 3; row++) {
            int at = 0;
            for (int piece = 0; piece < pieces; piece++) {
                int length = along / pieces + (piece < along % pieces ? 1 : 0);
                int id = hash(x0 + (alongX ? at : 3 * row), z0 + (alongX ? 3 * row : at));
                int tiers = lo + Math.floorMod(id >>> 4, hi - lo + 1);
                Tone tone = TONES[Math.floorMod(id >>> 9, TONES.length)];
                container(alongX ? x0 + at : x0 + 3 * row, alongX ? z0 + 3 * row : z0 + at, alongX, length, tiers, tone,
                        id);
                at += length;
            }
        }
    }

    /** The same field on both sides of the dock; the west one is the mirror image. */
    private void stackBoth(int x0, int z0, int x1, int z1, int lo, int hi) {
        stack(x0, z0, x1, z1, lo, hi);
        stack(m(x1), z0, m(x0), z1, lo, hi);
    }

    private void walls() {
        // the boundary of the box is tall stacks, and a second, ragged ring for the skyline; at the south-east and
        // the north-west corner both are one container high, so that the ship shows over them
        stack(LOW - 3, LOW - 3, -GAP - 1, LOW - 1, 1, 1);
        stack(-GAP, LOW - 3, HIGH + 3, LOW - 1, 3, 3);
        stack(LOW - 3, HIGH + 1, GAP - 1, HIGH + 3, 3, 3);
        stack(GAP, HIGH + 1, HIGH + 3, HIGH + 3, 1, 1);
        stack(LOW - 3, LOW, LOW - 1, -GAP - 1, 1, 1);
        stack(LOW - 3, -GAP, LOW - 1, HIGH, 3, 3);
        stack(HIGH + 1, LOW, HIGH + 3, GAP - 1, 3, 3);
        stack(HIGH + 1, GAP, HIGH + 3, HIGH, 1, 1);
        stack(LOW - 6, LOW - 6, -GAP - 1, LOW - 4, 1, 1);
        stack(-GAP, LOW - 6, HIGH + 6, LOW - 4, 1, 4);
        stack(LOW - 6, HIGH + 4, GAP - 1, HIGH + 6, 1, 4);
        stack(GAP, HIGH + 4, HIGH + 6, HIGH + 6, 1, 1);
        stack(LOW - 6, LOW - 3, LOW - 4, -GAP - 1, 1, 1);
        stack(LOW - 6, -GAP, LOW - 4, HIGH + 3, 1, 4);
        stack(HIGH + 4, LOW - 3, HIGH + 6, GAP - 1, 1, 4);
        stack(HIGH + 4, GAP, HIGH + 6, HIGH + 3, 1, 1);
        // a runner who reaches a low run of the wall finds two bars on top of its inner row, which nobody clears
        fence(GAP, HIGH + 1, HIGH + 3, HIGH + 1);
        fence(HIGH + 1, GAP, HIGH + 1, HIGH + 3);
        fence(LOW - 3, LOW - 1, -GAP - 1, LOW - 1);
        fence(LOW - 1, LOW - 3, LOW - 1, -GAP - 1);
    }

    /** Two iron bars on top of each column of a line, so that nothing standing next to it can climb or jump over. */
    private void fence(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int y = SKY;
                while (v.isAir(x, y, z)) {
                    y--;
                }
                v.fill(x, y + 1, z, x, y + 2, z, "iron_bars");
            }
        }
    }

    private void yards() {
        // the mass behind each run, a wall of three high stacks that drops to one at the corner gaps, and the crane
        // rail in front of it
        stack(26, LOW, 31, GAP - 1, 3, 3);
        stack(26, GAP, 31, HIGH, 1, 1);
        stack(m(31), LOW, m(26), -GAP - 1, 1, 1);
        stack(m(31), -GAP, m(26), HIGH, 3, 3);
        rail(25, -14, 9);
        rail(m(25), -8, 15);
        // the runs: two high, walkable on top
        stack(19, -14, 24, 9, 2, 2);
        stack(-25, -8, -20, 15, 2, 2);
        // corners of the yard, and the rows that close the stern and the bow: low, so that the hull shows over them
        stack(19, -32, 24, -27, 1, 2);
        stack(-25, -32, -20, -21, 1, 2);
        stack(19, 20, 24, 31, 1, 2);
        stack(-25, 26, -20, 31, 1, 2);
        stackBoth(6, -32, 18, -30, 1, 2);
        stackBoth(6, 26, 18, 31, 1, 2);
        // covers in the wide lane round the dock: three wide and never side by side, so that every column
        // meets one and the way past is at least four wide
        stackBoth(10, -15, 12, -12, 1, 2);
        stackBoth(13, -8, 15, -5, 1, 1);
        stackBoth(16, -1, 18, 2, 1, 2);
        stackBoth(10, 6, 12, 9, 1, 1);
        stackBoth(13, 13, 15, 16, 1, 1);
        // stern and bow plazas
        stackBoth(11, -26, 13, -22, 1, 1);
        stackBoth(11, 20, 13, 25, 1, 1);
    }

    /** A crane rail: a steel beam along a run, with a lighter top; the rest of the line is the wall of the yard. */
    private void rail(int x, int z0, int z1) {
        for (int z = LOW; z <= HIGH; z++) {
            boolean beside = z >= z0 && z <= z1;
            boolean gap = x > 0 ? z >= GAP : z < -GAP;
            v.fill(x, GROUND, z, x, GROUND + (beside ? 4 : gap ? 2 : 8), z, "polished_deepslate");
            if (beside) {
                v.set(x, GROUND + 5, z, "smooth_stone");
            }
        }
    }

    // ---- ship ----

    /** Half width of the deck at row {@code z}, counted in cells from the middle; -1 where there is no hull. */
    static int beam(int z) {
        if (z < STERN || z > BOW) {
            return -1;
        }
        if (z == STERN) {
            return 8;
        }
        if (z <= 6) {
            return 9;
        }
        double t = (z - 6) / 15.0;
        return Math.max(3, (int) Math.round(9 * Math.sqrt(1 - t * t)));
    }

    private static boolean isRib(int z) {
        return z == -12 || z == -11 || z == -4 || z == -3 || z == 4 || z == 5 || z == 12 || z == 13;
    }

    /** The plating is left off in the two bays of each side that lie under the catwalks. */
    private static boolean isOpen(int z) {
        return z >= -10 && z <= -5 || z >= 6 && z <= 11;
    }

    private void hull() {
        for (int z = STERN; z <= BOW; z++) {
            int d = beam(z);
            for (int x = -d - 1; x <= d; x++) {
                int a = ax(x);
                v.set(x, GROUND + 4, z, deckPlate(x, z, a == d));
                boolean solid = z == STERN || z >= 14;
                boolean wall = a == d;
                boolean rib = wall && isRib(z);
                boolean open = wall && !rib && !solid && isOpen(z);
                for (int y = GROUND; y < GROUND + 3; y++) {
                    if (solid || wall && !open) {
                        v.set(x, y, z, rib ? RIB : plate(x, y, z));
                    }
                }
                v.set(x, GROUND + 3, z, wall ? plate(x, GROUND + 3, z) : ceiling(x, z));
            }
        }
        bulkheads();
        engines();
    }

    private static String plate(int x, int y, int z) {
        return y == GROUND ? Texture.mix(x, y, z, 3, BOOT_PLATE) : Texture.mix(x, y, z, 3, HULL_PLATE);
    }

    private static String deckPlate(int x, int z, boolean edge) {
        if (edge && Math.floorMod(z, 4) < 2) {
            return ACCENT;
        }
        return Texture.mix(x, 0, z, 3, DECK_PLATE);
    }

    private static String ceiling(int x, int z) {
        int row = Math.floorDiv(z + 20, 7);
        boolean lit = Math.floorMod(z + 20, 7) < 2 && Math.floorMod(x + 12 + row % 2 * 3, 6) < 2 && z < 14;
        return lit ? HULL_LIGHT : Texture.mix(x, 0, z, 3, "polished_deepslate", "deepslate_tiles", "deepslate_bricks");
    }

    /** Two walls across the hall, one door at the west and one at the east end. */
    private void bulkheads() {
        for (int z : new int[]{-4, -3}) {
            for (int x = -4; x <= 8; x++) {
                v.fill(x, GROUND, z, x, GROUND + 2, z, plate(x, GROUND + 1, z));
            }
        }
        for (int z : new int[]{4, 5}) {
            for (int x = -9; x <= 3; x++) {
                v.fill(x, GROUND, z, x, GROUND + 2, z, plate(x, GROUND + 1, z));
            }
        }
    }

    /** Cover under the deck: a main engine in the stern hall and a boiler in the forward one. */
    private void engines() {
        machine(-4, -15, 1, -12);
        machine(-3, 9, 2, 10);
    }

    private void machine(int x0, int z0, int x1, int z1) {
        v.fill(x0, GROUND, z0, x1, GROUND + 2, z1, "polished_deepslate");
        v.fill(x0, GROUND + 2, z0, x1, GROUND + 2, z1, "iron_block");
        for (int x = x0 + 1; x < x1; x += 2) {
            v.fill(x, GROUND + 1, z0, x, GROUND + 1, z0, HULL_LIGHT);
            v.fill(x, GROUND + 1, z1, x, GROUND + 1, z1, HULL_LIGHT);
        }
    }

    // ---- deck ----

    private void deck() {
        // stern deckhouse with its funnel, a spine of containers staged on deck, and housings in the two side lanes
        bulwark();
        house(-6, -15, 5, -8, 5);
        funnel(0, -12);
        base = DECK;
        stack(-3, -7, 2, 14, 2, 2);
        base = GROUND;
        housing(6, -4, 9, -1);
        housing(6, 10, 8, 11);
        housing(-9, 10, -7, 11);
        housing(-6, -2, -4, 1);
        // the open frames of the unfinished sides, between the pads and the bridges
        for (int z : new int[]{-12, -11, -4, -3, 4, 5, 12, 13}) {
            for (int x : new int[]{-beam(z) - 1, beam(z)}) {
                v.fill(x, DECK, z, x, DECK + 3, z, RIB);
            }
        }
    }

    private static boolean onDeck(int x, int z) {
        return beam(z) >= 0 && ax(x) <= beam(z);
    }

    /** Whether the bulwark leaves a cell open: the jump pads land over it and the bridges leave through it. */
    private static boolean window(int x, int z) {
        if (z >= -8 && z <= -5 || z >= 6 && z <= 9) {
            return ax(x) >= 9;
        }
        if (z == STERN) {
            return true;
        }
        if (z == BOW) {
            return x >= -3 && x <= 2;
        }
        return x >= 0 ? z >= -20 && z <= -15 || z >= -1 && z <= 4 : z >= -20 && z <= -15 || z >= -3 && z <= 2;
    }

    /** A one-high rail round the deck: a runner sees over it, so the deck and the lanes shoot at one another. */
    private void bulwark() {
        for (int z = STERN; z <= BOW; z++) {
            for (int x = -beam(z) - 1; x <= beam(z); x++) {
                boolean edge = !onDeck(x - 1, z) || !onDeck(x + 1, z) || !onDeck(x, z - 1) || !onDeck(x, z + 1);
                if (!edge || window(x, z)) {
                    continue;
                }
                v.set(x, DECK, z, Texture.mix(x, 0, z, 3, "deepslate_bricks", "polished_deepslate", "deepslate_tiles"));
            }
        }
    }

    private void house(int x0, int z0, int x1, int z1, int height) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = DECK; y < DECK + height; y++) {
                    int h = y - DECK;
                    boolean window = wall && h >= 1 && h <= 2 && (x + z) % 3 != 0;
                    v.set(x, y, z, window ? "gray_stained_glass" : h == height - 1 ? "polished_andesite" : HOUSE);
                }
            }
        }
        for (int x = x0 + 1; x < x1; x += 2) {
            v.fill(x, DECK + 1, z0 + 1, x, DECK + 2, z0 + 1, LIGHT);
            v.fill(x, DECK + 1, z1 - 1, x, DECK + 2, z1 - 1, LIGHT);
        }
    }

    private void funnel(int cx, int cz) {
        for (int y = DECK + 5; y < DECK + 11; y++) {
            v.cylinder(cx, y, y, cz, 2, y >= DECK + 9 ? DARK : "orange_terracotta");
        }
        v.fill(cx, DECK + 11, cz, cx, DECK + 16, cz, "iron_bars");
    }

    /** A winch or ventilator housing, three high, which hides a runner without hiding a lamp. */
    private void housing(int x0, int z0, int x1, int z1) {
        v.fill(x0, DECK, z0, x1, DECK + 2, z1, "polished_deepslate");
        v.fill(x0, DECK + 2, z0, x1, DECK + 2, z1, "iron_block");
        for (int x = x0 + 1; x < x1; x++) {
            v.fill(x, DECK + 1, z0, x, DECK + 1, z0, LIGHT);
            v.fill(x, DECK + 1, z1, x, DECK + 1, z1, LIGHT);
        }
        v.fill(x0, DECK + 1, z0 + 1, x0, DECK + 1, z1 - 1, ACCENT);
    }

    // ---- bridges, stairs, pads ----

    /**
     * A catwalk from the hull over the lane to the run: four walkable cells between two girders that carry a three-high
     * bar rail, and hangers up to a cross-arm under the crane girder, each with a lamp. The first rests on the covers
     * below it, the second on posts at the hull.
     */
    private void bridges() {
        for (int[] bridge : new int[][]{{-8, -5}, {6, 9}}) {
            int lo = bridge[0] - 1;
            int hi = bridge[1] + 1;
            for (int a = 10; a <= 18; a++) {
                for (int x : new int[]{a, m(a)}) {
                    for (int z = bridge[0]; z <= bridge[1]; z++) {
                        v.set(x, GROUND + 4, z, Texture.mix(x, 0, z, 3, DECK_PLATE));
                    }
                    for (int z : new int[]{lo, hi}) {
                        v.set(x, GROUND + 3, z, "polished_deepslate");
                        v.set(x, GROUND + 4, z, "stone_bricks");
                        // three high, so that nobody jumps from a run or the rim of the hull onto the top of a rail
                        v.fill(x, DECK, z, x, DECK + 2, z, "iron_bars");
                    }
                }
            }
            for (int a : new int[]{12, 16}) {
                for (int x : new int[]{a, m(a)}) {
                    for (int z : new int[]{lo, hi}) {
                        v.set(x, DECK + 3, z, LIGHT);
                        v.fill(x, DECK + 4, z, x, GIRDER - 2, z, "iron_bars");
                    }
                    v.fill(x, GIRDER - 1, lo, x, GIRDER - 1, hi, "polished_deepslate");
                }
            }
            // the catwalk over the stagger of covers rests on them; the second one has posts where the lane stays wide
            if (bridge[0] < 0) {
                continue;
            }
            for (int[] post : new int[][]{{10, lo}, {10, hi}, {-11, lo}, {-11, hi}}) {
                v.fill(post[0], GROUND, post[1], post[0], GROUND + 2, post[1], "polished_deepslate");
            }
        }
    }

    private void stairs() {
        flight(-3, 2, -24, 1, 5, Facing.SOUTH);
        flight(-3, 2, 25, -1, 5, Facing.NORTH);
        flight(19, 25, -20, 1, 6, Facing.SOUTH);
        flight(19, 25, 15, -1, 6, Facing.NORTH);
        flight(m(25), m(19), -14, 1, 6, Facing.SOUTH);
        flight(m(25), m(19), 21, -1, 6, Facing.NORTH);
    }

    /** Steps from {@code z0} in direction {@code dz}, one higher each, so the last one stands at GROUND + steps. */
    private void flight(int x0, int x1, int z0, int dz, int steps, Facing ascent) {
        for (int k = 0; k < steps; k++) {
            int z = dz > 0 ? z0 + k : z0 - k;
            for (int x = x0; x <= x1; x++) {
                if (k > 0) {
                    v.fill(x, GROUND, z, x, GROUND + k - 1, z, "deepslate_tiles");
                }
                v.set(x, GROUND + k, z, Blocks.stairs("deepslate_tile_stairs", ascent, false));
            }
        }
    }

    /**
     * Dry-dock steps in front of each pad's window: three solid steps of one block each, from two blocks over the floor
     * to the notch in the hull's rim, one under the deck. The pad is flush with the floor, so its flight rises only
     * 1.8 blocks in the first two ticks; the steps start low enough to be passed over and catch whoever comes down, also
     * one who lets go of the keys in the air. Nobody walks up them from the lane, since the first is two blocks high.
     */
    private void stages() {
        // first column, direction towards the hull, first and last cell across, whether the flight runs along x, and
        // the cells across where the rim of the hull is notched; the wings beside the landing cells close the gaps that
        // would be left between the steps and the posts, covers and catwalk girders next to them
        for (int[] s : new int[][]{{11, -1, 0, 5, 1, 0, 4}, {11, -1, -18, -16, 1, -18, -16},
                {-12, 1, -1, 5, 1, -1, 2}, {-12, 1, -18, -16, 1, -18, -16}, {-21, 1, 6, 8, 0, 6, 8},
                {-21, 1, -9, -7, 0, -9, -7}}) {
            for (int k = 0; k < 3; k++) {
                int along = s[0] + s[1] * k;
                for (int across = s[2]; across <= s[3]; across++) {
                    int x = s[4] == 1 ? along : across;
                    int z = s[4] == 1 ? across : along;
                    int top = GROUND + 1 + k;
                    if (k == 2 && (across < s[5] || across > s[6])) {
                        continue;
                    }
                    for (int y = GROUND; y < top && k < 2; y++) {
                        v.set(x, y, z, Texture.mix(x, y, z, 3, "stone_bricks", "polished_andesite", "stone_bricks"));
                    }
                    v.set(x, top, z, k == 0 ? ACCENT : Texture.mix(x, 0, z, 3, "smooth_stone", "polished_diorite"));
                    if (k == 2) {
                        v.fill(x, top + 1, z, x, DECK, z, Voxels.AIR);
                    }
                }
            }
        }
    }

    private void pads() {
        for (Marker pad : markers()) {
            if (!pad.kind().equals("jump_pad")) {
                continue;
            }
            int x = (int) pad.x();
            int z = (int) pad.z();
            // flush with the floor, inside a ring of accent: walking over it launches
            v.fill(x - 2, GROUND - 1, z - 2, x + 1, GROUND - 1, z + 1, ACCENT);
            v.fill(x - 1, GROUND - 1, z - 1, x, GROUND - 1, z, PAD);
        }
    }

    // ---- crane and light ----

    /** Two crane girders from wall to wall, one over each pair of catwalks, dark so that the hull stays the centrepiece. */
    private void gantries() {
        for (int z : new int[]{-7, 7}) {
            for (int x : new int[]{26, -28}) {
                v.fill(x, GROUND + 9, z, x + 1, GIRDER - 1, z + 1, "polished_deepslate");
            }
            // a box girder: a top plate, two chords and a web of bars between them; over the hull only the top and a
            // web of bars are left, so that the ship stays in view
            for (int x = -28; x <= 27; x++) {
                boolean over = ax(x) <= 10;
                for (int side : new int[]{z, z + 1}) {
                    if (!over) {
                        v.set(x, GIRDER, side, "polished_deepslate");
                    }
                    v.set(x, GIRDER + 1, side, Math.floorMod(x, 4) == 0 && !over ? "polished_deepslate" : "iron_bars");
                    v.set(x, GIRDER + 2, side, "polished_deepslate");
                }
            }
        }
    }

    /** A steel mast on the spine, with a crossbar and a light at its head, the tallest thing on the ship. */
    private void mast(int x, int z) {
        int foot = DECK + 6;
        v.fill(x, foot, z, x, foot + 1, z, "polished_deepslate");
        v.fill(x, foot + 2, z, x, foot + 9, z, "iron_bars");
        v.fill(x - 2, foot + 6, z, x + 2, foot + 6, z, "polished_deepslate");
        v.set(x, foot + 10, z, LIGHT);
    }

    /** A hazard stripe on the floor round the hull, and mooring posts in front of its closed sides. */
    private void dockEdge() {
        for (int z = STERN - 1; z <= BOW + 1; z++) {
            for (int x = -BOW; x <= BOW; x++) {
                boolean touches = false;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        touches |= onDeck(x + dx, z + dz);
                    }
                }
                if (touches && !onDeck(x, z)) {
                    v.set(x, GROUND - 1, z, Math.floorMod(x + z, 4) < 2 ? ACCENT : DARK);
                }
            }
        }
        for (int[] at : new int[][]{{7, 17}, {-8, 17}}) {
            post(at[0], at[1]);
        }
    }

    /** A dashed accent line on the floor along the foot of every stack, like the kerb stripes of a container yard. */
    private void curbs() {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                if (footprint.contains(spot(x, z)) || !v.isAir(x, GROUND, z) || Math.floorMod(x + z, 4) >= 2) {
                    continue;
                }
                boolean foot = footprint.contains(spot(x - 1, z)) || footprint.contains(spot(x + 1, z))
                        || footprint.contains(spot(x, z - 1)) || footprint.contains(spot(x, z + 1));
                String floor = v.get(x, GROUND - 1, z);
                if (foot && !floor.equals(ACCENT) && !floor.equals(DARK)) {
                    v.set(x, GROUND - 1, z, ACCENT);
                }
            }
        }
    }

    /** Cargo staged on the quay at player height, and bollards at the foot of the low rows that close the plazas. */
    private void props() {
        // against the covers of the plazas and in the yard behind the bow, where the lane stays three wide
        crate(14, -25, 2, 2, 2);
        crate(-16, -25, 2, 2, 2);
        crate(14, 20, 2, 2, 2);
        crate(21, 13, 2, 2, 2);
        for (int[] at : new int[][]{{6, -29}, {18, -29}, {-7, -29}, {-19, -29}, {6, 25}, {18, 25}, {-7, 25}, {-19, 25}}) {
            post(at[0], at[1]);
        }
    }

    /** A pallet load: a dark pallet, crates of oak above it and a lid of stripped logs. */
    private void crate(int x0, int z0, int w, int d, int h) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                v.set(x, GROUND, z, "dark_oak_planks");
                for (int y = GROUND + 1; y < GROUND + h; y++) {
                    v.set(x, y, z, y == GROUND + h - 1 ? "stripped_oak_log" : "oak_planks");
                }
            }
        }
    }

    private void post(int x, int z) {
        if (!v.isAir(x, GROUND, z)) {
            return;
        }
        v.set(x, GROUND, z, "polished_blackstone_bricks");
        v.set(x, GROUND + 1, z, ACCENT);
    }

    /** Hidden light blocks in the open air at one height, so that the lanes between the tall stacks are not dark. */
    private void glow(int y, int step) {
        for (int x = LOW + 2; x <= HIGH - 1; x += step) {
            for (int z = LOW + 2; z <= HIGH - 1; z += step) {
                int dx = Math.floorMod(hash(x, z), 3) - 1;
                int dz = Math.floorMod(hash(z, x), 3) - 1;
                boolean free = v.isAir(x + dx, y, z + dz) && v.isAir(x + dx, y - 1, z + dz)
                        && !v.isAir(x + dx, y - 2, z + dz);
                if (free) {
                    v.set(x + dx, y, z + dz, "light[level=12]");
                }
            }
        }
    }

    /** Orange lamps on poles that stand on the roofs, so that no lane has a pole in it. */
    private void lamps() {
        // covers round the dock and in the plazas, and the walls that close the bays
        for (int[] at : new int[][]{{14, 14}, {12, -24}, {12, 22}, {7, -30}, {7, 28}}) {
            lampOnTop(at[0], at[1]);
            lampOnTop(m(at[0]), at[1]);
        }
        // the wall behind each run
        for (int z : new int[]{-24, -12, 0, 12, 24}) {
            lampOnTop(27, z);
            lampOnTop(m(27), z);
        }
        // the deck: housings, the spine and the rail
        for (int[] at : new int[][]{{7, -2}, {7, 11}, {-8, 11}, {-5, 0}, {0, 2}, {9, -12}, {-10, -12}}) {
            lampOnTop(at[0], at[1]);
        }
        mast(0, 10);
    }

    private void lampOnTop(int x, int z) {
        int y = GROUND + 14;
        while (v.isAir(x, y, z)) {
            y--;
        }
        v.fill(x, y + 1, z, x, y + 4, z, "iron_bars");
        v.set(x, y + 5, z, LIGHT);
        v.set(x, y + 6, z, Blocks.slab("polished_deepslate_slab", false));
    }

    /** Floodlight masts far outside the yard, so that the sky has a skyline. */
    private void skyline() {
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int x = sx * 40 - 1;
                int z = sz * 40 - 1;
                v.fill(x, GROUND, z, x + 2, GROUND + 1, z + 2, DARK);
                v.fill(x + 1, GROUND + 2, z + 1, x + 1, GROUND + 21, z + 1, STEEL);
                v.fill(x, GROUND + 22, z, x + 2, GROUND + 22, z + 2, DARK);
                // the lamps look in towards the yard
                int inward = sz < 0 ? z + 3 : z - 1;
                v.fill(x, GROUND + 22, inward, x + 2, GROUND + 22, inward, DARK);
                v.fill(x, GROUND + 23, inward, x + 2, GROUND + 24, inward, LIGHT);
            }
        }
    }
}
