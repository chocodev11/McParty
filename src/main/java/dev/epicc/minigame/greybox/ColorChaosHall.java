package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ColorChaosSettings;
import dev.epicc.minigame.MinigameArenaSpec;

/**
 * Scenery around the Color Chaos floor: a colonnade hall around a sunken court. The floor hangs over a paved pit
 * whose inlaid squares frame every floor size, and eliminated players land on it. A retaining wall with a balustrade
 * rings the pit; behind it a pointed arcade on fluted columns, with a lantern in every arch, fronts a gallery on all
 * four sides. Towers stand at the corners behind a cypress each. Outside, pilasters and string courses divide the
 * walls into bays and a half-round apse stands in the middle of every side; only the north one carries a dome, and
 * only the north arcade a pediment, for finding your bearings. Four tones of one grey family, so nothing reads as a
 * floor colour: white columns and arches, mid stone walls under a pale upper storey, deepslate roofs and bases.
 * Everything above the pit lies outside the arena box and at least six blocks from the largest floor.
 */
public final class ColorChaosHall {

    private static final String PAVING = "polished_andesite";
    /** Every other square band of the pit's paving. */
    private static final String PAVING_BAND = "andesite";
    /** Lines in the paving, and the foot of every wall. */
    private static final String INLAY = "polished_deepslate";
    /** The walls, which the white columns and pilasters stand against. */
    private static final String STONE = "stone_bricks";
    private static final String WALL = "smooth_stone";
    private static final String TRIM = "smooth_quartz";
    private static final String CARVED = "chiseled_quartz_block";
    private static final String SHAFT = Blocks.axis("quartz_pillar", 'y');
    private static final String BALUSTER = "stone_brick_wall";
    private static final String RAIL = Blocks.slab("smooth_quartz_slab", false);
    /** Roofs, and the backs of doors and windows, so that every opening reads dark. */
    private static final String DARK = "deepslate_tiles";
    private static final String DARK_STAIRS = "deepslate_tile_stairs";
    private static final String TRIM_STAIRS = "smooth_quartz_stairs";
    private static final String STONE_STAIRS = "stone_brick_stairs";
    private static final String LANTERN = "lantern";
    private static final String CHAIN = Blocks.axis("iron_chain", 'y');
    private static final String NEEDLES = "spruce_leaves[persistent=true]";

    /** As in {@link ColorChaosSettings}: the ground lies 4 under the floor, and nothing stands within 6 of it. */
    private static final int GROUND_DROP = 4;
    private static final int CLEAR = ColorChaosSettings.MAX_FLOOR / 2 + 6;
    private static final int BAY = 8;
    private static final int GALLERY = 5;
    private static final int TOWER = 9;
    /** Radius of the dome and the apses. */
    private static final int DOME = 7;
    /** Half the width of the pediment: it spans the middle three bays. */
    private static final int PEDIMENT = 14;
    /** Cypress layers above the planter: 2 a full square, 1 a plus, 0 a single block. */
    private static final int[] CYPRESS = {1, 2, 2, 2, 1, 1, 1, 0, 0};

    /**
     * Rows are block heights, depths count cells out from the floor's center lines. The pit reaches to the retaining
     * wall at {@code inner}; the columns stand three further out, at {@code front()}.
     */
    private record Hall(int floor, int inner) {

        int ground() {
            return floor - GROUND_DROP;
        }

        /** The terrace lies one above the floor, so its balustrade shows just over a player's eyes. */
        int terrace() {
            return floor + 1;
        }

        int walk() {
            return floor + 2;
        }

        int front() {
            return inner + 3;
        }

        /** First depth of the back wall, behind the gallery. */
        int back() {
            return front() + 3 + GALLERY;
        }

        int outer() {
            return back() + 1;
        }

        int capital() {
            return walk() + 12;
        }

        int cornice() {
            return capital() + 5;
        }

        /** Top of the back wall, one above the gallery roof. */
        int eaves() {
            return cornice() + 8;
        }

        int towerTop() {
            return floor + 36;
        }

        /** Top of the dome's drum. */
        int drum() {
            return cornice() + 15;
        }

        int top() {
            return drum() + DOME + 6;
        }
    }

    /**
     * One side of the court, drawn as the north one and turned for the others. {@code along} runs left to right and
     * {@code depth} away from the floor, both counted in cells from the floor's center lines.
     */
    private record Side(Turn turn, int cx, int cz) {

