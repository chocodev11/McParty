package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WardenRunTest {

    private static final GreyboxMap MAP = WardenRun.build();
    private static final Voxels V = MAP.voxels();
    private static final List<Marker> ROUTE = MAP.markers("route");
    private static final Marker START = MAP.markers("spawn").getFirst();
    /** Every cell a runner can stand in, starting from a spawn and sprint-jumping gaps of up to three. */
    private static final Set<Long> REACH = Walk.reach(V, floor(START.x()), (int) START.y(), floor(START.z()), 3);
    /** Order in which the line walk looks for footing beside the line, nearest first. */
    private static final int[] BESIDE = {0, -1, 1, -2, 2};

    @Test
    void sixteenSpawnsStandInOneRowFacingTheRun() {
        List<Marker> spawns = MAP.markers("spawn");
        assertEquals(16, spawns.size());
        for (int i = 0; i < spawns.size(); i++) {
            Marker spawn = spawns.get(i);
            assertTrue(Walk.standable(V, floor(spawn.x()), (int) spawn.y(), floor(spawn.z())), "spawn " + i);
            assertTrue(REACH.contains(key(spawn)), "spawn " + i);
            assertEquals(START.y(), spawn.y(), "spawn " + i);
            assertEquals(START.z(), spawn.z(), "spawn " + i);
            assertEquals(0.0f, spawn.yaw(), "spawn " + i);
            if (i > 0) {
                assertTrue(spawn.x() - spawns.get(i - 1).x() >= 1.5 - 1.0e-9, "spawns " + (i - 1) + " and " + i);
            }
        }
        MinigameArenaSpec arena = MAP.arena();
        assertTrue(Walk.standable(V, floor(arena.spawnX()), (int) arena.spawnY(), floor(arena.spawnZ())));
    }

    /** The Warden climbs out of an open pit behind the start. */
    @Test
    void theDenOpensBehindTheSpawnsWithRoomForTheWarden() {
        List<Marker> dens = MAP.markers("den");
        assertEquals(1, dens.size());
        Marker den = dens.getFirst();
        assertEquals(0.5, den.x());
        double behind = START.z() - den.z();
        assertTrue(behind >= 12 && behind <= 20, "the den is " + behind + " behind the spawns");
        assertFalse(V.isAir(0, (int) den.y() - 1, floor(den.z())), "the den has no floor");
        for (int x = -1; x <= 1; x++) {
            for (int z = floor(den.z()) - 1; z <= floor(den.z()) + 1; z++) {
                for (int y = (int) den.y(); y <= den.y() + 12; y++) {
                    assertTrue(V.isAir(x, y, z), "the den is blocked at " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void theRacingLineRunsStraightAlongTheWholeCourse() {
        double length = 0;
        for (int i = 0; i < ROUTE.size(); i++) {
            Marker point = ROUTE.get(i);
            assertEquals(0.5, point.x(), "route " + i);
            assertTrue(Walk.standable(V, 0, (int) point.y(), floor(point.z())), "route " + i + " " + point);
            assertTrue(REACH.contains(key(point)), "route " + i + " is out of reach: " + point);
            if (i > 0) {
                Marker last = ROUTE.get(i - 1);
                assertTrue(point.z() > last.z(), "route " + i + " runs backwards");
                length += Math.hypot(point.z() - last.z(), point.y() - last.y());
            }
        }
        assertTrue(ROUTE.getFirst().z() < START.z(), "the line starts behind the spawns");
        assertTrue(length >= 700 && length <= 750, "the line is " + length);
        assertTrue(MAP.markers("finish").isEmpty(), "an endless run has no finish");
    }

    /**
     * Row by row down the line, the footing nearest to it: never more than three rows of void (two in the first 150
     * blocks), never more than one block up, three free blocks above, a route point on both lips of every gap, and
     * nothing in a gap to land on.
     */
    @Test
    void theLineNeverAsksForMoreThanASprintJump() {
        int y = (int) ROUTE.getFirst().y();
        int gap = 0;
        int gaps = 0;
        for (int z = WardenRun.GATE_ROW; z <= floor(ROUTE.getLast().z()); z++) {
            int[] at = footing(z, y);
            if (at == null) {
                gap++;
                assertTrue(gap <= (z < 150 ? 2 : 3), "a gap of " + gap + " at " + z);
                for (int x = -1; x <= 1; x++) {
                    for (int k = WardenRun.FALL_Y; k <= y + 2; k++) {
                        assertTrue(Walk.passable(V, x, k, z), "a missed jump lands at " + x + " " + k + " " + z);
                    }
                }
                continue;
            }
            int feet = at[1];
            assertTrue(feet <= y + 1, "a climb of " + (feet - y) + " at " + z);
            for (int k = 0; k < 3; k++) {
                assertTrue(Walk.passable(V, at[0], feet + k, z), "no room to jump at " + at[0] + " " + feet + " " + z);
            }
            if (gap > 0) {
                gaps++;
                assertTrue(feet <= y + (gap == 3 ? 0 : 1), "a gap of 3 up a block at " + z);
                assertTrue(hasRoute(z - gap - 1) && hasRoute(z), "the gap before " + z + " lacks a route point");
            }
            y = feet;
            gap = 0;
        }
        assertTrue(gaps >= 30, gaps + " gaps");
    }

    /**
     * The chase tears out 8 blocks to each side of the line, from the block under its feet (down to 3 under them) to
     * 9 above: everything a runner reaches past the plaza lies in there, with room to jump above it.
     */
    @Test
    void everythingReachablePastThePlazaLiesInTheTear() {
        for (long cell : REACH) {
            int x = x(cell);
            int y = y(cell);
            int z = z(cell);
            if (z < WardenRun.GATE_ROW) {
                continue;
            }
            String at = x + " " + y + " " + z;
            assertTrue(Math.abs(x) <= WardenRun.TEAR, "a runner outlives the chase at " + at);
            int floor = (int) Math.floor(lineFeet(z + 0.5)) - 1;
            assertTrue(y - 1 >= floor - 2 && y - 1 <= floor + 9, "the Warden leaves the floor under " + at);
            assertTrue(Walk.passable(V, x, y + 2, z), "no room to jump at " + at);
        }
    }

    @Test
    void echoShardsMostlyWaitOnTheRiskyLines() {
        List<Marker> coins = MAP.markers("coin");
        assertTrue(coins.size() >= 20 && coins.size() <= 30, coins.size() + " coins");
        int risky = 0;
        for (Marker coin : coins) {
            int x = floor(coin.x());
            int y = (int) coin.y();
            int z = floor(coin.z());
            assertTrue(REACH.contains(key(coin)), "a coin out of reach at " + coin);
            if (V.isAir(x - 1, y - 1, z) || V.isAir(x + 1, y - 1, z)) {
                risky++;
            }
        }
        assertTrue(risky * 3 >= coins.size() * 2, risky + " of " + coins.size() + " coins on narrow footing");
    }

    @Test
    void shriekersSitOnTheRoadWhereAFootFindsThem() {
        List<Marker> shriekers = MAP.markers("shrieker");
        assertTrue(shriekers.size() >= 8 && shriekers.size() <= 12, shriekers.size() + " shriekers");
        for (Marker shrieker : shriekers) {
            int x = floor(shrieker.x());
            int y = (int) shrieker.y();
            int z = floor(shrieker.z());
            assertTrue(V.get(x, y, z).startsWith("minecraft:sculk_shrieker"), "no shrieker at " + shrieker);
            assertTrue(Math.abs(shrieker.x() - 0.5) <= 3, "a shrieker off the road at " + shrieker);
            assertTrue(REACH.contains(Walk.key(x, y + 1, z)), "nobody can step on the shrieker at " + shrieker);
        }
    }

    @Test
    void theFallHeightLiesUnderEveryFloor() {
        List<Marker> falls = MAP.markers("fall");
        assertEquals(1, falls.size());
        double fall = falls.getFirst().y();
        int lowest = REACH.stream().mapToInt(WardenRunTest::y).min().orElseThrow() - 1;
        assertTrue(fall <= lowest - 8, "the fall height " + fall + " is close to the floor at " + lowest);
        assertTrue(fall > MAP.arena().minY() + 1, "the fall height is under the arena");
    }

    @Test
    void theWholeRunFitsTheArena() {
        MinigameArenaSpec arena = MAP.arena();
        for (Marker marker : MAP.markers()) {
            assertTrue(inside(arena, marker.x(), marker.y(), marker.z()), "outside the arena: " + marker);
        }
        for (long cell : REACH) {
            assertTrue(inside(arena, x(cell) + 0.5, y(cell), z(cell) + 0.5), "outside the arena: " + x(cell)
                    + " " + y(cell) + " " + z(cell));
        }
        assertTrue(V.count() < 200_000, V.count() + " blocks");
    }

    /** Lanterns, candles, fire, skulls, veins and dripstone all hang from or stand on a block. */
    @Test
    void everythingSmallHoldsOn() {
        List<String> loose = new ArrayList<>();
        V.forEach((x, y, z, state) -> {
            int bracket = state.indexOf('[');
            String id = bracket < 0 ? state : state.substring(0, bracket);
            boolean held = switch (id) {
                case "minecraft:soul_lantern" -> state.contains("hanging=true") ? !V.isAir(x, y + 1, z)
                        : !V.isAir(x, y - 1, z);
                case "minecraft:candle", "minecraft:soul_fire", "minecraft:skeleton_skull" -> !V.isAir(x, y - 1, z);
                case "minecraft:pointed_dripstone" -> !V.isAir(x, y + 1, z);
                case "minecraft:sculk_vein", "minecraft:glow_lichen" -> faces(state, x, y, z);
                default -> true;
            };
            if (!held) {
                loose.add(state + " at " + x + " " + y + " " + z);
            }
        });
        assertTrue(loose.isEmpty(), loose.size() + " loose, first " + loose.subList(0, Math.min(8, loose.size())));
    }

    /** Every face a vein or lichen grows on is a block. */
    private static boolean faces(String state, int x, int y, int z) {
        int[][] sides = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};
        String[] names = {"down", "up", "north", "south", "east", "west"};
        boolean any = false;
        for (int i = 0; i < names.length; i++) {
            if (state.contains(names[i] + "=true")) {
                any = true;
                if (V.isAir(x + sides[i][0], y + sides[i][1], z + sides[i][2])) {
                    return false;
                }
            }
        }
        return any;
    }

    /** Where a runner stands on row {@code z} coming from feet {@code y}: x and feet, or null over a gap. */
    private static int[] footing(int z, int y) {
        for (int x : BESIDE) {
            for (int feet : new int[]{y, y + 1, y - 1, y - 2, y - 3}) {
                if (Walk.standable(V, x, feet, z)) {
                    return new int[]{x, feet};
                }
            }
        }
        return null;
    }

    private static boolean hasRoute(int z) {
        return ROUTE.stream().anyMatch(point -> floor(point.z()) == z);
    }

    /** Feet height of the racing line at {@code z}. */
    private static double lineFeet(double z) {
        for (int i = 1; i < ROUTE.size(); i++) {
            Marker from = ROUTE.get(i - 1);
            Marker to = ROUTE.get(i);
            if (z <= to.z()) {
                double t = Math.clamp((z - from.z()) / (to.z() - from.z()), 0.0, 1.0);
                return from.y() + (to.y() - from.y()) * t;
            }
        }
        return ROUTE.getLast().y();
    }

    private static boolean inside(MinigameArenaSpec arena, double x, double y, double z) {
        return x >= arena.minX() && x <= arena.maxX() + 1 && y >= arena.minY() && y <= arena.maxY()
                && z >= arena.minZ() && z <= arena.maxZ() + 1;
    }

    private static long key(Marker marker) {
        return Walk.key(floor(marker.x()), (int) marker.y(), floor(marker.z()));
    }

    private static int x(long cell) {
        return (short) (cell >> 32);
    }

    private static int y(long cell) {
        return (short) (cell >> 16);
    }

    private static int z(long cell) {
        return (short) cell;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
