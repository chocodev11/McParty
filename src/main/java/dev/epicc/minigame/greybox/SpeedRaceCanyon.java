package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Speed Race stand-in: ashstone ridges round a lava lake. A pale stone road kerbed in blackstone runs through a
 * basalt canyon whose floor is molten, downhill from a lava pond held up under the start to a cave mouth in the ash
 * massif at the finish. A volcano stands in the middle of the canyon; lava pours from its crater and over the rims.
 * <ul>
 * <li>West arm, southbound over the pond: start terrace under a blackstone gate, launch straight, three mushroom
 * trampolines between two spired rock towers that throw racers over a lava gap into a gorge, then switchbacks down
 * to the lake with ice on the outside of every hairpin.</li>
 * <li>Bottom arm, eastbound: a basalt vent blowing up to a 3-wide high route, or the longer low route, then slow
 * lanes under a natural arch.</li>
 * <li>East arm, northbound: parkour shortcut past a rock spur, boost causeway under basalt gantries, finish straight
 * into the cave mouth between two lava falls.</li>
 * </ul>
 * The game reads the markers: {@code gate} is one per barrier block; {@code trampoline} sits on the middle of a
 * cap 3 wide and 5 long, {@code boost} on the middle of a 3x3 pad (yaw = push direction); {@code fan} and
 * {@code fan_top} are the bottom and top of a 3x3 updraft column; {@code checkpoint} and {@code finish} are
 * respawn poses; {@code plane} holds two opposite corners of each of their planes, finish last; {@code kill} is the
 * fall height after 0 to 10 checkpoints. Touching the lava respawns a racer as well.
 */
public final class SpeedRaceCanyon {

    public static final String ID = "speed_race";
    public static final String TEMPLATE = "speed_race_arena";

    /** Lava level of the lake on the canyon floor. */
    static final int LAVA = 63;
    /** Lava level of the pond held up behind the gorge, under the start and the launch straight. */
    static final int POND = 76;
    static final int GATE_Z = -64;
    private static final int TOP = 100;
    private static final int BENCH = 85;
    /** Lowest height a ledge may have: above the top of any jump from the highest deck. */
    private static final int NECK = 88;
    /** Rim of the crater, the highest rock; the rock tiers run from the lake up to here. */
    private static final int PEAK = 114;
    /** Crater of the volcano as {x, z, radius}, its lava four blocks under the rim. */
    private static final int[] CRATER = {-6, -76, 5};

    /** Placeholders that {@link #texture} replaces once everything is built. */
    private static final String ROCK = "bedrock";
    private static final String DECK = "polished_andesite";
    private static final String KERB = "smooth_stone";

    private static final String STAIRS = "polished_andesite_stairs";
    private static final String ARROW = "polished_deepslate";
    private static final String BRICKS = "polished_blackstone_bricks";
    private static final String CHISELED = "chiseled_polished_blackstone";
    private static final String CAP = "polished_blackstone";
    private static final String BRICK_STAIRS = "polished_blackstone_brick_stairs";
    private static final String COLUMN = "polished_basalt";
    private static final String LAMP = "shroomlight";
    private static final String HOT = "magma_block";
    private static final String MOLTEN = "minecraft:lava";
    private static final String PLANKS = "spruce_planks";

    /**
     * Rock from the lake up in tiers of one tone, the middle ones mixed: blackstone at the lava, basalt, deepslate, then
     * pale tuff on the peaks.
     */
    private static final String[][] TIERS = {
            {"blackstone"},
            {"basalt", "basalt", "smooth_basalt"},
            {"deepslate", "deepslate", "cobbled_deepslate"},
            {"tuff"}};

    /**
     * Spires out of the lava as {x, z, foot radius, top, lean x, lean z}, none closer than six blocks to the track,
     * each leaning away from it.
     */
    private static final int[][] LAKE_SPIRES = {
            {-59, -60, 3, 104, -3, 1}, {-29, -64, 2, 100, 2, -1}, {-60, -36, 2, 100, -2, 0}, {-19, 9, 4, 108, 3, -2},
            {-2, -3, 3, 98, 1, -3}, {15, 14, 4, 110, -3, -3}, {46, -60, 3, 104, 3, 0}, {44, -98, 4, 108, 3, 1},
            {17, -64, 2, 96, -2, 0}};
    /**
     * Spires on the rims and along the spine of the volcano as {x, z, foot radius, top, lean x, lean z}, where the
     * racers look up at them.
     */
    private static final int[][] RIM_SPIRES = {
            {-70, -45, 4, 116, -2, 0}, {-71, 8, 5, 117, -1, 2}, {-70, 40, 3, 112, -2, 1}, {-40, 65, 4, 114, 1, 2},
            {-8, 65, 3, 110, 0, 2}, {24, 64, 4, 116, -1, 2}, {58, 30, 4, 114, 2, 0}, {59, -25, 5, 117, 2, -1},
            {58, -75, 3, 112, 2, 0}, {-60, -98, 4, 113, -1, -2}, {-46, -127, 6, 117, 0, -2}, {-72, -138, 4, 110, 0, 0},
            {20, -128, 4, 117, -1, -2}, {42, -132, 5, 116, 2, -1}, {-9, -32, 3, 104, -1, 2}, {-3, -46, 2, 100, 1, 1},
            {-4, -108, 3, 106, 1, -1}, {-11, -124, 4, 110, -1, -2}};
    /**
     * Lava running over the rims and down the volcano as {x, z, direction}: crater west into the pond and east into
     * the lake, behind the start, off the canyon walls and either side of the cave mouth.
     */
    private static final int[][] FLOWS = {
            {-58, -96, 2}, {-75, -41, 1}, {-75, 25, 1}, {-24, 65, 0}, {16, 65, 0}, {60, -12, 3}, {62, -50, 3},
            {19, -119, 2}, {41, -119, 2}};

    /** Centreline of the main route as {x, z} block cells, from the start grid to just past the finish. */
    static final int[][] ROUTE = {
            {-44, -72}, {-44, 4}, {-54, 4}, {-54, 16}, {-36, 16}, {-36, 28}, {-44, 28}, {-44, 40}, {-38, 40},
            {-38, 50}, {-14, 50}, {-14, 40}, {30, 40}, {42, 40}, {42, 14}, {30, 14}, {30, -116}};
    /** Each shortcut runs straight from the route point where it leaves to the one where it rejoins. */
    static final int[][][] SHORTCUTS = {
            {{-38, 40}, {-14, 40}},
            {{30, 40}, {30, 14}}};

