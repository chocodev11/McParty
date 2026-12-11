package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Laser Tag stand-in, a modern downtown block: a 44x44 block in three levels, closed in by the ground floors of the
 * buildings round it. A glass tower stands in the middle; its podium terrace (+6) runs out over four glazed
 * skybridges to the roofs of two-storey annexes. Glass pavilions joined by footbridges make one loop over the roofs
 * (+3), and billboard pylons, a street tree and crate stacks break up a dirt plaza so that nobody sees further than the
 * laser reaches. An avenue with a centre line and a crossing runs round the inside of the facades beside a covered
 * arcade one storey high; on every side a lit lobby juts into it and a truck waits in a loading bay. One quadrant is
 * drawn four times. Outside the block a ring road runs between the facades and a second row of buildings: towers to
 * the north and west, mid-rise to the south and east, grey stone with a brick, a terracotta and a sandstone front among
 * them, so the four sides can be told apart while every view ends on a facade. A neon billboard hangs over the yard on
 * every side.
 */
public final class LaserTagYard {

    public static final String ID = "laser_tag";
    public static final String TEMPLATE = "laser_tag_arena";

    /** Walking level of the ground lanes; the floor is the block below. */
    static final int GROUND = 64;
    /** Playable cells run from LOW to HIGH on both axes: 44 blocks. */
    static final int LOW = -22;
    static final int HIGH = 21;
    /** Block rows of the pavilion roofs (walked at +3) and of the terrace and skybridges (walked at +6). */
    private static final int ROOF = GROUND + 2;
    private static final int CATWALK = GROUND + 5;
    /** Top row of the lobbies against the facades: too high to jump onto from anywhere. */
    private static final int WALL_TOP = GROUND + 6;
    /** Ceiling row of the covered walk along the facades, one storey up. */
    private static final int SOFFIT = GROUND + 5;
    /** The arcade's beams and the pilasters under them repeat every BEAM blocks: two wide, then a bay of three. */
    private static final int BEAM = 5;
    /** Top row of the tower's shaft; a narrower crown stands on it. */
    private static final int TOWER_TOP = GROUND + 29;
    /** In one quarter's drawing the avenue takes the rows from LANE to HIGH along its south and east sides. */
    private static final int LANE = 18;
    /** Scenery reaches from -EDGE to EDGE - 1 on both axes. */
    private static final int EDGE = 44;
    /** Rows out from the facade planes: buildings of the block, then pavement, road, pavement and the far row. */
    private static final int ROAD = 11;
    private static final int FAR = 18;

    /** Light stone: paving, kerbs, spandrels and the lightest of the frames. */
    private static final String PAVING = "smooth_stone";
    private static final String PIER = "stone_bricks";
    private static final String BAND = "polished_andesite";
    /** Road paint only. */
    private static final String LINE = "white_concrete";
    private static final String ASPHALT = "gray_concrete";
    private static final String DARK = "polished_deepslate";
    private static final String RED = "red_concrete";
    private static final String GLASS = "gray_stained_glass";
    private static final String SMOKED = "tinted_glass";
    /** Behind glass: a warm lit room, an invisible light in front of it in deep buildings, or a dark room. */
    private static final String INTERIOR = "smooth_sandstone";
    private static final String LIGHT = "light[level=15]";
    private static final String ROOM = "black_concrete";
    private static final String LAMP = "pearlescent_froglight";
    /** The only glowing accent beside the red: the tower crown, billboards, pylons and lobby bands. */
    private static final String NEON = "sea_lantern";
    /** Plain planks where two quarters draw the same cell: the deck pattern would differ between them. */
    private static final String TIMBER = "spruce_planks";
    private static final String LEAVES = "oak_leaves[persistent=true]";
    private static final String HEDGE = "azalea_leaves[persistent=true]";

    /**
     * A facade family: plinth, wall panels mixed in patches, pilasters, the band over the shops, glass, the sill slab,
     * the pilaster spacing, the window width inside a bay and the storey height.
     */
    private record Style(String plinth, String[] panels, String frame, String trim, String glass, String sill, int bay,
                         int pane, int storey) {
    }

    /** Plain stone wall without the tile border of smooth stone, which would draw a grid over a whole face. */
    private static final String[] WALL = {"stone", "stone", "andesite", "cobblestone"};
    private static final String SILL = "smooth_stone_slab";
    /** Stone between brick pilasters under red bands, after the street the arena is modelled on. */
    private static final Style STONE = new Style(BAND, WALL, PIER, RED, GLASS, SILL, 7, 3, 4);
    /** The same stone with wide smoked windows and taller storeys. */
    private static final Style PALE = new Style(BAND, WALL, PIER, RED, SMOKED, SILL, 8, 4, 5);
    /** A warm brick building between the stone ones, under a stone band instead of a red one. */
    private static final Style OFFICE = new Style(BAND, new String[]{"bricks", "bricks", "granite"}, PAVING, PAVING,
            GLASS, SILL, 6, 2, 4);
    /** Terracotta with brick patches, the second warm building. */
    private static final Style TERRA = new Style(BAND, new String[]{"terracotta", "terracotta", "bricks"}, PIER,
            PAVING, GLASS, SILL, 7, 3, 5);
    /** Pale sandstone with smoked glass, the yellow building of the skyline. */
    private static final Style SAND = new Style(BAND, new String[]{"smooth_sandstone", "smooth_sandstone",
            "cut_sandstone"}, "cut_sandstone", RED, SMOKED, "smooth_sandstone_slab", 8, 4, 4);
    /** Curtain wall: dark glass filling every bay between light pilasters. */
    private static final Style CURTAIN = new Style(DARK, new String[]{BAND, "andesite"}, PAVING, RED, GLASS, SILL,
            5, 3, 4);
    /** Stone floor plates with ribbon windows. */
    private static final Style RIBBON = new Style(DARK, WALL, PIER, RED, GLASS, SILL, 10, 8, 4);
    /** Dark slate with lit glass, so the stone fronts have something to stand against. */
    private static final Style GRAPHITE = new Style("deepslate_tiles", new String[]{DARK, DARK, "deepslate_bricks"},
            "smooth_basalt", RED, GLASS, "polished_deepslate_slab", 6, 4, 5);

