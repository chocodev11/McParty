package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.SpleefPlatform;
import dev.epicc.minigame.SpleefSettings;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpleefBowlTest {

    /**
     * The config.yml defaults, one that moves and shrinks everything, a single layer in a tight box, and two close
     * layers in the smallest box, where the wall rises least over the top layer.
     */
    private static final List<SpleefSettings> CONFIGS = List.of(
            config(0, 0, 16, 64, 10, 3, 61.0, 20, 53),
            config(120, -75, 12, 90, 6, 2, 84.0, 26, 70),
            config(-30, 8, 12, 40, 8, 1, 36.0, 12, 20),
            config(0, 0, 8, 64, 5, 2, 60.0, 10, 50));

    @Test
    void onlyTheLakeUnderTheFallLineComesNearTheArena() {
        for (SpleefSettings settings : CONFIGS) {
            MinigameArenaSpec arena = settings.arena();
            // one block past the box still carries a player standing at its edge; lights have nothing to stand on
            SpleefBowl.build(settings).forEach((x, y, z, state) -> {
                if (!isLight(state) && x >= arena.minX() - 1 && x <= arena.maxX() + 1 && z >= arena.minZ() - 1
                        && z <= arena.maxZ() + 1) {
                    // whoever lands on the ice stands at or under the fall line, so is out
                    assertTrue(state.endsWith("ice") && y + 1 <= settings.fallY(),
                            state + " at " + x + " " + y + " " + z);
                }
            });
        }
    }

    @Test
    void aHoleShowsIceAndNeverAnotherSnowFloor() {
        for (SpleefSettings settings : CONFIGS) {
            Voxels v = SpleefBowl.build(settings);
            SpleefPlatform platform = settings.platform();
            int radius = platform.radius();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    // the first block a falling player sees, not just whatever lies at the very bottom
                    int y = platform.bottomY() - 1;
                    while (y > v.minY() && v.isAir(platform.centerX() + dx, y, platform.centerZ() + dz)) {
                        y--;
                    }
                    String seen = v.get(platform.centerX() + dx, y, platform.centerZ() + dz);
                    assertTrue(seen.endsWith("blue_ice") || seen.endsWith("packed_ice"),
                            seen + " under " + dx + " " + dz + " at " + y);
                }
            }
        }
    }

    @Test
    void theBowlClosesTheViewFromEveryLayer() {
        for (SpleefSettings settings : CONFIGS) {
            Voxels v = SpleefBowl.build(settings);
            SpleefPlatform platform = settings.platform();
            int box = settings.arena().maxX() - platform.centerX();
            for (int layer = 0; layer < platform.layers(); layer++) {
                int eyes = platform.bottomY() + layer * platform.layerGap() + 2;
                // quarter degrees: a slanting view slips through a joint one cell thick
                for (double degrees = 0; degrees < 360; degrees += 0.25) {
                    double distance = firstBlock(v, platform.centerX() + 0.5, eyes, platform.centerZ() + 0.5, degrees);
                    assertTrue(distance > box, "layer " + layer + " at " + degrees + " degrees: " + distance);
                }
            }
        }
    }

    @Test
    void thinFallsRunDownTheWallAllRound() {
        for (SpleefSettings settings : CONFIGS) {
            Voxels v = SpleefBowl.build(settings);
            SpleefPlatform platform = settings.platform();
            // halfway up from the lake, where every fall runs and the dark shore ice does not
            int y = (v.minY() + platform.bottomY()) / 2;
            Set<Long> seen = new HashSet<>();
            int[] quarters = new int[4];
            int falls = 0;
            for (int x = v.minX(); x <= v.maxX(); x++) {
                for (int z = v.minZ(); z <= v.maxZ(); z++) {
                    if (!v.get(x, y, z).endsWith("blue_ice") || !seen.add(Walk.key(x, 0, z))) {
                        continue;
                    }
                    List<int[]> fall = spread(v, x, y, z, seen);
                    assertTrue(fall.size() <= 4, "a fall " + fall.size() + " cells across at " + x + " " + z);
                    for (int[] cell : fall) {
                        int[] end = downFall(v, cell[0], y, cell[1]);
                        assertTrue(end[1] <= v.minY() + 1, "a fall breaks at " + end[0] + " " + end[1] + " " + end[2]);
                    }
                    double degrees = Math.toDegrees(Math.atan2(z - platform.centerZ(), x - platform.centerX()));
                    quarters[(int) Math.floorMod(Math.round(degrees + 360.0), 360) / 90]++;
                    falls++;
                }
            }
            assertTrue(falls >= 8, "only " + falls + " falls");
            for (int quarter = 0; quarter < 4; quarter++) {
                assertTrue(quarters[quarter] >= 1, "no fall in quarter " + quarter);
            }
        }
    }

    @Test
    void noIceShowsThroughTheBackOfTheWall() {
        for (SpleefSettings settings : CONFIGS) {
            Voxels v = SpleefBowl.build(settings);
            SpleefPlatform platform = settings.platform();
            double far = v.maxX() - platform.centerX();
            // under the rim, where only the back of the wall stands outside the bowl
            for (int y = v.minY() + 1; y <= platform.topY() + 2; y++) {
                for (double degrees = 0; degrees < 360; degrees += 0.25) {
                    String seen = seenFromOutside(v, platform.centerX() + 0.5, y, platform.centerZ() + 0.5, degrees, far);
                    assertTrue(!seen.endsWith("ice"), seen + " at " + y + ", " + degrees + " degrees");
                }
            }
        }
    }

    @Test
    void nothingFloats() {
        for (SpleefSettings settings : CONFIGS) {
            Voxels v = SpleefBowl.build(settings);
            int[] lights = {0};
            v.forEach((x, y, z, state) -> lights[0] += isLight(state) ? 1 : 0);
            assertEquals(v.count() - lights[0],
                    connected(v, settings.platform().centerX(), v.minY(), settings.platform().centerZ()));
        }
    }

    @Test
    void lightsHangOnlyBetweenTheLayersClearOfPickups() {
        for (SpleefSettings settings : CONFIGS) {
            SpleefPlatform platform = settings.platform();
            int[] lights = {0};
            SpleefBowl.build(settings).forEach((x, y, z, state) -> {
                if (!isLight(state)) {
                    return;
                }
                int dx = x - platform.centerX();
                int dz = z - platform.centerZ();
                int over = y - platform.bottomY();
                // pickups need the two cells over a layer, and nothing lights over the top or under the bottom
                assertTrue(dx * dx + dz * dz <= platform.radius() * platform.radius(), "light off the layers at " + x
                        + " " + z);
                assertTrue(over > 0 && y < platform.topY() && over % platform.layerGap() >= 3,
                        "light at " + y + " between layers at " + platform.bottomY() + " every "
                                + platform.layerGap());
                lights[0]++;
            });
            assertTrue(platform.layers() < 2 || lights[0] > 0, "no lights between " + platform.layers() + " layers");
        }
    }

    @Test
    void sprucesStandOnRockAndKeepTheirLeaves() {
        Voxels v = SpleefBowl.build(CONFIGS.getFirst());
        Set<Long> trunks = new HashSet<>();
        v.forEach((x, y, z, state) -> {
            if (state.contains("leaves")) {
                assertTrue(state.contains("persistent=true"), state);
            }
            if (state.endsWith("spruce_log")) {
                String below = v.get(x, y - 1, z);
                assertTrue(!below.equals(Voxels.AIR) && !below.contains("leaves"), "trunk over " + below);
                trunks.add(Walk.key(x, 0, z));
            }
        });
        assertTrue(trunks.size() >= 20, "only " + trunks.size() + " spruces");
    }

    @Test
    void isSmallEnoughToCloneForEveryParty() {
        int count = SpleefBowl.build(CONFIGS.getFirst()).count();
        assertTrue(count < 150_000, count + " blocks");
    }

    private static SpleefSettings config(int centerX, int centerZ, int radius, int bottomY, int gap, int layers,
                                         double fallY, int box, int minY) {
        SpleefPlatform platform = new SpleefPlatform(centerX, centerZ, radius, bottomY, gap, layers, null);
        MinigameArenaSpec arena = new MinigameArenaSpec("spleef_arena", centerX + 0.5, platform.topY() + 1,
                centerZ + 0.5, 0.0f, 0.0f, centerX - box, minY, centerZ - box, centerX + box, platform.topY() + 56,
                centerZ + box);
        return new SpleefSettings(120, fallY, 7.0, arena, List.of(), platform, 1.4, 8, 2, 6, 4, 2, 30, 10);
    }

    private static boolean isLight(String state) {
        return state.startsWith("minecraft:light[");
    }

    /** The blue ice cells joined side by side to the one at {@code x z}, on one level. */
    private static List<int[]> spread(Voxels v, int x, int y, int z, Set<Long> seen) {
        List<int[]> cells = new ArrayList<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x, z});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            cells.add(at);
            for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = at[0] + side[0];
                int nz = at[1] + side[1];
                if (v.get(nx, y, nz).endsWith("blue_ice") && seen.add(Walk.key(nx, 0, nz))) {
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        return cells;
    }

    /**
     * Where the blue ice below {@code x y z} ends: a fall pours straight down or steps one block down onto the column
     * in front, face to face.
     */
    private static int[] downFall(Voxels v, int x, int y, int z) {
        while (y > v.minY() + 1) {
            if (v.get(x, y - 1, z).endsWith("blue_ice")) {
                y--;
                continue;
            }
            int[] step = null;
            for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (v.get(x + side[0], y - 1, z + side[1]).endsWith("blue_ice")) {
                    step = side;
                    break;
                }
            }
            if (step == null) {
                break;
            }
            x += step[0];
            z += step[1];
            y--;
        }
        return new int[]{x, y, z};
    }

    /** Horizontal distance to the first block in that direction; negative when the view runs out into the sky. */
    private static double firstBlock(Voxels v, double x, int y, double z, double degrees) {
        double dx = Math.cos(Math.toRadians(degrees));
        double dz = Math.sin(Math.toRadians(degrees));
        for (double d = 0; d < 200; d += 0.25) {
            if (!v.isAir((int) Math.floor(x + dx * d), y, (int) Math.floor(z + dz * d))) {
                return d;
            }
        }
        return -1;
    }

    /**
     * The first block met walking in towards the point from {@code far} away. It steps cell by cell: sampling
     * along the ray skips the corner of a cell it only clips and sees the block behind.
     */
    private static String seenFromOutside(Voxels v, double x, int y, double z, double degrees, double far) {
        double dx = -Math.cos(Math.toRadians(degrees));
        double dz = -Math.sin(Math.toRadians(degrees));
        double fromX = x - dx * far;
        double fromZ = z - dz * far;
        int cellX = (int) Math.floor(fromX);
        int cellZ = (int) Math.floor(fromZ);
        // distance along the ray to the next cell boundary on each axis
        double nextX = ((dx > 0 ? cellX + 1 : cellX) - fromX) / dx;
        double nextZ = ((dz > 0 ? cellZ + 1 : cellZ) - fromZ) / dz;
        double walked = 0;
        while (walked < far) {
            String state = v.get(cellX, y, cellZ);
            if (!state.equals(Voxels.AIR)) {
                return state;
            }
            if (nextX < nextZ) {
                walked = nextX;
                nextX += Math.abs(1 / dx);
                cellX += dx > 0 ? 1 : -1;
            } else {
                walked = nextZ;
                nextZ += Math.abs(1 / dz);
                cellZ += dz > 0 ? 1 : -1;
            }
        }
        return Voxels.AIR;
    }

    /** Blocks joined face to face with the start. */
    private static int connected(Voxels v, int sx, int sy, int sz) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen.add(Walk.key(sx, sy, sz));
        queue.add(new int[]{sx, sy, sz});
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (int[] side : sides) {
                int x = at[0] + side[0];
                int y = at[1] + side[1];
                int z = at[2] + side[2];
                if (!v.isAir(x, y, z) && seen.add(Walk.key(x, y, z))) {
                    queue.add(new int[]{x, y, z});
                }
            }
        }
        return seen.size();
    }
}