    /**
     * Ten checkpoints, then the finish: respawn cell and feet level, travel direction, and the first and last
     * lateral cell of the plane, wide enough for the main route and the shortcut beside it.
     */
    private static final Plane[] PLANES = {
            new Plane(-44, 84, -36, Facing.SOUTH, -49, -39),
            new Plane(-44, 82, -4, Facing.SOUTH, -49, -39),
            new Plane(-48, 79, 16, Facing.EAST, 12, 20),
            new Plane(-44, 74, 34, Facing.SOUTH, -48, -40),
            new Plane(-22, 72, 50, Facing.EAST, 37, 54),
            new Plane(10, 72, 40, Facing.EAST, 35, 45),
            new Plane(42, 72, 27, Facing.NORTH, 28, 45),
            new Plane(30, 72, 1, Facing.NORTH, 26, 34),
            new Plane(30, 70, -39, Facing.NORTH, 25, 35),
            new Plane(30, 68, -76, Facing.NORTH, 25, 35),
            new Plane(30, 66, -115, Facing.NORTH, 25, 35)};

    /**
     * Fall height after 0, 1, ... 10 checkpoints, at least three blocks under the track it guards and no lower than
     * the lake bed, the floor of the arena. Lower down the lava is closer than that, and touching it respawns a
     * racer first.
     */
    private static final int[] KILL = {78, 76, 73, 71, 66, 66, 65, 65, 64, 62, 62};

    /** Coins as {x, feet, z}, in clusters of three to five along the course. */
    private static final int[][] COINS = {
            {-44, 86, -61}, {-44, 86, -58}, {-44, 85, -52}, {-44, 85, -49}, {-44, 85, -46},
            {-44, 82, -11}, {-44, 82, -9}, {-44, 82, -7},
            {-45, 79, 17}, {-43, 79, 17}, {-38, 77, 18}, {-37, 77, 20},
            {-29, 80, 40}, {-26, 80, 40}, {-23, 80, 40}, {-20, 80, 40},
            {-5, 72, 40}, {1, 72, 40}, {3, 72, 40},
            {16, 72, 43}, {18, 72, 43}, {22, 72, 43},
            {30, 72, 31}, {30, 71, 26}, {30, 71, 21},
            {30, 72, -11}, {30, 71, -14}, {30, 71, -20}, {30, 70, -23},
            {30, 70, -45}, {30, 70, -48}, {30, 69, -54}, {30, 69, -57},
            {30, 67, -94}, {30, 67, -97}, {30, 66, -101}, {30, 66, -104}, {30, 66, -107}};

    private record Plane(int x, int feet, int z, Facing forward, int from, int to) {
    }

