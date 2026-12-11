package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Warden Escape stand-in: the Dragon Escape layout in an Ancient City. About 320 blocks of floating rocks carry what
 * is left of a deep-dark city over the void, from a forecourt to a reinforced deepslate gate. Sculk has grown over
 * the rocks like turf, the worn streets keep a wool runner down the middle (the quiet line) and dark oak posts and
 * soul lanterns stand along their open edges. Everything is deepslate in near-equal tones: cracked patches in the
 * masonry, ribbed rock that darkens towards its hanging tips, dark courses at the foot of the walls. In running
 * order:
 * <ol>
 *   <li>forecourt: twelve spawns, all the same distance from the one gate</li>
 *   <li>street under a cliff, sculk sensors beside the runner, a crack to jump and a ruined wall to balance along
 *   under an overhang</li>
 *   <li>broken bridge of floating road pieces and one stretch of timber deck</li>
 *   <li>great stair up the face of a rock, into a pillared gallery cut into it: Warden A</li>
 *   <li>causeway around a fallen bell tower, or floating stones straight across</li>
 *   <li>stair down into the ice vault, a cut between two rocks: Warden C, from seven players on</li>
 *   <li>collapsed quarter: the street swings out and back, or floating stones straight ahead</li>
 *   <li>gate terrace between two rocks with four lure alcoves, up to the portal: Warden B</li>
 * </ol>
 * Five identical arches are the checkpoints. Each Warden walks four {@code patrol_a|b|c} points on its own rock, and
 * gaps it cannot jump keep it there. Every shrieker is also a marker, the echo shards ({@code coin}) lie on the risky
 * lines and the {@code route} points trace the racing line for distance ranking. The course needs no jump over a gap
 * of 2; the two shortcuts and most shards need gaps of 3. A runner below {@link #FALL_Y} has fallen.
 */
public final class WardenAncientCity {

    public static final String ID = "warden_escape";
    public static final String TEMPLATE = "warden_escape_arena";

    /** Floor block of the forecourt and the first street; runners stand one above. */
    static final int GROUND = 64;
    /** No block inside the arena reaches down to this height, so a runner there has fallen. */
    static final int FALL_Y = 40;
    /** The gate every runner has to pass: the line z = GATE_Z from GATE_WEST to GATE_EAST. */
    static final double GATE_WEST = -2.0;
    static final double GATE_EAST = 3.0;
    static final double GATE_Z = 4.0;
    /** Every spawn is this far from the gate. */
    static final double SPAWN_RUN = 12.0;

    private static final int SPAWNS = 12;
    /** How far the spawn curve swings around each gate post. */
    private static final double SWEEP = Math.toRadians(65);
    /** Floor of the gallery and the causeway, twelve steps up the rock. */
    private static final int HIGH_STREET = GROUND + 12;
    private static final int VAULT = HIGH_STREET - 6;
    private static final int PORTAL = VAULT + 5;
    /** Broken wall heights down the ice vault; all too tall to climb onto. */
    private static final int[] VAULT_WALLS = {4, 6, 5, 3};
    /** Rows of the gallery where the roof and the rock above it fell in. */
    private static final int[][] SHAFTS = {{111, 113}, {123, 126}};
    /**
     * Floating fragments of the city around the course, out of reach: {x, z, floor, half width x, half width z,
     * kind}; kind 0 is a tower, 1 a hall, 2 an arcade.
     */
    private static final int[][] ISLES = {
            {-44, -12, 58, 6, 7, 0}, {42, 6, 66, 7, 6, 1}, {-50, 38, 74, 8, 6, 2}, {40, 54, 56, 5, 5, 0},
            {-42, 84, 60, 6, 8, 1}, {52, 100, 78, 7, 9, 2}, {-54, 128, 82, 7, 8, 0}, {42, 150, 62, 6, 6, 1},
            {-44, 176, 66, 5, 6, 0}, {54, 196, 84, 8, 8, 1}, {-52, 226, 72, 8, 7, 2}, {44, 240, 58, 6, 6, 0},
            {-44, 266, 62, 6, 8, 1}, {48, 284, 74, 7, 7, 0}};
    private static final String SHRIEKER = "sculk_shrieker[can_summon=false]";
    private static final String LOG = "dark_oak_log[axis=y]";
    private static final String LANTERN = "soul_lantern";
    /** Parts of ids that never give a wall a whole face to join. */
    private static final List<String> THIN = List.of("stairs", "slab", "_wall", "carpet", "candle", "lantern", "skull",
            "vein", "fire", "sensor", "shrieker");

    private WardenAncientCity() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-62, 20, -46, 62, 128, 314);
        Deck deck = new Deck(v, FALL_Y + 1);
        List<Marker> markers = new ArrayList<>();
        List<int[]> route = new ArrayList<>();

        den(deck);
        forecourt(deck, markers, route);
        gatehouse(deck, route);
        street(deck, markers, route);
        streetCliff(deck);
        brokenBridge(deck, markers, route);
        checkpoint(deck, markers, route, 10, GROUND, 72, 82);
        greatStair(deck, markers, route);
        gallery(deck, markers, route);
        stairRock(deck);
        alcoves(deck.v);
        checkpoint(deck, markers, route, -5, HIGH_STREET, 138, 148);
        causeway(deck, markers, route);
        checkpoint(deck, markers, route, -9, HIGH_STREET, 180, 189);
        iceVault(deck, markers, route);
        checkpoint(deck, markers, route, -3, VAULT, 220, 228);
        collapsedQuarter(deck, markers, route);
        checkpoint(deck, markers, route, -1, VAULT + 1, 255, 264);
        gateTerrace(deck, markers, route);
        portal(deck, markers);
        runner(deck, route);
        runner(deck, List.of(route.getLast(), new int[]{0, PORTAL + 1, 292})); // on into the portal
        deck.undersides();
        deck.armPosts();
        horizon(v);
        sculkFringe(v);
        weather(v);
        wardens(markers);
        routePoints(markers, route);
        markers.add(Marker.at("fall", 0.5, FALL_Y, 0.5));

        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, GROUND + 1, -7.5, 0.0f, 0.0f,
                -30, FALL_Y - 8, -32, 30, 104, 296);
        return new GreyboxMap(ID, "Warden Escape", arena, v, markers);
    }

    /** Behind the start: a broken gateway over a sculk bed, joined to the forecourt by a short neck. */
    private static void den(Deck deck) {
        Voxels v = deck.v;
        for (int x = -6; x <= 6; x++) {
            for (int z = -30; z <= -20; z++) {
                boolean rim = Math.abs(x) == 6 || z == -30 || z == -20;
                boolean bed = Math.abs(x) + Math.abs(z + 25) <= 5;
                deck.set(x, GROUND, z, rim ? "polished_deepslate" : bed ? "sculk" : "deepslate_tiles");
            }
        }
        for (int z = -19; z <= -13; z++) {
            for (int x = -2; x <= 2; x++) {
                deck.set(x, GROUND, z, paving(x, 2));
            }
        }
        for (int side : new int[]{-1, 1}) {
            deck.post(2 * side, GROUND, -16);
            v.fill(4 * side, GROUND + 1, -29, 5 * side, GROUND + 9, -28, "deepslate_bricks");
            v.fill(4 * side, GROUND + 5, -29, 5 * side, GROUND + 5, -28, "chiseled_deepslate");
            v.set(3 * side, GROUND + 1, -22, "candle[candles=2,lit=true]");
            v.set(5 * side, GROUND + 1, -21, "skeleton_skull[rotation=" + (8 - side) + "]");
        }
        // the lintel snapped off on the east side
        v.fill(-5, GROUND + 10, -29, 1, GROUND + 11, -28, "deepslate_tiles");
        v.set(0, GROUND + 9, -28, Blocks.hanging(LANTERN));
        brazier(v, 5, GROUND + 10, -29);
        v.set(0, GROUND + 1, -29, "sculk_catalyst");
    }

    /** A rounded square whose spawn ring keeps the same distance from the gate everywhere. */
    private static void forecourt(Deck deck, List<Marker> markers, List<int[]> route) {
        for (int x = -18; x <= 18; x++) {
            for (int z = -12; z <= 3; z++) {
                double d = toGate(x + 0.5, z + 0.5);
                if (d <= 16.0) {
                    deck.set(x, GROUND, z, forecourtFloor(x, d));
                }
            }
        }
        for (int i = 0; i < SPAWNS; i++) {
            double t = i / (SPAWNS - 1.0);
            double[] at = fromGate(SPAWN_RUN, t);
            double gateX = Math.clamp(at[0], GATE_WEST, GATE_EAST);
            markers.add(new Marker("spawn", at[0], GROUND + 1, at[1], yaw(at[0], at[1], gateX, GATE_Z)));
            deck.set(block(at[0]), GROUND, block(at[1]), "blue_wool");
            double[] behind = fromGate(SPAWN_RUN + 2.5, t);
            deck.v.set(block(behind[0]), GROUND + 1, block(behind[1]), "blue_candle[candles=3,lit=true]");
        }
        // a low wall between neighbours, so every runner waits in a start alcove of their own
        for (int i = 0; i <= SPAWNS; i++) {
            double t = (i - 0.5) / (SPAWNS - 1.0);
            for (double r = SPAWN_RUN + 0.8; r <= SPAWN_RUN + 2.5; r += 0.8) {
                double[] at = fromGate(r, t);
                deck.v.fill(block(at[0]), GROUND + 1, block(at[1]), block(at[0]), GROUND + 2, block(at[1]),
                        r < SPAWN_RUN + 1 ? "chiseled_deepslate" : "deepslate_bricks");
            }
        }
        // lantern posts around the rim; the middle one is left out for the way back to the den
        for (int i = 0; i <= 6; i++) {
            if (i != 3) {
                double[] at = fromGate(15.2, i / 6.0);
                deck.post(block(at[0]), GROUND, block(at[1]));
            }
        }
        route.add(new int[]{0, GROUND + 1, -8});
    }

    private static String forecourtFloor(int x, double d) {
        if (d > 14.8) {
            return "polished_deepslate";
        }
        if (d <= 1.0) {
            return "blue_wool"; // the start line
        }
        if (Math.abs(x) <= 1 || d > 11.0 && d <= 13.0) {
            return "gray_wool";
        }
        return d > 6.0 && d <= 7.0 ? "chiseled_deepslate" : "deepslate_tiles";
    }

    static double toGate(double x, double z) {
        return Math.hypot(x - Math.clamp(x, GATE_WEST, GATE_EAST), z - GATE_Z);
    }

    /** A point {@code r} from the gate; {@code t} runs along that curve from its west end (0) to its east end (1). */
    private static double[] fromGate(double r, double t) {
        double bow = r * SWEEP;
        double straight = GATE_EAST - GATE_WEST;
        double s = t * (2 * bow + straight);
        if (s < bow) {
            double a = SWEEP - s / r;
            return new double[]{GATE_WEST - r * Math.sin(a), GATE_Z - r * Math.cos(a)};
        }
        if (s <= bow + straight) {
            return new double[]{GATE_WEST + s - bow, GATE_Z - r};
        }
        double a = (s - bow - straight) / r;
        return new double[]{GATE_EAST + r * Math.sin(a), GATE_Z - r * Math.cos(a)};
    }

    /** Two towers and a curtain wall close the forecourt; the 5-wide arch is the only way on. */
    private static void gatehouse(Deck deck, List<int[]> route) {
        Voxels v = deck.v;
        for (int x = -18; x <= 18; x++) {
            for (int z = 4; z <= 7; z++) {
                if (Math.abs(x) <= 7 || z <= 5) {
                    deck.set(x, GROUND, z, Math.abs(x) <= 1 ? "gray_wool" : "deepslate_tiles");
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            v.fill(3 * side, GROUND + 1, 4, 7 * side, GROUND + 9, 7, "deepslate_bricks");
            v.fill(3 * side, GROUND + 1, 4, 7 * side, GROUND + 2, 7, "deepslate_tiles");
            v.fill(3 * side, GROUND + 6, 4, 7 * side, GROUND + 6, 7, "chiseled_deepslate");
            v.clear(5 * side, GROUND + 3, 4, 5 * side, GROUND + 4, 4);
            v.set(5 * side, GROUND + 3, 4, LANTERN);
            v.fill(3 * side, GROUND + 1, 4, 3 * side, GROUND + 9, 4, "polished_deepslate");
            v.fill(7 * side, GROUND + 1, 4, 7 * side, GROUND + 9, 4, "polished_deepslate");
            brazier(v, 5 * side, GROUND + 10, 5);
            for (int a = 8; a <= 18; a++) {
                boolean pier = a % 3 == 0;
                v.fill(a * side, GROUND + 1, 4, a * side, GROUND + (pier ? 4 : 3), 5,
                        pier ? "polished_deepslate" : "deepslate_bricks");
                v.fill(a * side, GROUND + 1, 4, a * side, GROUND + 1, 5, "deepslate_tiles");
            }
            v.fill(2 * side, GROUND + 5, 4, 2 * side, GROUND + 5, 7, Blocks.stairs("deepslate_brick_stairs",
                    side < 0 ? Facing.WEST : Facing.EAST, true));
        }
        v.fill(-2, GROUND + 6, 4, 2, GROUND + 7, 7, "deepslate_bricks");
        v.set(0, GROUND + 6, 4, "sculk_catalyst");
        v.set(0, GROUND + 5, 4, Blocks.hanging(LANTERN));
        v.set(0, GROUND + 5, 7, Blocks.hanging(LANTERN));
        route.add(new int[]{0, GROUND + 1, 3});
    }

    /**
     * 9 wide with the wool runner down the middle and sculk sensors waiting on the stone beside it. The east curb is
     * open to the void behind a row of dark oak posts; the cliff closes the west side.
     */
    private static void street(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        for (int z = 8; z <= 42; z++) {
            if (z == 24 || z == 25) {
                continue; // the crack
            }
            int cx = streetX(z);
            boolean worn = z == 23 || z == 26; // the lips of the crack
            for (int o = -4; o <= 4; o++) {
                boolean cracked = worn && Math.abs(o) >= 2 && Math.abs(o) <= 3;
                deck.set(cx + o, GROUND, z, cracked ? "cracked_deepslate_tiles" : paving(o, 4));
            }
        }
        for (int z = 10; z <= 40; z += 6) {
            logPost(v, streetX(z) + 4, GROUND, z);
        }
        // {z, height}: what stands of the colonnade beyond the curb
        for (int[] c : new int[][]{{13, 6}, {20, 8}, {30, 5}, {37, 7}}) {
            int x = streetX(c[0]) + 6;
            v.fill(x, GROUND - 4, c[0], x + 1, GROUND + c[1], c[0] + 1, "deepslate_bricks");
            v.fill(x, GROUND + c[1], c[0], x + 1, GROUND + c[1], c[0] + 1, "chiseled_deepslate");
            v.fill(x, GROUND - 5, c[0], x + 1, GROUND - 5, c[0] + 1, "cobbled_deepslate");
            v.set(x, GROUND + c[1] + 1, c[0], LANTERN);
            v.clear(x + 1, GROUND + c[1] - 1, c[0] + 1, x + 1, GROUND + c[1], c[0] + 1);
        }
        // {x, north z, south z}: what is left of a house wall in the slot under the cliff, a jump out and up
        for (int[] wall : new int[][]{{-3, 28, 30}, {-2, 33, 34}, {-1, 37, 39}}) {
            v.fill(wall[0], GROUND - 3, wall[1], wall[0], GROUND, wall[2], "deepslate_bricks");
            v.fill(wall[0], GROUND + 1, wall[1], wall[0], GROUND + 1, wall[2], "chiseled_deepslate");
            v.set(wall[0], GROUND - 4, wall[1], Blocks.hanging(LANTERN));
        }
        coin(markers, -3, GROUND + 2, 29);
        coin(markers, -2, GROUND + 2, 33);

        // off the wool a step is heard: sensors on the stone either side of the runner
        sensor(deck, streetX(15) + 3, GROUND, 15);
        sensor(deck, streetX(20) - 3, GROUND, 20);
        sensor(deck, streetX(33) + 3, GROUND, 33);
        sculk(deck, streetX(38) + 3, GROUND, 38, 1);
        shrieker(v, markers, streetX(38) + 3, GROUND + 1, 38);
        v.set(streetX(21) - 4, GROUND + 1, 21, "skeleton_skull[rotation=2]");

        for (int z : new int[]{14, 22, 31, 40}) {
            route.add(new int[]{streetX(z), GROUND + 1, z});
        }
    }

    private static int streetX(int z) {
        return bend(z, 8, 0, 42, 6);
    }

    /**
     * The upper district stands on a cliff west of the street: sheer to the curb, cut back behind the ruined wall,
     * and reaching out over it. Lamps sit in niches in the face; nothing up there can be reached.
     */
    private static void streetCliff(Deck deck) {
        Voxels v = deck.v;
        for (int z = 8; z <= 44; z++) {
            boolean slot = z >= 26 && z <= 41;
            int face = slot ? -6 : streetX(Math.min(z, 42)) - 5;
            int crest = GROUND + 9 + wave(z / 2, 3);
            for (int d = 0; d <= 9 - recess(face, z); d++) {
                deck.rock(face - d, z, GROUND, crest - Math.max(0, d - 6) * 3);
            }
            if (Math.floorMod(z, 8) == 3) {
                v.clear(face, GROUND + 2, z, face, GROUND + 3, z);
                v.set(face, GROUND + 2, z, LANTERN);
            }
            veins(v, face + 1, crest - 1, z, Facing.WEST, 1 + wave(z, 2));
            if (z >= 29 && z <= 37) {
                // the floor of the upper district still reaches out over the slot
                for (int x = -5; x <= -1; x++) {
                    int top = crest - (x + 6) / 2;
                    int under = GROUND + 6 + (x == -1 || z == 29 || z == 37 ? 1 : 0);
                    for (int y = under; y <= top; y++) {
                        v.set(x, y, z, rockBlock(x, z, top - y));
                    }
                    if (x <= -4 && z % 2 == 1) {
                        v.set(x, under - 1, z, "sculk_vein[up=true]");
                    }
                }
            }
        }
        v.set(-5, GROUND + 5, 31, Blocks.hanging(LANTERN));
        v.set(-4, GROUND + 5, 35, Blocks.hanging(LANTERN));
        hall(v, -8, GROUND + 10, 15, 2, 3, 2);
    }

    /** Five floating pieces that zig-zag; each shares a column with the next, so a straight jump is always there. */
    private static void brokenBridge(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        // neither the missing corners nor the lamps touch a shared column; the climb is the one short gap
        fragment(deck, 4, 6, 45, 48, GROUND, 4, 48);
        fragment(deck, 6, 8, 51, 54, GROUND, 8, 51);
        timber(deck, 8, 10, 56, 59, GROUND + 1);
        fragment(deck, 10, 12, 62, 64, GROUND + 1, 12, 64);
        fragment(deck, 8, 10, 67, 69, GROUND, 10, 69);
        pier(v, 5, GROUND, 46);
        pier(v, 7, GROUND, 52);
        pier(v, 11, GROUND + 1, 63);
        pier(v, 9, GROUND, 68);
        v.set(4, GROUND + 1, 45, LANTERN);
        v.set(6, GROUND + 1, 54, LANTERN);
        v.set(12, GROUND + 2, 62, LANTERN);
        v.set(8, GROUND + 1, 67, LANTERN);
        floatingStone(v, 16, GROUND + 1, 63);
        coin(markers, 16, GROUND + 2, 63);
        route.add(new int[]{5, GROUND + 1, 46});
        route.add(new int[]{9, GROUND + 2, 57});
        route.add(new int[]{11, GROUND + 2, 63});
        route.add(new int[]{9, GROUND + 1, 68});
    }

    /** The same arch over a square island every time, so a checkpoint reads at a glance. */
    private static void checkpoint(Deck deck, List<Marker> markers, List<int[]> route, int cx, int floor,
                                   int z0, int z1) {
        Voxels v = deck.v;
        int mid = (z0 + z1) / 2;
        for (int o = -4; o <= 4; o++) {
            for (int z = z0; z <= z1; z++) {
                deck.set(cx + o, floor, z, z == mid ? "blue_wool" : paving(o, 4));
            }
        }
        for (int side : new int[]{-1, 1}) {
            v.fill(cx + 4 * side, floor + 1, mid, cx + 4 * side, floor + 5, mid, "polished_deepslate");
            v.set(cx + 4 * side, floor + 6, mid, "chiseled_deepslate");
            v.set(cx + 4 * side, floor + 7, mid, LANTERN);
            v.set(cx + 3 * side, floor + 5, mid, Blocks.stairs("deepslate_tile_stairs",
                    side < 0 ? Facing.WEST : Facing.EAST, true));
            v.set(cx + side, floor + 5, mid, Blocks.hanging(LANTERN));
            deck.post(cx + 4 * side, floor, z1);
        }
        v.fill(cx - 3, floor + 6, mid, cx + 3, floor + 6, mid, "deepslate_tiles");
        v.fill(cx - 2, floor + 7, mid, cx + 2, floor + 7, mid, Blocks.slab("deepslate_tile_slab", false));
        v.set(cx, floor + 7, mid, "sculk_catalyst");
        markers.add(new Marker("checkpoint", cx + 0.5, floor + 1, mid + 0.5, 0.0f));
        route.add(new int[]{cx, floor + 1, mid});
    }

    /** Twelve steps in three flights up the west face of the rock, with a parapet on the open side. */
    private static void greatStair(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        for (int z = 83; z <= 104; z++) {
            int floor = stairFloor(z);
            boolean step = floor != stairFloor(z - 1);
            int cx = stairX(z);
            for (int o = -3; o <= 3; o++) {
                deck.set(cx + o, floor, z, step ? flight(o, Facing.SOUTH) : paving(o, 3));
            }
            int x = cx - 4;
            deck.set(x, floor, z, "polished_deepslate");
            // the parapet broke away on the first landing: a stone floats beyond the hole
            if (z == 90 || z == 91) {
                continue;
            }
            v.fill(x, floor + 1, z, x, floor + 2, z, "deepslate_bricks");
            if (z == 84 || z == 94 || z == 100) {
                v.set(x, floor + 2, z, LANTERN); // set into the parapet, so it is no step up
            }
        }
        // an obelisk at the head of the stair
        int x = stairX(101) - 6;
        v.fill(x, GROUND - 4, 101, x, HIGH_STREET + 4, 101, "polished_deepslate");
        v.set(x, GROUND - 5, 101, "cobbled_deepslate");
        v.fill(x, HIGH_STREET - 2, 101, x, HIGH_STREET - 2, 101, "chiseled_deepslate");
        brazier(v, x, HIGH_STREET + 5, 101);
        int shard = stairX(90) - 8;
        floatingStone(v, shard, stairFloor(90), 90);
        coin(markers, shard, stairFloor(90) + 1, 90);
        // the last step of every flight and the end of every landing, so a straight line follows the slope
        for (int z : new int[]{84, 88, 91, 95, 98, 102}) {
            route.add(new int[]{stairX(z), stairFloor(z) + 1, z});
        }
    }

    private static int stairX(int z) {
        return bend(z, 83, 10, 104, 6);
    }

    /** Flights of four steps start at z 85, 92 and 99. */
    private static int stairFloor(int z) {
        int floor = GROUND;
        for (int step = 85; step <= 102; step++) {
            if (z >= step && (step - 85) % 7 < 4) {
                floor++;
            }
        }
        return floor;
    }

    /**
     * Warden A's hall, cut into the west face of the rock: ribbed arches, windows to the void on the open side, two
     * shafts where the roof fell in with the rubble lying under them, and dark alcoves in the rock to hide in.
     */
    private static void gallery(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        int floor = HIGH_STREET;
        for (int z = 105; z <= 137; z++) {
            galleryRow(deck, z);
        }
        for (int z : new int[]{105, 137}) {
            int cx = galleryX(z);
            v.fill(cx - 4, floor + 7, z, cx + 4, floor + 7, z, "chiseled_deepslate");
            v.set(cx - 4, floor + 8, z, LANTERN);
        }
        for (int z : new int[]{107, 118, 130}) {
            v.set(galleryX(z), floor + 5, z, Blocks.hanging(LANTERN));
        }
        // the roof came down against the rock wall under each shaft, so the middle of the hall stays open
        for (int[] s : SHAFTS) {
            rubble(v, s[0], s[1]);
        }
        sculk(deck, galleryX(108) - 3, floor, 108, 1);
        shrieker(v, markers, galleryX(108) - 3, floor + 1, 108);
        // nothing to step up on beside a window, or the sill becomes a ledge
        sculk(deck, galleryX(132) - 3, floor, 132, 1);
        shrieker(v, markers, galleryX(132) - 3, floor + 1, 132);
        sensor(deck, galleryX(114) + 3, floor, 114);
        sensor(deck, galleryX(126) - 3, floor, 126);
        for (int[] c : new int[][]{{110, 1}, {116, -1}, {122, -1}, {134, 1}}) {
            v.set(galleryX(c[0]) + 3 * c[1], floor + 1, c[0], "candle[candles=3,lit=true]");
        }
        v.set(galleryX(113) - 3, floor + 3, 113, "skeleton_wall_skull[facing=east]");
        v.set(galleryX(126) + 3, floor + 3, 126, "skeleton_wall_skull[facing=west]");
        for (int z : new int[]{112, 122, 132}) {
            route.add(new int[]{galleryX(z), floor + 1, z});
        }
    }

    private static void galleryRow(Deck deck, int z) {
        Voxels v = deck.v;
        int floor = HIGH_STREET;
        int cx = galleryX(z);
        // walls reach back to the previous row's wall, so the bend leaves no slits
        int west = Math.min(galleryX(z - 1), cx) - 4;
        int east = Math.max(galleryX(z - 1), cx) + 4;
        boolean rib = z == 105 || z == 137 || (z - 109) % 6 == 0;
        boolean window = !rib && ((z - 109) % 6 == 2 || (z - 109) % 6 == 3);
        for (int x = west; x <= east; x++) {
            int o = x - cx;
            boolean wall = Math.abs(o) >= 4;
            deck.set(x, floor, z, wall ? "polished_deepslate" : paving(o, 3));
            if (wall) {
                v.fill(x, floor + 1, z, x, floor + 5, z, rib ? "polished_deepslate" : "deepslate_bricks");
                if (window && o < 0) {
                    v.clear(x, floor + 4, z, x, floor + 5, z); // too high a sill to climb into
                }
                if (o < 0 && z % 2 == 0) {
                    v.set(x, floor + 7, z, "deepslate_bricks"); // the battlement on the open side
                }
            }
            if (!shaft(z) || o < -1 || o > 3) {
                v.set(x, floor + 6, z, rib ? "polished_deepslate" : "deepslate_tiles");
            }
        }
        if (rib) {
            for (int side : new int[]{-1, 1}) {
                v.fill(cx + 3 * side, floor + 1, z, cx + 3 * side, floor + 5, z, "polished_deepslate");
                v.set(cx + 3 * side, floor + 3, z, "chiseled_deepslate");
                v.set(cx + 2 * side, floor + 5, z, Blocks.stairs("deepslate_tile_stairs",
                        side < 0 ? Facing.WEST : Facing.EAST, true));
            }
        }
    }

    private static boolean shaft(int z) {
        for (int[] s : SHAFTS) {
            if (z >= s[0] && z <= s[1]) {
                return true;
            }
        }
        return false;
    }

    private static int galleryX(int z) {
        return bend(Math.clamp(z, 105, 137), 105, 6, 137, -4);
    }

    /** A heap along the rock wall of the gallery: a high bank against the wall, a low one towards the middle. */
    private static void rubble(Voxels v, int z0, int z1) {
        for (int z = z0; z <= z1; z++) {
            int cx = galleryX(z);
            v.fill(cx + 3, HIGH_STREET + 1, z, cx + 3, HIGH_STREET + 2, z, "cobbled_deepslate");
            v.set(cx + 2, HIGH_STREET + 1, z, z == z0 || z == z1
                    ? "cobbled_deepslate_slab[type=bottom]" : "cracked_deepslate_tiles");
        }
    }

    /**
     * The rock the great stair climbs: sheer against the steps, solid under the stair and the gallery, and hanging
     * over the gallery roof with the shafts left open. Its crest is out of reach everywhere.
     */
    private static void stairRock(Deck deck) {
        Voxels v = deck.v;
        for (int z = 83; z <= 140; z++) {
            int crest = rockCrest(z);
            if (z <= 104) {
                int cx = stairX(z);
                for (int o = -4; o <= 3; o++) {
                    deck.rock(cx + o, z, GROUND, stairFloor(z) - 1);
                }
                for (int d = 0; d <= 11 - recess(cx, z); d++) {
                    deck.rock(cx + 4 + d, z, GROUND, crest - Math.max(0, d - 6) * 2);
                }
                continue;
            }
            int cx = galleryX(z);
            for (int x = cx - 4; x <= cx + 4 && z <= 137; x++) {
                deck.rock(x, z, GROUND, HIGH_STREET - 1);
            }
            for (int d = 1; d <= 11 - recess(cx, z); d++) {
                deck.rock(cx + 4 + d, z, GROUND, crest - Math.max(0, d - 6) * 2);
            }
            if (z >= 107 && z <= 135) {
                for (int o = -1; o <= 4; o++) {
                    if (shaft(z) && o <= 3) {
                        continue;
                    }
                    int top = crest - 2 * (4 - o);
                    for (int y = HIGH_STREET + 7; y <= top; y++) {
                        v.set(cx + o, y, z, rockBlock(cx + o, z, top - y));
                    }
                }
            }
        }
        // sculk veins creep down the rock side of each shaft
        for (int[] s : SHAFTS) {
            for (int z = s[0]; z <= s[1]; z++) {
                veins(v, galleryX(z) + 3, HIGH_STREET + 8, z, Facing.EAST, 2);
            }
        }
        tower(v, galleryX(120) + 11, rockCrest(120) - 4, 120, 2, 12);
    }

    /** How far the back of a rock pulls in at row {@code z}, so its far face is never one plane. */
    private static int recess(int x, int z) {
        return (int) (Texture.noise(x, 0, z, 4) * 4);
    }

    /** Rising with the stair, level over the gallery, dropping past its far end. */
    private static int rockCrest(int z) {
        int rise = GROUND + 8 + (z - 83) * 2 / 3;
        int level = HIGH_STREET + 12 + wave(z / 3, 2);
        int drop = HIGH_STREET + 8 + (140 - z);
        return Math.min(Math.min(rise, level), drop);
    }

    /** Dark niches in the rock side of the gallery, between the ribs, for a runner to wait in while A passes. */
    private static void alcoves(Voxels v) {
        for (int z0 : new int[]{117, 129}) {
            for (int z = z0; z <= z0 + 2; z++) {
                int cx = galleryX(z);
                v.clear(cx + 4, HIGH_STREET + 1, z, cx + 5, HIGH_STREET + 4, z);
                v.set(cx + 5, HIGH_STREET, z, "deepslate_tiles");
            }
            v.set(galleryX(z0 + 1) + 5, HIGH_STREET + 1, z0 + 1, "skeleton_skull[rotation=4]");
        }
    }

    /** The safe way swings out west around the tower; seven floating stones cut straight across. */
    private static void causeway(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        int floor = HIGH_STREET;
        int[][] line = {{-5, 148}, {-15, 158}, {-18, 163}, {-18, 169}, {-10, 180}};
        for (int x = -22; x <= -3; x++) {
            for (int z = 149; z <= 179; z++) {
                double d = distance(x, z, line);
                boolean ridge = z >= 163 && z <= 169;
                boolean broken = z == 166 || z == 167;
                if (!broken && d <= (ridge ? 0.5 : 1.3)) {
                    deck.set(x, floor, z, d <= 0.6 ? "gray_wool" : "deepslate_tiles");
                }
            }
        }
        // {z, side}: lamp stubs just off the walkway
        for (int[] lamp : new int[][]{{153, -1}, {159, -1}, {175, -1}}) {
            int edge = deck.edge(-22, -3, lamp[0], lamp[1]);
            deck.set(edge + lamp[1], floor, lamp[0], "polished_deepslate");
            deck.post(edge + lamp[1], floor, lamp[0]);
        }
        // {z, side}: shriekers line the edges of the walkway; keep to the wool and they stay quiet
        for (int[] s : new int[][]{{151, 1}, {157, 1}, {171, -1}, {174, 1}, {178, -1}}) {
            shrieker(v, markers, deck.edge(-22, -3, s[0], s[1]), floor + 1, s[0]);
        }
        bellTower(deck);
        // both lips of the break in the ridge glow from underneath
        v.set(-18, floor - 1, 165, Blocks.hanging(LANTERN));
        v.set(-18, floor - 1, 168, Blocks.hanging(LANTERN));
        for (int z = 152; z <= 176; z += 4) {
            floatingStone(v, -6, floor, z);
        }
        coin(markers, -6, floor + 1, 156);
        coin(markers, -6, floor + 1, 164);
        coin(markers, -6, floor + 1, 172);
        coin(markers, -18, floor + 1, 164);
        for (int[] at : line) {
            route.add(new int[]{at[0], floor + 1, at[1]});
        }
    }

    /** Too sheer to climb from either side: its belfry openings start two blocks above the street. */
    private static void bellTower(Deck deck) {
        Voxels v = deck.v;
        int base = HIGH_STREET - 12;
        for (int x = -14; x <= -10; x++) {
            for (int z = 162; z <= 166; z++) {
                boolean sideX = x == -14 || x == -10;
                boolean sideZ = z == 162 || z == 166;
                if (sideX || sideZ) {
                    int top = HIGH_STREET + 10 - Math.floorMod(x + 2 * z, 4); // the snapped-off crown
                    v.fill(x, base, z, x, top, z, sideX && sideZ ? "polished_deepslate" : "deepslate_bricks");
                }
                deck.rock(x, z, base, base);
            }
        }
        v.shell(-14, HIGH_STREET + 1, 162, -10, HIGH_STREET + 1, 166, "chiseled_deepslate");
        for (int[] face : new int[][]{{-12, 162}, {-12, 166}, {-14, 164}, {-10, 164}}) {
            v.clear(face[0], HIGH_STREET + 3, face[1], face[0], HIGH_STREET + 4, face[1]);
            v.set(face[0], HIGH_STREET + 4, face[1], Blocks.hanging(LANTERN));
        }
    }

    /** Six steps down into an 11-wide hall between two rocks: ice crates to weave around, a stretch of roof still up. */
    private static void iceVault(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        for (int z = 190; z <= 219; z++) {
            int floor = vaultFloor(z);
            // going down, the step belongs to the higher row: its tall half meets the floor behind
            boolean step = floor != vaultFloor(z + 1);
            boolean roofed = z >= 207 && z <= 212;
            int half = z < 199 ? 4 : 5;
            int cx = vaultX(z);
            for (int o = -half - 1; o <= half + 1; o++) {
                boolean wall = Math.abs(o) > half;
                deck.set(cx + o, floor, z, wall ? "polished_deepslate"
                        : step ? flight(o, Facing.NORTH) : paving(o, half));
                deck.rock(cx + o, z, VAULT, floor - 1);
            }
            // level along the stair down, so its top never steps up to the rocks; broken further in
            int top = z < 199 ? HIGH_STREET + 2
                    : floor + (roofed ? 5 : VAULT_WALLS[(z - 199) / 3 % VAULT_WALLS.length]);
            for (int side : new int[]{-1, 1}) {
                int x = cx + side * (half + 1);
                v.fill(x, floor + 1, z, x, top, z, z % 6 == 1 ? "polished_deepslate" : "deepslate_bricks");
                v.set(x, floor + 1, z, "deepslate_tiles");
                if (!roofed && z % 4 == 0) {
                    v.set(x, floor + 2, z, LANTERN); // set into the wall
                }
            }
            if (roofed) {
                v.fill(cx - 6, floor + 6, z, cx + 6, floor + 6, z,
                        z == 207 || z == 212 ? "chiseled_deepslate" : "deepslate_tiles");
            }
        }
        v.set(vaultX(210), VAULT + 5, 210, Blocks.hanging(LANTERN));
        // out of jumping reach of the stair, or its top would lead onto the walls
        iceBox(v, vaultX(201) - 5, 201);
        iceBox(v, vaultX(204) + 2, 204);
        iceBox(v, vaultX(214) - 3, 214);
        // one low crate holds a shard
        int crate = vaultX(199) + 3;
        v.fill(crate, VAULT + 1, 199, crate + 1, VAULT + 1, 200, "packed_ice");
        coin(markers, crate, VAULT + 2, 199);

        sculk(deck, vaultX(206) + 4, VAULT, 206, 2);
        v.set(vaultX(206) + 5, VAULT + 1, 206, "sculk_catalyst");
        sculk(deck, vaultX(217) - 4, VAULT, 217, 2);
        v.set(vaultX(217) - 5, VAULT + 1, 217, "sculk_catalyst");
        v.set(vaultX(201) + 5, VAULT + 1, 201, "skeleton_skull[rotation=6]");
        v.set(vaultX(213) - 5, VAULT + 1, 213, "candle[candles=4,lit=true]");
        vaultRocks(deck);

        route.add(new int[]{vaultX(191), HIGH_STREET + 1, 191});
        for (int z : new int[]{198, 206, 214}) {
            route.add(new int[]{vaultX(z), VAULT + 1, z});
        }
    }

    private static int vaultX(int z) {
        return bend(z, 190, -9, 219, -3);
    }

    private static int vaultFloor(int z) {
        return Math.clamp(HIGH_STREET - (z - 192), VAULT, HIGH_STREET);
    }

    private static void iceBox(Voxels v, int x, int z) {
        v.fill(x, VAULT + 1, z, x + 1, VAULT + 2, z + 1, "packed_ice");
        v.fill(x, VAULT + 3, z, x + 1, VAULT + 3, z + 1, Blocks.slab("dark_oak_slab", false));
    }

    /** The cut the vault runs through: a rock on either side, standing behind its broken walls. */
    private static void vaultRocks(Deck deck) {
        for (int z = 190; z <= 219; z++) {
            int cx = vaultX(z);
            int half = z < 199 ? 4 : 5;
            for (int side : new int[]{-1, 1}) {
                // three blocks above the stepped wall tops of the stair down, so they lead nowhere
                int crest = VAULT + 14 + wave(z / 2 + 2 * side, 3);
                for (int d = 0; d <= 6; d++) {
                    deck.rock(cx + side * (half + 2 + d), z, VAULT, crest - Math.max(0, d - 3) * 2);
                }
            }
        }
        int lamp = vaultX(196) - 8;
        deck.v.set(lamp, top(deck.v, lamp, 196) + 1, 196, LANTERN);
        int fire = vaultX(214) + 9;
        brazier(deck.v, fire, top(deck.v, fire, 214), 214);
    }

    /** The street swings out east and back over four pieces; the floating line on the west goes straight. */
    private static void collapsedQuarter(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        fragment(deck, -3, 1, 231, 235, VAULT, 1, 235);
        timber(deck, -1, 8, 238, 240, VAULT);
        fragment(deck, 6, 9, 242, 247, VAULT + 1, 9, 247);
        fragment(deck, -1, 8, 250, 252, VAULT + 1, 8, 252);
        pier(v, -1, VAULT, 233);
        pier(v, 7, VAULT + 1, 245);
        pier(v, 3, VAULT + 1, 251);
        // a house wall still stands on the far side
        for (int z = 243; z <= 247; z++) {
            deck.set(10, VAULT + 1, z, "polished_deepslate");
            v.fill(10, VAULT + 2, z, 10, VAULT + (z % 2 == 1 ? 5 : 4), z, "deepslate_bricks");
        }
        v.set(10, VAULT + 3, 245, LANTERN);
        v.set(-3, VAULT + 1, 231, LANTERN);
        v.set(8, VAULT + 2, 250, LANTERN);
        v.set(-1, VAULT + 2, 250, LANTERN);
        logPost(v, 8, VAULT, 240);
        logPost(v, -1, VAULT, 238);
        shrieker(v, markers, 9, VAULT + 2, 243);

        for (int z : new int[]{232, 236, 240, 250}) {
            floatingStone(v, -5, VAULT, z);
        }
        v.fill(-5, VAULT, 244, -5, VAULT, 246, "chiseled_deepslate");
        v.set(-5, VAULT - 1, 245, Blocks.hanging(LANTERN));
        floatingStone(v, -5, VAULT + 1, 253);
        coin(markers, -5, VAULT + 1, 236);
        coin(markers, -5, VAULT + 1, 245);
        coin(markers, -5, VAULT + 1, 250);

        route.add(new int[]{-1, VAULT + 1, 233});
        route.add(new int[]{1, VAULT + 1, 239});
        route.add(new int[]{6, VAULT + 1, 239});
        route.add(new int[]{7, VAULT + 2, 242});
        route.add(new int[]{7, VAULT + 2, 245});
        route.add(new int[]{2, VAULT + 2, 251});
    }

    /**
     * Warden B's beat: an 11-wide terrace in two short flights between two rocks, with two dark alcoves cut into each
     * rock to throw a lure into or to wait in, up to the portal.
     */
    private static void gateTerrace(Deck deck, List<Marker> markers, List<int[]> route) {
        Voxels v = deck.v;
        for (int z = 265; z <= 279; z++) {
            int floor = avenueFloor(z);
            boolean step = floor != avenueFloor(z - 1);
            for (int x = -5; x <= 5; x++) {
                deck.set(x, floor, z, step ? flight(x, Facing.SOUTH) : paving(x, 5));
                deck.rock(x, z, VAULT + 1, floor - 1);
            }
        }
        for (int z = 262; z <= 298; z++) {
            int edge = z < 280 ? 5 : 8;
            for (int side : new int[]{-1, 1}) {
                int crest = PORTAL + 3 + (z - 262) / 4 + wave(z / 2 + 3 * side, 2);
                for (int d = 1; d <= 7; d++) {
                    deck.rock(side * (edge + d), z, VAULT + 1, crest - Math.max(0, d - 4) * 2);
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int z0 : new int[]{267, 273}) {
                int floor = avenueFloor(z0);
                v.clear(6 * side, floor + 1, z0, 7 * side, floor + 5, z0 + 1);
                v.fill(6 * side, floor, z0, 7 * side, floor, z0 + 1, "deepslate_tiles");
                v.set(7 * side, floor + 1, z0 + (side < 0 ? 0 : 1), "candle[candles=2,lit=true]");
                v.set(7 * side, floor + 5, z0 + (side < 0 ? 1 : 0), Blocks.hanging(LANTERN));
            }
            deck.post(5 * side, PORTAL, 279);
            brazier(v, 9 * side, top(v, 9 * side, 270), 270);
            brazier(v, 10 * side, top(v, 10 * side, 284), 284);
        }
        coin(markers, -6, avenueFloor(273) + 1, 274);
        coin(markers, 6, avenueFloor(267) + 1, 267);
        for (int z : new int[]{269, 271, 276, 278, 286}) {
            route.add(new int[]{0, avenueFloor(z) + 1, z});
        }
    }

    private static int avenueFloor(int z) {
        int floor = VAULT + 1;
        for (int step : new int[]{270, 271, 277, 278}) {
            if (z >= step) {
                floor++;
            }
        }
        return floor;
    }

    /**
     * The reinforced deepslate frame with a warden's antlers, and behind it a curtain of light with soul fire burning
     * on the far side. The finish is the middle row of the frame; the beacon beyond it shows the way from afar.
     */
    private static void portal(Deck deck, List<Marker> markers) {
        Voxels v = deck.v;
        for (int z = 280; z <= 295; z++) {
            for (int x = -8; x <= 8; x++) {
                deck.set(x, PORTAL, z, z == 294 ? "soul_soil" : paving(x, 8));
            }
        }
        for (int z = 288; z <= 290; z++) {
            for (int x = -8; x <= 8; x++) {
                int a = Math.abs(x);
                for (int h = 1; h <= 12; h++) {
                    if (a == 8) {
                        if (h <= 9) {
                            v.set(x, PORTAL + h, z, h == 9 ? "chiseled_deepslate" : "polished_deepslate");
                        }
                    } else if (a >= 6 || h >= 11 || a == 5 && h == 10) {
                        v.set(x, PORTAL + h, z, "reinforced_deepslate");
                    }
                }
            }
            v.fill(-5, PORTAL + 13, z, 5, PORTAL + 13, z, "deepslate_tiles");
            v.fill(-3, PORTAL + 14, z, 3, PORTAL + 14, z, "deepslate_bricks");
            v.fill(-1, PORTAL + 15, z, 1, PORTAL + 15, z, "chiseled_deepslate");
        }
        for (int side : new int[]{-1, 1}) {
            antler(v, side);
            v.set(2 * side, PORTAL + 13, 288, "sculk_catalyst");
            brazier(v, 5 * side, PORTAL + 14, 288);
            v.set(3 * side, PORTAL + 10, 288, Blocks.hanging(LANTERN));
            v.set(5 * side, PORTAL + 1, 287, "candle[candles=4,lit=true]");
            v.set(7 * side, PORTAL + 1, 286, LANTERN);
            v.fill(6 * side, PORTAL + 1, 293, 8 * side, PORTAL + 11, 293, "deepslate_bricks");
            v.fill(8 * side, PORTAL + 1, 291, 8 * side, PORTAL + 11, 295, "deepslate_bricks");
            shrieker(v, markers, 2 * side, PORTAL + 1, 282);
            tower(v, 12 * side, top(v, 12 * side, 291), 291, 2, 14); // the gate towers on the rocks either side
        }
        v.fill(-5, PORTAL + 1, 293, 5, PORTAL + 10, 293, "light_blue_stained_glass");
        v.fill(-5, PORTAL + 11, 293, 5, PORTAL + 11, 293, "chiseled_deepslate");
        v.fill(-5, PORTAL + 1, 294, 5, PORTAL + 1, 294, "soul_fire");
        v.fill(-7, PORTAL + 1, 295, 7, PORTAL + 11, 295, "deepslate_tiles");
        // the exit beacon behind the frame: its beam shows where to run when the frame itself is hidden
        v.fill(-1, PORTAL - 1, 296, 1, PORTAL - 1, 298, "iron_block");
        v.set(0, PORTAL, 297, "beacon");
        v.set(0, PORTAL + 1, 297, "light_blue_stained_glass");
        for (int x = -8; x <= 8; x++) {
            for (int z = 296; z <= 298; z++) {
                deck.rock(x, z, VAULT + 1, PORTAL);
            }
        }
        markers.add(new Marker("finish", 0.5, PORTAL + 1, 289.5, 0.0f));
    }

    private static void antler(Voxels v, int side) {
        // every step shares a face with the last one, so no piece of the antler hangs on an edge
        int[][] branches = {{6, 13}, {7, 13}, {7, 14}, {8, 14}, {8, 15}, {8, 16}, {9, 16}, {9, 17}, {9, 18},
                {10, 18}, {10, 19}, {10, 20}, {10, 21}, {10, 22}, {10, 23}, {9, 23}, {9, 24}, {11, 19}, {11, 20},
                {12, 20}, {12, 21}, {12, 22}, {8, 18}, {8, 19}, {7, 19}, {7, 20}, {7, 21}};
        for (int[] p : branches) {
            v.set(side * p[0], PORTAL + p[1], 289, "polished_deepslate");
        }
        v.set(side * 9, PORTAL + 25, 289, LANTERN);
        v.set(side * 12, PORTAL + 23, 289, LANTERN);
        v.set(side * 7, PORTAL + 22, 289, LANTERN);
    }

    /**
     * Each Warden walks a loop of four points on its own rock: A the gallery, B the gate terrace, C (from seven
     * players on) the ice vault. They wake facing the way the runners come.
     */
    private static void wardens(List<Marker> markers) {
        int hall = HIGH_STREET + 1;
        patrol(markers, "a", new int[]{galleryX(121), hall, 121},
                new int[]{galleryX(108) - 2, hall, 108}, new int[]{galleryX(134) - 2, hall, 134},
                new int[]{galleryX(134) + 2, hall, 134}, new int[]{galleryX(108) + 2, hall, 108});
        int top = PORTAL + 1;
        int foot = avenueFloor(267) + 1;
        patrol(markers, "b", new int[]{0, top, 283},
                new int[]{-3, foot, 267}, new int[]{-3, top, 284}, new int[]{3, top, 284}, new int[]{3, foot, 267});
        int vault = VAULT + 1;
        patrol(markers, "c", new int[]{vaultX(209), vault, 209},
                new int[]{vaultX(202) - 3, vault, 202}, new int[]{vaultX(217) - 3, vault, 217},
                new int[]{vaultX(217) + 3, vault, 217}, new int[]{vaultX(202) + 3, vault, 202});
    }

    private static void patrol(List<Marker> markers, String name, int[] spawn, int[]... loop) {
        markers.add(new Marker("warden", spawn[0] + 0.5, spawn[1], spawn[2] + 0.5, 180.0f));
        for (int[] at : loop) {
            markers.add(Marker.at("patrol_" + name, at[0] + 0.5, at[1], at[2] + 0.5));
        }
    }

    /** The racing line, each point looking at the next. */
    private static void routePoints(List<Marker> markers, List<int[]> route) {
        for (int i = 0; i < route.size(); i++) {
            int[] at = route.get(i);
            float yaw = 0.0f;
            if (i + 1 < route.size()) {
                int[] next = route.get(i + 1);
                yaw = yaw(at[0], at[2], next[0], next[2]);
            }
            markers.add(new Marker("route", at[0] + 0.5, at[1], at[2] + 0.5, yaw));
        }
    }

    /** Scenery nobody can reach: fragments of the city floating on both sides of the course. */
    private static void horizon(Voxels v) {
        for (int[] i : ISLES) {
            isle(v, i[0], i[1], i[2], i[3], i[4], i[5]);
        }
    }

    /**
     * A floating fragment of the city: an oval rock with a bite out of one side where a piece broke away, patches of
     * sculk on its rim, paving in the middle and a ruin on it.
     */
    private static void isle(Voxels v, int cx, int cz, int floor, int hx, int hz, int kind) {
        Deck rock = new Deck(v, v.minY());
        int biteX = cx + (Math.floorMod(cz, 2) == 0 ? hx : -hx);
        int biteZ = cz + (Math.floorMod(cx, 2) == 0 ? hz : -hz) / 2;
        for (int dx = -hx; dx <= hx; dx++) {
            for (int dz = -hz; dz <= hz; dz++) {
                int bx = cx + dx - biteX;
                int bz = cz + dz - biteZ;
                if (oval(dx, dz, hx + 0.5, hz + 0.5) > 1.0 || bx * bx + bz * bz < 7) {
                    continue;
                }
                boolean paved = oval(dx, dz, hx - 1.5, hz - 1.5) <= 1.0;
                boolean rim = oval(dx, dz, hx - 2.5, hz - 2.5) > 1.0;
                rock.set(cx + dx, floor, cz + dz, !paved ? rockBlock(cx + dx, cz + dz, 0)
                        : rim ? "polished_deepslate" : "deepslate_tiles");
            }
        }
        rock.undersides();
        switch (kind) {
            case 0 -> tower(v, cx, floor, cz, Math.min(hx, hz) - 3, 12 + Math.floorMod(cz, 5));
            case 1 -> hall(v, cx, floor, cz, hx - 4, hz - 3, 2);
            default -> arcade(v, cx, floor, cz, hz - 2);
        }
        v.set(cx + hx - 2, floor + 1, cz, LANTERN);
        v.set(cx - hx + 2, floor + 1, cz, LANTERN);
    }

    /** A square tower with a broken crown, a chiseled band, a lit window on every side and soul fire on one corner. */
    private static void tower(Voxels v, int cx, int floor, int cz, int half, int height) {
        int top = floor + height;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                boolean corner = Math.abs(dx) == half && Math.abs(dz) == half;
                if (Math.abs(dx) < half && Math.abs(dz) < half) {
                    continue;
                }
                int h = corner ? top : top - 1 - Math.floorMod(dx * 2 - dz, 3);
                v.fill(cx + dx, floor + 1, cz + dz, cx + dx, h, cz + dz,
                        corner ? "polished_deepslate" : "deepslate_bricks");
                if (!corner) {
                    v.fill(cx + dx, floor + 1, cz + dz, cx + dx, floor + 2, cz + dz, "deepslate_tiles");
                }
                foundation(v, cx + dx, floor, cz + dz);
            }
        }
        v.shell(cx - half, floor + 5, cz - half, cx + half, floor + 5, cz + half, "chiseled_deepslate");
        for (int[] face : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            int x = cx + face[0] * half;
            int z = cz + face[1] * half;
            v.clear(x, floor + 7, z, x, floor + 8, z);
            v.set(x, floor + 8, z, Blocks.hanging(LANTERN));
        }
        brazier(v, cx + half, top + 1, cz + half);
    }

    /**
     * A house of the city: deepslate walls between dark oak posts, window slits, and a tiled roof along z whose
     * last {@code fallen} rows have caved in.
     */
    private static void hall(Voxels v, int cx, int floor, int cz, int hx, int hz, int fallen) {
        for (int dx = -hx; dx <= hx; dx++) {
            for (int dz = -hz; dz <= hz; dz++) {
                boolean side = Math.abs(dx) == hx;
                if (!side && Math.abs(dz) != hz) {
                    continue;
                }
                boolean post = side && (Math.abs(dz) == hz || dz % 3 == 0);
                v.fill(cx + dx, floor + 1, cz + dz, cx + dx, floor + 4, cz + dz, post ? LOG : "deepslate_bricks");
                if (!post) {
                    v.set(cx + dx, floor + 1, cz + dz, "deepslate_tiles");
                }
                foundation(v, cx + dx, floor, cz + dz);
                if (side && !post && Math.floorMod(dz, 3) == 1) {
                    v.clear(cx + dx, floor + 2, cz + dz, cx + dx, floor + 3, cz + dz);
                }
            }
        }
        v.clear(cx, floor + 1, cz - hz, cx, floor + 3, cz - hz);
        for (int dz = -hz - 1; dz <= hz + 1 - fallen; dz++) {
            for (int i = 0; i <= hx; i++) {
                int y = floor + 5 + i;
                String tile = i == 0 ? "deepslate_brick_stairs" : "deepslate_tile_stairs";
                v.set(cx - hx - 1 + i, y, cz + dz, Blocks.stairs(tile, Facing.EAST, false));
                v.set(cx + hx + 1 - i, y, cz + dz, Blocks.stairs(tile, Facing.WEST, false));
            }
            v.set(cx, floor + 5 + hx, cz + dz, "polished_deepslate");
        }
        // the gable ends
        for (int i = 0; i < hx; i++) {
            v.fill(cx - hx + 1 + i, floor + 5 + i, cz - hz, cx + hx - 1 - i, floor + 5 + i, cz - hz, "deepslate_bricks");
        }
        v.set(cx, floor + 4 + hx, cz, Blocks.hanging(LANTERN));
    }

    /**
     * Sculk spills a little way over every bare rock rim, in tongues one to three blocks long, so the top of a
     * rock does not end in a ruled line. Only exposed rock directly under a sculk top turns; masonry stays.
     */
    private static void sculkFringe(Voxels v) {
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                int top = top(v, x, z);
                if (!v.get(x, top, z).equals("minecraft:sculk")) {
                    continue;
                }
                int tongue = 1 + wave(x + 2 * z, 2) * wave(2 * x - z, 3) / 3;
                for (int y = top - 1; y >= top - tongue && exposedRock(v, x, y, z); y--) {
                    v.set(x, y, z, "sculk");
                }
            }
        }
    }

    private static boolean exposedRock(Voxels v, int x, int y, int z) {
        String state = v.get(x, y, z);
        if (!state.equals("minecraft:deepslate") && !state.equals("minecraft:cobbled_deepslate")) {
            return false;
        }
        for (Facing side : Facing.values()) {
            if (v.isAir(x + side.dx(), y, z + side.dz())) {
                return true;
            }
        }
        return false;
    }

    /** Masonry under a wall that stands on uneven rock, down to whatever is below it. */
    private static void foundation(Voxels v, int x, int y, int z) {
        for (int k = y; k > y - 12 && v.isAir(x, k, z); k--) {
            v.set(x, k, z, "cobbled_deepslate");
        }
    }

    /** What is left of an aqueduct: three arches on square piers, one span already fallen. */
    private static void arcade(Voxels v, int cx, int floor, int cz, int reach) {
        int[] piers = {cz - reach, cz - reach / 3, cz + reach / 3, cz + reach};
        for (int p : piers) {
            v.fill(cx - 1, floor + 1, p, cx, floor + 9, p, "polished_deepslate");
            v.fill(cx - 1, floor + 4, p, cx, floor + 4, p, "chiseled_deepslate");
        }
        for (int i = 0; i + 1 < piers.length - 1; i++) {
            int z0 = piers[i];
            int z1 = piers[i + 1];
            v.fill(cx - 1, floor + 10, z0, cx, floor + 10, z1, "deepslate_bricks");
            v.fill(cx - 1, floor + 9, z0 + 1, cx, floor + 9, z0 + 1, Blocks.stairs("deepslate_brick_stairs",
                    Facing.NORTH, true));
            v.fill(cx - 1, floor + 9, z1 - 1, cx, floor + 9, z1 - 1, Blocks.stairs("deepslate_brick_stairs",
                    Facing.SOUTH, true));
            v.set(cx, floor + 9, (z0 + z1) / 2, Blocks.hanging(LANTERN));
        }
        brazier(v, cx, floor + 11, piers[1]);
    }

    /** The worn street: polished curbs, deepslate tiles and the wool path down the middle. */
    private static String paving(int offset, int half) {
        int a = Math.abs(offset);
        return a == half ? "polished_deepslate" : a <= 1 ? "gray_wool" : "deepslate_tiles";
    }

    /** One block of a flight of stairs; the path carries on up the middle in the paler stone. */
    private static String flight(int offset, Facing ascent) {
        String id = Math.abs(offset) <= 1 ? "polished_deepslate_stairs" : "deepslate_tile_stairs";
        return Blocks.stairs(id, ascent, false);
    }

    /** Bare rock. Sculk grows over its top in broad patches and leaves the stone showing between them. */
    private static String rockBlock(int x, int z, int belowTop) {
        return belowTop == 0 && Texture.noise(x, 0, z, 6) < 0.62 ? "sculk" : "deepslate";
    }

    /**
     * Cracks through the finished masonry and ribs down the bare rock: its patches are three wide and four times as
     * tall. The paving stays almost one tone, so the wool runner and the curbs still read.
     */
    private static void weather(Voxels v) {
        v.retexture("deepslate_bricks", (x, y, z) -> Texture.mix(x, y, z, 3, "deepslate_bricks", "deepslate_bricks",
                "deepslate_bricks", "cracked_deepslate_bricks"));
        v.retexture("deepslate_tiles", (x, y, z) -> Texture.mix(x, y, z, 2, "deepslate_tiles", "deepslate_tiles",
                "deepslate_tiles", "deepslate_tiles", "cracked_deepslate_tiles"));
        v.retexture("deepslate", (x, y, z) -> Texture.mix(x, Math.floorDiv(y, 4), z, 3, "deepslate", "deepslate",
                "cobbled_deepslate", "smooth_basalt"));
    }

    private static boolean thin(String state) {
        for (String part : THIN) {
            if (state.contains(part)) {
                return true;
            }
        }
        return false;
    }

    /** Height of the highest block in the column. */
    private static int top(Voxels v, int x, int z) {
        int y = v.maxY();
        while (y > v.minY() && v.isAir(x, y, z)) {
            y--;
        }
        return y;
    }

    /** Below 1 inside the ellipse with half axes {@code rx} and {@code rz}. */
    private static double oval(int dx, int dz, double rx, double rz) {
        return dx * dx / (rx * rx) + dz * dz / (rz * rz);
    }

    /** Triangle wave between 0 and {@code amp}, one period every {@code 2 * amp}. */
    private static int wave(int t, int amp) {
        return amp - Math.abs(Math.floorMod(t, 2 * amp) - amp);
    }

    /** A floating piece of broken road with cracked ends and one corner knocked off. */
    private static void fragment(Deck deck, int x0, int x1, int z0, int z1, int floor, int notchX, int notchZ) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x != notchX || z != notchZ) {
                    deck.set(x, floor, z, z == z0 || z == z1 ? "cracked_deepslate_tiles" : "deepslate_tiles");
                }
            }
        }
    }

    /** A stretch of the old timber deck: dark oak planks on log beams, no rock under it. */
    private static void timber(Deck deck, int x0, int x1, int z0, int z1, int floor) {
        boolean alongZ = z1 - z0 >= x1 - x0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                deck.plank(x, floor, z, "dark_oak_planks");
                boolean beam = alongZ ? x == x0 || x == x1 : z == z0 || z == z1;
                if (beam) {
                    deck.v.set(x, floor - 1, z, "stripped_dark_oak_log[axis=" + (alongZ ? "z" : "x") + "]");
                }
            }
        }
    }

    /** The stump of the support that used to carry a piece of road. */
    private static void pier(Voxels v, int x, int floor, int z) {
        v.fill(x, floor - 12, z, x, floor - 1, z, "deepslate_bricks");
        v.set(x, floor - 3, z, "chiseled_deepslate");
        v.set(x, floor - 13, z, "cobbled_deepslate");
    }

    /**
     * The wool path and its blue carpet dashes follow the route wherever there is a clear flat floor, so the racing
     * line is also the quiet line a runner reads.
     */
    private static void runner(Deck deck, List<int[]> route) {
        Voxels v = deck.v;
        for (int i = 0; i + 1 < route.size(); i++) {
            int[] a = route.get(i);
            int[] b = route.get(i + 1);
            for (int[] column : columns(a[0], a[2], b[0], b[2])) {
                int x = column[0];
                int z = column[1];
                Integer floor = deck.floor(x, z);
                if (floor == null || !v.isAir(x, floor + 1, z)) {
                    continue;
                }
                String top = v.get(x, floor, z);
                if (top.contains("stairs") || top.contains("blue_wool") || top.contains("sculk")) {
                    continue;
                }
                v.set(x, floor, z, "gray_wool");
                if (Math.floorMod(z, 4) != 0) {
                    v.set(x, floor + 1, z, "blue_carpet");
                }
            }
        }
    }

    /**
     * Every column the straight line between two block centres passes through, so a diagonal stays wool from edge
     * to edge. After {@code i} steps in x the line crosses the next x boundary at {@code (2i + 1) / 2dx} of its
     * length, after {@code j} in z the next z boundary at {@code (2j + 1) / 2dz}: whole numbers decide which is first.
     */
    private static List<int[]> columns(int x0, int z0, int x1, int z1) {
        int dx = Math.abs(x1 - x0);
        int dz = Math.abs(z1 - z0);
        int x = x0;
        int z = z0;
        List<int[]> cells = new ArrayList<>(List.of(new int[]{x, z}));
        while (x != x1 || z != z1) {
            long first = (2L * Math.abs(x - x0) + 1) * dz - (2L * Math.abs(z - z0) + 1) * dx;
            if (first == 0) {
                // through a corner: both blocks beside it are touched
                cells.add(new int[]{x + Integer.signum(x1 - x0), z});
                cells.add(new int[]{x, z + Integer.signum(z1 - z0)});
            }
            if (first <= 0) {
                x += Integer.signum(x1 - x0);
            }
            if (first >= 0) {
                z += Integer.signum(z1 - z0);
            }
            cells.add(new int[]{x, z});
        }
        return cells;
    }

    private static double distance(int x, int z, int[][] line) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < line.length; i++) {
            double ax = line[i][0];
            double az = line[i][1];
            double dx = line[i + 1][0] - ax;
            double dz = line[i + 1][1] - az;
            double t = Math.clamp(((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz), 0.0, 1.0);
            best = Math.min(best, Math.hypot(x - ax - t * dx, z - az - t * dz));
        }
        return best;
    }

    /** A creeping stain of sculk, with veins reaching one block past it. */
    private static void sculk(Deck deck, int cx, int floor, int cz, int r) {
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                int d = Math.abs(dx) + Math.abs(dz);
                Integer at = deck.floor(cx + dx, cz + dz);
                if (d > r + 1 || at == null || at != floor) {
                    continue;
                }
                if (d <= r) {
                    deck.v.set(cx + dx, floor, cz + dz, "sculk");
                } else if (deck.v.isAir(cx + dx, floor + 1, cz + dz)) {
                    deck.v.set(cx + dx, floor + 1, cz + dz, "sculk_vein[down=true]");
                }
            }
        }
    }

    private static void sensor(Deck deck, int x, int floor, int z) {
        sculk(deck, x, floor, z, 1);
        deck.v.set(x, floor + 1, z, "sculk_sensor");
    }

    private static void shrieker(Voxels v, List<Marker> markers, int x, int y, int z) {
        v.set(x, y, z, SHRIEKER);
        markers.add(Marker.at("shrieker", x + 0.5, y, z + 0.5));
    }

    /** Sculk veins hanging down a rock face from {@code top}; {@code face} points from the vein to the rock. */
    private static void veins(Voxels v, int x, int top, int z, Facing face, int length) {
        for (int y = top; y > top - length; y--) {
            if (v.isAir(x, y, z) && !v.isAir(x + face.dx(), y, z + face.dz())) {
                v.set(x, y, z, "sculk_vein[" + face.id() + "=true]");
            }
        }
    }

    /** A dark oak post with a lantern on it, along an open edge. */
    private static void logPost(Voxels v, int x, int floor, int z) {
        v.fill(x, floor + 1, z, x, floor + 2, z, LOG);
        v.set(x, floor + 3, z, LANTERN);
    }

    /** One block of the risky lines, hanging in the void and lit from underneath. */
    private static void floatingStone(Voxels v, int x, int floor, int z) {
        v.set(x, floor, z, "chiseled_deepslate");
        v.set(x, floor - 1, z, Blocks.hanging(LANTERN));
    }

    /** Soul fire in a bowl; only ever placed where nobody can walk into it. */
    private static void brazier(Voxels v, int x, int y, int z) {
        v.set(x, y, z, "soul_soil");
        v.set(x, y + 1, z, "soul_fire");
    }

    private static void coin(List<Marker> markers, int x, int y, int z) {
        markers.add(Marker.at("coin", x + 0.5, y, z + 0.5));
    }

    /** Eased bend: x goes from x0 at z0 to x1 at z1 without a kink at either end. */
    private static int bend(int z, int z0, int x0, int z1, int x1) {
        double t = (double) (z - z0) / (z1 - z0);
        return (int) Math.round(x0 + (x1 - x0) * t * t * (3 - 2 * t));
    }

    private static int block(double c) {
        return (int) Math.floor(c);
    }

    /** Minecraft yaw that looks from (x, z) towards (tx, tz). */
    private static float yaw(double x, double z, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    /**
     * The floor blocks of the course and the rock standing on it. Remembering where they are gives every island
     * its underside in one pass: the further a column is from the island's edge, the deeper the rock hangs.
     */
    private static final class Deck {

        private final Voxels v;
        /** Lowest block the rock may reach. */
        private final int limit;
        private final Map<Long, Integer> floors = new HashMap<>();
        /** Per column, the level the underside hangs from. */
        private final Map<Long, Integer> base = new HashMap<>();
        private final List<int[]> posts = new ArrayList<>();

        private Deck(Voxels v, int limit) {
            this.v = v;
            this.limit = limit;
        }

        /** A wall post with a lantern on it; its arms are worked out once everything around it stands. */
        private void post(int x, int floor, int z) {
            v.set(x, floor + 1, z, "polished_deepslate_wall");
            v.set(x, floor + 2, z, LANTERN);
            posts.add(new int[]{x, floor + 1, z});
        }

        /** The arms a block update would give every post: one towards each whole block beside it. */
        private void armPosts() {
            for (int[] p : posts) {
                List<String> arms = new ArrayList<>();
                for (Facing side : Facing.values()) {
                    String beside = v.get(p[0] + side.dx(), p[1], p[2] + side.dz());
                    if (!beside.equals(Voxels.AIR) && !thin(beside)) {
                        arms.add(side.id() + "=low");
                    }
                }
                String post = "polished_deepslate_wall" + (arms.isEmpty() ? "" : "[" + String.join(",", arms) + "]");
                v.set(p[0], p[1], p[2], post);
            }
        }

        private void set(int x, int y, int z, String block) {
            plank(x, y, z, block);
            base.merge(column(x, z), y, Math::min);
        }

        /** A floor block without rock under it. */
        private void plank(int x, int y, int z, String block) {
            v.set(x, y, z, block);
            floors.put(column(x, z), y);
        }

        /** Rock on the island from {@code level} up to {@code top}; it fills air only, and grows sculk where bare. */
        private void rock(int x, int z, int level, int top) {
            boolean bare = v.isAir(x, top + 1, z);
            for (int y = level; y <= top; y++) {
                if (v.isAir(x, y, z)) {
                    v.set(x, y, z, rockBlock(x, z, bare ? top - y : top - y + 1));
                }
            }
            base.merge(column(x, z), level, Math::min);
        }

        private Integer floor(int x, int z) {
            return floors.get(column(x, z));
        }

        /** Outermost floor column of row z between x0 and x1, on the west ({@code side < 0}) or the east. */
        private int edge(int x0, int x1, int z, int side) {
            int x = side < 0 ? x0 : x1;
            while (floor(x, z) == null) {
                x -= side;
            }
            return x;
        }

        private void undersides() {
            Map<Long, Integer> inset = inset();
            base.forEach((key, y) -> {
                int x = (int) (key >> 32);
                int z = key.intValue();
                int in = inset.get(key);
                // a cone under each rock, swelling and thinning slowly so no single column hangs out of it
                int swell = in >= 2 ? (int) (Texture.noise(x, 0, z, 5) * 6) : 0;
                int depth = Math.min(2 + (int) Math.round(in * 1.6), 22) + swell;
                boolean paved = Integer.valueOf(y).equals(floors.get(key));
                for (int k = 1; k <= depth && y - k >= limit; k++) {
                    if (v.isAir(x, y - k, z)) {
                        double f = (double) k / depth + (Texture.noise(x, y - k, z, 4) - 0.5) * 0.3;
                        v.set(x, y - k, z, k == 1 && paved ? "deepslate_bricks"
                                : f > 0.8 ? "cracked_deepslate_tiles" : f > 0.55 ? "smooth_basalt"
                                : in == 1 && k <= 2 ? "cobbled_deepslate" : rockBlock(x, z, k));
                    }
                }
            });
        }

        /** Steps, diagonals included, from each column to the nearest column off the island. */
        private Map<Long, Integer> inset() {
            Map<Long, Integer> inset = new HashMap<>();
            ArrayDeque<Long> queue = new ArrayDeque<>();
            for (long key : base.keySet()) {
                if (open(key)) {
                    inset.put(key, 1);
                    queue.add(key);
                }
            }
            while (!queue.isEmpty()) {
                long key = queue.poll();
                int x = (int) (key >> 32);
                int z = (int) key;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long next = column(x + dx, z + dz);
                        if (base.containsKey(next) && !inset.containsKey(next)) {
                            inset.put(next, inset.get(key) + 1);
                            queue.add(next);
                        }
                    }
                }
            }
            return inset;
        }

        private boolean open(long key) {
            int x = (int) (key >> 32);
            int z = (int) key;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!base.containsKey(column(x + dx, z + dz))) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static long column(int x, int z) {
            return (long) x << 32 | z & 0xFFFFFFFFL;
        }
    }
}
