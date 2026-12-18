package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpleefSkyTest {

    private static final String SNOW = "minecraft:snow_block";
    private static final String WOOL = "minecraft:white_wool";
    private static final String CALCITE = "minecraft:calcite";
    private static final String GREY = "minecraft:light_gray_wool";
    private static final Set<String> CLOUDS = Set.of(WOOL, CALCITE, GREY);
    private static final int BOTTOM = SpleefSky.BOTTOM;
    private static final int TOP = SpleefSky.TOP;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final GreyboxMap map = SpleefSky.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();

    private static boolean isLight(String state) {
        return state.startsWith("minecraft:light[");
    }

    private static boolean inBox(MinigameArenaSpec arena, int x, int z) {
        return x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ();
    }

    private static int xOf(long key) {
        return (short) (key >> 32 & 0xFFFF);
    }

    private static int zOf(long key) {
        return (short) (key & 0xFFFF);
    }

    /** Which of eight 45 degree sides of the spawn column the block lies on. */
    private static int octant(int x, int z) {
        double angle = Math.atan2(z, x);
        return (int) Math.floor((angle < 0 ? angle + 2.0 * Math.PI : angle) / (Math.PI / 4)) % 8;
    }

    /** Distance from the centre of the block to the arena spawn column. */
    private double fromSpawn(int x, int z) {
        return Math.hypot(x + 0.5 - arena.spawnX(), z + 0.5 - arena.spawnZ());
    }

    private Set<Long> columns(int y) {
        return columnsOf(v, y);
    }

    @Test
    void identifiesItselfAsTheSkyVariantOfSpleef() {
        assertEquals("spleef@sky", map.id());
        assertEquals("spleef_sky", map.template());
        assertEquals("Tầng Mây", map.name());
        assertEquals(SpleefSky.TEMPLATE, arena.template());
        assertTrue(arena.isValid());
    }

    @Test
    void holdsExactlyThreeBroadFloorsOfSnowAndNoSnowAnywhereElse() {
        TreeMap<Integer, Integer> perLayer = new TreeMap<>();
        v.forEach((x, y, z, state) -> {
            if (state.endsWith("snow_block")) {
                perLayer.merge(y, 1, Integer::sum);
            }
        });
        assertEquals(new TreeSet<>(List.of(BOTTOM, BOTTOM + SpleefSky.GAP, BOTTOM + 2 * SpleefSky.GAP)),
                new TreeSet<>(perLayer.keySet()), "snow layers " + perLayer);
        // the first map's floors hold about 800 blocks; these are cloud shaped, so a little less
        perLayer.forEach((y, count) -> assertTrue(count >= 650 && count <= 750, "floor at " + y + " has " + count));
    }

    @Test
    void everyFloorBlockStandsWithinNineteenOfTheSpawnColumn() {
        double[] furthest = {0.0};
        v.forEach((x, y, z, state) -> {
            if (state.equals(SNOW)) {
                furthest[0] = Math.max(furthest[0], fromSpawn(x, z));
            }
        });
        assertTrue(furthest[0] <= 19.5, "snow " + furthest[0] + " from the spawn column");
        assertTrue(furthest[0] >= 16.0, "the floors are only " + furthest[0] + " wide");
    }

    @Test
    void theBoxHoldsEveryFloorWithHeadroomOverTheTopOne() {
        v.forEach((x, y, z, state) -> {
            if (state.equals(SNOW)) {
                assertTrue(inBox(arena, x, z) && y >= arena.minY() && y <= arena.maxY(), "snow outside the box at " + x
                        + " " + y + " " + z);
            }
        });
        assertTrue(arena.maxY() >= TOP + 4 + 1, "headroom over the top floor: " + (arena.maxY() - TOP));
        assertTrue(arena.minY() < BOTTOM);
        assertEquals(arena.spawnX(), 0.5);
        assertEquals(arena.spawnZ(), 0.5);
        assertEquals(TOP + 1, arena.spawnY());
        assertEquals(SNOW, v.get((int) Math.floor(arena.spawnX()), TOP, (int) Math.floor(arena.spawnZ())),
                "the spawn stands on the top floor");
    }

    /** What {@code SpleefSettings.on} asks of the markers: one fall height and one evenly spaced floor per layer. */
    @Test
    void markersAreOneFallHeightAndOneFloorPerSnowLayer() {
        assertEquals(Set.of("fall", "floor"), new HashSet<>(map.markers().stream().map(Marker::kind).toList()),
                "the spawn ring comes from the game, so there is nothing else to mark");
        List<Marker> falls = map.markers("fall");
        assertEquals(1, falls.size());
        Marker fall = falls.getFirst();
        assertTrue(fall.y() < BOTTOM && fall.y() >= BOTTOM - 6, "fall height " + fall.y());
        assertTrue(fall.y() > arena.minY(), "the clamp would hold a faller above the fall height");
        assertTrue(inBox(arena, (int) Math.floor(fall.x()), (int) Math.floor(fall.z())));

        List<Integer> heights = map.markers("floor").stream().map(floor -> (int) Math.floor(floor.y())).distinct()
                .sorted().toList();
        assertEquals(SpleefSky.LAYERS, map.markers("floor").size());
        assertEquals(List.of(BOTTOM, BOTTOM + SpleefSky.GAP, BOTTOM + 2 * SpleefSky.GAP), heights,
                "one floor marker at each snow layer");
        int gap = (heights.getLast() - heights.getFirst()) / (heights.size() - 1);
        assertEquals(SpleefSky.GAP, gap);
        assertTrue(gap >= 9, "the floors are only " + gap + " apart, the first map's are 10");
        for (int i = 1; i < heights.size(); i++) {
            assertEquals(gap, heights.get(i) - heights.get(i - 1), "floors are evenly spaced");
        }
        for (Marker floor : map.markers("floor")) {
            assertTrue(inBox(arena, (int) Math.floor(floor.x()), (int) Math.floor(floor.z())));
            assertEquals(SNOW, v.get((int) Math.floor(floor.x()), (int) Math.floor(floor.y()),
                    (int) Math.floor(floor.z())), "a floor marker names the height of snow");
        }
        // the timeout ranks a player by floorDiv(blockY - bottom, gap): standing on a floor counts for that floor
        for (int layer = 0; layer < SpleefSky.LAYERS; layer++) {
            assertEquals(layer, Math.floorDiv(BOTTOM + layer * gap + 1 - heights.getFirst(), gap));
        }
        assertEquals(-1, Math.floorDiv((int) fall.y() - heights.getFirst(), gap), "a faller ranks under every floor");
    }

    @Test
    void aFallerIsOutLongBeforeTheCloudAndNothingStandsInTheBoxAboveIt() {
        double fall = map.markers("fall").getFirst().y();
        int[] highest = {Integer.MIN_VALUE};
        v.forEach((x, y, z, state) -> {
            if (inBox(arena, x, z) && !state.equals(SNOW) && !isLight(state)) {
                highest[0] = Math.max(highest[0], y);
                assertTrue(y <= fall - 7, "scenery in the box at " + x + " " + y + " " + z);
            }
        });
        assertTrue(highest[0] >= fall - 12, "no cloud under the arena: " + highest[0]);
    }

    /** White dominates; the only grey is a soft light one on the lowest row under a puff. */
    @Test
    void cloudsAreWhiteWithSoftGreyOnlyUnderneath() {
        int[] counts = new int[3];
        int[] strayGrey = {0};
        v.forEach((x, y, z, state) -> {
            if (!CLOUDS.contains(state)) {
                return;
            }
            counts[state.equals(WOOL) ? 0 : state.equals(CALCITE) ? 1 : 2]++;
            if (state.equals(GREY) && !v.isAir(x, y - 1, z)) {
                strayGrey[0]++;
            }
        });
        int total = counts[0] + counts[1] + counts[2];
        assertEquals(0, strayGrey[0], "light grey above another cloud block");
        assertTrue(counts[0] >= 0.6 * total, "white wool is only " + counts[0] + " of " + total + " cloud blocks");
        assertTrue(counts[2] <= 0.06 * total, "light grey is " + counts[2] + " of " + total + " cloud blocks");
        int white = 0;
        int tops = 0;
        for (int x = arena.minX(); x <= arena.maxX(); x++) {
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                int y = BOTTOM - 1;
                while (y > v.minY() && v.isAir(x, y, z)) {
                    y--;
                }
                if (v.isAir(x, y, z)) {
                    continue;
                }
                tops++;
                white += v.get(x, y, z).equals(GREY) ? 0 : 1;
            }
        }
        assertTrue(tops >= 0.95 * 45 * 45, "the cloud covers only " + tops + " of the box's columns");
        assertEquals(tops, white, "light grey on top of the cloud under the arena");
    }

    @Test
    void nothingStandsOnOrDirectlyOverAFloorAndLightsHangClearOfPickups() {
        int[] lights = {0};
        v.forEach((x, y, z, state) -> {
            if (state.equals(SNOW)) {
                // the two cells a pickup and a player need over a floor block
                assertTrue(v.isAir(x, y + 1, z) && v.isAir(x, y + 2, z), "blocked above " + x + " " + y + " " + z);
            }
            if (!isLight(state)) {
                return;
            }
            lights[0]++;
            assertTrue(v.get(x, y - 3, z).equals(SNOW) && v.isAir(x, y - 1, z) && v.isAir(x, y - 2, z),
                    "light not hanging 3 over a floor at " + x + " " + y + " " + z);
            assertTrue(y < TOP, "light over the top floor at " + y);
        });
        assertTrue(lights[0] >= 40, "only " + lights[0] + " lights for the two lower floors");
        // no block shares a layer with a floor anywhere inside the box
        for (int layer = 0; layer < SpleefSky.LAYERS; layer++) {
            int y = BOTTOM + layer * SpleefSky.GAP;
            for (int x = arena.minX(); x <= arena.maxX(); x++) {
                for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                    String state = v.get(x, y, z);
                    assertTrue(state.equals(Voxels.AIR) || state.equals(SNOW), state + " on a floor layer at " + x + " "
                            + z);
                }
            }
        }
    }

    @Test
    void theDiscRoundTheSpawnIsSolidSnowAndTheGamesSpawnRingStandsOnIt() {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                if (fromSpawn(x, z) <= 7.5) {
                    assertEquals(SNOW, v.get(x, TOP, z), "hole in the spawn disc at " + x + " " + z);
                    assertTrue(v.isAir(x, TOP + 1, z) && v.isAir(x, TOP + 2, z) && v.isAir(x, TOP + 3, z));
                }
            }
        }
        // the game puts twelve players on a ring of radius 7 round the arena spawn
        for (int i = 0; i < 12; i++) {
            double angle = 2.0 * Math.PI * i / 12;
            int x = (int) Math.floor(arena.spawnX() + 7.0 * Math.cos(angle));
            int z = (int) Math.floor(arena.spawnZ() + 7.0 * Math.sin(angle));
            assertTrue(Walk.standable(v, x, TOP + 1, z), "ring spot " + x + " " + z);
        }
    }

    @Test
    void everyFloorIsOnePieceWithoutPocketsAndThePlayersOnTheTopOneCannotReachTheOthers() {
        for (int layer = 0; layer < SpleefSky.LAYERS; layer++) {
            Set<Long> floor = columns(BOTTOM + layer * SpleefSky.GAP);
            assertEquals(floor.size(), joined(floor), "floor " + layer + " falls apart");
            assertEquals(0, pockets(floor), "floor " + layer + " has air shut in by snow");
        }
        int x = (int) Math.floor(arena.spawnX());
        int z = (int) Math.floor(arena.spawnZ());
        Set<Long> reach = Walk.reach(v, x, TOP + 1, z);
        Set<Long> top = new HashSet<>();
        for (long column : columns(TOP)) {
            // the key packs x, y, z in 16 bits each; the floor columns carry y 0 and the walk stands one over the floor
            top.add(column | (long) ((TOP + 1) & 0xFFFF) << 16);
        }
        assertEquals(top, reach, "a player on the top floor must reach all of it and nothing else");
        for (long key : reach) {
            assertTrue(inBox(arena, xOf(key), zOf(key)), "reached outside the box at " + xOf(key) + " " + zOf(key));
        }
    }

    @Test
    void floorsHaveALobedCloudOutlineAndTheLowerOnesPeekOut() {
        for (int layer = 0; layer < SpleefSky.LAYERS; layer++) {
            Set<Long> floor = columns(BOTTOM + layer * SpleefSky.GAP);
            double mx = 0;
            double mz = 0;
            for (long key : floor) {
                mx += xOf(key);
                mz += zOf(key);
            }
            mx /= floor.size();
            mz /= floor.size();
            // how far the floor reaches from its middle in 90 directions: a disc has one radius within a block
            double near = Double.MAX_VALUE;
            double far = 0;
            double sum = 0;
            double squares = 0;
            for (int i = 0; i < 90; i++) {
                double cos = Math.cos(Math.toRadians(i * 4));
                double sin = Math.sin(Math.toRadians(i * 4));
                double reach = 0;
                while (floor.contains(Walk.key((int) Math.round(mx + (reach + 0.25) * cos), 0,
                        (int) Math.round(mz + (reach + 0.25) * sin)))) {
                    reach += 0.25;
                }
                near = Math.min(near, reach);
                far = Math.max(far, reach);
                sum += reach;
                squares += reach * reach;
            }
            double mean = sum / 90;
            double deviation = Math.sqrt(squares / 90 - mean * mean);
            assertTrue(far - near >= 6.0 && deviation >= 2.0, "floor " + layer + " is too round: reach from " + near
                    + " to " + far + ", deviation " + deviation);
            if (layer + 1 < SpleefSky.LAYERS) {
                Set<Long> above = columns(BOTTOM + (layer + 1) * SpleefSky.GAP);
                int showing = 0;
                for (long key : floor) {
                    if (!above.contains(key)) {
                        showing++;
                    }
                }
                assertTrue(showing >= 60, "floor " + layer + " shows only " + showing + " blocks round the one above");
            }
        }
    }

    /**
     * No slit between lobes or notch in a rim: a square of three blocks fits into every empty column round a floor,
     * and an empty stretch between two snow blocks of a row or a column is at least three long.
     */
    @Test
    void noBayOfAnyFloorOutlineIsNarrowerThanThreeBlocks() {
        assertEquals(3, SpleefSky.BAY);
        for (int layer = 0; layer < SpleefSky.LAYERS; layer++) {
            Set<Long> floor = columns(BOTTOM + layer * SpleefSky.GAP);
            for (int x = -SpleefSky.BOX; x <= SpleefSky.BOX; x++) {
                for (int z = -SpleefSky.BOX; z <= SpleefSky.BOX; z++) {
                    assertTrue(floor.contains(Walk.key(x, 0, z)) || roomy(floor, x, z), "floor " + layer
                            + " has a slit at " + x + " " + z);
                }
            }
            for (int along = -SpleefSky.BOX; along <= SpleefSky.BOX; along++) {
                int[] rowRun = {0};
                int[] columnRun = {0};
                boolean[] rowSeen = {false};
                boolean[] columnSeen = {false};
                for (int across = -SpleefSky.BOX; across <= SpleefSky.BOX; across++) {
                    stretch(floor.contains(Walk.key(across, 0, along)), rowRun, rowSeen, "row " + along + " of floor " + layer);
                    stretch(floor.contains(Walk.key(along, 0, across)), columnRun, columnSeen,
                            "column " + along + " of floor " + layer);
                }
            }
        }
    }

    /** Whether some square of three blocks that holds the column is free of snow. */
    private static boolean roomy(Set<Long> floor, int x, int z) {
        for (int z0 = z - 2; z0 <= z; z0++) {
            for (int x0 = x - 2; x0 <= x; x0++) {
                boolean free = true;
                for (int dz = 0; dz < 3 && free; dz++) {
                    for (int dx = 0; dx < 3 && free; dx++) {
                        free = !floor.contains(Walk.key(x0 + dx, 0, z0 + dz));
                    }
                }
                if (free) {
                    return true;
                }
            }
        }
        return false;
    }

    /** One step along a line: an empty stretch that closes on snow again must have been three or more long. */
    private static void stretch(boolean snow, int[] run, boolean[] seen, String line) {
        if (!snow) {
            run[0]++;
            return;
        }
        assertTrue(!seen[0] || run[0] == 0 || run[0] >= 3, "a gap of " + run[0] + " between snow in " + line);
        seen[0] = true;
        run[0] = 0;
    }

    /** A knock-off should not be luckier on one side than on another: every side has something under the rim. */
    @Test
    void everySideOfTheTopFloorHasALowerFloorShowingAndUnderItsRim() {
        Set<Long> top = columns(TOP);
        Set<Long> middle = columns(TOP - SpleefSky.GAP);
        Set<Long> bottom = columns(BOTTOM);
        int[] peeking = new int[8];
        int[] rim = new int[8];
        int[] caught = new int[8];
        for (Set<Long> lower : List.of(middle, bottom)) {
            for (long key : lower) {
                if (!top.contains(key)) {
                    peeking[octant(xOf(key), zOf(key))]++;
                }
            }
        }
        for (long key : top) {
            int x = xOf(key);
            int z = zOf(key);
            boolean edge = false;
            for (int[] side : SIDES) {
                edge |= !top.contains(Walk.key(x + side[0], 0, z + side[1]));
            }
            if (!edge) {
                continue;
            }
            // two blocks straight out from the middle: where someone knocked off the rim comes down
            double angle = Math.atan2(z, x);
            long below = Walk.key(x + (int) Math.round(2 * Math.cos(angle)), 0, z + (int) Math.round(2 * Math.sin(angle)));
            rim[octant(x, z)]++;
            if (middle.contains(below) || bottom.contains(below)) {
                caught[octant(x, z)]++;
            }
        }
        for (int side = 0; side < 8; side++) {
            assertTrue(peeking[side] >= 12, "side " + side + " shows only " + peeking[side] + " lower blocks");
            assertTrue(caught[side] >= 0.4 * rim[side], "side " + side + " has a floor under only " + caught[side]
                    + " of " + rim[side] + " rim blocks");
        }
    }

    @Test
    void cloudsAreTheOnlySceneryAndNeverTouchAFloor() {
        int[] clouds = {0};
        int[] below = {0};
        int[] around = {0};
        v.forEach((x, y, z, state) -> {
            if (state.equals(SNOW) || isLight(state)) {
                return;
            }
            assertTrue(CLOUDS.contains(state), "unexpected block " + state);
            clouds[0]++;
            if (y < BOTTOM && inBox(arena, x, z)) {
                below[0]++;
            }
            if (y >= BOTTOM && y <= TOP && !inBox(arena, x, z)) {
                around[0]++;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        assertTrue(!v.get(x + dx, y + dy, z + dz).equals(SNOW), "cloud touches a floor at " + x + " " + y
                                + " " + z);
                    }
                }
            }
        });
        assertTrue(clouds[0] >= 20_000, "only " + clouds[0] + " cloud blocks");
        assertTrue(below[0] >= 5_000, "only " + below[0] + " blocks of cloud under the arena");
        assertTrue(around[0] >= 3_000, "only " + around[0] + " blocks of cloud at the height of the floors");
    }

    /** The scenery must not close into a ring round the floors, the bowl of the other map. */
    @Test
    void theArenaFloatsInOpenSkyWithSeveralStretchesNoCloudRisesIn() {
        int[] tallest = new int[36];
        int[] highest = {0};
        v.forEach((x, y, z, state) -> {
            double distance = Math.hypot(x, z);
            if (state.equals(SNOW) || isLight(state) || distance < 22.0) {
                return;
            }
            double angle = Math.atan2(z, x);
            int sector = (int) Math.floor((angle < 0 ? angle + 2.0 * Math.PI : angle) / (Math.PI / 18)) % 36;
            tallest[sector] = Math.max(tallest[sector], y);
            highest[0] = Math.max(highest[0], y);
        });
        int open = 0;
        int wall = 0;
        for (int height : tallest) {
            open += height < BOTTOM ? 1 : 0;
            wall += height >= TOP ? 1 : 0;
        }
        assertTrue(open >= 10, "only " + open + " of 36 directions look out over the bare cloud");
        assertTrue(wall >= 8 && wall <= 26, wall + " of 36 directions have cloud as high as the top floor");
        assertTrue(highest[0] >= TOP + 10, "no tower rises over the top floor: " + highest[0]);
        // a run of open sectors, not scattered ones: the horizon opens in at least two directions
        int runs = 0;
        for (int i = 0; i < 36; i++) {
            boolean here = tallest[i] < BOTTOM;
            boolean before = tallest[Math.floorMod(i - 1, 36)] < BOTTOM;
            runs += here && !before ? 1 : 0;
        }
        assertTrue(runs >= 2, "only " + runs + " stretches of open sky");
    }

    @Test
    void isSmallEnoughToCloneForEveryPartyAndTheSameEveryTime() {
        assertTrue(v.count() < 150_000, v.count() + " blocks");
        GreyboxMap again = SpleefSky.build();
        assertEquals(v.count(), again.voxels().count());
        assertEquals(map.markers(), again.markers());
        assertEquals(columns(TOP), columnsOf(again.voxels(), TOP));
        assertEquals(columns(BOTTOM), columnsOf(again.voxels(), BOTTOM));
    }

    private static Set<Long> columnsOf(Voxels voxels, int y) {
        Set<Long> columns = new HashSet<>();
        voxels.forEach((x, by, z, state) -> {
            if (by == y && state.equals(SNOW)) {
                columns.add(Walk.key(x, 0, z));
            }
        });
        return columns;
    }

    /** Columns joined side by side to the first one found. */
    private static int joined(Set<Long> floor) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = floor.iterator().next();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            long key = queue.poll();
            for (int[] side : SIDES) {
                long next = Walk.key(xOf(key) + side[0], 0, zOf(key) + side[1]);
                if (floor.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen.size();
    }

    /** Empty columns inside the floor's outline that no empty column joined side by side leads out of. */
    private static int pockets(Set<Long> floor) {
        int min = -20;
        int max = 20;
        Set<Long> outside = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = Walk.key(min, 0, min);
        outside.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            long key = queue.poll();
            for (int[] side : SIDES) {
                int x = xOf(key) + side[0];
                int z = zOf(key) + side[1];
                long next = Walk.key(x, 0, z);
                if (x >= min && x <= max && z >= min && z <= max && !floor.contains(next) && outside.add(next)) {
                    queue.add(next);
                }
            }
        }
        int pockets = 0;
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) {
                long key = Walk.key(x, 0, z);
                pockets += floor.contains(key) || outside.contains(key) ? 0 : 1;
            }
        }
        return pockets;
    }
}