        void set(int along, int y, int depth, String block) {
            turn.set(cx + along, y, cz - 1 - depth, block);
        }

        void fill(int along0, int y0, int depth0, int along1, int y1, int depth1, String block) {
            turn.fill(cx + along0, y0, cz - 1 - depth0, cx + along1, y1, cz - 1 - depth1, block);
        }

        /** {@code ascent} is meant for the north side and turns with it. */
        String stairs(String id, Facing ascent, boolean upsideDown) {
            return Blocks.stairs(id, turn.face(ascent), upsideDown);
        }
    }

    private ColorChaosHall() {
    }

    public static Voxels build(ColorChaosSettings settings) {
        MinigameArenaSpec arena = settings.arena();
        int cx = settings.centerX();
        int cz = settings.centerZ();
        // how far the arena box reaches from the floor's center lines on its farthest side
        int box = Math.max(Math.max(arena.maxX() - cx, cx - 1 - arena.minX()),
                Math.max(arena.maxZ() - cz, cz - 1 - arena.minZ()));
        // a player at the box edge hangs a cell over it, so the stonework starts two out; whole bays put a column
        // every eight blocks right up to the towers
        Hall hall = new Hall(settings.floorY(), Math.ceilDiv(Math.max(box + 2, CLEAR), BAY) * BAY);
        int reach = hall.outer() + DOME + 2;
        Voxels v = new Voxels(cx - reach, hall.ground(), cz - reach, cx + reach - 1, hall.top(), cz + reach - 1);

        // pass by pass, so that wherever two sides meet the later pass wins the same way at every corner
        v.quarters(2 * cx - 1, 2 * cz - 1, turn -> pit(new Side(turn, cx, cz), hall));
        v.quarters(2 * cx - 1, 2 * cz - 1, turn -> {
            Side side = new Side(turn, cx, cz);
            backWall(side, hall);
            facade(side, hall);
            apse(side, hall);
            gallery(side, hall);
            arcade(side, hall);
            balustrade(side, hall);
        });
        v.quarters(2 * cx - 1, 2 * cz - 1, turn -> {
            Side side = new Side(turn, cx, cz);
            tower(side, hall);
            cypress(side, hall);
            if (turn.quarters() == 0) {
                pediment(side, hall);
                dome(side, hall);
            } else {
                halfDome(side, hall);
            }
        });
        texture(v, cx, cz);
        return v;
    }