    private LaserTagYard() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, GROUND - 2, -EDGE, EDGE - 1, GROUND + 40, EDGE - 1);
        streets(v);
        blocks(v);
        v.quarters(-1, -1, LaserTagYard::paving);
        v.quarters(-1, -1, turn -> {
            tower(turn);
            terrace(turn);
            skybridge(turn);
            annex(turn);
            pavilion(turn, 15, 2, 17, 10, true);
            pavilion(turn, 9, 14, 17, 16, true);
            pavilion(turn, 5, 6, 6, 13, false);
            footbridges(turn);
            stairs(turn);
            lobby(turn);
            loadingBay(turn);
            cover(turn);
        });
        v.quarters(-1, -1, turn -> arcade(v, turn));
        v.quarters(-1, -1, turn -> lights(v, turn));
        // in the lane below the tower, looking up it
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 3.5, GROUND, 10.5, 180.0f, -15.0f,
                LOW - 1, GROUND - 2, LOW - 1, HIGH + 1, GROUND + 10, HIGH + 1);
        return new GreyboxMap(ID, "Laser Tag", arena, v, markers(v));
    }

    /** The ground of one quarter, x and z from 0 to HIGH, and the jump pad on its east side. */
    private static void paving(Turn turn) {
        for (int x = 0; x <= HIGH; x++) {
            for (int z = 0; z <= HIGH; z++) {
                turn.set(x, GROUND - 1, z, ground(x, z));
            }
        }
        turn.fill(18, GROUND - 1, 5, 21, GROUND - 1, 8, "verdant_froglight");
        turn.fill(19, GROUND - 1, 6, 20, GROUND - 1, 7, "lime_concrete");
    }

    /**
     * The plaza, a trodden dirt yard inside a stone kerb round a paved square at the tower; outside it the avenue: a
     * pavement along the facades, three rows of road with a dashed centre line, and a crossing where the road turns the
     * corner.
     */
    private static String ground(int x, int z) {
        if (x < LANE && z < LANE) {
            if (x == LANE - 1 || z == LANE - 1) {
                return BAND;
            }
            if (Math.max(x, z) < 5) {
                // two-block flags in a chequer inside a brick border
                return Math.max(x, z) == 4 ? PIER : (x / 2 + z / 2) % 2 == 0 ? BAND : "stone";
            }
            return Texture.mix(x, 0, z, 4, "coarse_dirt", "coarse_dirt", "dirt");
        }
        int out = HIGH - Math.max(x, z);
        if (out == 0) {
            // a lighter flag in front of every pilaster of the arcade; the south row is the next quarter's east row
            int along = x == HIGH ? z : -1 - x;
            return Math.floorMod(along, BEAM) < 2 ? BAND : PIER;
        }
        if (z >= LANE && x >= 15 && x <= 19) {
            return x % 2 == 1 ? LINE : asphalt(x, z);
        }
        if (x >= LANE && z >= LANE) {
            return asphalt(x, z);
        }
        int along = z >= LANE ? x : -1 - z;
        return out == 2 && Math.floorMod(along, 4) < 2 ? LINE : asphalt(x, z);
    }

    /** Smooth stone with patches of andesite, for the frames, fascias and rims in the yard. */
    private static String stone(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, PAVING, PAVING, "andesite");
    }

    /** Timber decking on the walkable roofs, planks in runs along x with a darker board here and there. */
    private static String deck(int x, int z) {
        return Texture.mix(x / 3, 0, z, 2, "spruce_planks", "spruce_planks", "stripped_spruce_wood");
    }

    private static String asphalt(int x, int z) {
        return Texture.mix(x, 0, z, 3, ASPHALT, ASPHALT, "mud");
    }

    /**
     * The one dark glass object in the stone city: smoked glass between dark floor bands and stone corners, a lit lobby
     * under the terrace and a glowing crown that shows down every lane.
     */
    private static void tower(Turn turn) {
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                for (int y = GROUND; y <= TOWER_TOP; y++) {
                    turn.set(x, y, z, towerCell(x, y, z));
                }
            }
        }
        // the crown, a lit ring under a stone band, and the mast: the four quarters' pieces stand together in the middle
        turn.fill(0, TOWER_TOP + 1, 0, 1, TOWER_TOP + 2, 1, NEON);
        turn.fill(0, TOWER_TOP + 3, 0, 1, TOWER_TOP + 3, 1, stone(0, TOWER_TOP + 3, 0));
        turn.fill(0, TOWER_TOP + 4, 0, 0, TOWER_TOP + 7, 0, DARK);
        turn.set(0, TOWER_TOP + 8, 0, "lightning_rod");
    }

    private static String towerCell(int x, int y, int z) {
        int h = y - GROUND;
        if (x < 2 && z < 2) {
            // behind the glass: the lobby is lit, the offices here and there; a light hangs in the middle row of a lit
            // storey, between solid rows, so that no room inside is tall enough to stand in
            boolean lit = h >= 1 && h <= 3 || h >= 6 && Texture.noise(x + z, (h - 6) / 4, 7, 1) < 0.35;
            if (y == TOWER_TOP || !lit) {
                return ROOM;
            }
            boolean middle = h == 2 || h >= 6 && (h - 6) % 4 == 1;
            return middle && x + z == 1 ? LIGHT : INTERIOR;
        }
        if (h == 0) {
            return DARK;
        }
        if (x == 2 && z == 2) {
            return BAND;
        }
        if (y == TOWER_TOP || h >= 4 && h <= 5) {
            return stone(x, y, z);
        }
        return h > 3 && (h - 6) % 4 == 3 ? DARK : GLASS;
    }

    /** L2: the podium terrace round the tower on four legs with a ladder each. */
    private static void terrace(Turn turn) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.max(x, z) >= 3) {
                    turn.set(x, CATWALK, z, Math.max(x, z) == 4 ? stone(x, CATWALK, z) : deck(x, z));
                }
            }
        }
        // the lit pad a pickup sits on
        turn.set(1, CATWALK, 3, "sea_lantern");
        turn.set(4, GROUND, 4, DARK);
        for (int y = GROUND + 1; y < CATWALK; y++) {
            turn.set(4, y, 4, stone(4, y, 4));
        }
        for (int y = GROUND; y <= CATWALK; y++) {
            turn.set(4, y, 5, Blocks.ladder(turn.face(Facing.SOUTH)));
        }
    }

    /** A glazed skybridge out to the annex: head high on the roofs, walked under on the ground, walked over on top. */
    private static void skybridge(Turn turn) {
        for (int x = 5; x <= 9; x++) {
            for (int z = 3; z <= 4; z++) {
                turn.set(x, ROOF, z, stone(x, ROOF, z));
                for (int y = ROOF + 1; y <= ROOF + 2; y++) {
                    turn.set(x, y, z, x == 5 || x == 9 ? stone(x, y, z) : SMOKED);
                }
                turn.set(x, CATWALK, z, deck(x, z));
            }
        }
    }

    /**
     * A two-storey annex in grey stone whose roof the skybridge lands on: shop windows, a red band at the first floor,
     * a row of offices under a stone cornice, and plant on the roof.
     */
    private static void annex(Turn turn) {
        for (int x = 10; x <= 12; x++) {
            for (int z = -2; z <= 9; z++) {
                for (int y = GROUND; y <= CATWALK; y++) {
                    turn.set(x, y, z, annexCell(x, y, z));
                }
            }
        }
        turn.fill(10, CATWALK + 1, -2, 12, CATWALK + 2, 2, DARK);
        turn.fill(10, CATWALK + 1, 9, 12, CATWALK + 2, 9, DARK);
        turn.fill(11, CATWALK + 1, 5, 11, CATWALK + 2, 5, DARK);
    }

    private static String annexCell(int x, int y, int z) {
        int h = y - GROUND;
        boolean inside = x == 11 && z > -2 && z < 9;
        if (y == CATWALK) {
            return deck(x, z);
        }
        if (h == 4) {
            return inside ? ROOM : stone(x, y, z);
        }
        if (h == 2) {
            return inside ? ROOM : RED;
        }
        if (inside) {
            return h < 2 || Texture.noise(z / 3, 0, 3, 1) < 0.4 ? INTERIOR : ROOM;
        }
        boolean pier = x != 11 && (z == -2 || z == 2 || z == 5 || z == 9);
        return pier ? Texture.mix(x, y, z, 3, "stone_bricks", "stone", "andesite") : GLASS;
    }

    /**
     * A one-storey pavilion with a decked roof: shop glass between stone piers under a stone fascia; a narrow kiosk has
     * smoked glass, dark piers and a red band.
     */
    private static void pavilion(Turn turn, int x0, int z0, int x1, int z1, boolean glazed) {
        boolean alongX = x1 - x0 > z1 - z0;
        int length = alongX ? x1 - x0 : z1 - z0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean longFace = alongX ? z == z0 || z == z1 : x == x0 || x == x1;
                int along = alongX ? x - x0 : z - z0;
                boolean pier = corner || longFace && (along % 4 == 0 || along == length);
                turn.set(x, ROOF, z, rim ? stone(x, ROOF, z) : deck(x, z));
                String wall = !rim ? INTERIOR : pier ? (glazed ? PIER : DARK) : (glazed ? GLASS : SMOKED);
                turn.set(x, GROUND, z, wall);
                turn.set(x, GROUND + 1, z, !rim ? INTERIOR : glazed ? stone(x, GROUND + 1, z) : RED);
            }
        }
    }

    private static void footbridges(Turn turn) {
        turn.fill(7, ROOF, 6, 9, ROOF, 9, TIMBER);
        turn.fill(5, ROOF, 14, 8, ROOF, 15, TIMBER);
        turn.fill(15, ROOF, 11, 17, ROOF, 13, TIMBER);
        // across the open lane to the next quadrant's kiosk
        turn.fill(15, ROOF, -6, 16, ROOF, 1, TIMBER);
        turn.set(14, ROOF, -6, TIMBER);
    }

    private static void stairs(Turn turn) {
        // ground to the roofs, up the side of the kiosk
        for (int step = 0; step < 3; step++) {
            if (step > 0) {
                turn.fill(7, GROUND, 11 + step, 7, GROUND + step - 1, 11 + step, BAND);
            }
            turn.set(7, GROUND + step, 11 + step, Blocks.stairs("polished_andesite_stairs", turn.face(Facing.SOUTH), false));
        }
        // roofs to the top of the annex
        for (int step = 0; step < 3; step++) {
            if (step > 0) {
                turn.fill(9, ROOF + 1, 9 - step, 9, ROOF + step, 9 - step, BAND);
            }
            turn.set(9, ROOF + 1 + step, 9 - step, Blocks.stairs("polished_andesite_stairs", turn.face(Facing.NORTH), false));
        }
    }

    /**
     * A lit glass lobby jutting from the facade across the avenue, under a lit band, so the outer lane never runs
     * the length of the block.
     */
    private static void lobby(Turn turn) {
        for (int x = 18; x <= 21; x++) {
            for (int z = -2; z <= 0; z++) {
                for (int y = GROUND; y <= WALL_TOP; y++) {
                    int h = y - GROUND;
                    boolean inside = x > 18 && z == -1;
                    String block;
                    if (inside) {
                        block = h <= 3 ? INTERIOR : ROOM;
                    } else if ((x == 18 || x == 21) && z != -1 || h >= 5) {
                        block = stone(x, y, z);
                    } else {
                        block = h == 4 ? NEON : GLASS;
                    }
                    turn.set(x, y, z, block);
                }
            }
        }
    }

    /**
     * A box truck backed into a loading bay: a tall cargo box behind a low cab with a dark windscreen, black
     * wheels on a mustard skirt, and over it a dark loading canopy with lamps up to the arcade, which closes the bay
     * as high as the lobby.
     */
    private static void loadingBay(Turn turn) {
        for (int x = 9; x <= 14; x++) {
            for (int z = 19; z <= 21; z++) {
                boolean cab = x >= 13;
                boolean side = z != 20;
                turn.set(x, GROUND, z, (x == 10 || x == 13) && side ? "black_concrete"
                        : x == 14 ? PAVING : "yellow_terracotta");
                turn.set(x, GROUND + 1, z, "yellow_concrete");
                String upper = x == 9 ? "yellow_terracotta" : "yellow_concrete";
                if (cab) {
                    upper = x == 14 || side ? SMOKED : ROOM;
                }
                turn.set(x, GROUND + 2, z, upper);
                turn.set(x, GROUND + 3, z, cab ? DARK : x == 9 ? "yellow_terracotta" : "yellow_concrete");
                turn.set(x, GROUND + 4, z, z == 19 && (x == 10 || x == 13) ? LAMP : DARK);
            }
        }
    }

    /**
     * Crate stacks, a parked car, rooftop planters and plant, billboard pylons and a tree. Every piece is there to cut a
     * view: the tests say which.
     */
    private static void cover(Turn turn) {
        crates(turn, 0, 3, 1, 4);
        crates(turn, 3, 17, 4, 18);
        car(turn, 19, 10, false, "light_gray_concrete", SILL);
        // on the roofs: you can walk round them but not see down the loop
        planter(turn, 8, ROOF + 1, 15, 8, 15);
        planter(turn, 9, ROOF + 1, 15, 9, 16);
        planter(turn, 12, ROOF + 1, 14, 12, 15);
        plant(turn, 16, 5, 17, 5);
        plant(turn, 17, 2, 17, 4);
        pylon(turn, 8, 11, 3);
        pylon(turn, 13, 12, 2);
        tree(turn, 6, 16);
    }

    /** A stack of goods two blocks high: barrels under plank crates. */
    private static void crates(Turn turn, int x0, int z0, int x1, int z1) {
        turn.fill(x0, GROUND, z0, x1, GROUND, z1, "barrel[facing=up]");
        turn.fill(x0, GROUND + 1, z0, x1, GROUND + 1, z1, TIMBER);
    }

    /** A box of grey stone two blocks high: the bottom row stone, the top row a clipped hedge. */
    private static void planter(Turn turn, int x0, int y, int z0, int x1, int z1) {
        turn.fill(x0, y, z0, x1, y, z1, BAND);
        turn.fill(x0, y + 1, z0, x1, y + 1, z1, HEDGE);
    }

    /** Air handling units on a pavilion roof. */
    private static void plant(Turn turn, int x0, int z0, int x1, int z1) {
        turn.fill(x0, ROOF + 1, z0, x1, ROOF + 2, z1, BAND);
    }

    /**
     * A screen pylon, tall cover in the plaza, two blocks wide along x: its west face is a black screen crossed by a
     * lit line from one side and a red one from the other, like the billboards on the towers, in a plain dark case.
     */
    private static void pylon(Turn turn, int x, int z, int depth) {
        int top = WALL_TOP + 2;
        for (int dz = 0; dz < depth; dz++) {
            for (int y = GROUND; y <= top; y++) {
                int h = y - GROUND;
                String screen = "black_concrete";
                if (h == 4 && dz < Math.max(1, depth - 1)) {
                    screen = NEON;
                } else if (h == 6 && dz > 0) {
                    screen = RED;
                }
                turn.set(x, y, z + dz, h <= 1 || y == top ? DARK : screen);
                turn.set(x + 1, y, z + dz, DARK);
            }
        }
    }

    /**
     * A plane tree on a thick trunk with two boughs, its crown a lumpy mass in two greens, all of it over head height
     * on the roofs beside it.
     */
    private static void tree(Turn turn, int x, int z) {
        turn.fill(x, GROUND, z, x + 1, WALL_TOP, z + 1, "dark_oak_wood");
        int base = WALL_TOP + 1;
        // kept off the pylon to the north; the crown overhangs the arcade to the south instead
        for (int cx = x - 4; cx <= x + 5; cx++) {
            for (int cz = z - 2; cz <= z + 4; cz++) {
                for (int y = base; y <= base + 4; y++) {
                    // distance from the crown's centre, pushed in and out by lumps of two sizes
                    double dx = (cx - x - 0.5) / 3.6;
                    double dz = (cz - z - 1.0) / 2.6;
                    double dy = (y - base - 1.5) / 2.2;
                    double lump = Texture.noise(cx, y, cz, 3) * 0.7 + Texture.noise(cx, y, cz, 2) * 0.5 - 0.6;
                    if (dx * dx + dy * dy + dz * dz < 0.7 + lump) {
                        turn.set(cx, y, cz, Texture.mix(cx, y, cz, 2, LEAVES, LEAVES, HEDGE));
                    }
                }
            }
        }
        // the boughs start at the trunk's top row, so no bough is a floor at the height of the catwalks
        turn.set(x - 1, WALL_TOP, z, Blocks.axis("dark_oak_log", 'x'));
        turn.set(x - 2, WALL_TOP + 1, z, "dark_oak_wood");
        turn.set(x + 2, WALL_TOP, z + 1, Blocks.axis("dark_oak_log", 'x'));
        turn.set(x + 3, WALL_TOP + 1, z + 1, "dark_oak_wood");
    }

    /**
     * The covered walk along one side, one storey high and three deep: a pale soffit with two red ceiling lights per
     * bay either side of a lantern, under a red fascia and a slab cornice, ribbed by chamfered stone beams that land
     * on two-wide pilasters set into the facade. Over the jump pad it keeps to the wall row, which leaves the pad its
     * head room. Each quarter draws one side, its corner included.
     */
    private static void arcade(Voxels v, Turn turn) {
        for (int z = LOW; z <= HIGH; z++) {
            shopFront(turn, z);
        }
        for (int z = LOW + 3; z <= HIGH; z++) {
            int front = z >= 5 && z <= 8 ? 21 : 19;
            int bay = Math.floorMod(z, BEAM);
            for (int x = front; x <= 21; x++) {
                // none beside the notch over the pad, where the light would show on the soffit's edge
                boolean lamp = x == 20 && (bay == 2 || bay == 4) && (z < 4 || z > 9);
                turn.set(x, SOFFIT, z, lamp ? RED : PAVING);
                turn.set(x, SOFFIT + 1, z, x == front ? RED : BAND);
                turn.set(x, SOFFIT + 2, z, Blocks.slab(SILL, false));
                if (!v.isAir(turn.x(x, z), SOFFIT - 1, turn.z(x, z))) {
                    continue;
                }
                if (bay < 2) {
                    // the two rows of a beam lean on each other, which chamfers its lower edges
                    Facing lean = bay == 0 ? Facing.SOUTH : Facing.NORTH;
                    turn.set(x, SOFFIT - 1, z, Blocks.stairs("stone_brick_stairs", turn.face(lean), true));
                } else if (lamp) {
                    turn.set(x, SOFFIT - 1, z, LIGHT);
                } else if (bay == 3 && x == 20) {
                    turn.set(x, SOFFIT - 1, z, Blocks.hanging("lantern"));
                }
            }
        }
    }

    /**
     * The ground floor of the facade behind the arcade, in the building's first rows: a two-wide brick pilaster under
     * every beam and between them a lit shop window, or a plain pale panel in every other bay. Its foot stays flush
     * with the pilasters, so there is no sill to hop onto; above the glass the bay steps back into a shadow line.
     */
    private static void shopFront(Turn turn, int z) {
        boolean pilaster = Math.floorMod(z, BEAM) < 2;
        boolean shop = Math.floorMod(Math.floorDiv(z, BEAM), 2) == 0;
        for (int y = GROUND; y <= SOFFIT + 1; y++) {
            int h = y - GROUND;
            if (pilaster || h > 4) {
                turn.set(22, y, z, pilaster && h <= 4 ? PIER : PAVING);
            } else if (h == 0) {
                turn.set(22, y, z, BAND);
            } else if (h == 4) {
                turn.set(22, y, z, Voxels.AIR);
                turn.set(23, y, z, DARK);
            } else if (shop) {
                turn.set(22, y, z, GLASS);
                turn.set(23, y, z, LIGHT);
                turn.set(24, y, z, INTERIOR);
            } else {
                turn.set(22, y, z, PAVING);
            }
        }
    }

    /**
     * Invisible lights so the block is not pitch black at night, dim enough to leave the lit shop fronts and the tower
     * brighter: on a grid, in the first free row of 2, 5 or 8 above the ground, which is always over somebody's head
     * and under the next walking level.
     */
    private static void lights(Voxels v, Turn turn) {
        for (int x = 2; x <= HIGH; x += 6) {
            for (int z = 2; z <= HIGH; z += 6) {
                for (int y = GROUND + 2; y <= GROUND + 8; y += 3) {
                    if (v.isAir(turn.x(x, z), y, turn.z(x, z))) {
                        turn.set(x, y, z, "light[level=11]");
                        break;
                    }
                }
            }
        }
    }

    /** Four of every kind. Spawns are listed spot by spot, so consecutive players land in different quadrants. */
    private static List<Marker> markers(Voxels v) {
        List<Marker> markers = new ArrayList<>();
        // x, z and the yaw down the open lane, so that nobody appears facing the wall beside them. No spot sees
        // any part of a player on another: a tag from a standing start would be free.
        for (int[] spot : new int[][]{{20, 15, 127}, {5, 19, 180}, {14, 6, 180}, {6, 3, 180}}) {
            double x = spot[0] + 0.5;
            double z = spot[1] + 0.5;
            float yaw = (float) spot[2];
            v.quarters(-1, -1, turn -> markers.add(turn.marker("spawn", x, GROUND, z, yaw)));
        }
        // a pad faces the roof it throws the player onto, two blocks ahead and three up
        v.quarters(-1, -1, turn -> markers.add(turn.marker("jump_pad", 20.0, GROUND, 7.0, 90.0f)));
        v.quarters(-1, -1, turn -> markers.add(turn.marker("pickup", 1.5, CATWALK + 1.0, 3.5, 0.0f)));
        return markers;
    }

    /** Rows out from the nearest facade plane of the block, negative inside it. */
    private static int out(int c) {
        return c > HIGH ? c - HIGH - 1 : LOW - 1 - c;
    }

    /** Foundations and the street ring round the block: pavements, a road with a centre line, crossings at corners. */
    private static void streets(Voxels v) {
        for (int x = -EDGE; x < EDGE; x++) {
            for (int z = -EDGE; z < EDGE; z++) {
                v.set(x, GROUND - 2, z, "stone");
                v.set(x, GROUND - 1, z, street(x, z));
            }
        }
    }

    private static String street(int x, int z) {
        int px = out(x);
        int pz = out(z);
        int ring = Math.max(px, pz);
        int across = Math.min(px, pz);
        if (ring < ROAD || ring > ROAD + 4) {
            return ring == ROAD - 1 || ring == ROAD + 5 ? BAND : Texture.mix(x, 0, z, 3, PIER, PIER, "stone");
        }
        if (across >= ROAD) {
            return asphalt(x, z);
        }
        if (across >= ROAD - 4 && across <= ROAD - 2) {
            return (ring - ROAD) % 2 == 0 ? LINE : asphalt(x, z);
        }
        int along = px >= pz ? z : x;
        return ring == ROAD + 2 && Math.floorMod(along, 4) < 2 ? LINE : asphalt(x, z);
    }

    /** The buildings of the block round the yard and the far row across the ring road, then street furniture. */
    private static void blocks(Voxels v) {
        int in = LOW - 1;
        int out = HIGH + 1;
        int back = ROAD - 3;
        // towers to the north and west, mid-rise to the south and east, so the sides can be told apart while every
        // view out of the yard still ends on a facade
        building(v, -31, -31, -9, in, GROUND + 30, CURTAIN);
        building(v, -8, -31, 9, in, GROUND + 21, STONE);
        building(v, 10, -31, 30, in, GROUND + 25, GRAPHITE);
        building(v, -31, LOW, in, -3, GROUND + 18, PALE);
        building(v, -31, -2, in, HIGH, GROUND + 24, RIBBON);
        building(v, -31, out, -10, out + back, GROUND + 14, TERRA);
        building(v, -9, out, 8, out + back, GROUND + 19, PALE);
        building(v, 9, out, 30, out + back, GROUND + 17, OFFICE);
        building(v, out, LOW, out + back, -1, GROUND + 15, GRAPHITE);
        building(v, out, 0, out + back, HIGH, GROUND + 18, SAND);
        int near = HIGH + 1 + FAR;
        int far = LOW - 1 - FAR;
        int[][] north = {{-44, -27, 16}, {-26, -11, 22}, {-10, 5, 13}, {6, 23, 19}, {24, 43, 15}};
        int[][] west = {{-40, -21, 20}, {-20, -3, 14}, {-2, 15, 18}, {16, 39, 12}};
        int[][] south = {{-44, -21, 18}, {-20, -1, 24}, {0, 19, 20}, {20, 43, 22}};
        int[][] east = {{-40, -17, 21}, {-16, 5, 17}, {6, 23, 25}, {24, 39, 19}};
        Style[] styles = {STONE, CURTAIN, SAND, GRAPHITE, RIBBON, OFFICE, PALE, TERRA};
        for (int i = 0; i < north.length; i++) {
            building(v, north[i][0], -EDGE, north[i][1], far, GROUND + north[i][2], styles[i % styles.length]);
        }
        for (int i = 0; i < west.length; i++) {
            building(v, -EDGE, west[i][0], far, west[i][1], GROUND + west[i][2], styles[(i + 2) % styles.length]);
        }
        for (int i = 0; i < south.length; i++) {
            building(v, south[i][0], near, south[i][1], EDGE - 1, GROUND + south[i][2], styles[(i + 5) % styles.length]);
        }
        for (int i = 0; i < east.length; i++) {
            building(v, near, east[i][0], EDGE - 1, east[i][1], GROUND + east[i][2], styles[(i + 3) % styles.length]);
        }
        // a screen over the yard on every side, so each view from the terrace ends on a lit point
        billboard(v, true, in, -6, 7, GROUND + 9, GROUND + 16);
        billboard(v, false, in, 4, 15, GROUND + 10, GROUND + 17);
        billboard(v, true, out, 10, 19, GROUND + 10, GROUND + 15);
        billboard(v, false, out, 6, 15, GROUND + 10, GROUND + 15);
        furniture(v);
    }

    /**
     * A shell with a facade on every face and a flat roof with plant on it. Up to the first floor every face is flush,
     * so the faces that close the yard have no ledge; above it the walls of deep buildings step back between two-wide
     * pilasters under a flush crown, and the outer faces of shallow ones carry a slab ledge on every storey.
     */
    private static void building(Voxels v, int x0, int z0, int x1, int z1, int top, Style style) {
        boolean deep = Math.min(x1 - x0, z1 - z0) >= 6;
        for (int y = GROUND; y < top; y++) {
            for (int x = x0; x <= x1; x++) {
                facade(v, x, y, z0, 0, 1, x - x0, x1 - x0, top, style, deep);
                facade(v, x, y, z1, 0, -1, x - x0, x1 - x0, top, style, deep);
            }
            for (int z = z0 + 1; z < z1; z++) {
                facade(v, x0, y, z, 1, 0, z - z0, z1 - z0, top, style, deep);
                facade(v, x1, y, z, -1, 0, z - z0, z1 - z0, top, style, deep);
            }
        }
        if (!deep) {
            // a ledge at every sill from the second storey up; shallow buildings only stand outside the yard
            String ledge = Blocks.slab(style.sill(), false);
            for (int y = GROUND + 7 + style.storey(); y < top - 1; y += style.storey()) {
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    for (int z = z0 - 1; z <= z1 + 1; z++) {
                        boolean rim = x < x0 || x > x1 || z < z0 || z > z1;
                        if (rim && v.contains(x, y, z) && v.isAir(x, y, z)) {
                            v.set(x, y, z, ledge);
                        }
                    }
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                v.set(x, top, z, rim ? style.frame() : Texture.mix(x, top, z, 5, DARK, DARK, "deepslate_bricks"));
                if (rim) {
                    v.set(x, top + 1, z, Blocks.slab(SILL, false));
                }
            }
        }
        if (deep) {
            roof(v, x0, z0, x1, z1, top);
        }
    }

    /**
     * What stands on a deep building's roof, picked per building so no two neighbours match: a plant room with air
     * handling units, a timber water tank on legs, a radio mast, or a lit sign over planters.
     */
    private static void roof(Voxels v, int x0, int z0, int x1, int z1, int top) {
        int cx = Math.clamp((x0 + x1) / 2 + Math.floorMod(x0 * 7 + z0 * 3, 7) - 3, x0 + 4, x1 - 4);
        int cz = Math.clamp((z0 + z1) / 2 + Math.floorMod(x0 + z0, 3) - 1, z0 + 2, z1 - 2);
        int kind = Math.floorMod(x0 * 5 + z0 * 3 + top, 4);
        if (kind == 0) {
            v.fill(cx - 3, top + 1, cz - 1, cx, top + 2, cz + 1, BAND);
            v.fill(cx - 3, top + 3, cz - 1, cx, top + 3, cz + 1, Blocks.slab(SILL, false));
            for (int x = cx + 2; x <= Math.min(x1 - 2, cx + 6); x += 2) {
                v.set(x, top + 1, cz, "iron_block");
                v.set(x, top + 1, cz + 1, "iron_block");
            }
        } else if (kind == 1) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 && dz != 0) {
                        v.fill(cx + dx, top + 1, cz + dz, cx + dx, top + 2, cz + dz, "iron_bars");
                    }
                    String stave = dx != 0 && dz != 0 ? Voxels.AIR : Blocks.axis("stripped_spruce_log", 'y');
                    v.fill(cx + dx, top + 3, cz + dz, cx + dx, top + 6, cz + dz, dx == 0 && dz == 0 ? TIMBER : stave);
                }
            }
            v.fill(cx - 1, top + 3, cz - 1, cx + 1, top + 3, cz + 1, TIMBER);
            v.fill(cx - 1, top + 7, cz, cx + 1, top + 7, cz, Blocks.slab("spruce_slab", false));
            v.fill(cx, top + 7, cz - 1, cx, top + 7, cz + 1, Blocks.slab("spruce_slab", false));
            v.fill(cx + 3, top + 1, cz - 1, cx + 4, top + 2, cz, BAND);
        } else if (kind == 2) {
            v.fill(cx, top + 1, cz, cx + 1, top + 2, cz + 1, DARK);
            int tip = Math.min(top + 11, v.maxY());
            v.fill(cx, top + 3, cz, cx, tip - 1, cz, "iron_bars");
            v.set(cx, tip, cz, "lightning_rod");
            v.set(cx, top + 8, cz + 1, RED);
            v.fill(cx - 4, top + 1, cz - 1, cx - 2, top + 2, cz + 1, BAND);
            v.fill(cx - 4, top + 3, cz - 1, cx - 2, top + 3, cz + 1, Blocks.slab(SILL, false));
        } else {
            boolean alongX = x1 - x0 >= z1 - z0;
            int from = alongX ? cx - 3 : Math.max(z0 + 1, cz - 3);
            int plane = alongX ? z0 + 1 : x0 + 1;
            for (int i = from; i <= from + 6; i += 3) {
                v.set(alongX ? i : plane, top + 1, alongX ? plane : i, "iron_bars");
            }
            billboard(v, alongX, plane, from, from + 6, top + 2, top + 5);
            for (int i = from; i <= from + 6; i += 4) {
                int px = alongX ? i : cx + 1;
                int pz = alongX ? cz : i;
                v.fill(px, top + 1, pz, px + 2, top + 1, pz + 1, BAND);
                v.fill(px, top + 2, pz, px + 2, top + 2, pz + 1, HEDGE);
            }
        }
    }

    /**
     * One cell of a face; {@code inX, inZ} point into the building, {@code u} runs along the face to {@code length}.
     * Shops and bands are flush to the first floor. Above it a deep building's wall steps a block back between the
     * pilasters, its windows a block further behind a sill slab and now and then a whole bay glazed as a loggia
     * behind a rail, and the storey under the roof closes in a flush crown.
     */
    private static void facade(Voxels v, int x, int y, int z, int inX, int inZ, int u, int length, int top,
                               Style style, boolean deep) {
        int h = y - GROUND;
        int m = Math.floorMod(u - length / 2, style.bay());
        boolean pier = u <= 1 || u >= length - 1 || m < 2;
        String panel = Texture.mix(x, y, z, 4, style.panels());
        if (h == 0) {
            v.set(x, y, z, pier ? style.frame() : style.plinth());
            return;
        }
        if (h <= 2) {
            v.set(x, y, z, pier ? style.frame() : style.glass());
            if (!pier) {
                inside(v, x + inX, y, z + inZ, LIGHT);
                inside(v, x + 2 * inX, y, z + 2 * inZ, INTERIOR);
            }
            return;
        }
        if (h == 4) {
            v.set(x, y, z, style.trim());
            return;
        }
        if (h < 7 || y == top - 1 || pier) {
            v.set(x, y, z, h < 7 ? panel : style.frame());
            return;
        }
        int s = (h - 7) % style.storey();
        int floor = (h - 7) / style.storey();
        int bay = Math.floorDiv(u - length / 2, style.bay());
        int margin = (style.bay() - 2 - style.pane()) / 2;
        boolean window = s > 0 && s < style.storey() - 1 && m - 2 >= margin && m - 2 < margin + style.pane();
        int plane = inX != 0 ? x : z;
        boolean loggia = deep && s > 0 && s < style.storey() - 1 && y < top - style.storey()
                && Texture.noise(bay * 7 + plane * 3, floor, inX * 2 + inZ, 1) < 0.1;
        boolean lit = Texture.noise(bay * 5 + plane * 3, floor, inX * 2 + inZ + 9, 1) < 0.3;
        int glass = deep ? 2 : 0;
        if (deep && !loggia) {
            v.set(x + inX, y, z + inZ, window ? Voxels.AIR : panel);
            if (s == 0) {
                v.set(x, y, z, Blocks.slab(style.sill(), false));
            }
        } else if (loggia && s == 1) {
            v.set(x + inX, y, z + inZ, "iron_bars");
        }
        if (!window && !loggia) {
            if (!deep) {
                v.set(x, y, z, panel);
            }
            return;
        }
        v.set(x + inX * glass, y, z + inZ * glass, style.glass());
        inside(v, x + inX * (glass + 1), y, z + inZ * (glass + 1), lit ? LIGHT : ROOM);
        if (lit) {
            inside(v, x + inX * (glass + 2), y, z + inZ * (glass + 2), INTERIOR);
        }
    }

    /** Fills the room behind a window only where the shell is still open, so it never punches a hole in a face. */
    private static void inside(Voxels v, int x, int y, int z, String block) {
        if (v.isAir(x, y, z)) {
            v.set(x, y, z, block);
        }
    }

    /**
     * A screen set into a facade plane of the yard, along x or z at {@code plane}: a dark frame round a black panel
     * crossed by two beams, a lit one from the left and a red one from the right.
     */
    private static void billboard(Voxels v, boolean alongX, int plane, int from, int to, int y0, int y1) {
        int reach = (to - from) * 2 / 3;
        for (int i = from; i <= to; i++) {
            for (int y = y0; y <= y1; y++) {
                boolean frame = i == from || i == to || y == y0 || y == y1;
                String block = frame ? DARK : "black_concrete";
                if (y == y0 + 2 && i - from <= reach) {
                    block = NEON;
                } else if (y == y1 - 2 && to - i <= reach) {
                    block = RED;
                }
                v.set(alongX ? i : plane, y, alongX ? plane : i, block);
            }
        }
    }

    /** Street lamps along the block's pavement, trees and parked cars along the far one. */
    private static void furniture(Voxels v) {
        int lamp = HIGH + ROAD;
        int tree = HIGH + ROAD + 6;
        for (int i = -36; i <= 36; i += 12) {
            int at = i;
            v.quarters(-1, -1, turn -> {
                streetLamp(turn, at, lamp);
                streetTree(turn, at + 6, tree);
            });
        }
        v.quarters(-1, -1, turn -> {
            car(turn, -14, HIGH + ROAD + 1, true, "yellow_concrete", "smooth_sandstone_slab");
            car(turn, 8, HIGH + ROAD + 1, true, RED, "red_nether_brick_slab");
            car(turn, 26, HIGH + ROAD + 5, true, "polished_blackstone", "polished_blackstone_slab");
        });
    }

    private static void streetLamp(Turn turn, int x, int z) {
        turn.fill(x, GROUND, z, x, GROUND + 3, z, "iron_bars");
        turn.set(x, GROUND + 4, z, LAMP);
        turn.set(x, GROUND + 5, z, Blocks.slab("smooth_stone_slab", false));
    }

    private static void streetTree(Turn turn, int x, int z) {
        turn.fill(x, GROUND, z, x, GROUND + 2, z, "oak_log");
        turn.fill(x - 1, GROUND + 3, z - 1, x + 1, GROUND + 4, z + 1, LEAVES);
        turn.set(x, GROUND + 5, z, LEAVES);
    }

    /**
     * A parked car four long and two wide from its corner at (x, z): bumpers in the body colour at the ends and four
     * wheels between them, the cabin between a bonnet and a boot above.
     */
    private static void car(Turn turn, int x, int z, boolean alongX, String body, String slab) {
        for (int along = 0; along < 4; along++) {
            boolean end = along == 0 || along == 3;
            for (int side = 0; side < 2; side++) {
                int cx = alongX ? x + along : x + side;
                int cz = alongX ? z + side : z + along;
                turn.set(cx, GROUND, cz, end ? body : "black_concrete");
                turn.set(cx, GROUND + 1, cz, end ? Blocks.slab(slab, false) : SMOKED);
            }
        }
    }
}
