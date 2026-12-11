package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Shooting Range stand-in on a farm, mirrored about the platform axis x = 0 so the left and right firing marks
 * get the same gallery. A 26x4 booth under a striped awning, on a three block ledge, faces north over, by depth
 * from its front fence: animal pens (9-15), a bank walk, an irrigation channel (18-22) running out of a barred
 * culvert at each end, two crop terraces at +3 and +6 (22-34) on stone walls with flowered lips, and open sky for
 * the flyers (36-50) over a yard of irrigated fields, pumpkins and two wells, closed by a red barn with a hayloft
 * balcony, two silos and wooded rock walls.
 * Apple trees, two blossom arches and two windmills cut single sightlines.
 *
 * <p>Markers: {@code spawn} are the twelve firing marks, listed from the axis outwards so that a small party
 * stands mirrored in the middle. A spot's depth and height tell which animals or monsters belong there:
 * {@code target} is a pen spot, {@code rail_start} and {@code rail_end} pair up by order (swim, walk and fly
 * paths), {@code golden} is the middle of a straight run along its yaw, {@code pickup} is a lit power-up pad on
 * the deck.
 */
public final class ShootingRangeFarm {

    public static final String ID = "shooting_range";
    public static final String TEMPLATE = "shooting_range_arena";

    /** Walking level of the field; the floor is the block below. */
    static final int GROUND = 64;
    /** Walking level of the firing deck: low enough that the pens stay in sight a step behind the fence. */
    static final int DECK = GROUND + 3;
    /** Walking levels of the two crop terraces beyond the channel. */
    static final int TERRACE = GROUND + 3;
    static final int UPPER_TERRACE = GROUND + 6;
    /** Top of the rock walls down the valley sides. */
    private static final int CLIFF = GROUND + 12;
    /** Deck cells: 26 wide around x = 0 and four deep behind the front fence. Depth into the field is -z. */
    static final int LEFT = -13;
    static final int RIGHT = 12;
    static final int BACK = 3;

    /** Close enough to the fence for a downward shot at the pens to clear it. */
    private static final double MARK_Z = 0.2;
    /** Power-up pads of the left half, each between two marks: no mark is much more than three blocks from one. */
    private static final int[] PICKUPS = {-9, -3};
    /** Left edge of the barn roof, one entry per block of height: steep below, flat towards the ridge. */
    private static final int[] GAMBREL = {-11, -11, -10, -10, -9, -7, -4, -1};
    /** Hills of the left half as x, z, radius, summit; the right half mirrors them. */
    private static final int[][] HILLS = {
            {-36, 12, 13, 75}, {-37, -8, 13, 78}, {-36, -28, 13, 81}, {-35, -46, 14, 85},
            {-31, -66, 17, 90}, {-15, -76, 15, 89}, {-1, -78, 15, 86}, {-19, 20, 12, 76}, {-4, 21, 12, 74}};
    /** Trees of the left half on the hills as x, z: dark oak giants (north-west trunk block), oaks, spruces. */
    private static final int[][] GIANTS = {{-32, -41}, {-27, -69}};
    private static final int[][] OAKS = {{-29, 8}, {-31, -12}, {-29, -27}, {-29, -55}, {-13, -68}, {-19, 14},
            {-6, 13}};
    private static final int[][] SPRUCES = {{-34, 1}, {-33, -20}, {-34, -33}, {-33, -51}, {-31, -61}, {-21, -66},
            {-6, -71}, {-26, 13}, {-12, 15}};
    private static final String OAK_LEAVES = "oak_leaves[persistent=true]";
    private static final String SPRUCE_LEAVES = "spruce_leaves[persistent=true]";
    private static final String GIANT_LEAVES = "dark_oak_leaves[persistent=true]";
    private static final String AZALEA_LEAVES = "azalea_leaves[persistent=true]";
    private static final String HAY = "hay_block[axis=x]";