    /** Mixes stones of one tone into the large surfaces, picked in one side's coordinates so all four sides match. */
    private static void texture(Voxels v, int cx, int cz) {
        for (int y = v.minY(); y <= v.maxY(); y++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int x = v.minX(); x <= v.maxX(); x++) {
                    if (v.isAir(x, y, z)) {
                        continue;
                    }
                    // doubled offsets from the floor's centre point, turned back onto the north side
                    int u = 2 * (x - cx) + 1;
                    int w = 2 * (z - cz) + 1;
                    while (u < w || u >= -w) {
                        int turned = u;
                        u = -w;
                        w = turned;
                    }
                    v.set(x, y, z, textured(v.get(x, y, z), Math.floorDiv(u, 2), y, Math.floorDiv(w, 2)));
                }
            }
        }
    }

    private static String textured(String state, int x, int y, int z) {
        int bracket = state.indexOf('[');
        String id = state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
        return switch (id) {
            case INLAY -> Texture.mix(x, y, z, 2, INLAY, INLAY, INLAY, "deepslate_bricks");
            // bricks only: a plain stone in between reads as a patched hole
            case STONE -> Texture.mix(x, y, z, 3, STONE, STONE, "cracked_stone_bricks");
            case DARK -> Texture.mix(x, y, z, 2, DARK, DARK, DARK, "cracked_deepslate_tiles", "deepslate_bricks");
            case DARK_STAIRS -> Texture.mix(x, y, z, 2, DARK_STAIRS, DARK_STAIRS, DARK_STAIRS, "deepslate_brick_stairs")
                    + state.substring(bracket);
            default -> state;
        };
    }

    /**
     * The paving from the middle out to the retaining wall, laid over the plain ground the settings paint. Squares
     * every four rings frame each floor size from below, the bands between them take turns in two stones; diagonals
     * and a rosette mark the middle.
     */
    private static void pit(Side side, Hall hall) {
        int wall = hall.inner();
        for (int depth = 0; depth < wall; depth++) {
            for (int along = -1 - depth; along <= depth; along++) {
                int across = along < 0 ? -1 - along : along;
                String block = across + depth <= 3 ? WALL
                        : across == depth || depth % 4 == 0 ? INLAY : depth / 4 % 2 == 0 ? PAVING_BAND : PAVING;
                side.set(along, hall.ground(), depth, block);
            }
        }
        side.fill(-1 - wall, hall.ground(), wall, wall, hall.ground() + 1, wall, INLAY);
        side.fill(-1 - wall, hall.ground() + 2, wall, wall, hall.floor(), wall, STONE);
        side.fill(-1 - wall, hall.terrace(), wall, wall, hall.terrace(), wall, TRIM);
        // strips under the balustrade's pedestals carry the columns' rhythm down into the pit
        for (int along : columns(hall)) {
            side.fill(along, hall.ground() + 2, wall, along, hall.floor(), wall, TRIM);
        }
        for (int depth = wall + 1; depth <= hall.outer(); depth++) {
            side.fill(-1 - depth, hall.terrace(), depth, depth, hall.terrace(), depth, PAVING);
        }
    }

    /** Column centres along a side: eight apart, and the middle bay one wider, as a side is an even width. */
    private static int[] columns(Hall hall) {
        int perHalf = hall.inner() / BAY;
        int[] columns = new int[2 * perHalf];
        for (int i = 0; i < perHalf; i++) {
            columns[2 * i] = BAY / 2 + i * BAY;
            columns[2 * i + 1] = -1 - columns[2 * i];
        }
        return columns;
    }

    /** The middle of the bay on a column's outer side; the last one leans on the tower. */
    private static int bay(int column) {
        return column > 0 ? column + BAY / 2 : column - BAY / 2;
    }

    /** Posts between pedestals, with a lantern on every pedestal. */
    private static void balustrade(Side side, Hall hall) {
        int depth = hall.inner();
        int y = hall.walk();
        side.fill(-depth, y, depth, depth - 1, y, depth, BALUSTER);
        side.fill(-depth, y + 1, depth, depth - 1, y + 1, depth, RAIL);
        pedestal(side, -depth, y, depth);
        pedestal(side, depth - 1, y, depth);
        for (int along : columns(hall)) {
            pedestal(side, along, y, depth);
        }
    }

    private static void pedestal(Side side, int along, int y, int depth) {
        side.fill(along, y, depth, along, y + 1, depth, TRIM);
        side.set(along, y + 2, depth, LANTERN);
    }

    /**
     * Columns carrying pointed arches, then architrave, frieze, cornice and a balustraded attic, with the gallery roof
     * rising behind it.
     */
    private static void arcade(Side side, Hall hall) {
        int front = hall.front();
        int a = hall.capital();
        side.fill(-front, a, front, front - 1, a + 2, front + 2, STONE);
        side.fill(-front, a + 3, front, front - 1, a + 3, front + 2, TRIM);
        side.fill(-front, a + 4, front, front - 1, a + 4, front + 2, WALL);
        side.fill(-front, a + 5, front, front - 1, a + 5, front + 2, TRIM);
        // stairs jutting out over the columns, turning the inside corners of the court
        ring(side, a + 5, front - 1, side.stairs(TRIM_STAIRS, Facing.NORTH, true), "inner_left");

        arch(side, -3, 2, a, front, front + 2, TRIM_STAIRS, CARVED);
        for (int along : columns(hall)) {
            column(side, hall, along);
            side.set(along, a + 4, front, CARVED);
            int middle = bay(along);
            arch(side, middle - 2, middle + 2, a, front, front + 2, TRIM_STAIRS, CARVED);
            side.set(middle, a + 1, front + 1, CHAIN);
            side.set(middle, a, front + 1, Blocks.hanging(LANTERN));
        }

        int attic = a + 6;
        side.fill(-front, attic, front, front - 1, attic, front, BALUSTER);
        side.fill(-front, attic + 1, front, front - 1, attic + 1, front, RAIL);
        for (int along : columns(hall)) {
            side.fill(along, attic, front, along, attic + 1, front, TRIM);
            side.set(along, attic + 2, front, CARVED);
        }
        // a stair on a tile, so each step of the slope touches the one below
        for (int step = 0; step <= GALLERY + 1; step++) {
            int depth = front + 1 + step;
            side.fill(-front, attic + step, depth, front - 1, attic + step, depth,
                    side.stairs(DARK_STAIRS, Facing.NORTH, false));
            side.fill(-front, attic + step - 1, depth, front - 1, attic + step - 1, depth, step == 0 ? TRIM : DARK);
        }
    }

    /**
     * Stairs round a whole ring: each side turns the corner at its left end and leaves its right end to the next side.
     * Nothing updates the blocks after painting, so the corner's shape is written out.
     */
    private static void ring(Side side, int y, int depth, String stairs, String corner) {
        side.set(-1 - depth, y, depth, shaped(stairs, corner));
        side.fill(-depth, y, depth, depth - 1, y, depth, stairs);
    }

    private static String shaped(String stairs, String shape) {
        return stairs.substring(0, stairs.length() - 1) + ",shape=" + shape + "]";
    }

    /** Plinth, base, a plus-shaped shaft that reads as round, and a carved capital. */
    private static void column(Side side, Hall hall, int along) {
        int front = hall.front();
        int y = hall.walk();
        side.fill(along - 1, y, front, along + 1, y, front + 2, INLAY);
        side.fill(along - 1, y + 1, front, along + 1, y + 1, front + 2, TRIM);
        side.fill(along, y + 2, front, along, hall.capital() - 1, front + 2, SHAFT);
        side.fill(along - 1, y + 2, front + 1, along + 1, hall.capital() - 1, front + 1, SHAFT);
        side.fill(along - 1, hall.capital(), front, along + 1, hall.capital(), front + 2, CARVED);
    }

    /**
     * A pointed arch over {@code left..right} springing at row {@code y}: upside-down stairs step in from both sides
     * until they meet, and a keystone closes the point, one block over an odd span and two over an even one.
     */
    private static void arch(Side side, int left, int right, int y, int depth0, int depth1, String stairs,
                             String keystone) {
        String west = side.stairs(stairs, Facing.WEST, true);
        String east = side.stairs(stairs, Facing.EAST, true);
        int lo = left;
        int hi = right;
        int row = y;
        for (; lo < hi; lo++, hi--, row++) {
            side.fill(lo, row, depth0, hi, row, depth1, Voxels.AIR);
            side.fill(lo, row, depth0, lo, row, depth1, west);
            side.fill(hi, row, depth0, hi, row, depth1, east);
        }
        side.fill(hi, row, depth0, lo, row, depth1, keystone);
    }

    /** A vaulted gallery: quartz ceiling, and pilasters with a lamp on the back wall behind the columns. */
    private static void gallery(Side side, Hall hall) {
        int front = hall.front();
        int ceiling = hall.capital() + 3;
        side.fill(-front, ceiling, front + 3, front - 1, ceiling, hall.back() - 1, TRIM);
        for (int along : columns(hall)) {
            side.fill(along, hall.walk(), hall.back() - 1, along, ceiling - 1, hall.back() - 1, TRIM);
            side.set(along, hall.walk() + 4, hall.back() - 2, CARVED);
            side.set(along, hall.walk() + 5, hall.back() - 2, LANTERN);
        }
    }

    /** Two blocks thick, with a dark door behind every arch and a slit window over each of the narrow ones. */
    private static void backWall(Side side, Hall hall) {
        int back = hall.back();
        int end = hall.outer();
        // layer by layer: the outer layer's ends are the next sides' corners, which have a plinth there
        side.fill(-1 - back, hall.ground() + 1, back, back, hall.eaves(), back, STONE);
        side.fill(-1 - end, hall.terrace() + 1, end, end, hall.eaves(), end, STONE);
        side.fill(-1 - end, hall.ground() + 1, end, end, hall.terrace(), end, INLAY);
        side.fill(-1 - end, hall.eaves() + 1, back, end, hall.eaves() + 1, end, TRIM);
        door(side, hall, -2, 1);
        for (int along : columns(hall)) {
            int middle = bay(along);
            door(side, hall, middle - 1, middle + 1);
            int y = hall.walk() + 9;
            side.fill(middle - 1, y - 1, back, middle + 1, y - 1, back, TRIM);
            side.fill(middle, y, back, middle, y + 3, back, Voxels.AIR);
            side.fill(middle, y, back + 1, middle, y + 3, back + 1, DARK);
        }
    }

    private static void door(Side side, Hall hall, int left, int right) {
        int back = hall.back();
        int spring = hall.walk() + right - left + 2;
        side.fill(left, hall.walk(), back, right, spring - 1, back, Voxels.AIR);
        side.fill(left, hall.walk(), back + 1, right, spring + 2, back + 1, DARK);
        arch(side, left, right, spring, back, back, STONE_STAIRS, TRIM);
    }

    /**
     * The outside of the back wall: a plinth with a sloped cap, a pilaster at every column and quoins at the corners,
     * string courses under the windows, an upper window in each bay and a cornice jutting over the eaves.
     */
    private static void facade(Side side, Hall hall) {
        int face = hall.outer() + 1;
        side.fill(-1 - face, hall.ground() + 1, face, face, hall.terrace(), face, INLAY);
        ring(side, hall.walk(), face, side.stairs(TRIM_STAIRS, Facing.SOUTH, false), "outer_left");
        for (int along : columns(hall)) {
            side.fill(along, hall.walk() + 1, face, along, hall.eaves() - 1, face, TRIM);
        }
        side.fill(-1 - face, hall.walk() + 1, face, -face, hall.eaves() - 1, face, TRIM);
        side.fill(face - 1, hall.walk() + 1, face, face, hall.eaves() - 1, face, TRIM);
        side.fill(-1 - face, hall.walk() + 8, face, face, hall.walk() + 8, face, TRIM);
        side.fill(-1 - face, hall.capital() + 4, face, face, hall.capital() + 4, face, TRIM);
        side.fill(-1 - face, hall.eaves(), face, face, hall.eaves() + 1, face, TRIM);
        ring(side, hall.eaves() + 1, face + 1, side.stairs(TRIM_STAIRS, Facing.SOUTH, true), "outer_left");

        int y = hall.capital() + 5;
        for (int along : columns(hall)) {
            int middle = bay(along);
            // the two bays beside the apse stay blind
            if (Math.abs(2 * middle + 1) <= 2 * BAY + 1) {
                continue;
            }
            side.fill(middle - 1, y, hall.outer(), middle + 1, y + 4, hall.outer(), Voxels.AIR);
            side.fill(middle - 1, y, hall.back(), middle + 1, y + 4, hall.back(), DARK);
            side.set(middle, y + 5, hall.outer(), CARVED);
        }
    }

    /**
     * A half-round apse on the ground outside the middle of every side, as tall as the arcade, with a tall window
     * between each pair of pilasters. The dome's drum rises from the north one; the others carry a half dome.
     */
    private static void apse(Side side, Hall hall) {
        for (int depth = hall.outer() + 1; depth <= hall.back() + DOME; depth++) {
            for (int along = -DOME - 1; along <= DOME; along++) {
                int d2 = round2(hall, along, depth);
                if (d2 > 4 * DOME * DOME) {
                    continue;
                }
                side.fill(along, hall.ground() + 1, depth, along, hall.cornice(), depth, STONE);
                if (d2 > 4 * (DOME - 1) * (DOME - 1)) {
                    side.fill(along, hall.ground() + 1, depth, along, hall.terrace(), depth, INLAY);
                    side.set(along, hall.walk(), depth, TRIM);
                    side.set(along, hall.cornice(), depth, TRIM);
                    rim(side, hall, along, depth, hall.walk(), hall.cornice(), hall.walk() + 3, hall.walk() + 11);
                }
            }
        }
    }

    private static void halfDome(Side side, Hall hall) {
        for (int depth = hall.outer() + 1; depth <= hall.back() + DOME; depth++) {
            for (int along = -DOME - 1; along <= DOME; along++) {
                vault(side, hall, along, depth, hall.cornice() + 1);
            }
        }
    }

    /** Squared distance from the axis of the dome and the apses, in half cells; the axis is the back wall's middle. */
    private static int round2(Hall hall, int along, int depth) {
        int dx = 2 * along + 1;
        int dz = 2 * (depth - hall.back()) - 1;
        return dx * dx + dz * dz;
    }

    /** A cell on the rim of an apse or the drum: a pilaster every 45 degrees and a window between each pair. */
    private static void rim(Side side, Hall hall, int along, int depth, int from, int to, int sill, int lintel) {
        double degrees = Math.toDegrees(Math.atan2(2 * (depth - hall.back()) - 1, 2 * along + 1));
        double sector = Math.floorMod(Math.round(degrees * 2), 90) / 2.0;
        if (sector < 4 || sector > 41) {
            side.fill(along, from, depth, along, to, depth, TRIM);
        } else if (sector > 15 && sector < 30) {
            side.fill(along, sill, depth, along, lintel, depth, DARK);
        }
    }

    /** One column of a dark vault over {@code base}, with quartz ribs on the diagonals. */
    private static void vault(Side side, Hall hall, int along, int depth, int base) {
        int dx = 2 * along + 1;
        int dz = 2 * (depth - hall.back()) - 1;
        for (int k = 0; (2 * k + 1) * (2 * k + 1) + dx * dx + dz * dz <= 4 * DOME * DOME; k++) {
            side.set(along, base + k, depth, Math.abs(dx) == Math.abs(dz) ? TRIM : DARK);
        }
    }

    /**
     * A square tower behind the corner of the court: a stone shaft, a ledge, then a pale belfry stage with a dark
     * opening to each side under a stepped roof.
     */
    private static void tower(Side side, Hall hall) {
        int lo = hall.front();
        int hi = lo + TOWER - 1;
        int middle = lo + TOWER / 2;
        int bottom = hall.terrace();
        int top = hall.towerTop();
        int sill = top - 6;
        side.fill(lo, bottom, lo, hi, sill - 2, hi, STONE);
        side.fill(lo, sill - 1, lo, hi, top, hi, WALL);
        // hollow above its own floor, so the shaft never opens onto the void under the terrace
        side.fill(lo + 1, bottom + 1, lo + 1, hi - 1, top, hi - 1, Voxels.AIR);
        for (int along : new int[]{lo, hi}) {
            for (int depth : new int[]{lo, hi}) {
                side.fill(along, bottom, depth, along, top, depth, TRIM);
            }
        }
        String ledge = Blocks.slab("smooth_quartz_slab", true);
        side.fill(lo - 1, sill - 1, lo - 1, hi + 1, sill - 1, lo - 1, ledge);
        side.fill(lo - 1, sill - 1, hi + 1, hi + 1, sill - 1, hi + 1, ledge);
        side.fill(lo - 1, sill - 1, lo, lo - 1, sill - 1, hi, ledge);
        side.fill(hi + 1, sill - 1, lo, hi + 1, sill - 1, hi, ledge);
        for (int face : new int[]{lo, hi}) {
            // the dark backing stands on the sill and reaches the keystone, so it is held at both ends
            int inside = face == lo ? lo + 1 : hi - 1;
            side.fill(middle - 1, sill, face, middle + 1, sill, face, TRIM);
            side.fill(middle - 1, sill + 1, face, middle + 1, top - 2, face, Voxels.AIR);
            side.fill(middle - 1, sill, inside, middle + 1, top - 1, inside, DARK);
            side.set(middle, top - 1, face, CARVED);
            side.fill(face, sill, middle - 1, face, sill, middle + 1, TRIM);
            side.fill(face, sill + 1, middle - 1, face, top - 2, middle + 1, Voxels.AIR);
            side.fill(inside, sill, middle - 1, inside, top - 1, middle + 1, DARK);
            side.set(face, top - 1, middle, CARVED);
        }
        side.fill(lo - 1, top + 1, lo - 1, hi + 1, top + 1, hi + 1, TRIM);

        for (int step = 0; step <= TOWER / 2; step++) {
            int low = lo + step;
            int high = hi - step;
            int y = top + 2 + step;
            side.fill(low, y, low, high, y, high, DARK);
            if (low < high) {
                String northward = side.stairs(DARK_STAIRS, Facing.NORTH, false);
                String southward = side.stairs(DARK_STAIRS, Facing.SOUTH, false);
                side.fill(low + 1, y, low, high - 1, y, low, northward);
                side.fill(low + 1, y, high, high - 1, y, high, southward);
                side.fill(low, y, low + 1, low, y, high - 1, side.stairs(DARK_STAIRS, Facing.EAST, false));
                side.fill(high, y, low + 1, high, y, high - 1, side.stairs(DARK_STAIRS, Facing.WEST, false));
                side.set(low, y, low, shaped(northward, "outer_right"));
                side.set(high, y, low, shaped(northward, "outer_left"));
                side.set(low, y, high, shaped(southward, "outer_left"));
                side.set(high, y, high, shaped(southward, "outer_right"));
            }
        }
        side.set(middle, top + 3 + TOWER / 2, middle, CARVED);
    }

    /** A cypress in a planter where the balustrades of two sides meet, in front of the tower. */
    private static void cypress(Side side, Hall hall) {
        int middle = hall.inner() + 1;
        int y = hall.walk();
        side.fill(middle - 1, y, middle - 1, middle + 1, y, middle + 1, TRIM);
        for (int layer = 0; layer < CYPRESS.length; layer++) {
            int row = y + 1 + layer;
            int spread = Math.min(CYPRESS[layer], 1);
            side.fill(middle - spread, row, middle, middle + spread, row, middle, NEEDLES);
            side.fill(middle, row, middle - spread, middle, row, middle + spread, NEEDLES);
            if (CYPRESS[layer] == 2) {
                side.fill(middle - 1, row, middle - 1, middle + 1, row, middle + 1, NEEDLES);
            }
        }
    }

    /** A gable over the middle three bays of the north side, with a round window. */
    private static void pediment(Side side, Hall hall) {
        int front = hall.front();
        int base = hall.cornice() + 1;
        side.fill(-PEDIMENT, base, front, PEDIMENT - 1, base + 2, front, Voxels.AIR);
        for (int row = 0; row < PEDIMENT / 2; row++) {
            int half = PEDIMENT - 2 * row;
            int y = base + row;
            side.fill(-half, y, front - 1, half - 1, y, front, WALL);
            // a step is two cells long: tiling both keeps the sloped edge one unbroken dark line
            side.fill(-half + 1, y, front - 1, -half + 1, y, front, DARK);
            side.fill(half - 2, y, front - 1, half - 2, y, front, DARK);
            side.fill(-half, y, front - 1, -half, y, front, side.stairs(DARK_STAIRS, Facing.EAST, false));
            side.fill(half - 1, y, front - 1, half - 1, y, front, side.stairs(DARK_STAIRS, Facing.WEST, false));
        }
        side.fill(-1, base + PEDIMENT / 2, front - 1, 0, base + PEDIMENT / 2, front, TRIM);
        side.fill(-1, base + 2, front - 1, 0, base + 5, front - 1, TRIM);
        side.fill(-2, base + 3, front - 1, 1, base + 4, front - 1, TRIM);
        side.fill(-1, base + 3, front - 1, 0, base + 4, front - 1, DARK);
    }

    /**
     * A dark dome on a drum over the north back wall and apse: higher than anything else, so it shows from every part
     * of the floor.
     */
    private static void dome(Side side, Hall hall) {
        for (int depth = hall.back() - DOME; depth <= hall.back() + DOME + 1; depth++) {
            for (int along = -DOME - 1; along <= DOME; along++) {
                int d2 = round2(hall, along, depth);
                if (d2 <= 4 * (DOME + 1) * (DOME + 1)) {
                    side.set(along, hall.drum() + 1, depth, TRIM);
                }
                if (d2 > 4 * DOME * DOME) {
                    continue;
                }
                side.fill(along, hall.cornice() + 1, depth, along, hall.drum(), depth, WALL);
                if (d2 > 4 * (DOME - 1) * (DOME - 1)) {
                    rim(side, hall, along, depth, hall.cornice() + 1, hall.drum(), hall.drum() - 6, hall.drum() - 2);
                }
                vault(side, hall, along, depth, hall.drum() + 2);
            }
        }
        int crown = hall.drum() + 2 + DOME;
        side.fill(-1, crown, hall.back(), 0, crown, hall.back() + 1, TRIM);
        side.fill(-1, crown + 1, hall.back(), 0, crown + 1, hall.back() + 1, LANTERN);
        side.fill(-1, crown + 2, hall.back(), 0, crown + 2, hall.back() + 1, TRIM);
        side.fill(-1, crown + 3, hall.back(), 0, crown + 3, hall.back() + 1, CARVED);
    }
}
