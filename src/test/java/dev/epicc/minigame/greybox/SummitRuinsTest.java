package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SummitRuinsTest {

    /** {@code bridge-blocks} in the spec: what a player carries for the whole climb. */
    private static final int BRIDGE_BLOCKS = 32;
    private static final int LAUNCHES = 12;
    private static final Set<String> STONES =
            Set.of("minecraft:stripped_oak_log", "minecraft:oak_log", "minecraft:oak_fence");
    /**
     * Longest gap, edge to edge, that a vanilla sprint jump clears, by where it lands: one block up, level, then
     * one, two and three down. {@code MOMENTUM} adds the speed a run of jumps builds up, which the map must hold
     * against; {@code SPRINT} is what a runner can be counted on to do.
     */
    private static final double[] NO_JUMPS = {};
    private static final double[] SPRINT = {3.0, 4.0, 4.0, 4.5, 5.0};
    private static final double[] MOMENTUM = {3.9, 4.9, 5.5, 5.8, 6.4};

    private final GreyboxMap map = SummitRuins.build();
    private final Voxels v = map.voxels();
    private final List<Marker> spawns = map.markers("spawn");
    private final List<Marker> checkpoints = map.markers("checkpoint");
    private final Marker hill = map.markers("hill").get(0);
    private final List<Leg> legs = legs();

    /** A build corridor and the walking level of its bridge, which runs along the side that is not nine wide. */
    private record Leg(int x0, int y0, int z0, int x1, int y1, int z1, int level) {
        boolean alongX() {
            return x1 - x0 + 1 != 9;
        }

        int gap() {
            return alongX() ? x1 - x0 + 1 : z1 - z0 + 1;
        }

        boolean contains(int x, int y, int z) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
        }
    }

    @Test
    void everyLaunchIsAFiveByFiveIslandInItsOwnColour() {
        assertEquals(LAUNCHES, spawns.size());
        Set<String> colors = new HashSet<>();
        for (Marker spawn : spawns) {
            int[] at = cell(spawn);
            assertTrue(Walk.standable(v, at[0], at[1], at[2]), "spawn " + spawn);
            String floor = v.get(at[0], at[1] - 1, at[2]);
            assertTrue(floor.endsWith("_wool"), floor);
            assertTrue(colors.add(floor), "colour used twice: " + floor);
            int[] box = island(at[0], at[1] - 1, at[2]);
            assertEquals(5, box[2] - box[0] + 1, "width of " + floor);
            assertEquals(5, box[3] - box[1] + 1, "depth of " + floor);
            assertEquals(25, box[4], "cells of " + floor);
        }
    }

    @Test
    void everySpawnFacesItsOwnCorridor() {
        for (int i = 0; i < LAUNCHES; i++) {
            Marker spawn = spawns.get(i);
            double yaw = Math.toRadians(spawn.yaw());
            int x = (int) Math.floor(spawn.x() - 4 * Math.sin(yaw));
            int z = (int) Math.floor(spawn.z() + 4 * Math.cos(yaw));
            assertTrue(legs.get(i).contains(x, legs.get(i).level() - 1, z), "spawn " + i + " looks away: " + spawn);
        }
    }

    @Test
    void launchIslandsStandFourApart() {
        List<int[]> boxes = new ArrayList<>();
        for (Marker spawn : spawns) {
            int[] at = cell(spawn);
            boxes.add(island(at[0], at[1] - 1, at[2]));
        }
        for (int[] a : boxes) {
            double nearest = Double.MAX_VALUE;
            for (int[] b : boxes) {
                if (a != b) {
                    int dx = Math.max(0, Math.max(b[0] - a[2], a[0] - b[2]) - 1);
                    int dz = Math.max(0, Math.max(b[1] - a[3], a[1] - b[3]) - 1);
                    nearest = Math.min(nearest, Math.hypot(dx, dz));
                }
            }
            assertEquals(4.0, nearest, 0.3, "island at " + a[0] + " " + a[1]);
        }
    }

    @Test
    void everyRouteCrossesTheSameFlatGapsAtTheSameHeights() {
        assertEquals(17, legs.size());
        List<Integer> gaps = null;
        List<Integer> levels = null;
        for (int spawn = 0; spawn < LAUNCHES; spawn++) {
            List<Integer> routeGaps = new ArrayList<>();
            List<Integer> routeLevels = new ArrayList<>();
            for (int index : route(spawn)) {
                Leg leg = legs.get(index);
                routeGaps.add(leg.gap());
                routeLevels.add(leg.level());
                // open air at the bridge row from edge to edge, and an island to stand on at both ends
                int row = leg.level() - 1;
                for (int t = (leg.alongX() ? leg.x0() : leg.z0()), end = t + leg.gap(); t < end; t++) {
                    int[] c = along(index, t);
                    assertTrue(v.isAir(c[0], row, c[1]), "leg " + index + " is not open at " + c[0] + " " + c[1]);
                }
                for (int[] edge : new int[][]{takeOff(index), landing(index)}) {
                    assertTrue(Walk.standable(v, edge[0], edge[1], edge[2]), "no edge for leg " + index);
                }
            }
            if (gaps == null) {
                gaps = routeGaps;
                levels = routeLevels;
            }
            assertEquals(gaps, routeGaps, "gaps from spawn " + spawn);
            assertEquals(levels, routeLevels, "heights from spawn " + spawn);
        }
        assertEquals(5, gaps.size());
        int total = 0;
        for (int gap : gaps) {
            assertTrue(gap >= 4 && gap <= 7, "gap of " + gap);
            total += gap;
        }
        assertTrue(total >= 24 && total <= 28, "direct bridging needs " + total);
    }

    @Test
    void corridorsAreNineWideEightHighAndHoldNothingButASteppingStoneWellUnderTheBridge() {
        for (Leg leg : legs) {
            assertEquals(8, leg.y1() - leg.y0() + 1, leg.toString());
            assertEquals(9, leg.alongX() ? leg.z1() - leg.z0() + 1 : leg.x1() - leg.x0() + 1, leg.toString());
            for (int x = leg.x0(); x <= leg.x1(); x++) {
                for (int y = leg.y0(); y <= leg.y1(); y++) {
                    for (int z = leg.z0(); z <= leg.z1(); z++) {
                        assertTrue(v.isAir(x, y, z) || y <= leg.level() - 3 && STONES.contains(kind(v.get(x, y, z))),
                                v.get(x, y, z) + " in a corridor at " + x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    @Test
    void checkpointIslandsClimbThreeToSixWithoutBlocks() {
        assertEquals(5, checkpoints.size());
        for (Marker checkpoint : checkpoints) {
            int[] at = cell(checkpoint);
            int minX = at[0];
            int maxX = at[0];
            int minZ = at[2];
            int maxZ = at[2];
            Set<Long> walkable = Walk.reach(v, at[0], at[1], at[2]);
            for (int x = at[0] - 12; x <= at[0] + 12; x++) {
                for (int z = at[2] - 12; z <= at[2] + 12; z++) {
                    for (int y = at[1] - 8; y <= at[1] + 8; y++) {
                        if (walkable.contains(Walk.key(x, y, z))) {
                            minX = Math.min(minX, x);
                            maxX = Math.max(maxX, x);
                            minZ = Math.min(minZ, z);
                            maxZ = Math.max(maxZ, z);
                        }
                    }
                }
            }
            for (int size : new int[]{maxX - minX + 1, maxZ - minZ + 1}) {
                assertTrue(size >= 7 && size <= 9, "island " + size + " across at " + checkpoint);
            }
        }
        for (int spawn = 0; spawn < LAUNCHES; spawn++) {
            int[] route = route(spawn);
            for (int i = 0; i + 1 < route.length; i++) {
                int rise = legs.get(route[i + 1]).level() - legs.get(route[i]).level();
                assertTrue(rise >= 3 && rise <= 6, "island " + (i + 1) + " rises " + rise);
                int[] in = landing(route[i]);
                int[] out = takeOff(route[i + 1]);
                assertTrue(Walk.reach(v, in[0], in[1], in[2]).contains(Walk.key(out[0], out[1], out[2])),
                        "island " + (i + 1) + " cannot be climbed from spawn " + spawn);
            }
        }
    }

    @Test
    void theSummitHasARaisedHillWithStairsOnEverySide() {
        int x = (int) Math.floor(hill.x());
        int y = (int) hill.y();
        int z = (int) Math.floor(hill.z());
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                boolean inside = Math.max(Math.abs(dx), Math.abs(dz)) <= 7;
                assertEquals(!inside, v.isAir(x + dx, y - 3, z + dz), "summit floor at " + dx + " " + dz);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                assertTrue(!v.isAir(x + dx, y - 1, z + dz), "hole in the hill");
                for (int up = 0; up < 3; up++) {
                    assertTrue(v.isAir(x + dx, y + up, z + dz), "capture zone is blocked at " + dx + " " + dz);
                }
            }
        }
        for (Facing side : Facing.values()) {
            String up = "facing=" + side.opposite().id();
            String outer = v.get(x + 4 * side.dx(), y - 2, z + 4 * side.dz());
            String inner = v.get(x + 3 * side.dx(), y - 1, z + 3 * side.dz());
            assertTrue(outer.contains("_stairs") && outer.contains(up), side + ": " + outer);
            assertTrue(inner.contains("_stairs") && inner.contains(up), side + ": " + inner);
            assertTrue(Walk.standable(v, x + 6 * side.dx(), y - 2, z + 6 * side.dz()), side + " has no approach");
            assertTrue(Walk.reach(v, x + 6 * side.dx(), y - 2, z + 6 * side.dz()).contains(Walk.key(x, y, z)),
                    side + " does not lead up");
        }
    }

    /** Every gap on its own: one that can be jumped for free would still hide behind the gaps that cannot. */
    @Test
    void withoutABlockNobodyGetsOneIslandFurtherEvenWithMomentum() {
        List<Marker> poses = new ArrayList<>(spawns);
        poses.addAll(checkpoints);
        for (Marker from : poses) {
            Set<Long> reach = keys(cells(v, cell(from), MOMENTUM));
            for (Marker checkpoint : checkpoints) {
                int[] to = cell(checkpoint);
                assertTrue(to[1] <= from.y() || !reach.contains(Walk.key(to[0], to[1], to[2])),
                        "free way from " + from + " to " + checkpoint);
            }
            for (long top : hillTop()) {
                assertTrue(!reach.contains(top), "free way up from " + from);
            }
        }
    }

    /** Otherwise the lower rim of an island reaches the next gap without anyone climbing the island. */
    @Test
    void noSteppingStoneCanBeJumpedOnWithoutClimbingItsIsland() {
        for (int index = 0; index < legs.size(); index++) {
            Leg leg = legs.get(index);
            Set<Long> stones = new HashSet<>();
            for (int x = leg.x0(); x <= leg.x1(); x++) {
                for (int z = leg.z0(); z <= leg.z1(); z++) {
                    for (int y = leg.level() - 1; y > SummitRuins.VOID_Y; y--) {
                        if (STONES.contains(kind(v.get(x, y, z)))) {
                            stones.add(Walk.key(x, y + 1, z));
                            break;
                        }
                    }
                }
            }
            assertTrue(!stones.isEmpty(), "leg " + index + " has no stepping stone");
            for (int[] at : cells(v, cell(origin(index)), NO_JUMPS)) {
                // the last step under the bridge is as good as the top
                if (at[1] >= leg.level() - 1) {
                    continue;
                }
                for (int[] to : arcs(v, at, MOMENTUM)) {
                    assertTrue(!stones.contains(Walk.key(to[0], to[1], to[2])),
                            "leg " + index + " is boarded from " + at[0] + " " + at[1] + " " + at[2]);
                }
            }
        }
    }

    @Test
    void withTheCorridorsBridgedEveryLaunchReachesTheHill() {
        Voxels built = SummitRuins.build().voxels();
        for (Leg leg : legs) {
            built.fill(leg.x0(), leg.level() - 1, leg.z0(), leg.x1(), leg.level() - 1, leg.z1(), "white_wool");
        }
        for (Marker spawn : spawns) {
            int[] at = cell(spawn);
            Set<Long> reach = Walk.reach(built, at[0], at[1], at[2]);
            assertTrue(reach.containsAll(hillTop()), "no way up from " + spawn);
        }
    }

    @Test
    void theSteppingStonesCostOneBlockPerGapFromEveryLaunch() {
        for (Marker spawn : spawns) {
            assertEquals(5, cheapest(v, cell(spawn), SPRINT, 0, 1), "with jumps from " + spawn);
        }
    }

    @Test
    void aPlayerWhoNeverJumpsGapsPaysTheSameFromEveryLaunchAndCanAffordIt() {
        double first = cheapest(v, cell(spawns.get(0)), NO_JUMPS, 0, 1);
        assertTrue(first <= BRIDGE_BLOCKS, "needs " + first);
        for (Marker spawn : spawns) {
            assertEquals(first, cheapest(v, cell(spawn), NO_JUMPS, 0, 1), "from " + spawn);
        }
    }

    /** Takes the gate islands away: a launch that still gets to the hill had a way past them. */
    @Test
    void thereIsNoWayPastTheGatesHoweverAPlayerBuilds() {
        Voxels open = SummitRuins.build().voxels();
        for (Marker gate : checkpoints.subList(0, 2)) {
            int[] at = cell(gate);
            open.fill(at[0] - 4, SummitRuins.VOID_Y, at[2] - 4, at[0] + 3, open.maxY(), at[2] + 3, Voxels.AIR);
        }
        for (Marker spawn : spawns) {
            assertEquals(Double.MAX_VALUE, cheapest(open, cell(spawn), MOMENTUM, 0, 1), "past the gates from " + spawn);
        }
    }

    /** Running and building as they like inside the corridors, nobody is more than two blocks of travel ahead. */
    @Test
    void buildingFreelyGivesNoLaunchAShortCut() {
        List<Double> costs = new ArrayList<>();
        for (Marker spawn : spawns) {
            costs.add(cheapest(v, cell(spawn), SPRINT, 1, 0.5));
        }
        assertTrue(Collections.max(costs) - Collections.min(costs) <= 2.0, "cost by spawn: " + costs);
    }

    @Test
    void everyLaunchIsTheSameWalkFromItsGateTop() {
        Voxels built = directBridges();
        List<Integer> walks = new ArrayList<>();
        for (int spawn = 0; spawn < LAUNCHES; spawn++) {
            int[] top = cell(checkpoints.get(route(spawn)[1] - LAUNCHES));
            Set<Long> plinth = new HashSet<>();
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    plinth.add(Walk.key(top[0] + dx, top[1], top[2] + dz));
                }
            }
            walks.add(steps(built, cell(spawns.get(spawn)), plinth));
        }
        assertEquals(1, new HashSet<>(walks).size(), "walks by spawn: " + walks);
    }

    /** Past the gate top the route is shared; only which of the two causeway rows a runner takes can differ. */
    @Test
    void noLaunchIsMoreThanTwoStepsFurtherFromTheHill() {
        Voxels built = directBridges();
        List<Integer> walks = new ArrayList<>();
        for (Marker spawn : spawns) {
            walks.add(steps(built, cell(spawn), hillTop()));
        }
        assertTrue(Collections.max(walks) - Collections.min(walks) <= 2, "walks by spawn: " + walks);
    }

    @Test
    void theTwoHalvesOfTheCourseMirrorEachOther() {
        MinigameArenaSpec box = map.arena();
        assertEquals(box.minX(), -box.maxX());
        for (int x = 1; x <= box.maxX(); x++) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    assertEquals(kind(v.get(x, y, z)), kind(v.get(-x, y, z)), "at " + x + " " + y + " " + z);
                }
            }
        }
    }

    /** The spec puts the void line about eight under the lowest island bottom: any closer and a fall ends mid-air. */
    @Test
    void thereIsNothingButVoidUnderTheIslands() {
        MinigameArenaSpec box = map.arena();
        assertTrue(box.minY() <= SummitRuins.VOID_Y - 8, "the arena wall would catch a falling player");
        int lowest = box.maxY();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = box.minY(); y < lowest; y++) {
                    if (!v.isAir(x, y, z)) {
                        lowest = y;
                    }
                }
            }
        }
        assertEquals(SummitRuins.VOID_Y + 8, lowest, "lowest rock in the arena");
    }

    /** A ladder or vine in reach would be a way up that costs no blocks. */
    @Test
    void nothingInTheArenaCanBeClimbed() {
        MinigameArenaSpec box = map.arena();
        v.forEach((x, y, z, state) -> {
            String id = kind(state);
            boolean climbable = id.endsWith("ladder") || id.contains("vine") || id.endsWith("scaffolding");
            boolean inside = x >= box.minX() && x <= box.maxX() && y >= box.minY() && y <= box.maxY()
                    && z >= box.minZ() && z <= box.maxZ();
            assertTrue(!climbable || !inside, state + " at " + x + " " + y + " " + z);
        });
    }

    /** The painter sets leaves without a distance to the nearest log, so any that are not persistent decay. */
    @Test
    void leavesNeverDecay() {
        v.forEach((x, y, z, state) -> {
            if (kind(state).endsWith("_leaves")) {
                assertTrue(state.contains("persistent=true"), state + " at " + x + " " + y + " " + z);
            }
        });
    }

    @Test
    void theBeaconBeamOverTheHillIsNotBlocked() {
        int x = (int) Math.floor(hill.x());
        int y = (int) hill.y() - 2;
        int z = (int) Math.floor(hill.z());
        assertEquals("minecraft:beacon", v.get(x, y, z));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertEquals("minecraft:gold_block", v.get(x + dx, y - 1, z + dz), "beacon base");
            }
        }
        for (int above = y + 1; above <= v.maxY(); above++) {
            assertTrue(v.isAir(x, above, z) || v.get(x, above, z).contains("glass"), "beam stops at " + above);
        }
    }

    @Test
    void markersAreInsideTheArenaAndTheMapStaysSmall() {
        MinigameArenaSpec box = map.arena();
        for (Marker m : map.markers()) {
            assertTrue(m.x() >= box.minX() && m.x() <= box.maxX() + 1 && m.y() >= box.minY() && m.y() <= box.maxY()
                    && m.z() >= box.minZ() && m.z() <= box.maxZ() + 1, m.toString());
        }
        assertTrue(Walk.standable(v, (int) Math.floor(box.spawnX()), (int) box.spawnY(),
                (int) Math.floor(box.spawnZ())), "arena spawn");
        for (Marker checkpoint : checkpoints) {
            int[] at = cell(checkpoint);
            assertTrue(Walk.standable(v, at[0], at[1], at[2]), checkpoint.toString());
            assertTrue(!v.get(at[0], at[1] - 1, at[2]).contains("_stairs"), "respawns on a step: " + checkpoint);
        }
        assertTrue(v.count() < 150_000, "blocks: " + v.count());
    }

    /** The painter writes without physics, so a block that hangs on nothing stays until its first update. */
    @Test
    void everythingThatNeedsSupportHasIt() {
        v.forEach((x, y, z, state) -> {
            String id = kind(state);
            if (id.equals("banner") || id.endsWith("_carpet") || id.endsWith("lantern")) {
                assertTrue(!v.isAir(x, y - 1, z), state + " stands on nothing at " + x + " " + y + " " + z);
            }
        });
    }

    private List<Leg> legs() {
        List<Marker> low = map.markers("corridor_min");
        List<Marker> high = map.markers("corridor_max");
        assertEquals(low.size(), high.size());
        List<Leg> result = new ArrayList<>();
        for (int i = 0; i < low.size(); i++) {
            result.add(new Leg((int) low.get(i).x(), (int) low.get(i).y(), (int) low.get(i).z(),
                    (int) high.get(i).x(), (int) high.get(i).y(), (int) high.get(i).z(), (int) origin(i).y()));
        }
        return result;
    }

    /** Corridor indices a player from this spawn crosses: their own, their gate's and the three up the middle. */
    private int[] route(int spawn) {
        return new int[]{spawn, spawns.get(spawn).x() < 0 ? 12 : 13, 14, 15, 16};
    }

    /** Where a leg is entered from: its spawn for a launch leg, otherwise the checkpoint before it. */
    private Marker origin(int leg) {
        return leg < LAUNCHES ? spawns.get(leg) : checkpoints.get(leg - LAUNCHES);
    }

    /** Column {x, z} of the straight bridge of a leg at position {@code t} along it. */
    private int[] along(int index, int t) {
        Leg leg = legs.get(index);
        if (index >= LAUNCHES + 2) {
            return new int[]{(int) Math.floor(hill.x()), t};
        }
        int[] from = cell(origin(index));
        return leg.alongX() ? new int[]{t, from[2]} : new int[]{from[0], t};
    }

    private int[] takeOff(int index) {
        return end(index, true);
    }

    private int[] landing(int index) {
        return end(index, false);
    }

    /** Feet cell on the island just before or just past a leg. */
    private int[] end(int index, boolean near) {
        Leg leg = legs.get(index);
        int low = (leg.alongX() ? leg.x0() : leg.z0()) - 1;
        int high = low + leg.gap() + 1;
        double from = leg.alongX() ? origin(index).x() : origin(index).z();
        boolean lowIsNear = Math.abs(from - low) < Math.abs(from - high);
        int[] c = along(index, near == lowIsNear ? low : high);
        return new int[]{c[0], leg.level(), c[1]};
    }

    private Set<Long> hillTop() {
        Set<Long> cells = new HashSet<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                cells.add(Walk.key((int) Math.floor(hill.x()) + dx, (int) hill.y(), (int) Math.floor(hill.z()) + dz));
            }
        }
        return cells;
    }

    private record Step(int[] cell, double cost) {
    }

    /**
     * Cheapest way from a cell onto the hill, building only inside corridors: {@code run} per block travelled and
     * {@code place} per block laid. {@code Double.MAX_VALUE} when there is none.
     */
    private double cheapest(Voxels grid, int[] start, double[] jump, double run, double place) {
        Set<Long> goal = hillTop();
        Map<Long, Double> best = new HashMap<>();
        PriorityQueue<Step> queue = new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
        best.put(Walk.key(start[0], start[1], start[2]), 0.0);
        queue.add(new Step(start, 0.0));
        while (!queue.isEmpty()) {
            Step step = queue.poll();
            int[] at = step.cell();
            long key = Walk.key(at[0], at[1], at[2]);
            if (step.cost() > best.get(key)) {
                continue;
            }
            if (goal.contains(key)) {
                return step.cost();
            }
            List<int[]> walked = moves(grid, at, jump);
            List<int[]> built = placements(grid, at, jump);
            for (int i = 0; i < walked.size() + built.size(); i++) {
                boolean placed = i >= walked.size();
                int[] next = placed ? built.get(i - walked.size()) : walked.get(i);
                double travel = Math.max(1.0, Math.hypot(next[0] - at[0], next[2] - at[2]));
                double cost = step.cost() + run * travel + (placed ? place : 0.0);
                long to = Walk.key(next[0], next[1], next[2]);
                if (cost < best.getOrDefault(to, Double.MAX_VALUE)) {
                    best.put(to, cost);
                    queue.add(new Step(next, cost));
                }
            }
        }
        return Double.MAX_VALUE;
    }

    /**
     * One placed block: bridge on, place a step and hop on it, jump and put it underfoot, or set it against
     * something further off and jump across to it.
     */
    private List<int[]> placements(Voxels grid, int[] at, double[] jump) {
        int x = at[0];
        int y = at[1];
        int z = at[2];
        List<int[]> result = new ArrayList<>();
        for (Facing facing : Facing.values()) {
            int nx = x + facing.dx();
            int nz = z + facing.dz();
            if (buildable(grid, nx, y - 1, nz) && Walk.passable(grid, nx, y, nz)
                    && Walk.passable(grid, nx, y + 1, nz)) {
                result.add(new int[]{nx, y, nz});
            }
            if (buildable(grid, nx, y, nz) && Walk.passable(grid, x, y + 2, z) && Walk.passable(grid, nx, y + 1, nz)
                    && Walk.passable(grid, nx, y + 2, nz)) {
                result.add(new int[]{nx, y + 1, nz});
            }
        }
        if (buildable(grid, x, y, z) && Walk.passable(grid, x, y + 2, z)) {
            result.add(new int[]{x, y + 1, z});
        }
        for (int[] to : arcs(grid, at, jump)) {
            if (buildable(grid, to[0], to[1] - 1, to[2]) && againstSomething(grid, to[0], to[1] - 1, to[2])
                    && Walk.passable(grid, to[0], to[1], to[2]) && Walk.passable(grid, to[0], to[1] + 1, to[2])) {
                result.add(to);
            }
        }
        return result;
    }

    private boolean buildable(Voxels grid, int x, int y, int z) {
        if (!grid.isAir(x, y, z)) {
            return false;
        }
        for (Leg leg : legs) {
            if (leg.contains(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    private static boolean againstSomething(Voxels grid, int x, int y, int z) {
        return !grid.isAir(x, y - 1, z) || !grid.isAir(x, y + 1, z) || !grid.isAir(x - 1, y, z)
                || !grid.isAir(x + 1, y, z) || !grid.isAir(x, y, z - 1) || !grid.isAir(x, y, z + 1);
    }

    /** The map with only the straight bridge of every leg built; the gate causeway is two wide. */
    private Voxels directBridges() {
        Voxels built = SummitRuins.build().voxels();
        for (int index = 0; index < legs.size(); index++) {
            Leg leg = legs.get(index);
            for (int t = (leg.alongX() ? leg.x0() : leg.z0()), end = t + leg.gap(); t < end; t++) {
                int[] c = along(index, t);
                built.set(c[0], leg.level() - 1, c[1], "white_wool");
                if (index == LAUNCHES || index == LAUNCHES + 1) {
                    built.set(c[0], leg.level() - 1, c[1] - 1, "white_wool");
                }
            }
        }
        return built;
    }

    private static int steps(Voxels grid, int[] start, Set<Long> goal) {
        Set<Long> seen = new HashSet<>();
        List<int[]> frontier = List.of(start);
        seen.add(Walk.key(start[0], start[1], start[2]));
        for (int steps = 0; !frontier.isEmpty(); steps++) {
            List<int[]> next = new ArrayList<>();
            for (int[] at : frontier) {
                if (goal.contains(Walk.key(at[0], at[1], at[2]))) {
                    return steps;
                }
                for (int[] move : moves(grid, at, NO_JUMPS)) {
                    if (seen.add(Walk.key(move[0], move[1], move[2]))) {
                        next.add(move);
                    }
                }
            }
            frontier = next;
        }
        throw new AssertionError("not reachable from " + start[0] + " " + start[1] + " " + start[2]);
    }

    /** Every standing cell reachable from the start without placing anything. */
    private static List<int[]> cells(Voxels grid, int[] start, double[] jump) {
        List<int[]> found = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        found.add(start);
        seen.add(Walk.key(start[0], start[1], start[2]));
        for (int i = 0; i < found.size(); i++) {
            for (int[] move : moves(grid, found.get(i), jump)) {
                if (seen.add(Walk.key(move[0], move[1], move[2]))) {
                    found.add(move);
                }
            }
        }
        return found;
    }

    private static Set<Long> keys(List<int[]> cells) {
        Set<Long> keys = new HashSet<>();
        for (int[] c : cells) {
            keys.add(Walk.key(c[0], c[1], c[2]));
        }
        return keys;
    }

    /** Single moves: the walking rules of {@link Walk}, which only hands out whole reach sets, plus jumps. */
    private static List<int[]> moves(Voxels grid, int[] at, double[] jump) {
        int x = at[0];
        int y = at[1];
        int z = at[2];
        List<int[]> result = new ArrayList<>();
        for (Facing facing : Facing.values()) {
            int nx = x + facing.dx();
            int nz = z + facing.dz();
            if (Walk.passable(grid, nx, y, nz) && Walk.passable(grid, nx, y + 1, nz)) {
                for (int ny = y; ny >= y - 4 && Walk.passable(grid, nx, ny, nz); ny--) {
                    if (Walk.standable(grid, nx, ny, nz)) {
                        result.add(new int[]{nx, ny, nz});
                        break;
                    }
                }
            } else if (Walk.passable(grid, x, y + 2, z) && Walk.standable(grid, nx, y + 1, nz)) {
                result.add(new int[]{nx, y + 1, nz});
            }
        }
        for (int[] to : arcs(grid, at, jump)) {
            if (Walk.standable(grid, to[0], to[1], to[2])) {
                result.add(to);
            }
        }
        return result;
    }

    /** Cells a sprint jump from here can end in, whether or not there is anything to land on. */
    private static List<int[]> arcs(Voxels grid, int[] at, double[] jump) {
        List<int[]> result = new ArrayList<>();
        if (jump.length == 0 || !Walk.passable(grid, at[0], at[1] + 2, at[2])) {
            return result;
        }
        int span = (int) jump[jump.length - 1] + 1;
        for (int dx = -span; dx <= span; dx++) {
            for (int dz = -span; dz <= span; dz++) {
                if (Math.abs(dx) + Math.abs(dz) < 2) {
                    continue;
                }
                double gap = Math.hypot(Math.max(0, Math.abs(dx) - 1), Math.max(0, Math.abs(dz) - 1));
                if (gap > jump[jump.length - 1] || !headRoom(grid, at, dx, dz)) {
                    continue;
                }
                for (int i = 0; i < jump.length; i++) {
                    int ny = at[1] + 1 - i;
                    // the drop onto the landing column has to be free; once it is not, nothing lower is
                    if (ny <= at[1] && !Walk.passable(grid, at[0] + dx, ny, at[2] + dz)) {
                        break;
                    }
                    if (gap <= jump[i]) {
                        result.add(new int[]{at[0] + dx, ny, at[2] + dz});
                    }
                }
            }
        }
        return result;
    }

    private static boolean headRoom(Voxels grid, int[] at, int dx, int dz) {
        int steps = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i <= steps; i++) {
            int px = (int) Math.floor(at[0] + 0.5 + (double) dx * i / steps);
            int pz = (int) Math.floor(at[2] + 0.5 + (double) dz * i / steps);
            if (!Walk.passable(grid, px, at[1] + 1, pz) || !Walk.passable(grid, px, at[1] + 2, pz)) {
                return false;
            }
        }
        return true;
    }

    /** {minX, minZ, maxX, maxZ, cells} of the blocks joined to this one in its own layer. */
    private int[] island(int x, int y, int z) {
        int[] box = {x, z, x, z, 0};
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen.add(Walk.key(x, y, z));
        queue.add(new int[]{x, z});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            box[0] = Math.min(box[0], at[0]);
            box[1] = Math.min(box[1], at[1]);
            box[2] = Math.max(box[2], at[0]);
            box[3] = Math.max(box[3], at[1]);
            box[4]++;
            for (Facing facing : Facing.values()) {
                int nx = at[0] + facing.dx();
                int nz = at[1] + facing.dz();
                if (!v.isAir(nx, y, nz) && seen.add(Walk.key(nx, y, nz))) {
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        return box;
    }

    private static int[] cell(Marker marker) {
        return new int[]{(int) Math.floor(marker.x()), (int) marker.y(), (int) Math.floor(marker.z())};
    }

    /** Block id without its state; a player's colour is the one thing the two halves do not share. */
    private static String kind(String state) {
        int bracket = state.indexOf('[');
        String id = bracket < 0 ? state : state.substring(0, bracket);
        return id.endsWith("_wool") ? "wool" : id.endsWith("_banner") ? "banner" : id;
    }
}
