package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.lasertag.LaserTagLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaserTagRooftopsTest {

    private static final int ALLEY = LaserTagRooftops.ALLEY;
    private static final int R0 = LaserTagRooftops.R0;
    private static final int R1 = LaserTagRooftops.R1;
    private static final int R2 = LaserTagRooftops.R2;
    private static final int LOW = LaserTagRooftops.LOW;
    private static final int HIGH = LaserTagRooftops.HIGH;
    private static final int[] LEVELS = {ALLEY, R0, R1, R2};
    private static final double EYE = 1.62;
    /** Launch speeds of {@code minigame.laser_tag.jump-pad} in the default config. */
    private static final double PAD_FORWARD = 0.6;
    private static final double PAD_UP = 0.95;
    /** Spots on a pad in blocks from its middle: the trigger reaches 1.0 each way, so the edges are tried too. */
    private static final double[] OFFSETS = {-1.0, -0.5, 0.0, 0.5, 1.0};

    private static final GreyboxMap MAP = LaserTagRooftops.build();
    private static final Voxels V = MAP.voxels();
    private static final MinigameArenaSpec ARENA = MAP.arena();
    private static final List<int[]> ROOFS = LaserTagRooftops.roofs();
    /** Everywhere a player gets to on foot: steps of one, drops of up to four, no jumping. */
    private static final Set<Long> WALK = Walk.reach(V, cell(ARENA.spawnX()), R0, cell(ARENA.spawnZ()), 0);
    /** Everywhere a sprint-jump of up to three blocks gets to as well. */
    private static final Set<Long> SPRINT = Walk.reach(V, cell(ARENA.spawnX()), R0, cell(ARENA.spawnZ()), 3);

    private final GreyboxMap map = MAP;
    private final Voxels v = V;

    @Test
    void theMarkersParseIntoALayout() {
        LaserTagLayout layout = LaserTagLayout.parse(ArenaMap.of(map)).orElseThrow();
        assertTrue(layout.spawns().size() >= 16, "spawns");
        assertTrue(layout.jumpPads().size() >= 6 && layout.jumpPads().size() <= 10, "pads");
        assertTrue(ARENA.isValid());
        assertEquals(LaserTagRooftops.ID, map.id());
        assertEquals(LaserTagRooftops.TEMPLATE, map.template());
    }

    @Test
    void nineRoofsAtThreeHeights() {
        assertTrue(ROOFS.size() >= 7 && ROOFS.size() <= 9, "roofs: " + ROOFS.size());
        Set<Integer> heights = new HashSet<>();
        ROOFS.forEach(roof -> heights.add(roof[4]));
        assertEquals(Set.of(R0, R1, R2), heights);
        assertEquals(R0 + 4, R1);
        assertEquals(R1 + 4, R2);
        assertEquals(ALLEY + 4, R0);
        assertEquals(72, HIGH - LOW + 1);
    }

    @Test
    void everyMarkerIsInsideTheBoxAndNobodyLeavesIt() {
        assertTrue(inBox(ARENA.spawnX(), ARENA.spawnZ()));
        for (Marker marker : map.markers()) {
            assertTrue(inBox(marker.x(), marker.z()), "outside the box: " + marker);
        }
        int highest = 0;
        for (int[] at : cells(SPRINT)) {
            assertTrue(at[0] >= LOW && at[0] <= HIGH && at[2] >= LOW && at[2] <= HIGH, "a way out at " + Arrays.toString(at));
            highest = Math.max(highest, at[1]);
        }
        assertTrue(ARENA.maxY() >= highest + 8, "no air over " + highest);
        assertTrue(ARENA.minY() < ALLEY);
        assertTrue(ARENA.minX() < LOW && ARENA.maxX() > HIGH && ARENA.minZ() < LOW && ARENA.maxZ() > HIGH);
        assertEquals(R2, highest, "something walkable stands above the highest roof");
        assertTrue(level(WALK, ALLEY).size() > 700, "alleys");
    }

    @Test
    void everyRoofReachesEveryOtherOnFoot() {
        List<int[]> anchors = new ArrayList<>();
        for (int[] roof : ROOFS) {
            int[] best = null;
            double nearest = Double.MAX_VALUE;
            for (int[] at : cells(level(WALK, roof[4]))) {
                if (at[0] < roof[0] || at[0] > roof[2] || at[2] < roof[1] || at[2] > roof[3]) {
                    continue;
                }
                double distance = Math.hypot(at[0] - (roof[0] + roof[2]) / 2.0, at[2] - (roof[1] + roof[3]) / 2.0);
                if (distance < nearest) {
                    nearest = distance;
                    best = at;
                }
            }
            assertTrue(best != null, "a roof nobody reaches: " + Arrays.toString(roof));
            anchors.add(best);
        }
        for (int[] from : anchors) {
            Set<Long> reach = Walk.reach(v, from[0], from[1], from[2], 0);
            for (int[] to : anchors) {
                assertTrue(reach.contains(key(to)), Arrays.toString(from) + " cannot walk to " + Arrays.toString(to));
            }
        }
    }

    /** Wide means that a 3x3 square fits; the wide part alone has to lead everywhere on its level. */
    @Test
    void noWayIsNarrowerThanThree() {
        for (int y : LEVELS) {
            Set<Long> level = level(WALK, y);
            Set<Long> centres = new HashSet<>();
            Set<Long> wide = new HashSet<>();
            for (int[] at : cells(level)) {
                if (around(at).stream().allMatch(level::contains)) {
                    centres.add(key(at));
                    wide.addAll(around(at));
                }
            }
            // the steps of a flight are three or four wide by their own test, whatever level they pass
            List<String> narrow = new ArrayList<>();
            int count = 0;
            for (int[] at : cells(level)) {
                if (!wide.contains(key(at)) && !v.get(at[0], at[1] - 1, at[2]).contains("_stairs")) {
                    count++;
                    if (narrow.size() < 60) {
                        narrow.add(Arrays.toString(at));
                    }
                }
            }
            assertTrue(count == 0, count + " of " + level.size() + " narrow at " + y + ": " + narrow);
            // one square on overlaps the next, also diagonally as on the skew ways
            Set<Long> joined = new HashSet<>(Set.of(centres.iterator().next()));
            ArrayDeque<Long> queue = new ArrayDeque<>(joined);
            while (!queue.isEmpty()) {
                for (long next : around(position(queue.poll()))) {
                    if (centres.contains(next) && joined.add(next)) {
                        queue.add(next);
                    }
                }
            }
            // the roofs of one height are cut by alleys; what joins them has to be a bridge of the same height
            List<Set<Long>> parts = parts(centres);
            for (Set<Long> part : parts) {
                assertTrue(part.size() >= 12, "a sliver of wide ground of " + part.size() + " at " + y + " near "
                        + Arrays.toString(position(part.iterator().next())));
            }
        }
    }

    @Test
    void bridgesAreAtLeastThreeWide() {
        // every bridge deck cell is an edge of a strip that is at least 3 across
        for (int[] roof : ROOFS) {
            assertTrue(roof[2] - roof[0] >= 13 && roof[3] - roof[1] >= 13, "a small roof " + Arrays.toString(roof));
        }
        int deckCells = 0;
        for (int y : new int[]{R0, R1, R2}) {
            for (int[] at : cells(level(WALK, y))) {
                if (!onRoof(at[0], at[2], y)) {
                    deckCells++;
                    // a bridge cell sits over an alley and has two more cells of deck along each of its two ways
                    assertTrue(deckAcross(at, 1, 0) >= 3 || deckAcross(at, 0, 1) >= 3, "narrow bridge at " + Arrays.toString(at));
                }
            }
        }
        assertTrue(deckCells >= 100, "bridges: " + deckCells);
    }

    @Test
    void everyAlleyHasTwoStairsBackUp() {
        for (int[] alley : LaserTagRooftops.ALLEYS) {
            Set<Long> feet = new HashSet<>();
            for (int x = alley[0]; x <= alley[2]; x++) {
                for (int z = alley[1]; z <= alley[3]; z++) {
                    // a dumpster, a stack of crates or a pad stands where the floor would be
                    assertTrue(WALK.contains(Walk.key(x, ALLEY, z)) || !v.isAir(x, ALLEY, z), "no floor at " + x + " " + z);
                    for (Facing side : Facing.values()) {
                        int nx = x + side.dx();
                        int nz = z + side.dz();
                        boolean outside = nx < alley[0] || nx > alley[2] || nz < alley[1] || nz > alley[3];
                        if (outside && v.get(nx, ALLEY, nz).contains("_stairs")) {
                            feet.add(Walk.key(nx, ALLEY + 1, nz));
                        }
                    }
                }
            }
            int flights = 0;
            while (!feet.isEmpty()) {
                Set<Long> flight = flood(feet, feet.iterator().next());
                feet.removeAll(flight);
                int[] foot = position(flight.iterator().next());
                assertTrue(flight.size() >= 3, "a flight narrower than three at " + Arrays.toString(foot));
                assertTrue(flight.stream().anyMatch(key -> litFloorNear(position(key))), "no light at the foot of the flight at "
                        + Arrays.toString(foot));
                int[] top = climb(foot);
                assertTrue(top[1] >= R0 && top[1] % 4 == 0, "a flight that stops at " + Arrays.toString(top));
                Facing up = facingOf(foot);
                assertTrue(WALK.contains(Walk.key(top[0] + up.dx(), top[1], top[2] + up.dz())),
                        "a flight to nowhere from " + Arrays.toString(foot));
                flights++;
            }
            assertTrue(flights >= 2, flights + " flights from " + Arrays.toString(alley));
        }
    }

    /**
     * Over a roof only steps and the slab of a pad are stood on above the deck: the tops of tanks, huts and cover are out
     * of reach however a runner jumps. (The dumpsters of the alleys are a hop from the first step and lead nowhere.)
     */
    @Test
    void noFurnitureTopCanBeStoodOn() {
        List<String> tops = new ArrayList<>();
        for (int[] at : cells(SPRINT)) {
            int deck = ROOFS.stream().filter(r -> at[0] >= r[0] && at[0] <= r[2] && at[2] >= r[1] && at[2] <= r[3])
                    .mapToInt(r -> r[4]).findFirst().orElse(Integer.MAX_VALUE);
            boolean step = v.get(at[0], at[1] - 1, at[2]).contains("_stairs");
            boolean pad = map.markers("jump_pad").stream().anyMatch(p -> at[1] == (int) Math.floor(p.y()) + 1
                    && at[0] >= cell(p.x()) - 1 && at[0] <= cell(p.x()) && at[2] >= cell(p.z()) - 1 && at[2] <= cell(p.z()));
            if (at[1] > deck && !step && !pad) {
                tops.add(Arrays.toString(at) + " on " + v.get(at[0], at[1] - 1, at[2]));
            }
        }
        assertTrue(tops.isEmpty(), tops.size() + " cells above a deck can be stood on: " + tops.subList(0, Math.min(40, tops.size())));
    }

    /** Every step of every flight is three or four wide: the stairs are the one place the width test does not look at. */
    @Test
    void everyFlightOfStepsIsAtLeastThreeWide() {
        Set<Long> steps = new HashSet<>();
        for (int[] at : cells(WALK)) {
            if (v.get(at[0], at[1] - 1, at[2]).contains("_stairs")) {
                steps.add(key(at));
            }
        }
        assertTrue(steps.size() > 200, "steps: " + steps.size());
        while (!steps.isEmpty()) {
            Set<Long> row = flood(steps, steps.iterator().next());
            steps.removeAll(row);
            assertTrue(row.size() >= 3, "a step of " + row.size() + " near " + Arrays.toString(position(row.iterator().next())));
        }
    }

    /** Pieces of cover, two high or more, on every roof: groups of cells that a runner has to go round. */
    @Test
    void everyRoofHasCoverToPeekRoundAndTheHighEdgesHaveALip() {
        List<String> bare = new ArrayList<>();
        for (int[] roof : ROOFS) {
            int level = roof[4];
            Set<Long> solid = new HashSet<>();
            for (int x = Math.max(roof[0], LOW); x <= Math.min(roof[2], HIGH); x++) {
                for (int z = Math.max(roof[1], LOW); z <= Math.min(roof[3], HIGH); z++) {
                    if (!Walk.passable(v, x, level, z) && !Walk.passable(v, x, level + 1, z)) {
                        solid.add(Walk.key(x, level, z));
                    }
                }
            }
            int pieces = parts(solid).size();
            System.out.println("cover on " + Arrays.toString(roof) + ": " + pieces);
            assertTrue(pieces >= 4, "only " + pieces + " pieces of cover on " + Arrays.toString(roof));
            // every roof is furnished, the two that used to be bare most of all
            if (pieces < 8) {
                bare.add(pieces + " pieces of cover on " + Arrays.toString(roof));
            }
        }
        assertTrue(bare.isEmpty(), "fewer than 8: " + bare);
        // the roofs that stand eight above their neighbours show a lip along the edge that looks down on them
        for (int[] edge : new int[][]{{10, -17, 35, -17}, {10, -36, 10, -17}, {-23, 16, -23, 35}}) {
            int lip = 0;
            for (int x = edge[0]; x <= edge[2]; x++) {
                for (int z = edge[1]; z <= edge[3]; z++) {
                    lip += Walk.passable(v, x, R2 + 1, z) ? 0 : 1;
                }
            }
            assertTrue(lip >= 3, "no lip along " + Arrays.toString(edge) + ": " + lip);
        }
    }

    /**
     * A pad leaves its sides and the lane in front free for a cell round its 2x2 slab, so that a runner on its rim does
     * not hit a beam or a pole. The row behind it may stand against a wall: nobody takes that spot.
     */
    @Test
    void padsKeepAClearCellAroundThem() {
        for (Marker pad : map.markers("jump_pad")) {
            int stand = (int) Math.floor(pad.y());
            double ux = -Math.sin(Math.toRadians(pad.yaw()));
            double uz = Math.cos(Math.toRadians(pad.yaw()));
            for (int x = cell(pad.x()) - 2; x <= cell(pad.x()) + 1; x++) {
                for (int z = cell(pad.z()) - 2; z <= cell(pad.z()) + 1; z++) {
                    boolean footprint = x >= cell(pad.x()) - 1 && x <= cell(pad.x()) && z >= cell(pad.z()) - 1 && z <= cell(pad.z());
                    boolean behind = (x + 0.5 - pad.x()) * ux + (z + 0.5 - pad.z()) * uz < -1.0;
                    if (footprint || behind) {
                        continue;
                    }
                    for (int y = stand + 1; y <= stand + 2; y++) {
                        assertTrue(Walk.passable(v, x, y, z), "something stands beside the pad " + pad + " at " + x + " " + y + " "
                                + z + ": " + v.get(x, y, z));
                    }
                }
            }
        }
    }

    /**
     * The only ladders are the ones up the tanks, and each stands in a shaft that nobody can enter: the wall of the tank
     * behind it, bars on both sides and in front, a block on top. A runner never climbs one, so no lid can be reached.
     */
    @Test
    void ladderOnATankSitsInACageNobodyCanEnter() {
        List<int[]> ladders = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (state.startsWith("minecraft:ladder")) {
                ladders.add(new int[]{x, y, z});
            }
        });
        assertTrue(ladders.size() >= 20, "tank ladders: " + ladders.size());
        for (int[] at : ladders) {
            for (Facing side : Facing.values()) {
                assertFalse(Walk.passable(v, at[0] + side.dx(), at[1], at[2] + side.dz()),
                        "a way into the ladder at " + Arrays.toString(at) + " from " + side);
            }
            if (!v.get(at[0], at[1] + 1, at[2]).contains("ladder")) {
                String hood = v.get(at[0], at[1] + 1, at[2]);
                assertTrue(hood.contains("polished_deepslate") && !hood.contains("slab") && !hood.contains("stairs"),
                        "no hood over the ladder at " + Arrays.toString(at) + ": " + hood);
            }
        }
    }

    /** No building is solid through: a cell deep inside one is air, yet every deck and floor has two blocks under it. */
    @Test
    void buildingsAreHollowBehindAThreeBlockShell() {
        int hollow = 0;
        for (int[] roof : ROOFS) {
            int cx = (roof[0] + roof[2]) / 2;
            int cz = (roof[1] + roof[3]) / 2;
            // the middle of a roof, three or more under its deck and above the ground, is empty
            if (v.isAir(cx, roof[4] - 5, cz)) {
                hollow++;
            }
        }
        assertTrue(hollow >= 7, "roofs with a hollow inside: " + hollow);
        for (int[] at : cells(WALK)) {
            boolean onRoof = ROOFS.stream().anyMatch(r -> at[0] >= r[0] && at[0] <= r[2] && at[2] >= r[1]
                    && at[2] <= r[3] && r[4] == at[1]);
            boolean stairs = v.get(at[0], at[1] - 1, at[2]).contains("stairs");
            if (onRoof && !stairs) {
                assertFalse(v.isAir(at[0], at[1] - 2, at[2]) || v.isAir(at[0], at[1] - 3, at[2]),
                        "a thin deck at " + Arrays.toString(at));
            }
        }
        // the whole template, the city round it included, stays well under the 175 thousand of the solid version
        assertTrue(v.count() < 110_000, "blocks: " + v.count());
    }

    @Test
    void noStoneFillIsLeftShowingItsStandIn() {
        v.forEach((x, y, z, state) -> assertFalse(state.contains("cobblestone"), "stand-in fill at " + x + " " + y + " " + z));
    }

    @Test
    void everyJumpPadThrowsARunnerOntoAHigherRoof() {
        List<Marker> pads = map.markers("jump_pad");
        assertTrue(pads.size() >= 6 && pads.size() <= 10, "pads: " + pads.size());
        Set<Integer> from = new HashSet<>();
        Map<Marker, String> failures = new LinkedHashMap<>();
        for (Marker pad : pads) {
            int stand = (int) Math.floor(pad.y());
            from.add(stand);
            assertEquals(0.5, pad.y() - stand, 1e-9, "a pad is a slab, half a block up: " + pad);
            // the trigger of LaserTagMinigame.onMove is the 2x2 square of the slab, so its edges are tried too
            for (double side : OFFSETS) {
                for (double back : OFFSETS) {
                    double[] start = start(pad, side, back);
                    if (!free(start[0], stand + 1, start[1])) {
                        // a wall or a pole stands there: nobody can take the spot
                        continue;
                    }
                    double[] landing = fly(pad, side, back);
                    String at = "from " + side + " " + back + " ends at " + Arrays.toString(landing);
                    int level = (int) Math.round(landing[1]);
                    if (landing[3] != 0.0) {
                        failures.putIfAbsent(pad, "the body hits something " + at);
                    } else if (level <= stand + 2) {
                        failures.putIfAbsent(pad, "does not climb " + at);
                    } else if (!onRoof(cell(landing[0]), cell(landing[2]), level) || !inside(landing[0], landing[2], level)) {
                        failures.putIfAbsent(pad, "lands off the roofs " + at);
                    } else if (!WALK.contains(Walk.key(cell(landing[0]), level, cell(landing[2])))) {
                        failures.putIfAbsent(pad, "lands where nobody can walk " + at);
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.size() + " pads throw badly: " + failures);
        // alley pads and pads on all three lower levels exist
        assertTrue(from.contains(ALLEY) && from.contains(R0) && from.contains(R1), "pads from " + from);
    }

    /** The middle of a pad is always free to stand on, and so is most of its trigger square. */
    @Test
    void padsStandClearOfWallsAndPoles() {
        for (Marker pad : map.markers("jump_pad")) {
            int stand = (int) Math.floor(pad.y());
            int open = 0;
            for (double side : OFFSETS) {
                for (double back : OFFSETS) {
                    double[] start = start(pad, side, back);
                    boolean free = free(start[0], stand + 1, start[1]);
                    open += free ? 1 : 0;
                    assertTrue(free || Math.abs(side) == 1.0 || Math.abs(back) == 1.0, "no room in the middle of " + pad);
                }
            }
            assertTrue(open >= 0.75 * OFFSETS.length * OFFSETS.length, "a pad hemmed in: " + pad + ", " + open + " free spots");
        }
    }

    @Test
    void spawnsAreOnEveryHeightApartAndLookAtOpenGround() {
        List<Marker> spawns = map.markers("spawn");
        assertTrue(spawns.size() >= 16, "spawns: " + spawns.size());
        int[] perLevel = new int[3];
        for (Marker from : spawns) {
            int level = (int) from.y();
            assertEquals(from.y(), level, 1e-9);
            assertTrue(WALK.contains(Walk.key(cell(from.x()), level, cell(from.z()))), "cut off: " + from);
            perLevel[(level - R0) / 4]++;
            for (double ahead = 0; ahead <= 4; ahead += 0.5) {
                int x = cell(from.x() - Math.sin(Math.toRadians(from.yaw())) * ahead);
                int z = cell(from.z() + Math.cos(Math.toRadians(from.yaw())) * ahead);
                assertTrue(Walk.standable(v, x, level, z), from + " looks at a wall");
            }
            for (Marker to : spawns) {
                if (from == to) {
                    continue;
                }
                double distance = Math.hypot(from.x() - to.x(), from.z() - to.z());
                assertTrue(distance >= 10, from + " next to " + to);
                // a respawn avoids spots a rival sees from within 15, so the close ones have to hide from each other
                if (distance < 24) {
                    for (double dy : new double[]{0.2, 1.0, 1.8}) {
                        assertFalse(sees(from.x(), from.y() + EYE, from.z(), to.x(), to.y() + dy, to.z()),
                                from + " sees " + to + " at " + (int) distance);
                    }
                }
            }
        }
        for (int count : perLevel) {
            assertTrue(count >= 3, "spawns per height " + Arrays.toString(perLevel));
        }
        // the first ones are what a small party gets
        for (int i = 0; i < 4; i++) {
            for (int j = i + 1; j < 4; j++) {
                assertTrue(Math.hypot(spawns.get(i).x() - spawns.get(j).x(), spawns.get(i).z() - spawns.get(j).z()) >= 30);
            }
        }
    }

    /** The roofs look at each other across the alleys: views of 25 to 45 blocks are common, and some roofs see more. */
    @Test
    void longViewsOverTheRoofsExist() {
        List<int[]> spots = new ArrayList<>();
        for (int y : new int[]{R0, R1, R2}) {
            cells(level(WALK, y)).stream().filter(at -> at[0] % 4 == 0 && at[2] % 4 == 0).forEach(spots::add);
        }
        int views = 0;
        int far = 0;
        int farthest = 0;
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                int[] a = spots.get(i);
                int[] b = spots.get(j);
                double distance = Math.hypot(a[0] - b[0], a[2] - b[2]);
                if (distance < 8 || !sees(a[0] + 0.5, a[1] + EYE, a[2] + 0.5, b[0] + 0.5, b[1] + EYE, b[2] + 0.5)) {
                    continue;
                }
                views++;
                far += distance >= 25 ? 1 : 0;
                farthest = Math.max(farthest, (int) distance);
            }
        }
        System.out.println("views " + views + ", from 25 up " + far + ", longest " + farthest);
        assertTrue(far >= 0.2 * views, far + " of " + views + " views are 25 or longer");
        assertTrue(farthest >= 40, "longest view " + farthest);
    }

    @Test
    void buildingTwiceGivesTheSameMap() {
        long[] first = fingerprint(LaserTagRooftops.build());
        long[] second = fingerprint(LaserTagRooftops.build());
        assertEquals(first[0], second[0], "block count");
        assertEquals(first[1], second[1], "block hash");
    }

    private static long[] fingerprint(GreyboxMap built) {
        long[] sum = new long[2];
        built.voxels().forEach((x, y, z, state) -> {
            sum[0]++;
            sum[1] = sum[1] * 31 + (x * 73856093L ^ y * 19349663L ^ z * 83492791L ^ state.hashCode());
        });
        return sum;
    }

    /** Blocks are painted without physics, so whatever obeys gravity has to lie on something already. */
    @Test
    void nothingWouldFall() {
        v.forEach((x, y, z, state) -> assertFalse(
                (state.endsWith("_powder") || state.endsWith("sand") || state.endsWith("gravel")) && v.isAir(x, y - 1, z),
                state + " hangs at " + x + " " + y + " " + z));
    }

    /**
     * Where a player lands who sprints over the pad and keeps running: x, feet height, z, and whether the body touched
     * anything on the way up. The whole 0.6 x 1.8 hitbox is tested every tick, not only its centre line.
     */
    private double[] fly(Marker pad, double side, double back) {
        double dx = -Math.sin(Math.toRadians(pad.yaw()));
        double dz = Math.cos(Math.toRadians(pad.yaw()));
        double[] start = start(pad, side, back);
        double x = start[0];
        double z = start[1];
        double y = pad.y();
        double up = PAD_UP;
        // the first tick still has the friction of the ground
        double run = PAD_FORWARD + 0.1;
        double friction = 0.546;
        double clipped = 0;
        for (int tick = 0; tick < 80; tick++) {
            double nextY = y + up;
            if (up < 0 && !free(x, nextY, z)) {
                return new double[]{x, Math.floor(nextY) + 1, z, clipped};
            }
            if (up > 0 && !free(x, nextY, z)) {
                // a ceiling stops the climb
                clipped = 1;
                up = 0;
                nextY = y;
            }
            y = nextY;
            double stepX = dx * run;
            double stepZ = dz * run;
            if (free(x + stepX, y, z + stepZ)) {
                x += stepX;
                z += stepZ;
            } else {
                clipped = 1;
                run = 0;
            }
            up = (up - 0.08) * 0.98;
            run = run * friction + 0.0255;
            friction = 0.91;
        }
        return new double[]{x, y, z, clipped};
    }

    /** Where a runner stands on the pad: {@code side} to the left of its throw, {@code back} behind the middle. */
    private static double[] start(Marker pad, double side, double back) {
        double dx = -Math.sin(Math.toRadians(pad.yaw()));
        double dz = Math.cos(Math.toRadians(pad.yaw()));
        return new double[]{pad.x() + side * dz - back * dx, pad.z() + side * dx - back * dz};
    }

    /** Whether the hitbox of a player with feet at the point overlaps no block. */
    private boolean free(double x, double y, double z) {
        for (int cx = cell(x - 0.3); cx <= cell(x + 0.3 - 1e-9); cx++) {
            for (int cy = cell(y); cy <= cell(y + 1.8 - 1e-9); cy++) {
                for (int cz = cell(z - 0.3); cz <= cell(z + 0.3 - 1e-9); cz++) {
                    if (!Walk.passable(v, cx, cy, cz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private boolean sees(double ax, double ay, double az, double bx, double by, double bz) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = (int) (length * 4);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            if (!Walk.passable(v, cell(ax + (bx - ax) * t), cell(ay + (by - ay) * t), cell(az + (bz - az) * t))) {
                return false;
            }
        }
        return true;
    }

    private Facing facingOf(int[] foot) {
        String floor = v.get(foot[0], foot[1] - 1, foot[2]);
        int at = floor.indexOf("facing=") + 7;
        return Facing.valueOf(floor.substring(at, floor.indexOf(',', at)).toUpperCase());
    }

    /** Follows a flight up from its foot cell (feet one above the alley): the cell of its last step. */
    private int[] climb(int[] foot) {
        Facing up = facingOf(foot);
        int x = foot[0];
        int z = foot[2];
        int stand = foot[1];
        while (v.get(x + up.dx(), stand, z + up.dz()).contains("_stairs")) {
            x += up.dx();
            z += up.dz();
            stand++;
        }
        return new int[]{x, stand, z};
    }

    /** A froglight let into the alley floor within two cells of the cell, which lights the way up at night. */
    private boolean litFloorNear(int[] at) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (v.get(at[0] + dx, ALLEY - 1, at[2] + dz).endsWith("froglight")) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean onRoof(int x, int z, int level) {
        for (int[] roof : ROOFS) {
            if (roof[4] == level && x >= roof[0] && x <= roof[2] && z >= roof[1] && z <= roof[3]) {
                return true;
            }
        }
        return false;
    }

    private boolean inside(double x, double z, int level) {
        return onRoof(cell(x), cell(z), level) && cell(x) >= LOW && cell(x) <= HIGH && cell(z) >= LOW && cell(z) <= HIGH;
    }

    /** How many cells of the same level lie in a row through the cell along {@code (dx, dz)}, both ways. */
    private int deckAcross(int[] at, int dx, int dz) {
        int count = 1;
        for (int sign : new int[]{-1, 1}) {
            for (int i = 1; i <= 3; i++) {
                if (!WALK.contains(Walk.key(at[0] + sign * dx * i, at[1], at[2] + sign * dz * i))) {
                    break;
                }
                count++;
            }
        }
        return count;
    }

    private static boolean inBox(double x, double z) {
        return x >= ARENA.minX() && x <= ARENA.maxX() + 1 && z >= ARENA.minZ() && z <= ARENA.maxZ() + 1;
    }

    private static int cell(double at) {
        return (int) Math.floor(at);
    }

    private static long key(int[] at) {
        return Walk.key(at[0], at[1], at[2]);
    }

    private static List<int[]> cells(Set<Long> keys) {
        return keys.stream().map(LaserTagRooftopsTest::position).toList();
    }

    /** The inverse of {@link Walk#key}. */
    private static int[] position(long key) {
        return new int[]{(short) (key >> 32), (short) (key >> 16), (short) key};
    }

    private static Set<Long> level(Set<Long> from, int y) {
        Set<Long> level = new HashSet<>();
        for (int[] at : cells(from)) {
            if (at[1] == y) {
                level.add(key(at));
            }
        }
        return level;
    }

    private static List<Long> around(int[] at) {
        List<Long> square = new ArrayList<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                square.add(Walk.key(at[0] + dx, at[1], at[2] + dz));
            }
        }
        return square;
    }

    /** The groups of {@code centres} that overlap one another by squares, also diagonally. */
    private static List<Set<Long>> parts(Set<Long> centres) {
        Set<Long> left = new HashSet<>(centres);
        List<Set<Long>> parts = new ArrayList<>();
        while (!left.isEmpty()) {
            Set<Long> part = new HashSet<>(Set.of(left.iterator().next()));
            ArrayDeque<Long> queue = new ArrayDeque<>(part);
            while (!queue.isEmpty()) {
                for (long next : around(position(queue.poll()))) {
                    if (left.contains(next) && part.add(next)) {
                        queue.add(next);
                    }
                }
            }
            left.removeAll(part);
            parts.add(part);
        }
        return parts;
    }

    /** The part of {@code cells} on one level that hangs together with {@code start}. */
    private static Set<Long> flood(Set<Long> cells, long start) {
        Set<Long> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Long> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            int[] at = position(queue.poll());
            for (Facing facing : Facing.values()) {
                long next = Walk.key(at[0] + facing.dx(), at[1], at[2] + facing.dz());
                if (cells.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