    private SpeedRaceCanyon() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-80, LAVA - 1, -150, 68, 118, 76);
        List<Marker> markers = new ArrayList<>();
        startPlaza(v, markers);
        launchStraight(v);
        trampolines(v, markers);
        switchbacks(v);
        fanTower(v, markers);
        slowZone(v);
        parkour(v);
        boostBridge(v, markers);
        finishStraight(v);
        int[][] underside = underside(v);
        // the canyon is laid out around the track above; banks and posts then carry the track out of the lava
        canyon(v);
        caveMouth(v);
        rocks(v);
        banks(v, underside);
        supports(v);
        trim(v);
        arrows(v);
        for (int[] flow : FLOWS) {
            flow(v, flow[0], flow[1], Facing.values()[flow[2]]);
        }
        flow(v, CRATER[0] - CRATER[2], CRATER[1], Facing.WEST);
        flow(v, CRATER[0] + CRATER[2], CRATER[1] - 1, Facing.EAST);
        growth(v);
        texture(v);
        checkpoints(markers);
        for (int[] coin : COINS) {
            markers.add(marker("coin", coin[0], coin[1], coin[2], 0.0f));
        }
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, -43.5, 86, -71.5, 0.0f, 0.0f,
                -62, LAVA - 1, -128, 50, TOP, 57);
        return new GreyboxMap(ID, "Speed Race", arena, v, markers);
    }

    /**
     * 13-wide walled terrace with two rows of six, funnelling into the 9-wide barrier gate under a blackstone
     * portal.
     */
    private static void startPlaza(Voxels v, List<Marker> markers) {
        deck(v, -50, -78, -38, -65, 86);
        v.fill(-51, 85, -79, -37, 88, -79, BRICKS);
        v.fill(-51, 89, -79, -37, 89, -79, CAP);
        for (int x : new int[]{-51, -37}) {
            v.fill(x, 85, -78, x, 88, -65, BRICKS);
            v.fill(x, 89, -78, x, 89, -65, CAP);
            // basalt pilasters a block over the wall, each with a lantern, from the back corners forward
            for (int z = -79; z <= -67; z += 6) {
                v.fill(x, 85, z, x, 90, z, COLUMN);
                v.set(x, 91, z, "lantern");
            }
        }
        for (int x = -45; x <= -43; x++) {
            v.fill(x, 85, -79, x, 90, -79, COLUMN);
        }
        v.set(-44, 91, -79, "lantern");
        v.fill(-50, 86, -66, -50, 88, -65, BRICKS);
        v.fill(-38, 86, -66, -38, 88, -65, BRICKS);
        v.fill(-49, 86, -65, -49, 88, -65, BRICKS);
        v.fill(-39, 86, -65, -39, 88, -65, BRICKS);
        // two piers of bricks between basalt columns under a deep lintel with lamps in its soffit
        for (int x : new int[]{-50, -39}) {
            v.fill(x, POND, GATE_Z - 1, x + 1, 92, GATE_Z + 1, BRICKS);
            for (int z = GATE_Z - 1; z <= GATE_Z + 1; z += 2) {
                v.fill(x == -50 ? x : x + 1, POND, z, x == -50 ? x : x + 1, 92, z, COLUMN);
            }
        }
        v.fill(-50, 93, GATE_Z - 1, -38, 95, GATE_Z + 1, BRICKS);
        v.fill(-51, 96, GATE_Z - 1, -37, 96, GATE_Z + 1, CAP);
        for (int z : new int[]{GATE_Z - 2, GATE_Z + 2}) {
            Facing out = z < GATE_Z ? Facing.NORTH : Facing.SOUTH;
            v.fill(-51, 96, z, -37, 96, z, Blocks.stairs(BRICK_STAIRS, out.opposite(), true));
        }
        v.fill(-45, 97, GATE_Z, -43, 97, GATE_Z, CAP);
        v.set(-44, 98, GATE_Z, CHISELED);
        for (int x = -47; x <= -41; x += 2) {
            v.set(x, 93, GATE_Z, LAMP);
        }
        deck(v, -48, GATE_Z, -40, GATE_Z, 86);
        for (int x = -48; x <= -40; x++) {
            for (int y = 86; y <= 88; y++) {
                v.set(x, y, GATE_Z, "barrier");
                markers.add(marker("gate", x, y, GATE_Z, 0.0f));
            }
        }
        for (int z : new int[]{-71, -73}) {
            for (int x = -49; x <= -39; x += 2) {
                markers.add(marker("spawn", x, 86, z, 0.0f));
            }
        }
    }

    private static void launchStraight(Voxels v) {
        deck(v, -48, -63, -40, -55, 86);
        step(v, -48, -54, -40, -54, 85, Facing.SOUTH);
        deck(v, -48, -53, -40, -45, 85);
        step(v, -48, -44, -40, -44, 84, Facing.SOUTH);
        deck(v, -48, -43, -40, -29, 84);
    }

    /**
     * Three mushroom caps across the lip, a 5-long gap over the pond, then a landing deck cut into the gorge. The
     * inner faces of the rock towers either side (see {@link #ground}) catch any launch that drifts sideways.
     */
    private static void trampolines(Voxels v, List<Marker> markers) {
        // five long, so a sprint jump from the approach comes down on a cap instead of clearing it
        for (int x : new int[]{-47, -44, -41}) {
            v.fill(x - 1, 83, -28, x + 1, 83, -24, "red_mushroom_block");
            v.set(x, 83, -26, "mushroom_stem");
            v.fill(x, 82, -27, x, 82, -25, "red_mushroom_block");
            markers.add(marker("trampoline", x, 84, -26, 0.0f));
        }
        // a launch off the ground loses speed to friction, so the deck starts where such a launch with no input lands
        deck(v, -48, -18, -40, 0, 82);
    }

    /** Hairpins stepping down from 82 to 72, each with ice on its outside corner. */
    private static void switchbacks(Voxels v) {
        deck(v, -47, -1, -41, 7, 82);
        step(v, -48, 1, -48, 7, 81, Facing.WEST);
        deck(v, -49, 1, -49, 7, 81);
        step(v, -50, 1, -50, 7, 80, Facing.WEST);
        deck(v, -57, 1, -51, 9, 80);
        step(v, -57, 10, -51, 10, 79, Facing.SOUTH);
        deck(v, -57, 11, -51, 19, 79);
        deck(v, -50, 13, -43, 19, 79);
        step(v, -42, 13, -42, 19, 78, Facing.EAST);
        deck(v, -41, 13, -41, 19, 78);
        step(v, -40, 13, -40, 19, 77, Facing.EAST);
        deck(v, -39, 13, -33, 21, 77);
        step(v, -39, 22, -33, 22, 76, Facing.SOUTH);
        deck(v, -39, 23, -33, 31, 76);
        step(v, -40, 25, -40, 31, 75, Facing.WEST);
        deck(v, -47, 25, -41, 30, 75);
        step(v, -47, 31, -41, 31, 74, Facing.SOUTH);
        deck(v, -47, 32, -41, 36, 74);
        step(v, -47, 37, -41, 37, 73, Facing.SOUTH);
        step(v, -47, 38, -41, 38, 72, Facing.SOUTH);
        deck(v, -47, 39, -41, 43, 72);
        int[][] ice = {{-57, 80, 1}, {-57, 79, 17}, {-35, 77, 13}, {-35, 76, 29}, {-47, 75, 25}};
        for (int[] patch : ice) {
            v.fill(patch[0], patch[1] - 1, patch[2], patch[0] + 2, patch[1] - 1, patch[2] + 2, "packed_ice");
        }
    }

    /**
     * Straight on into the vent and up onto the 3-wide high route, or south the long way round. The vent is a
     * basalt chimney, glowing inside, with a smoking column at each corner.
     */
    private static void fanTower(Voxels v, List<Marker> markers) {
        deck(v, -40, 38, -36, 43, 72);
        deck(v, -40, 44, -36, 52, 72);
        deck(v, -35, 48, -17, 52, 72);
        deck(v, -16, 45, -12, 52, 72);
        deck(v, -16, 36, -8, 44, 72);

        v.fill(-35, 71, 39, -33, 71, 41, COLUMN);
        // higher than the top of the lift, so the only way out is forward
        for (int z : new int[]{38, 42}) {
            v.fill(-35, 71, z, -33, 84, z, ROCK);
        }
        // the back wall, whose top is the first block of the high route
        v.fill(-32, 66, 38, -32, 78, 42, ROCK);
        deck(v, -32, 39, -32, 41, 80);
        for (int y : new int[]{74, 77}) {
            v.set(-32, y, 40, LAMP);
            v.set(-32, y - 1, 39, LAMP);
            v.set(-32, y - 1, 41, LAMP);
        }
        for (int x : new int[]{-35, -32}) {
            for (int z : new int[]{38, 42}) {
                v.fill(x, LAVA, z, x, 88, z, COLUMN);
                v.set(x, 89, z, "campfire[lit=true,signal_fire=true]");
            }
        }
        for (int z : new int[]{38, 42}) {
            v.fill(-34, 85, z, -33, 87, z, BRICKS);
            v.fill(-34, 88, z, -33, 88, z, CHISELED);
        }
        markers.add(marker("fan", -34, 72, 40, 270.0f));
        markers.add(marker("fan_top", -34, 81, 40, 270.0f));

        deck(v, -31, 39, -19, 41, 80);
        deck(v, -18, 39, -17, 41, 76);
    }

    /**
     * Two sets of three lanes with a deck between them. Each set has one clean lane with a 2-block jump; it
     * moves from the middle to the south, so the fast line has to change lanes.
     */
    private static void slowZone(Voxels v) {
        deck(v, -7, 36, 25, 44, 72);
        v.fill(-7, 71, 36, 5, 71, 38, "soul_sand");
        v.fill(-7, 71, 42, 5, 71, 44, "honey_block");
        v.clear(-2, 71, 39, -1, 71, 41);
        v.fill(14, 71, 36, 25, 71, 38, "honey_block");
        v.fill(14, 71, 39, 25, 71, 41, PLANKS);
        v.clear(19, 71, 42, 20, 71, 44);
        int[] webs = {39, 40, 41, 40, 39, 40};
        for (int i = 0; i < webs.length; i++) {
            v.set(15 + 2 * i, 72, webs[i], "cobweb");
        }
        deck(v, 26, 36, 34, 44, 72);
    }

    /** The main route rounds a rock spur; the shortcut jumps straight past it on four gaps of glowing stakes. */
    private static void parkour(Voxels v) {
        deck(v, 35, 38, 44, 42, 72);
        deck(v, 40, 17, 44, 37, 72);
        deck(v, 35, 12, 44, 16, 72);
        int[][] stakes = {{72, 31}, {71, 26}, {71, 21}};
        for (int[] stake : stakes) {
            v.fill(30, stake[0] - 1, stake[1], 30, stake[0] - 1, stake[1] + 1, LAMP);
        }
        deck(v, 26, 10, 34, 18, 72);
    }

    /**
     * 3-wide causeway over the lava with a rest island for the checkpoint and three boost pads under basalt
     * gantries.
     */
    private static void boostBridge(Voxels v, List<Marker> markers) {
        deck(v, 29, -12, 31, 9, 72);
        deck(v, 27, -2, 33, 4, 72);
        step(v, 29, -13, 31, -13, 71, Facing.NORTH);
        deck(v, 29, -21, 31, -14, 71);
        step(v, 29, -22, 31, -22, 70, Facing.NORTH);
        deck(v, 29, -35, 31, -23, 70);
        int[][] pads = {{72, -8}, {71, -17}, {70, -26}};
        for (int[] pad : pads) {
            int feet = pad[0];
            int z = pad[1];
            v.fill(29, feet - 1, z - 1, 31, feet - 1, z + 1, HOT);
            for (int x : new int[]{27, 33}) {
                v.fill(x, feet - 3, z, x, feet + 3, z, COLUMN);
                v.set(x, feet + 4, z, CHISELED);
            }
            v.fill(28, feet + 4, z, 32, feet + 4, z, BRICKS);
            v.set(30, feet + 4, z, LAMP);
            for (int x : new int[]{28, 32}) {
                v.set(x, feet + 3, z, Blocks.stairs(BRICK_STAIRS,
                        x < 30 ? Facing.WEST : Facing.EAST, true));
            }
            markers.add(marker("boost", 30, feet, z, 180.0f));
        }
    }

    /** Down four steps toward the cave mouth, built with the rock around it, and a checkered line inside it. */
    private static void finishStraight(Voxels v) {
        deck(v, 26, -51, 34, -36, 70);
        step(v, 26, -52, 34, -52, 69, Facing.NORTH);
        deck(v, 26, -63, 34, -53, 69);
        step(v, 26, -64, 34, -64, 68, Facing.NORTH);
        deck(v, 26, -87, 34, -65, 68);
        step(v, 26, -88, 34, -88, 67, Facing.NORTH);
        deck(v, 26, -97, 34, -89, 67);
        step(v, 26, -98, 34, -98, 66, Facing.NORTH);
        deck(v, 26, -125, 34, -99, 66);
        for (int x = 26; x <= 34; x++) {
            for (int z = -115; z <= -114; z++) {
                v.set(x, 65, z, Math.floorMod(x + z, 2) == 0 ? "white_concrete" : "black_concrete");
            }
        }
    }

    /** Lowest block of the track in every column, or 0 where there is none. Read before any rock goes in. */
    private static int[][] underside(Voxels v) {
        int[][] bottom = new int[v.maxX() - v.minX() + 1][v.maxZ() - v.minZ() + 1];
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int y = LAVA + 1; y <= TOP; y++) {
                    if (!v.isAir(x, y, z)) {
                        bottom[x - v.minX()][z - v.minZ()] = y;
                        break;
                    }
                }
            }
        }
        return bottom;
    }

    /**
     * Lava over a bed of rock, or rock up to its top: only the faces that can be seen are filled, and hot rock
     * glows in patches where a face goes into the lava. Nothing here replaces a block of the track.
     */
    private static void canyon(Voxels v) {
        int width = v.maxX() - v.minX() + 1;
        int depth = v.maxZ() - v.minZ() + 1;
        int[][] ground = new int[width][depth];
        for (int i = 0; i < width; i++) {
            for (int k = 0; k < depth; k++) {
                ground[i][k] = ground(v.minX() + i, v.minZ() + k);
            }
        }
        for (int i = 0; i < width; i++) {
            for (int k = 0; k < depth; k++) {
                int x = v.minX() + i;
                int z = v.minZ() + k;
                int top = ground[i][k];
                if (top < 0) {
                    put(v, x, -top - 1, z, ROCK);
                    put(v, x, -top, z, "lava");
                    continue;
                }
                int low = top;
                int scorch = 0;
                for (Facing side : Facing.values()) {
                    int ni = i + side.dx();
                    int nk = k + side.dz();
                    if (ni < 0 || ni >= width || nk < 0 || nk >= depth) {
                        continue;
                    }
                    int next = ground[ni][nk];
                    low = Math.min(low, next < 0 ? -next : next + 1);
                    scorch = Math.max(scorch, next < 0 ? -next + 2 : 0);
                }
                for (int y = low; y < top; y++) {
                    put(v, x, y, z, y < scorch && Texture.noise(x, y, z, 4) > 0.5 ? HOT : ROCK);
                }
                put(v, x, top, z, ROCK);
            }
        }
    }

    /**
     * Rock top of a column, or minus the level of the lava in it. The pond is closed in by the walls, the bench
     * under the start, the volcano and the gorge ridge, so it never touches the lake below.
     */
    private static int ground(int x, int z) {
        int wall = wall(x, z);
        if (wall > 0) {
            return wall;
        }
        if (x >= -24 && x <= 12 && z <= -12) {
            return volcano(x, z);
        }
        if (x > -25 || z > -6) {
            return -LAVA;
        }
        // the two towers either side of the pads and the gorge; their inner faces are the catch walls
        boolean tower = x >= -52 && x <= -49 || x >= -39 && x <= -36;
        if (tower && z >= -28) {
            return 92 + rise(x, 0, z, 4, 6);
        }
        if (z >= -18) {
            return x >= -48 && x <= -40 ? 80 : 85 + rise(x, 1, z, 5, 5);
        }
        if (z > -80) {
            return -POND;
        }
        // level round the start terrace, broken further out
        return x >= -53 && x <= -35 ? BENCH : BENCH + rise(x, 2, z, 6, 6);
    }

    /**
     * Canyon wall height, or 0 inside the canyon: a cliff of about 90 at the face, then rising ridges whose crests
     * wander, everything higher than any deck a racer could jump from.
     */
    private static int wall(int x, int z) {
        int inside = Math.max(Math.max(westFace(z) - x, x - eastFace(z)), Math.max(z - southFace(x), northFace(x) - z));
        // the face steps back in prisms a few blocks across, each with its own height
        inside -= rise(x, 8, z, 2, 2);
        if (inside < 0) {
            return 0;
        }
        // 1 along the crest lines of the noise, 0 in the saddles between them
        double crest = 1 - Math.abs(2 * Texture.noise(x, 0, z, 12) - 1);
        return 90 + Math.min(inside, 8) + (int) Math.round(12 * crest * Math.min(1.0, inside / 6.0))
                + rise(x, 4, z, 2, 4);
    }

    /**
     * The volcano: a lava crater on a cone cut by radial gullies, and a lower ash spine of sharp crests along the
     * ridge, both dropping in a cliff to a shore of bays and headlands. Bays on the west hold pond lava, and the
     * shore stays solid where the pond meets the bench, the gorge ridge or the lake, so the pond never leaks.
     */
    private static int volcano(int x, int z) {
        boolean pond = z >= -78 && z <= -20;
        int west = z <= -80 ? 99 : x + 24 - (pond ? rise(-24, 10, z, 6, 4) : 0);
        int east = z <= -113 ? 99 : 12 - x - (z >= -110 && z <= -14 ? rise(12, 11, z, 6, 5) : 0);
        int south = -12 - z - (x >= -20 && x <= 8 ? rise(x, 12, -12, 5, 4) : 0);
        if (Math.min(west, south) < 0 && pond) {
            return -POND;
        }
        if (Math.min(Math.min(west, east), south) < 0) {
            return -LAVA;
        }
        double dx = x - CRATER[0];
        double dz = z - CRATER[1];
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r < CRATER[2]) {
            return -(PEAK - 4);
        }
        double fall = r - CRATER[2];
        // noise sampled round a circle, so the ribs and gullies close up all the way round the cone
        double angle = Math.atan2(dz, dx);
        double rib = 1 - Math.abs(2 * Texture.noise((int) Math.round(24 * Math.cos(angle)), 7,
                (int) Math.round(24 * Math.sin(angle)), 4) - 1);
        double cone = PEAK - 1.15 * Math.pow(fall, 1.15) - 6 * (1 - rib) * Math.min(1.0, fall / 6);
        double spine = 84 + 15 * (1 - Math.abs(2 * Texture.noise(x, 5, z, 8) - 1)) - 0.6 * Math.abs(x - CRATER[0]);
        // steep, in prisms of their own height like the canyon walls
        double cliff = POND + 2 + 4 * Math.min(Math.min(west, east), south) + 5 * Texture.noise(x, 6, z, 2);
        return (int) Math.round(Math.min(Math.max(cone, spine), cliff));
    }

    private static int westFace(int z) {
        return -66 + wave(z, 0.11, 2.5, 0) + wave(z, 0.29, 1.5, 2);
    }

    private static int eastFace(int z) {
        return 54 + wave(z, 0.1, 2.0, 1) + wave(z, 0.23, 1.5, 0);
    }

    private static int southFace(int x) {
        return 60 + wave(x, 0.12, 2.0, 0) + wave(x, 0.31, 1.5, 1);
    }

    /** Close behind the start in the west, behind the volcano, and a straight face round the cave mouth. */
    private static int northFace(int x) {
        if (x <= -25) {
            return -93 + wave(x, 0.13, 2.0, 0);
        }
        return x <= 12 ? -144 + wave(x, 0.09, 2.0, 0) : -113;
    }

    /** A slow sine step, so no face or rim runs dead straight. */
    private static int wave(int t, double frequency, double amplitude, double phase) {
        return (int) Math.round(amplitude * Math.sin(t * frequency + phase));
    }

    /** Smooth extra height of 0 to {@code height} blocks that changes over about {@code size} blocks. */
    private static int rise(int x, int seed, int z, int size, int height) {
        return (int) Math.round(height * Texture.noise(x, seed, z, size));
    }

    private static void put(Voxels v, int x, int y, int z, String block) {
        if (v.isAir(x, y, z)) {
            v.set(x, y, z, block);
        }
    }

    /**
     * The finish: a vaulted tunnel into the massif with lit walls, its mouth framed in blackstone with a keystone
     * and a row of lamps. The end wall keeps a finisher on the deck.
     */
    private static void caveMouth(Voxels v) {
        int front = -113;
        for (int x = 24; x <= 36; x++) {
            for (int z = -127; z <= front; z++) {
                for (int y = LAVA + 1; y <= 82; y++) {
                    put(v, x, y, z, ROCK);
                }
            }
        }
        for (int x = 26; x <= 34; x++) {
            int vault = 77 - (x - 30) * (x - 30) / 4;
            v.clear(x, 66, -125, x, vault, front);
        }
        for (int x : new int[]{25, 35}) {
            for (int z = -123; z <= -115; z += 4) {
                v.set(x, 70, z, LAMP);
            }
        }
        // a gilded panel with a lit core at the end of the tunnel, the last thing a finisher runs at
        v.fill(28, 66, -126, 32, 74, -126, BRICKS);
        v.fill(29, 67, -126, 31, 73, -126, "gilded_blackstone");
        v.fill(30, 68, -126, 30, 72, -126, LAMP);
        for (int x : new int[]{23, 24, 36, 37}) {
            v.fill(x, LAVA, front + 1, x, 77, front + 1, BRICKS);
        }
        for (int x = 23; x <= 37; x++) {
            int vault = Math.max(78 - (x - 30) * (x - 30) / 4, 74);
            v.fill(x, vault, front + 1, x, 80, front + 1, x == 30 ? CHISELED : BRICKS);
        }
        for (int x : new int[]{23, 37}) {
            for (int y = 68; y <= 76; y += 4) {
                v.fill(x, y, front + 1, x + (x < 30 ? 1 : -1), y, front + 1, CHISELED);
            }
        }
        for (int x = 26; x <= 34; x += 2) {
            v.set(x, 81, front + 1, LAMP);
        }
        v.fill(29, 82, front + 1, 31, 82, front + 1, CHISELED);
        v.set(30, 83, front + 1, CHISELED);
    }

    /**
     * Fins that keep the switchback legs apart, with lit arrows for the turn, the spur the parkour cuts past, lamps
     * down the gorge, then the spires and the arch.
     */
    private static void rocks(Voxels v) {
        fin(v, -50, 9, -33, 11, 87);
        fin(v, -52, 21, -40, 23, 84);
        fin(v, -39, 33, -32, 35, 82);
        fin(v, 36, 19, 38, 35, 82);
        for (int x : new int[]{-47, -43}) {
            sign(v, x, 84, 9, Facing.WEST);
            sign(v, x, 81, 21, Facing.EAST);
        }
        for (int x : new int[]{-38, -35}) {
            sign(v, x, 78, 33, Facing.WEST);
        }
        for (int z = -27; z <= -7; z += 5) {
            v.set(-49, 87, z, LAMP);
            v.set(-39, 87, z, LAMP);
        }
        // a spire on each tower over the trampolines, leaning out from the gap
        spire(v, new int[]{-55, -23, 3, 112, -3, 1});
        spire(v, new int[]{-33, -22, 3, 109, 3, 1});
        for (int[] spire : LAKE_SPIRES) {
            spire(v, spire);
        }
        for (int[] spire : RIM_SPIRES) {
            spire(v, spire);
        }
        arch(v);
    }

    /** A lit chevron on a rock face running east-west, with its tip at {@code x} pointing {@code way}. */
    private static void sign(Voxels v, int x, int y, int z, Facing way) {
        for (int i = -2; i <= 2; i++) {
            v.set(x - way.dx() * Math.abs(i), y + i, z, LAMP);
        }
    }

    /** A rock wall out of the lake whose crest is cut into teeth along it, never under {@code top}. */
    private static void fin(Voxels v, int x0, int z0, int x1, int z1, int top) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                v.fill(x, LAVA, z, x, top + rise(x, 3, z, 2, 6), z, ROCK);
            }
        }
    }

    /**
     * A spire {x, z, foot radius, top, lean x, lean z} rising from the ground or the lava under it to a blunt
     * point, bending over by the lean toward the top. Noise roughens its section so no ring is round; only a shell
     * two blocks thick is built. Up to {@link #NECK} the shaft stands plumb, so it leaves no ledge a racer could land
     * on; the taper and the lean start above that.
     */
    private static void spire(Voxels v, int[] spire) {
        int base = surface(v, spire[0], spire[1]);
        int neck = Math.max(base, NECK);
        int top = spire[3];
        for (int y = base; y <= top; y++) {
            double t = Math.max(0, y - neck) / (double) (top - neck);
            double radius = 1.2 + spire[2] * Math.pow(1 - t, 0.8);
            double ox = spire[0] + 0.5 + spire[4] * t * t;
            double oz = spire[1] + 0.5 + spire[5] * t * t;
            int reach = (int) Math.ceil(radius + 1);
            for (int x = (int) ox - reach; x <= ox + reach; x++) {
                for (int z = (int) oz - reach; z <= oz + reach; z++) {
                    double d = Math.hypot(x + 0.5 - ox, z + 0.5 - oz);
                    double edge = radius + 1.4 * (Texture.noise(x, Math.max(y, neck), z, 3) - 0.5);
                    boolean shell = d <= edge && (d > edge - 2 || y == top);
                    if (shell && (v.isAir(x, y, z) || v.get(x, y, z).equals(MOLTEN))) {
                        v.set(x, y, z, ROCK);
                    }
                }
            }
        }
    }

    /** Highest block of a column that is not a barrier, or one under the box where there is none. */
    private static int surface(Voxels v, int x, int z) {
        int y = v.maxY();
        while (y >= v.minY() && (v.isAir(x, y, z) || v.get(x, y, z).equals("minecraft:barrier"))) {
            y--;
        }
        return y;
    }

    /**
     * A natural arch over the slow zone, from a rock in the lake to the south wall. Plumb inside up to well over a
     * racer's head, so nothing under it is a ledge.
     */
    private static void arch(Voxels v) {
        for (int z = 22; z <= 58; z++) {
            double across = z - 40;
            // the outside breaks into prisms of their own height and depth, like the canyon walls
            int crest = rise(7, 14, z, 2, 4);
            int west = 6 - rise(6, 15, z, 3, 2);
            int east = 9 + rise(9, 16, z, 3, 2);
            for (int y = LAVA; y <= 92; y++) {
                boolean inner = y < 75 ? Math.abs(across) <= 10 : square(across / 10.5) + square((y - 75) / 9.5) <= 1;
                if (inner || !archRock(across, y + crest)) {
                    continue;
                }
                v.fill(west, y, z, east, y, z, ROCK);
            }
        }
    }

    private static boolean archRock(double across, int y) {
        return square(across / 17.5) + square((y - LAVA) / 28.5) <= 1;
    }

    private static double square(double value) {
        return value * value;
    }

    /**
     * Two lanes of lava from a rock cell down the ground in one direction until they reach the lake or the pond: a
     * notch where the ground ahead is higher, a fall where it drops. Rock walls its sides and barriers hold the open
     * face of the last fall, so none of it can flow.
     */
    private static void flow(Voxels v, int x, int z, Facing way) {
        Facing side = way.turn(1);
        int behind = surface(v, x - way.dx(), z - way.dz());
        // out of the crater at the level of its lava, otherwise from the top of the rock
        int level = v.get(x - way.dx(), behind, z - way.dz()).equals(MOLTEN) ? behind
                : Math.max(surface(v, x, z), surface(v, x + side.dx(), z + side.dz()));
        // lava top of the column before, whose face the cells up to it must keep closed
        int crest = level;
        for (int step = 0; step < 60; step++) {
            int cx = x + way.dx() * step;
            int cz = z + way.dz() * step;
            int ground = Math.min(surface(v, cx, cz), surface(v, cx + side.dx(), cz + side.dz()));
            boolean lake = v.get(cx, ground, cz).equals(MOLTEN) && step > 0;
            int here = lake ? ground + 1 : Math.min(level, ground);
            for (int lane = 0; lane < 2; lane++) {
                int lx = cx + side.dx() * lane;
                int lz = cz + side.dz() * lane;
                int cut = surface(v, lx, lz);
                for (int y = here; y <= Math.max(level, cut); y++) {
                    if (y <= level || y > crest) {
                        v.set(lx, y, lz, y <= level ? "lava" : Voxels.AIR);
                    }
                }
                for (int y = here; y <= Math.max(level, cut); y++) {
                    hold(v, lx, y, lz, way, side, lane);
                }
            }
            if (lake) {
                return;
            }
            crest = level;
            level = here;
        }
    }

    /** Fills round one cell of a flow: rock under it and beside the lanes, a barrier on the open face ahead. */
    private static void hold(Voxels v, int x, int y, int z, Facing way, Facing side, int lane) {
        boolean molten = v.get(x, y, z).equals(MOLTEN);
        if (molten) {
            put(v, x, y - 1, z, ROCK);
            put(v, x + way.dx(), y, z + way.dz(), "barrier");
            put(v, x - way.dx(), y, z - way.dz(), ROCK);
        }
        // the wall outside each lane also closes off what a notch cut out of the ground
        Facing out = lane == 0 ? side.opposite() : side;
        put(v, x + out.dx(), y, z + out.dz(), ROCK);
    }

    /** Patches of crimson growth on flat rock tops low in the canyon, with roots on some of them. */
    private static void growth(Voxels v) {
        for (int x = v.minX() + 1; x < v.maxX(); x++) {
            for (int z = v.minZ() + 1; z < v.maxZ(); z++) {
                int y = surface(v, x, z);
                boolean flat = true;
                for (Facing side : Facing.values()) {
                    flat &= surface(v, x + side.dx(), z + side.dz()) == y;
                }
                if (!flat || y < 70 || y > 86 || !v.get(x, y, z).equals("minecraft:" + ROCK)
                        || Texture.noise(x, 0, z, 5) < 0.62) {
                    continue;
                }
                v.set(x, y, z, "crimson_nylium");
                if (Texture.noise(x, 1, z, 2) > 0.62) {
                    v.set(x, y + 1, z, Texture.noise(x, 2, z, 2) > 0.5 ? "crimson_roots" : "crimson_fungus");
                }
            }
        }
    }

    /**
     * Rock banks under the solid runs: walls one block in from every open edge of the track, from the deck down
     * into the lava, with a hot crust at the lava line. The bridges keep their posts.
     */
    private static void banks(Voxels v, int[][] bottom) {
        int width = bottom.length;
        int depth = bottom[0].length;
        boolean[][] bank = new boolean[width][depth];
        for (int i = 1; i < width - 1; i++) {
            for (int k = 1; k < depth - 1; k++) {
                boolean solid = !bridge(v.minX() + i, v.minZ() + k);
                for (int di = -1; di <= 1 && solid; di++) {
                    for (int dk = -1; dk <= 1 && solid; dk++) {
                        solid = bottom[i + di][k + dk] > 0;
                    }
                }
                bank[i][k] = solid;
            }
        }
        for (int i = 1; i < width - 1; i++) {
            for (int k = 1; k < depth - 1; k++) {
                boolean edge = false;
                for (Facing side : Facing.values()) {
                    edge |= !bank[i + side.dx()][k + side.dz()];
                }
                if (bank[i][k] && edge) {
                    bankWall(v, v.minX() + i, bottom[i][k] - 1, v.minZ() + k);
                }
            }
        }
    }

    /** One column of a bank, from just under the track down to the lava or the rock below. */
    private static void bankWall(Voxels v, int x, int top, int z) {
        int y = top;
        while (y > v.minY() && v.isAir(x, y, z)) {
            y--;
        }
        boolean molten = v.get(x, y, z).equals(MOLTEN);
        for (int fill = molten ? y : y + 1; fill <= top; fill++) {
            v.set(x, fill, z, molten && fill == y + 1 ? HOT : ROCK);
        }
    }

    /** The boost causeway and the vent with its high route stand on posts instead of banks. */
    private static boolean bridge(int x, int z) {
        boolean boost = x >= 27 && x <= 33 && z >= -36 && z <= 9 && (z < -2 || z > 4);
        boolean fan = x >= -35 && x <= -17 && z >= 37 && z <= 43;
        return boost || fan;
    }

    /** Basalt columns under the causeway, the gantries and the high route, rock stems under the parkour stakes. */
    private static void supports(Voxels v) {
        for (int z = 7; z >= -35; z -= 6) {
            post(v, 30, z, COLUMN);
        }
        for (int x : new int[]{-28, -22, -18}) {
            post(v, x, 40, COLUMN);
        }
        for (int z : new int[]{31, 32, 26, 27, 21, 22}) {
            post(v, 30, z, ROCK);
        }
        for (int[] pad : new int[][]{{27, -8}, {33, -8}, {27, -17}, {33, -17}, {27, -26}, {33, -26}}) {
            post(v, pad[0], pad[1], COLUMN);
        }
    }

    /** Lowest block above the lake in a column, or -1. */
    private static int floorOf(Voxels v, int x, int z) {
        for (int y = LAVA + 1; y <= 90; y++) {
            if (!v.isAir(x, y, z)) {
                return y;
            }
        }
        return -1;
    }

    /** Fills down from the underside of the track to the lake bed. */
    private static void post(Voxels v, int x, int z, String block) {
        column(v, x, floorOf(v, x, z) - 1, z, block);
    }

    /** From {@code top} down through air and lava to the first solid block. */
    private static void column(Voxels v, int x, int top, int z, String block) {
        for (int y = top; y >= LAVA && (v.isAir(x, y, z) || v.get(x, y, z).equals(MOLTEN)); y--) {
            v.set(x, y, z, block);
        }
    }

    /** A blackstone kerb on every open edge of the deck, with a lamp every few blocks. Walls keep their face. */
    private static void trim(Voxels v) {
        String deck = "minecraft:" + DECK;
        for (int y = LAVA + 1; y <= 90; y++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int x = v.minX(); x <= v.maxX(); x++) {
                    boolean floor = v.isAir(x, y + 1, z) || v.get(x, y + 1, z).contains("stairs");
                    if (floor && v.get(x, y, z).equals(deck) && openSide(v, x, y, z)) {
                        v.set(x, y, z, Math.floorMod(x + z, 8) == 0 ? LAMP : KERB);
                    }
                }
            }
        }
    }

    private static boolean openSide(Voxels v, int x, int y, int z) {
        for (Facing side : Facing.values()) {
            int nx = x + side.dx();
            int nz = z + side.dz();
            if (v.isAir(nx, y - 1, nz) && v.isAir(nx, y, nz) && v.isAir(nx, y + 1, nz)) {
                return true;
            }
        }
        return false;
    }

    /** Dark chevrons in the deck ahead of every turn and down the long straights. */
    private static void arrows(Voxels v) {
        arrow(v, -44, 86, -57, Facing.SOUTH, 2);
        arrow(v, -44, 85, -47, Facing.SOUTH, 2);
        arrow(v, -44, 84, -32, Facing.SOUTH, 2);
        arrow(v, -46, 82, 4, Facing.WEST, 2);
        arrow(v, -54, 80, 7, Facing.SOUTH, 2);
        arrow(v, -51, 79, 16, Facing.EAST, 2);
        arrow(v, -36, 77, 19, Facing.SOUTH, 2);
        arrow(v, -38, 76, 28, Facing.WEST, 2);
        arrow(v, -44, 75, 30, Facing.SOUTH, 2);
        // the fork at the vent: straight into the lift, or south the long way
        arrow(v, -38, 72, 40, Facing.EAST, 2);
        arrow(v, -38, 72, 47, Facing.SOUTH, 1);
        arrow(v, -33, 72, 50, Facing.EAST, 1);
        arrow(v, -14, 72, 46, Facing.NORTH, 1);
        arrow(v, -10, 72, 40, Facing.EAST, 2);
        arrow(v, 33, 72, 40, Facing.EAST, 2);
        arrow(v, 42, 72, 37, Facing.NORTH, 1);
        arrow(v, 37, 72, 14, Facing.WEST, 1);
        arrow(v, 30, 72, 12, Facing.NORTH, 2);
        int[][] sprint = {{70, -44}, {69, -60}, {68, -72}, {68, -84}, {67, -95}, {66, -107}};
        for (int[] at : sprint) {
            arrow(v, 30, at[0], at[1], Facing.NORTH, 2);
        }
    }

    /** One chevron in the floor under {@code feet}: its tip, then {@code half} blocks swept back on each side. */
    private static void arrow(Voxels v, int x, int feet, int z, Facing ahead, int half) {
        Facing side = ahead.turn(1);
        for (int i = -half; i <= half; i++) {
            int back = Math.abs(i);
            v.set(x + side.dx() * i - ahead.dx() * back, feet - 1, z + side.dz() * i - ahead.dz() * back, ARROW);
        }
    }

    /**
     * Mixes of one tone for the placeholders: rock in tiers from dark at the lava to pale on the peaks, a calm pale
     * road, and a brick kerb overgrown in places.
     */
    private static void texture(Voxels v) {
        // patches four times taller than wide, so the rock streaks down like weathered columns; the tier edges
        // wander per column only, so they draw a wavy line and never leave an island of one tier inside the next
        v.retexture(ROCK, (x, y, z) -> {
            double band = (y + 0.5 - LAVA) / (PEAK - LAVA + 1) * TIERS.length + 0.8 * (Texture.noise(x, 0, z, 4) - 0.5);
            return Texture.mix(x, Math.floorDiv(y, 4), z, 2, TIERS[Math.clamp((int) Math.floor(band), 0, TIERS.length - 1)]);
        });
        v.retexture(DECK, (x, y, z) -> Texture.mix(x, y, z, 4, DECK, DECK, "andesite"));
        v.retexture(BRICKS, (x, y, z) -> Texture.mix(x, y, z, 2, BRICKS, BRICKS, "cracked_" + BRICKS));
        v.retexture(KERB, (x, y, z) -> Texture.mix(x, y, z, 4, BRICKS, BRICKS, "cracked_" + BRICKS,
                "crimson_nylium"));
    }

    private static void checkpoints(List<Marker> markers) {
        for (int i = 0; i < PLANES.length; i++) {
            Plane p = PLANES[i];
            markers.add(marker(i < PLANES.length - 1 ? "checkpoint" : "finish", p.x(), p.feet(), p.z(),
                    yaw(p.forward())));
        }
        for (int i = 0; i < PLANES.length; i++) {
            Plane p = PLANES[i];
            float yaw = yaw(p.forward());
            if (p.forward().dx() == 0) {
                markers.add(new Marker("plane", p.from(), KILL[i], p.z() + 0.5, yaw));
                markers.add(new Marker("plane", p.to() + 1, TOP, p.z() + 0.5, yaw));
            } else {
                markers.add(new Marker("plane", p.x() + 0.5, KILL[i], p.from(), yaw));
                markers.add(new Marker("plane", p.x() + 0.5, TOP, p.to() + 1, yaw));
            }
        }
        markers.add(marker("kill", -44, KILL[0], -72, 0.0f));
        for (int i = 1; i < KILL.length; i++) {
            Plane p = PLANES[i - 1];
            markers.add(marker("kill", p.x(), KILL[i], p.z(), 0.0f));
        }
    }

    /** Floor whose surface a player stands on at {@code feet}. */
    private static void deck(Voxels v, int x0, int z0, int x1, int z1, int feet) {
        v.fill(x0, feet - 1, z0, x1, feet - 1, z1, DECK);
    }

    /** One block down in direction {@code travel}: stairs on the first row of the lower floor. */
    private static void step(Voxels v, int x0, int z0, int x1, int z1, int feet, Facing travel) {
        deck(v, x0, z0, x1, z1, feet);
        v.fill(x0, feet, z0, x1, feet, z1, Blocks.stairs(STAIRS, travel.opposite(), false));
    }

    private static Marker marker(String kind, int x, int y, int z, float yaw) {
        return new Marker(kind, x + 0.5, y, z + 0.5, yaw);
    }

    private static float yaw(Facing facing) {
        return (facing.ordinal() * 90 + 180) % 360;
    }
}