    private ShootingRangeFarm() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-36, GROUND - 4, -74, 35, GROUND + 36, 16);
        land(v);
        field(v);
        channel(v);
        terraces(v);
        hills(v);
        culverts(v);
        booth(v);
        orchard(v);
        arches(v);
        windmills(v);
        barnyard(v);
        barn(v);
        silo(v, -16);
        silo(v, mirror(-16));
        texture(v);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.0, DECK, 1.5, 180.0f, 0.0f,
                -23, GROUND - 4, -52, 22, GROUND + 20, BACK);
        return new GreyboxMap(ID, "Shooting Range", arena, v, markers());
    }

    /** Block row covering the depths {@code depth} to {@code depth + 1} in front of the deck. */
    private static int row(int depth) {
        return -depth - 1;
    }

    /** Block column on the other side of the platform axis. */
    private static int mirror(int x) {
        return -1 - x;
    }

    /** The column's twin on the left half. */
    private static int side(int x) {
        return Math.min(x, mirror(x));
    }

    private static void pair(Voxels v, int x, int y, int z, String block) {
        pairFill(v, x, y, z, x, y, z, block);
    }

    private static void pairFill(Voxels v, int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        v.fill(x0, y0, z0, x1, y1, z1, block);
        v.fill(mirror(x0), y0, z0, mirror(x1), y1, z1, block);
    }

    private static void land(Voxels v) {
        int west = v.minX();
        int east = v.maxX();
        // the ledge under and behind the deck, faced with stone towards the field
        v.fill(west, GROUND - 3, -1, east, DECK - 2, v.maxZ(), "dirt");
        v.fill(west, DECK - 1, -1, east, DECK - 1, v.maxZ(), "grass_block");
        v.fill(west, GROUND - 3, -1, east, DECK - 2, -1, "stone_bricks");
        v.fill(west, GROUND, -1, east, GROUND, -1, "mossy_stone_bricks");
        // a mossy lip, so the face shows no dirt under its edge
        v.fill(west, DECK - 1, -1, east, DECK - 1, -1, "moss_block");
        // field and both banks of the channel
        v.fill(west, GROUND - 3, row(21), east, GROUND - 2, -2, "dirt");
        v.fill(west, GROUND - 1, row(21), east, GROUND - 1, -2, "grass_block");
        v.fill(west, GROUND - 3, row(27), east, TERRACE - 2, row(22), "dirt");
        v.fill(west, TERRACE - 1, row(27), east, TERRACE - 1, row(22), "grass_block");
        v.fill(west, TERRACE - 2, row(33), east, UPPER_TERRACE - 2, row(28), "dirt");
        v.fill(west, UPPER_TERRACE - 1, row(33), east, UPPER_TERRACE - 1, row(28), "grass_block");
        // barnyard, level with the upper terrace
        v.fill(west, UPPER_TERRACE - 3, v.minZ(), east, UPPER_TERRACE - 2, row(34), "dirt");
        v.fill(west, UPPER_TERRACE - 1, v.minZ(), east, UPPER_TERRACE - 1, row(34), "grass_block");
    }

    private static void field(Voxels v) {
        // paths: down the middle to the footbridge, between the pens and along the bank
        v.fill(-2, GROUND - 1, row(16), 1, GROUND - 1, -2, "dirt_path");
        pairFill(v, -12, GROUND - 1, row(14), -12, GROUND - 1, row(9), "dirt_path");
        v.fill(v.minX(), GROUND - 1, row(16), v.maxX(), GROUND - 1, row(16), "dirt_path");
        plot(v, GROUND, -22, -3, row(15), row(15), "wheat[age=7]");
        pen(v, -22, -13);
        pen(v, -11, -3);
        // kitchen plots below the deck, the field fence and its hay
        plot(v, GROUND, -19, -14, row(7), row(4), "wheat[age=7]");
        plot(v, GROUND, -10, -5, row(7), row(4), "carrots[age=7]");
        pairFill(v, -25, GROUND, row(15), -25, GROUND, row(1), "oak_fence");
        for (int depth : new int[]{3, 12}) {
            pairFill(v, -24, GROUND, row(depth + 1), -23, GROUND, row(depth), HAY);
            pair(v, -24, GROUND + 1, row(depth), HAY);
        }
        // a flower bed along the foot of the ledge
        for (int x = -24; x <= -3; x++) {
            pair(v, x, GROUND, row(1), Math.floorMod(x, 4) == 0 ? "cornflower" : "poppy");
        }
        // a scarecrow beside each wheat plot, wide of every line of fire
        pair(v, -21, GROUND, row(6), "oak_fence");
        pair(v, -21, GROUND + 1, row(6), "hay_block");
        pair(v, -21, GROUND + 2, row(6), "carved_pumpkin[facing=south]");
    }

    /** Crops at walking level {@code y} on farmland, on both sides of the axis. */
    private static void plot(Voxels v, int y, int x0, int x1, int z0, int z1, String crop) {
        pairFill(v, x0, y - 1, z0, x1, y - 1, z1, "farmland[moisture=7]");
        pairFill(v, x0, y, z0, x1, y, z1, crop);
    }

    /** A fenced pen with a straw bed; nothing inside is raised, so no animal can climb out. */
    private static void pen(Voxels v, int x0, int x1) {
        int front = row(9);
        int rear = row(14);
        pairFill(v, x0, GROUND - 1, rear, x1, GROUND - 1, front, "coarse_dirt");
        pairFill(v, x0 + 1, GROUND - 1, front - 2, x1 - 1, GROUND - 1, front - 2, HAY);
        pairFill(v, x0, GROUND, front, x1, GROUND, front, "oak_fence");
        pairFill(v, x0, GROUND, rear, x1, GROUND, rear, "oak_fence");
        pairFill(v, x0, GROUND, rear, x0, GROUND, front, "oak_fence");
        pairFill(v, x1, GROUND, rear, x1, GROUND, front, "oak_fence");
    }

    private static void channel(Voxels v) {
        // water two deep on a clay bed, closed off at both ends under the hills
        v.fill(-31, GROUND - 3, row(21), 30, GROUND - 3, row(18), "clay");
        v.fill(-31, GROUND - 2, row(21), 30, GROUND - 1, row(18), "water");
        v.fill(v.minX(), GROUND - 1, row(17), v.maxX(), GROUND - 1, row(17), "stone_bricks");
        // footbridge on the axis, a post at each corner
        v.fill(-2, GROUND - 1, row(21), 1, GROUND - 1, row(18), Blocks.slab("spruce_slab", true));
        pair(v, -2, GROUND, row(18), "spruce_fence");
        pair(v, -2, GROUND, row(21), "spruce_fence");
        // a ladder up the terrace wall gives the bridge somewhere to go
        v.fill(-1, GROUND, row(21), 0, TERRACE - 1, row(21), Blocks.ladder(Facing.SOUTH));
    }

    private static void terraces(Voxels v) {
        retainingWall(v, row(22), GROUND - 3, GROUND, TERRACE - 1);
        retainingWall(v, row(28), TERRACE - 1, TERRACE, UPPER_TERRACE - 1);
        // a walkway along the front of each terrace, crops behind it
        v.fill(v.minX(), TERRACE - 1, row(25), v.maxX(), TERRACE - 1, row(23), "dirt_path");
        v.fill(v.minX(), UPPER_TERRACE - 1, row(31), v.maxX(), UPPER_TERRACE - 1, row(29), "dirt_path");
        for (int depth = 26; depth <= 27; depth++) {
            v.fill(v.minX(), TERRACE - 1, row(depth), v.maxX(), TERRACE - 1, row(depth), "farmland[moisture=7]");
            v.fill(v.minX(), TERRACE, row(depth), v.maxX(), TERRACE, row(depth),
                    depth == 26 ? "wheat[age=7]" : "carrots[age=7]");
        }
        v.fill(-2, UPPER_TERRACE - 1, row(48), 1, UPPER_TERRACE - 1, row(32), "dirt_path");
        // sloped buttresses stand out under the pilasters of the upper wall
        for (int x = -1; x >= v.minX(); x -= 6) {
            pairFill(v, x, TERRACE - 1, row(27), x, TERRACE, row(27), "stone_bricks");
            pair(v, x, TERRACE + 1, row(27), Blocks.stairs("stone_brick_stairs", Facing.NORTH, false));
        }
        // flowers in clumps along both lips; the hills clear whatever they cover
        for (int x = v.minX(); x < 0; x++) {
            int fromAxis = mirror(x);
            if (Math.floorMod(fromAxis, 8) < 5) {
                pair(v, x, TERRACE, row(22), "poppy");
            }
            if (Math.floorMod(fromAxis + 3, 7) < 4) {
                pair(v, x, UPPER_TERRACE, row(28), "pink_petals[facing=north,flower_amount=4]");
            }
        }
    }

    /**
     * Stone face with a mossy course where it leaves the water or the terrace below, a paler coping under a mossy
     * lip and a pilaster every six.
     */
    private static void retainingWall(Voxels v, int z, int fromY, int footY, int toY) {
        v.fill(v.minX(), fromY, z, v.maxX(), toY - 1, z, "stone_bricks");
        v.fill(v.minX(), footY, z, v.maxX(), footY, z, "mossy_stone_bricks");
        v.fill(v.minX(), toY - 1, z, v.maxX(), toY - 1, z, "andesite");
        for (int x = -1; x >= v.minX(); x -= 6) {
            pairFill(v, x, fromY, z, x, toY - 1, z, "tuff_bricks");
        }
        v.fill(v.minX(), toY, z, v.maxX(), toY, z, "moss_block");
    }

    /** The channel runs into the rock under a stone lintel, barred where the cliff starts. */
    private static void culverts(Voxels v) {
        int x = -26;
        pairFill(v, x, GROUND - 2, row(21), x, GROUND - 1, row(18), "iron_bars");
        pairFill(v, x, GROUND, row(22), x, GROUND, row(17), "stone_bricks");
    }

    /**
     * Firing booth: boards under the marks, a lit pad per power-up and a striped awning on corner posts over a
     * plank back wall. All of it overhead stays above the steepest line of fire.
     */
    private static void booth(Voxels v) {
        int floor = DECK - 1;
        v.fill(LEFT - 1, floor, -1, RIGHT + 1, floor, BACK + 1, "spruce_planks");
        v.fill(LEFT - 1, floor, -1, RIGHT + 1, floor, -1, Blocks.axis("stripped_spruce_log", 'x'));
        for (int x = 1; x <= RIGHT; x += 2) {
            pairFill(v, -x - 1, floor, 0, -x, floor, 0, x % 4 == 1 ? "yellow_concrete" : "white_concrete");
        }
        for (int x : PICKUPS) {
            pairFill(v, x - 1, floor, 2, x, floor, 2, "sea_lantern");
        }
        // waist high fence in front, a plank wall on posts behind, invisible walls at the open sides
        v.fill(LEFT, DECK, -1, RIGHT, DECK, -1, "oak_fence");
        v.fill(LEFT, DECK, BACK + 1, RIGHT, DECK + 4, BACK + 1, "spruce_planks");
        // dark wainscot, a shadow course under the top beam and railed windows onto the yard behind
        v.fill(LEFT, DECK, BACK + 1, RIGHT, DECK, BACK + 1, "dark_oak_planks");
        v.fill(LEFT, DECK + 3, BACK + 1, RIGHT, DECK + 3, BACK + 1,
                Blocks.stairs("spruce_stairs", Facing.SOUTH, true));
        v.fill(LEFT, DECK + 4, BACK + 1, RIGHT, DECK + 4, BACK + 1, Blocks.axis("stripped_spruce_log", 'x'));
        for (int x : new int[]{-12, -6}) {
            pairFill(v, x, DECK + 1, BACK + 1, x + 2, DECK + 1, BACK + 1, "spruce_fence");
            pairFill(v, x, DECK + 2, BACK + 1, x + 2, DECK + 2, BACK + 1, Voxels.AIR);
        }
        // dark posts frame the boards, a practice board hangs between the middle two
        for (int x : new int[]{LEFT - 1, -8, -2}) {
            pairFill(v, x, DECK, BACK + 1, x, DECK + 4, BACK + 1, "stripped_dark_oak_log");
        }
        v.fill(-1, DECK + 1, BACK + 1, 0, DECK + 2, BACK + 1, "target");
        for (int x : new int[]{-11, -5}) {
            pair(v, x, DECK + 4, BACK, Blocks.hanging("lantern"));
        }
        pairFill(v, LEFT - 1, DECK, -1, LEFT - 1, DECK + 2, -1, "stripped_spruce_log");
        pairFill(v, LEFT - 1, DECK, 0, LEFT - 1, DECK + 2, BACK, "barrier");
        v.fill(LEFT - 1, DECK + 3, -1, RIGHT + 1, DECK + 3, -1, Blocks.axis("stripped_spruce_log", 'x'));
        // red and white awning, two blocks a stripe, scalloped along the front
        for (int x = LEFT - 1; x < 0; x++) {
            int fromAxis = mirror(x);
            String cloth = fromAxis / 2 % 2 == 0 ? "red_wool" : "white_wool";
            pairFill(v, x, DECK + 4, -2, x, DECK + 4, 1, cloth);
            pairFill(v, x, DECK + 5, 2, x, DECK + 5, BACK + 2, cloth);
            if (fromAxis % 2 == 0) {
                pair(v, x, DECK + 3, -2, cloth);
            }
        }
        v.fill(-2, DECK + 5, 1, 1, DECK + 5, 1, "target");
        v.fill(-1, DECK + 6, 1, 0, DECK + 6, 1, "target");
        for (int x : PICKUPS) {
            pair(v, x, DECK + 3, 1, Blocks.hanging("lantern"));
        }
        // yard behind the booth
        pairFill(v, -12, DECK, 8, -10, DECK, 9, HAY);
        pairFill(v, -11, DECK + 1, 8, -11, DECK + 1, 9, "hay_block[axis=z]");
        pairFill(v, -23, DECK, 7, -3, DECK, 7, "oak_fence");
    }

    /**
     * Apple trees stand on the lip of the lower terrace, well in front of what they hide, so each mark loses a
     * different stretch of the paths behind them.
     */
    private static void orchard(Voxels v) {
        int lip = row(22);
        pairFill(v, -11, TERRACE, lip, -11, TERRACE + 2, lip, "oak_log");
        crown(v, -11, TERRACE + 3, lip, OAK_LEAVES, 1, 1, 0);
        // framing trees past the end of the walkways
        pairFill(v, -24, TERRACE - 1, row(26), -24, TERRACE + 3, row(26), "oak_log");
        crown(v, -24, TERRACE + 3, row(26), OAK_LEAVES, 2, 2, 1);
    }

    /** Leaf layers from {@code y} upwards with the given radii, corners cut, trunk kept. */
    private static void crown(Voxels v, int x, int y, int z, String leaves, int... radii) {
        for (int layer = 0; layer < radii.length; layer++) {
            int r = radii[layer];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = r > 0 && Math.abs(dx) == r && Math.abs(dz) == r;
                    if (!corner && v.isAir(x + dx, y + layer, z + dz)) {
                        pair(v, x + dx, y + layer, z + dz, leaves);
                    }
                }
            }
        }
    }

    /**
     * A blossom arch over the outer end of each lower walkway: thin posts the walkers flick behind, so no mark
     * loses them for long, and a rounded crown above every line to them.
     */
    private static void arches(Voxels v) {
        int z = row(22);
        int crown = TERRACE + 6;
        String blossom = "cherry_leaves[persistent=true]";
        pairFill(v, -22, TERRACE, z, -22, crown - 2, z, "birch_fence");
        pairFill(v, -17, TERRACE, z, -17, crown - 2, z, "birch_fence");
        pairFill(v, -22, crown - 1, z, -21, crown - 1, z, blossom);
        pairFill(v, -18, crown - 1, z, -17, crown - 1, z, blossom);
        pairFill(v, -21, crown, z, -18, crown, z, blossom);
    }

    /** Two towers behind the upper terrace, each with four still sails facing the deck. */
    private static void windmills(Voxels v) {
        int cx = -20;
        int cz = row(35);
        int hub = UPPER_TERRACE + 7;
        int face = cz + 4;
        for (int x : new int[]{cx, mirror(cx)}) {
            v.cylinder(x, UPPER_TERRACE, UPPER_TERRACE + 2, cz, 2, "cobblestone");
            v.cylinder(x, UPPER_TERRACE + 3, UPPER_TERRACE + 9, cz, 2, "oak_planks");
            for (int[] post : new int[][]{{-1, -2}, {1, -2}, {-1, 2}, {1, 2}}) {
                v.fill(x + post[0], UPPER_TERRACE + 3, cz + post[1], x + post[0], UPPER_TERRACE + 9, cz + post[1],
                        "stripped_spruce_log");
            }
            v.disc(x, UPPER_TERRACE + 10, cz, 2, "dark_oak_planks");
            v.disc(x, UPPER_TERRACE + 11, cz, 1, "dark_oak_planks");
            v.set(x, UPPER_TERRACE + 12, cz, "dark_oak_planks");
        }
        pairFill(v, cx, hub, cz + 3, cx, hub, face, Blocks.axis("spruce_log", 'z'));
        // upright wheel: a spar to each side with two rows of cloth behind it
        for (int k = 1; k <= 6; k++) {
            pair(v, cx, hub + k, face, "spruce_planks");
            pair(v, cx + k, hub, face, "spruce_planks");
            pair(v, cx, hub - k, face, "spruce_planks");
            pair(v, cx - k, hub, face, "spruce_planks");
            if (k > 1) {
                pairFill(v, cx + 1, hub + k, face, cx + 2, hub + k, face, "white_wool");
                pairFill(v, cx + k, hub - 2, face, cx + k, hub - 1, face, "white_wool");
                pairFill(v, cx - 2, hub - k, face, cx - 1, hub - k, face, "white_wool");
                pairFill(v, cx - k, hub + 1, face, cx - k, hub + 2, face, "white_wool");
            }
        }
    }

    /**
     * The yard before the barn. Under the flyers nothing stands taller than two blocks, so every line of fire
     * passes over it; the covered wells stand by the hills, wide of all of them.
     */
    private static void barnyard(Voxels v) {
        int floor = UPPER_TERRACE - 1;
        int yard = UPPER_TERRACE;
        v.fill(-6, floor, row(50), 5, floor, row(47), "cobblestone");
        // a field each side of the path: bands of wheat and carrots either side of an irrigation ditch
        for (int depth = 36; depth <= 45; depth += 2) {
            String crop = depth % 4 == 0 ? "wheat[age=7]" : "carrots[age=7]";
            plot(v, yard, -10, -8, row(depth + 1), row(depth), crop);
            plot(v, yard, -6, -4, row(depth + 1), row(depth), crop);
        }
        pairFill(v, -7, floor, row(45), -7, floor, row(36), "water");
        // a pumpkin patch on each side
        pairFill(v, -16, floor, row(45), -12, floor, row(41), "coarse_dirt");
        for (int x = -16; x <= -12; x += 2) {
            for (int depth = 41; depth <= 45; depth += 2) {
                pair(v, x, yard, row(depth), "pumpkin");
            }
        }
        wells(v);
        // hay at the foot of the windmill, barrels against the barn
        pairFill(v, -17, yard, row(39), -14, yard, row(38), HAY);
        pairFill(v, -16, yard + 1, row(39), -15, yard + 1, row(38), HAY);
        pairFill(v, -12, yard, row(54), -11, yard, row(52), "barrel[facing=up]");
        pair(v, -11, yard + 1, row(53), "barrel[facing=up]");
    }

    /** A covered well on each side: a cobblestone head around the water, four posts and a stepped roof. */
    private static void wells(Voxels v) {
        int x = -22;
        int z = row(44);
        int yard = UPPER_TERRACE;
        pairFill(v, x - 1, yard - 1, z - 1, x + 1, yard, z + 1, "cobblestone");
        pair(v, x, yard - 1, z, "water");
        pair(v, x, yard, z, Voxels.AIR);
        for (int post : new int[]{x - 1, x + 1}) {
            pairFill(v, post, yard + 1, z - 1, post, yard + 2, z - 1, "spruce_fence");
            pairFill(v, post, yard + 1, z + 1, post, yard + 2, z + 1, "spruce_fence");
        }
        pairFill(v, x - 1, yard + 3, z - 1, x + 1, yard + 3, z + 1, Blocks.slab("dark_oak_slab", false));
        pair(v, x, yard + 3, z, "dark_oak_planks");
        pair(v, x, yard + 4, z, Blocks.slab("dark_oak_slab", false));
    }

    /** Red gambrel barn on the axis, its hayloft open onto the balcony the far targets use. */
    private static void barn(Voxels v) {
        int front = row(51);
        int rear = front - 9;
        int floor = UPPER_TERRACE;
        int eaves = floor + 9;
        v.shell(-10, floor, rear, 9, eaves - 1, front, "mangrove_planks");
        v.shell(-10, floor, rear, 9, floor, front, "cobblestone");
        pairFill(v, -10, floor + 1, front, -10, eaves - 1, front, "smooth_quartz");
        v.fill(-10, eaves - 1, front, 9, eaves - 1, front, "smooth_quartz");
        for (int i = 0; i < GAMBREL.length; i++) {
            int y = eaves + i;
            int edge = GAMBREL[i];
            boolean ridge = i == GAMBREL.length - 1;
            int inner = ridge ? -1 : Math.max(edge, GAMBREL[i + 1] - 1);
            pairFill(v, edge, y, rear - 1, inner, y, front, "dark_oak_planks");
            for (int z = front - 1; z > rear - 1; z -= 3) {
                pairFill(v, edge, y, z, inner, y, z, "stripped_dark_oak_wood");
            }
            pairFill(v, edge, y, front + 1, inner, y, front + 1, "smooth_quartz");
            // where the roof steps in, a stair rounds the outline off
            if (i == 0 || GAMBREL[i - 1] < edge) {
                for (Facing up : new Facing[]{Facing.EAST, Facing.WEST}) {
                    int x = up == Facing.EAST ? edge : mirror(edge);
                    v.fill(x, y, rear - 1, x, y, front, Blocks.stairs("dark_oak_stairs", up, false));
                    v.set(x, y, front + 1, Blocks.stairs("smooth_quartz_stairs", up, false));
                }
            }
            if (inner < -1) {
                v.fill(inner + 1, y, front, mirror(inner + 1), y, front, "mangrove_planks");
                v.fill(inner + 1, y, rear, mirror(inner + 1), y, rear, "mangrove_planks");
            }
        }
        // round gable window
        v.fill(-2, eaves + 1, front, 1, eaves + 3, front, "smooth_quartz");
        v.fill(-1, eaves + 2, front, 0, eaves + 2, front, "tinted_glass");
        // a white cupola on the ridge
        int ridge = eaves + GAMBREL.length;
        v.fill(-1, ridge, front - 5, 0, ridge + 1, front - 4, "smooth_quartz");
        v.fill(-1, ridge + 1, front - 4, 0, ridge + 1, front - 4, "tinted_glass");
        v.fill(-1, ridge + 2, front - 5, 0, ridge + 2, front - 4, "dark_oak_planks");
        v.fill(-1, ridge + 3, front - 5, 0, ridge + 3, front - 4, Blocks.slab("dark_oak_slab", false));
        // hayloft: a white framed opening with bales behind it
        v.fill(-5, floor + 2, front, 4, floor + 6, front, "smooth_quartz");
        v.clear(-4, floor + 2, front, 3, floor + 5, front);
        v.fill(-4, floor + 2, front - 1, 3, floor + 3, front - 1, HAY);
        v.fill(-4, floor + 4, front - 1, 3, floor + 5, front - 1, "dark_oak_planks");
        pairFill(v, -8, floor + 4, front, -7, floor + 5, front, "tinted_glass");
        pairFill(v, -8, floor + 6, front, -7, floor + 6, front, "smooth_quartz");
        pairFill(v, -8, floor + 3, front + 1, -7, floor + 3, front + 1, Blocks.slab("smooth_quartz_slab", true));
        for (int x : new int[]{-9, -6}) {
            pairFill(v, x, floor + 4, front + 1, x, floor + 5, front + 1,
                    "spruce_trapdoor[facing=south,half=bottom,open=true]");
        }
        // balcony
        v.fill(-9, floor + 1, front + 1, 8, floor + 1, front + 2, "spruce_planks");
        v.fill(-9, floor + 2, front + 2, 8, floor + 2, front + 2, "spruce_fence");
        pair(v, -9, floor, front + 2, "spruce_fence");
        pair(v, -4, floor, front + 2, "spruce_fence");
        // board and batten
        v.retexture("mangrove_planks", (x, y, z) -> Math.floorMod(x == -10 || x == 9 ? z : side(x), 3) == 0
                ? "stripped_mangrove_log" : "mangrove_planks");
        // bales stacked beside the balcony
        pairFill(v, -13, floor, front + 3, -11, floor, front + 2, HAY);
        pairFill(v, -12, floor + 1, front + 2, -11, floor + 1, front + 2, HAY);
    }

    private static void silo(Voxels v, int cx) {
        int cz = row(56);
        int top = UPPER_TERRACE + 14;
        v.cylinder(cx, UPPER_TERRACE, top, cz, 3, "smooth_stone");
        for (int y = UPPER_TERRACE + 4; y <= top; y += 5) {
            v.cylinder(cx, y, y, cz, 3, "stone_bricks");
        }
        v.disc(cx, top + 1, cz, 3, "waxed_oxidized_copper");
        v.disc(cx, top + 2, cz, 2, "waxed_oxidized_copper");
        v.disc(cx, top + 3, cz, 1, "waxed_oxidized_copper");
        v.set(cx, top + 4, cz, "lightning_rod");
        v.fill(cx, UPPER_TERRACE, cz + 4, cx, top, cz + 4, Blocks.ladder(Facing.SOUTH));
    }

    /**
     * Wooded ridge down both sides, behind the barn and behind the players, so the view never ends in void. Faces
     * three or more blocks high are bare rock in level beds; lower steps stay green.
     */
    private static void hills(Voxels v) {
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                int base = floorBlock(z);
                int top = height(x, z);
                // a shell down to the lowest neighbour; solid to the ground on the rim of the box
                boolean rim = x == v.minX() || x == v.maxX() || z == v.minZ() || z == v.maxZ();
                int low = rim ? base : Math.min(Math.min(height(x - 1, z), height(x + 1, z)),
                        Math.min(height(x, z - 1), height(x, z + 1)));
                int shell = Math.max(base + 1, Math.min(top, low + 1));
                boolean cliff = top - low >= 3;
                for (int y = shell; y <= top; y++) {
                    // a grass block on an open edge would show its dirt side and stripe the slope brown
                    String turf = y == top && top <= low ? "grass_block" : undergrowth(x, y, z);
                    v.set(x, y, z, y < top && cliff ? "stone" : turf);
                }
                if (top > base) {
                    bury(v, x, base, shell, z);
                }
            }
        }
        mossCurtains(v);
        for (int[] spot : GIANTS) {
            giant(v, spot[0], height(spot[0], spot[1]) + 1, spot[1]);
        }
        for (int[] spot : OAKS) {
            int y = height(spot[0], spot[1]) + 1;
            tree(v, spot[0], y, spot[1], "oak_log", 5, OAK_LEAVES, 3, 2, 3, 3, 2, 1);
        }
        for (int[] spot : SPRUCES) {
            int y = height(spot[0], spot[1]) + 1;
            tree(v, spot[0], y, spot[1], "spruce_log", 8, SPRUCE_LEAVES, 2, 3, 2, 3, 2, 2, 1, 1, 0);
        }
    }

    /** Moss with clumps of azalea in it, for every green face of the hills. */
    private static String undergrowth(int x, int y, int z) {
        return Texture.mix(side(x), y, z, 3, "moss_block", "moss_block", AZALEA_LEAVES);
    }

    /**
     * Moss hangs from the grass down the rock walls that face the field, in rounded curtains, and vines trail on
     * below them, so no curtain ends in a hard edge.
     */
    private static void mossCurtains(Voxels v) {
        for (int z = -65; z <= 11; z++) {
            for (int x = v.minX(); x < -1; x++) {
                int top = height(x, z);
                int foot = height(x + 1, z);
                // the noise drifts slowly along the wall, so neighbouring columns hang to similar depths
                int length = (int) (Texture.noise(x, 0, z, 5) * 11) - 4;
                for (int y = top - 1; top - foot >= 3 && y > Math.max(foot, top - 1 - length); y--) {
                    pair(v, x, y, z, undergrowth(x, y, z));
                }
                int trail = (int) (Texture.noise(x, 7, z, 2) * 8) - 2;
                // never right on the ground, where a path or a crop may lie
                int lowest = Math.max(foot + 1, top - 1 - Math.max(length, 0) - trail);
                for (int y = top - 1; top - foot >= 3 && y > lowest; y--) {
                    if (v.isAir(x + 1, y, z)) {
                        v.set(x + 1, y, z, "vine[west=true]");
                        v.set(mirror(x + 1), y, z, "vine[east=true]");
                    }
                }
            }
        }
    }

    /** A trunk and a round crown, one disc per layer from {@code crownAt} blocks above the foot. */
    private static void tree(Voxels v, int x, int y, int z, String log, int trunk, String leaves, int crownAt,
                             int... radii) {
        pairFill(v, x, y, z, x, y + trunk - 1, z, log);
        for (int layer = 0; layer < radii.length; layer++) {
            leafDisc(v, 2 * x + 1, y + crownAt + layer, 2 * z + 1, radii[layer], leaves);
        }
    }

    /** Dark oak with a 2x2 trunk, a few limbs and a wide flat crown. */
    private static void giant(Voxels v, int x, int y, int z) {
        pairFill(v, x, y, z, x + 1, y + 8, z + 1, "dark_oak_log");
        pairFill(v, x - 1, y + 6, z, x - 2, y + 6, z, Blocks.axis("dark_oak_log", 'x'));
        pairFill(v, x + 2, y + 7, z + 1, x + 3, y + 7, z + 1, Blocks.axis("dark_oak_log", 'x'));
        pairFill(v, x, y + 5, z - 1, x, y + 5, z - 2, Blocks.axis("dark_oak_log", 'z'));
        int[] radii = {3, 5, 6, 6, 5, 3};
        for (int layer = 0; layer < radii.length; layer++) {
            leafDisc(v, 2 * x + 2, y + 7 + layer, 2 * z + 2, radii[layer], GIANT_LEAVES);
        }
    }

    /**
     * Round layer of leaves around a centre given in doubled coordinates, so it can sit on a block ({@code odd})
     * or on the corner between four ({@code even}). Keeps what is already there and stops at the box.
     */
    private static void leafDisc(Voxels v, int cx2, int y, int cz2, int r, String leaves) {
        int limit = 4 * (r * r + r) + 1;
        for (int x = Math.floorDiv(cx2, 2) - r - 1; x <= Math.floorDiv(cx2, 2) + r; x++) {
            for (int z = Math.floorDiv(cz2, 2) - r - 1; z <= Math.floorDiv(cz2, 2) + r; z++) {
                int dx = 2 * x + 1 - cx2;
                int dz = 2 * z + 1 - cz2;
                if (dx * dx + dz * dz <= limit && v.contains(x, y, z) && v.isAir(x, y, z)) {
                    pair(v, x, y, z, leaves);
                }
            }
        }
    }

    /** Nothing farmed stays under a hill: buried crops, farmland and paths would pop on a block update. */
    private static void bury(Voxels v, int x, int base, int shell, int z) {
        String ground = v.get(x, base, z);
        if (ground.contains("farmland") || ground.contains("dirt_path")) {
            v.set(x, base, z, "dirt");
        }
        for (int y = base + 1; y < shell; y++) {
            v.set(x, y, z, Voxels.AIR);
        }
    }

    /** Top block of the flat land at this depth. */
    private static int floorBlock(int z) {
        if (z >= -1) {
            return DECK - 1;
        }
        if (z >= row(21)) {
            return GROUND - 1;
        }
        return z >= row(27) ? TERRACE - 1 : UPPER_TERRACE - 1;
    }

    private static int height(int x, int z) {
        int side = side(x);
        int base = floorBlock(z);
        // blocks into the hill country, past the field's sides, the barn or the yard behind the deck
        int into = Math.max(-25 - side, Math.max(-62 - z, z - 10));
        if (into <= 0) {
            return base;
        }
        int top = side <= -31 || z <= -67 || z >= 13 ? base + 4 : base;
        for (int[] hill : HILLS) {
            int dx = side - hill[0];
            int dz = z - hill[1];
            int far = dx * dx + dz * dz;
            int reach = hill[2] * hill[2];
            if (far < reach) {
                top = Math.max(top, hill[3] - (hill[3] - base) * far / reach);
            }
        }
        // climb at most two up for every block in, so no hill starts as a cliff
        top = Math.min(top, base + 2 * into);
        // except down the valley sides: a rock wall whose foot swings in and out, straight over the channel
        int wall = -25 - side - Math.abs(Math.floorMod(z + 2, 12) - 6) / 3;
        if (wall > 0 && z > -66 && z < 12) {
            top = Math.max(top, Math.min(base + 6 * wall, CLIFF));
        }
        return top;
    }

    /**
     * Breaks the wide surfaces into patches of near equal tones. Patches are read on the left half, so the two
     * halves of the gallery stay mirror images.
     */
    private static void texture(Voxels v) {
        // darker at the foot of the rock walls, lighter towards their tops; first, as later mixes lay stone too
        v.retexture("stone", (x, y, z) -> Texture.mix(side(x), y, z, 3, "andesite", "cobblestone",
                Texture.gradient(side(x), y, z, GROUND, CLIFF, "tuff", "tuff", "andesite")));
        mix(v, "cobblestone", 2, "cobblestone", "cobblestone", "mossy_cobblestone");
        mix(v, "stone_bricks", 3, "stone_bricks", "stone_bricks", "stone_bricks", "cracked_stone_bricks",
                "cobblestone");
        // turf turns to moss in a wavy band along the foot of the hills; the open field stays calm
        v.retexture("grass_block", (x, y, z) ->
                y == floorBlock(z) && side(x) < -23 + 4 * Texture.noise(side(x), 0, z, 5)
                        ? "moss_block" : "grass_block");
        mix(v, "coarse_dirt", 3, "coarse_dirt", "coarse_dirt", "dirt", "packed_mud");
        mix(v, "dirt", 4, "dirt", "dirt", "coarse_dirt");
        mix(v, OAK_LEAVES, 3, OAK_LEAVES, OAK_LEAVES, AZALEA_LEAVES);
        mix(v, GIANT_LEAVES, 4, GIANT_LEAVES, GIANT_LEAVES, AZALEA_LEAVES);
        mix(v, "waxed_oxidized_copper", 2, "waxed_oxidized_copper", "waxed_oxidized_cut_copper");
        // the silos pale towards their caps
        v.retexture("smooth_stone", (x, y, z) -> Texture.gradient(side(x), y, z, UPPER_TERRACE, UPPER_TERRACE + 14,
                "andesite", "andesite", "smooth_stone"));
    }

    private static void mix(Voxels v, String block, int patch, String... blocks) {
        v.retexture(block, (x, y, z) -> Texture.mix(side(x), y, z, patch, blocks));
    }

    private static List<Marker> markers() {
        List<Marker> markers = new ArrayList<>();
        for (int x = 1; x <= RIGHT; x += 2) {
            markers.add(new Marker("spawn", -x, DECK, MARK_Z, 180.0f));
            markers.add(new Marker("spawn", x, DECK, MARK_Z, 180.0f));
        }
        for (double x : new double[]{-19.5, -16.5, -8.0, -5.0}) {
            markers.add(Marker.at("target", x, GROUND, -12.0));
            markers.add(Marker.at("target", -x, GROUND, -12.0));
        }
        // swimmers just under the surface, far enough out to be seen over the pens
        rail(markers, -21.0, GROUND - 0.6, -21.0, -13.0, GROUND - 0.6, -21.0);
        rail(markers, -11.0, GROUND - 0.6, -21.5, -3.5, GROUND - 0.6, -21.5);
        // walkers on the terraces
        rail(markers, -21.0, TERRACE, -25.5, -14.0, TERRACE, -25.5);
        rail(markers, -9.5, TERRACE, -25.5, -3.5, TERRACE, -25.5);
        rail(markers, -21.0, UPPER_TERRACE, -30.5, -4.0, UPPER_TERRACE, -30.5);
        // flyers, and the perches on the balcony rail
        rail(markers, -16.5, GROUND + 10, -38.0, -8.0, GROUND + 10, -42.0);
        rail(markers, -15.0, GROUND + 14, -46.0, -5.0, GROUND + 13, -44.0);
        rail(markers, -8.5, GROUND + 9.5, -49.5, -2.0, GROUND + 9.5, -49.5);
        for (int x : new int[]{-8, 8}) {
            markers.add(new Marker("golden", x, GROUND, -16.5, 90.0f));
        }
        for (int x : new int[]{-8, 8}) {
            markers.add(new Marker("golden", x, UPPER_TERRACE, -31.5, 90.0f));
        }
        for (int x : PICKUPS) {
            markers.add(Marker.at("pickup", x, DECK, 2.5));
            markers.add(Marker.at("pickup", -x, DECK, 2.5));
        }
        return markers;
    }

    /** One path on the left and its mirror image on the right, each facing its far end. */
    private static void rail(List<Marker> markers, double x0, double y0, double z0, double x1, double y1, double z1) {
        for (int side : new int[]{1, -1}) {
            float yaw = (float) Math.toDegrees(Math.atan2(-side * (x1 - x0), z1 - z0));
            markers.add(new Marker("rail_start", side * x0, y0, z0, yaw));
            markers.add(new Marker("rail_end", side * x1, y1, z1, yaw));
        }
    }
}
