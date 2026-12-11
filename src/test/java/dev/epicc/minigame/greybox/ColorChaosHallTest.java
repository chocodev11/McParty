package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ColorChaosSettings;
import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColorChaosHallTest {

    /** The plaza spec: the ground, where eliminated players fall, lies 4 under the floor. */
    private static final int DROP = 4;
    /** The plaza spec: nothing to jump to within six blocks of the largest floor. */
    private static final int CLEAR = ColorChaosSettings.MAX_FLOOR / 2 + 6;
    /** The top of the arcade's cornice, up to which all four sides are built alike. */
    private static final int CORNICE = 19;
    private static final Set<String> NEUTRAL = Set.of(
            "smooth_stone", "polished_andesite", "andesite", "stone_bricks", "cracked_stone_bricks",
            "stone_brick_stairs", "stone_brick_wall", "smooth_quartz", "smooth_quartz_stairs", "smooth_quartz_slab",
            "quartz_pillar", "chiseled_quartz_block", "polished_deepslate", "deepslate_bricks",
            "deepslate_brick_stairs", "deepslate_tiles", "cracked_deepslate_tiles", "deepslate_tile_stairs");
    /** Small, far from the floor and nothing like its concrete: lanterns on their chains and the cypresses. */
    private static final Set<String> ACCENTS = Set.of("lantern", "iron_chain", "spruce_leaves");

    /** The config.yml defaults, then a tighter and a wider arena box somewhere else. */
    private static final List<ColorChaosSettings> CONFIGS = List.of(
            config(0, 0, 64, 30),
            config(-200, 33, 120, 22),
            config(57, 91, 80, 45));

    @Test
    void theFallSpaceIsOpenDownToThePaving() {
        for (ColorChaosSettings settings : CONFIGS) {
            int wall = retainingWall(settings);
            int box = settings.arena().maxX() - settings.centerX();
            // a player at the box edge hangs a cell over it
            assertTrue(wall >= Math.max(CLEAR, box + 2), "retaining wall at ring " + wall);
            ColorChaosHall.build(settings).forEach((x, y, z, state) -> {
                if (ring(settings, x, z) < wall) {
                    assertEquals(settings.floorY() - DROP, y, state + " at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void aGliderAtTheArenaWallHasNothingToLandOn() {
        for (ColorChaosSettings settings : CONFIGS) {
            MinigameArenaSpec arena = settings.arena();
            ColorChaosHall.build(settings).forEach((x, y, z, state) -> {
                // one block past the box still carries a player standing at its edge
                if (x >= arena.minX() - 1 && x <= arena.maxX() + 1 && z >= arena.minZ() - 1 && z <= arena.maxZ() + 1) {
                    assertTrue(y <= settings.floorY() - DROP, state + " at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void eliminatedPlayersLandOnPavingInsideAClosedWall() {
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            int wall = retainingWall(settings);
            int ground = settings.floorY() - DROP;
            for (int x = settings.centerX() - wall - 1; x <= settings.centerX() + wall; x++) {
                for (int z = settings.centerZ() - wall - 1; z <= settings.centerZ() + wall; z++) {
                    int out = ring(settings, x, z);
                    assertFalse(v.isAir(x, ground, z), "hole in the paving at " + x + " " + z);
                    for (int y = ground; out == wall && y <= settings.floorY() + 1; y++) {
                        assertFalse(v.isAir(x, y, z), "gap in the retaining wall at " + x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    @Test
    void everyStairHasTheShapeTheGameWouldGiveIt() {
        // painting skips physics, so a wrong or missing corner shape would stay on screen
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            v.forEach((x, y, z, state) -> {
                if (id(state).endsWith("stairs")) {
                    String written = state.contains("shape=") ? property(state, "shape") : "straight";
                    assertEquals(shape(v, x, y, z), written, state + " at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void nothingReadsAsAFloorColour() {
        ColorChaosHall.build(CONFIGS.getFirst()).forEach((x, y, z, state) ->
                assertTrue(NEUTRAL.contains(id(state)) || ACCENTS.contains(id(state)),
                        state + " could be read as a floor colour"));
    }

    @Test
    void lanternsHangOrStandAndLeavesStay() {
        // nothing is updated while painting; the first neighbour update would drop a lantern whose holder has no
        // sturdy centre (LanternBlock#canSurvive): a whole block, or a vertical chain for one that hangs
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            v.forEach((x, y, z, state) -> {
                if (id(state).equals("lantern")) {
                    boolean hanging = state.contains("hanging=true");
                    String holder = v.get(x, hanging ? y + 1 : y - 1, z);
                    assertTrue(wholeBlock(holder) || (hanging && id(holder).equals("iron_chain")
                                    && property(holder, "axis").equals("y")),
                            state + " at " + x + " " + y + " " + z + " hangs on or stands on " + holder);
                } else if (id(state).endsWith("leaves")) {
                    assertEquals("true", property(state, "persistent"), "decaying leaves at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void theHallClosesTheViewAllRound() {
        double corner = ColorChaosSettings.MAX_FLOOR / 2.0 - 0.5;
        double[][] eyes = {{0, 0}, {corner, corner}, {-corner, corner}, {corner, -corner}, {-corner, -corner}};
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            for (double[] eye : eyes) {
                // eye level, through the doors, through the slit windows, the attic and just under the eaves
                for (int height : new int[]{2, 4, 12, 20, 26}) {
                    int y = settings.floorY() + height;
                    for (int degrees = 0; degrees < 360; degrees += 2) {
                        double dx = Math.cos(Math.toRadians(degrees));
                        double dz = Math.sin(Math.toRadians(degrees));
                        boolean hit = false;
                        for (double d = 0; d < 150 && !hit; d += 0.25) {
                            hit = !v.isAir((int) Math.floor(settings.centerX() + eye[0] + dx * d), y,
                                    (int) Math.floor(settings.centerZ() + eye[1] + dz * d));
                        }
                        assertTrue(hit, "open sky at " + degrees + " degrees from " + eye[0] + " " + height + " "
                                + eye[1]);
                    }
                }
            }
        }
    }

    @Test
    void everySideIsTheSameUpToTheCornice() {
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            int cx = settings.centerX();
            int cz = settings.centerZ();
            v.forEach((x, y, z, state) -> {
                if (y <= settings.floorY() + CORNICE) {
                    // a quarter turn about the floor's centre
                    String turned = v.get(cx + cz - 1 - z, y, cz - cx + x);
                    assertEquals(turn(state), turned, "at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void onlyTheNorthSideRisesOverTheTowers() {
        for (ColorChaosSettings settings : CONFIGS) {
            int[] tops = new int[4];
            Arrays.fill(tops, Integer.MIN_VALUE);
            ColorChaosHall.build(settings).forEach((x, y, z, state) -> {
                int quarter = quarter(settings, x, z);
                tops[quarter] = Math.max(tops[quarter], y);
            });
            for (int quarter = 1; quarter < 4; quarter++) {
                assertTrue(tops[0] >= tops[quarter] + 2, "north top " + tops[0] + ", quarter " + quarter + " top "
                        + tops[quarter]);
            }
        }
    }

    @Test
    void nothingFloats() {
        for (ColorChaosSettings settings : CONFIGS) {
            Voxels v = ColorChaosHall.build(settings);
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            int[] start = {settings.centerX(), settings.floorY() - DROP, settings.centerZ()};
            seen.add(Walk.key(start[0], start[1], start[2]));
            queue.add(start);
            int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            while (!queue.isEmpty()) {
                int[] at = queue.poll();
                for (int[] side : sides) {
                    int[] next = {at[0] + side[0], at[1] + side[1], at[2] + side[2]};
                    if (!v.isAir(next[0], next[1], next[2]) && seen.add(Walk.key(next[0], next[1], next[2]))) {
                        queue.add(next);
                    }
                }
            }
            assertEquals(v.count(), seen.size());
        }
    }

    @Test
    void isSmallEnoughToCloneForEveryParty() {
        for (ColorChaosSettings settings : CONFIGS) {
            int count = ColorChaosHall.build(settings).count();
            assertTrue(count < 150_000, count + " blocks");
        }
    }

    private static ColorChaosSettings config(int centerX, int centerZ, int floorY, int box) {
        MinigameArenaSpec arena = new MinigameArenaSpec("color_chaos_arena", centerX + 0.5, floorY + 1, centerZ + 0.5,
                0.0f, 0.0f, centerX - box, floorY - 14, centerZ - box, centerX + box, floorY + 26, centerZ + box);
        ColorChaosSettings settings = new ColorChaosSettings(arena, floorY, 0, 80, 30, 5, 12, 75, 40, 10, 3,
                3, 6, 5, 2, 2, 3, 2);
        assertTrue(settings.isValid(), "the test config itself is invalid");
        return settings;
    }

    /** The first ring east of the floor's centre where stone stands at floor height. */
    private static int retainingWall(ColorChaosSettings settings) {
        Voxels v = ColorChaosHall.build(settings);
        int ring = 0;
        while (v.isAir(settings.centerX() + ring, settings.floorY(), settings.centerZ())) {
            ring++;
        }
        return ring;
    }

    /** How many cells out from the floor's centre lines a column is; the floor itself is rings 0 to 19. */
    private static int ring(ColorChaosSettings settings, int x, int z) {
        int dx = x >= settings.centerX() ? x - settings.centerX() : settings.centerX() - 1 - x;
        int dz = z >= settings.centerZ() ? z - settings.centerZ() : settings.centerZ() - 1 - z;
        return Math.max(dx, dz);
    }

    /** 0 north, then east, south and west; a column on a diagonal counts for the side clockwise of it. */
    private static int quarter(ColorChaosSettings settings, int x, int z) {
        int dx = 2 * (x - settings.centerX()) + 1;
        int dz = 2 * (z - settings.centerZ()) + 1;
        if (-dz >= Math.abs(dx) && dx < -dz) {
            return 0;
        }
        if (dx >= Math.abs(dz) && dz < dx) {
            return 1;
        }
        if (dz >= Math.abs(dx) && -dx < dz) {
            return 2;
        }
        return 3;
    }

    /** The hall's stone in whole blocks: stairs, slabs and wall posts leave a lantern's centre unsupported. */
    private static boolean wholeBlock(String state) {
        String id = id(state);
        return NEUTRAL.contains(id) && !id.endsWith("stairs") && !id.endsWith("slab") && !id.endsWith("wall");
    }

    private static String id(String state) {
        int bracket = state.indexOf('[');
        return state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
    }

    private static String property(String state, String name) {
        int from = state.indexOf(name + "=") + name.length() + 1;
        int comma = state.indexOf(',', from);
        return state.substring(from, comma < 0 ? state.indexOf(']', from) : comma);
    }

    /** StairBlock#getStairsShape: a crosswise stair of the same half behind or ahead bends this one. */
    private static String shape(Voxels v, int x, int y, int z) {
        String stair = v.get(x, y, z);
        Facing facing = facing(stair);
        String behind = v.get(x + facing.dx(), y, z + facing.dz());
        if (crosswise(stair, behind) && !continues(stair, v, x, y, z, facing(behind).opposite())) {
            return facing(behind) == facing.turn(-1) ? "outer_left" : "outer_right";
        }
        String ahead = v.get(x - facing.dx(), y, z - facing.dz());
        if (crosswise(stair, ahead) && !continues(stair, v, x, y, z, facing(ahead))) {
            return facing(ahead) == facing.turn(-1) ? "inner_left" : "inner_right";
        }
        return "straight";
    }

    private static Facing facing(String stair) {
        return Facing.valueOf(property(stair, "facing").toUpperCase(Locale.ROOT));
    }

    private static boolean crosswise(String stair, String other) {
        return id(other).endsWith("stairs") && property(other, "half").equals(property(stair, "half"))
                && (facing(other).dx() == 0) != (facing(stair).dx() == 0);
    }

    /** Whether the neighbour on that side is more of the same straight run, which holds the stair straight. */
    private static boolean continues(String stair, Voxels v, int x, int y, int z, Facing side) {
        String other = v.get(x + side.dx(), y, z + side.dz());
        return id(other).endsWith("stairs") && facing(other) == facing(stair)
                && property(other, "half").equals(property(stair, "half"));
    }

    /** The same state seen after a clockwise quarter turn. */
    private static String turn(String state) {
        for (Facing facing : Facing.values()) {
            String property = "facing=" + facing.id();
            if (state.contains(property)) {
                return state.replace(property, "facing=" + facing.turn(1).id());
            }
        }
        return state;
    }
}
