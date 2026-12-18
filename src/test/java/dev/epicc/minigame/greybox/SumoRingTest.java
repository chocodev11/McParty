package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.sumo.SumoFloor;
import dev.epicc.minigame.sumo.SumoFloor.Column;
import dev.epicc.minigame.sumo.SumoLayout;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SumoRingTest {

    private static final int GROUND = SumoRing.GROUND;
    private static final int SURFACE = SumoRing.SURFACE;
    private static final int UNDERSIDE = SumoRing.UNDERSIDE;
    private static final int WATER = SumoRing.WATER;

    private final GreyboxMap map = SumoRing.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec box = map.arena();

    private static boolean onFloor(int x, int z) {
        return x * x + z * z <= SumoRing.REACH;
    }

    private boolean inBox(int x, int z) {
        return box.minX() <= x && x <= box.maxX() && box.minZ() <= z && z <= box.maxZ();
    }

    /** What the session's scan counts as floor: something solid in either of the two rows. */
    private boolean hasFloor(Column column) {
        return inBox(column.x(), column.z()) && (!v.isAir(column.x(), SURFACE, column.z())
                || !v.isAir(column.x(), UNDERSIDE, column.z()));
    }

    private List<Column> seeds() {
        return Stream.concat(map.markers("center").stream(), map.markers("spawn").stream())
                .map(m -> new Column((int) Math.floor(m.x()), (int) Math.floor(m.z()))).toList();
    }

    @Test
    void theMarkersParseIntoTheGamesLayout() {
        SumoLayout layout = SumoLayout.parse(ArenaMap.of(map)).orElseThrow();
        assertEquals(11.5, layout.edgeRadius(), 1.0E-9);
        assertEquals(12, layout.spawns().size());
        assertEquals(GROUND, layout.center().y());
        assertEquals(UNDERSIDE - 1, layout.fallY());
        assertEquals(SumoRing.TEMPLATE, map.template());
        assertEquals(SumoRing.ID, map.id());
    }

    @Test
    void theFloorIsTwoLayersOfExactlyTheColumnsWithinTheEdgeRadius() {
        int columns = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (!onFloor(x, z)) {
                    continue;
                }
                columns++;
                assertFalse(v.isAir(x, SURFACE, z), "surface " + x + " " + z);
                assertFalse(v.isAir(x, UNDERSIDE, z), "underside " + x + " " + z);
                assertTrue(v.isAir(x, GROUND, z) && v.isAir(x, GROUND + 1, z), "clear above " + x + " " + z);
            }
        }
        assertEquals(421, columns, "the disc of radius 11 with its nubs rounded off");
        // the shrink works on the rows between the fall height and the walking level: within shove reach nothing but the
        // disc sits in them, and the scenery further out that does is never joined to it (see the next test)
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (hasFloor(new Column(x, z)) && !onFloor(x, z)) {
                    assertTrue(Math.hypot(x, z) >= SumoRing.CLEAR, "floor rows used at " + x + " " + z);
                }
            }
        }
    }

    @Test
    void theGameFindsTheFloorWithoutTheSceneryThatSharesItsRows() {
        List<Column> island = SumoFloor.island(seeds(), this::hasFloor);
        assertEquals(421, island.size());
        assertTrue(island.stream().allMatch(c -> onFloor(c.x(), c.z())));

        SumoFloor floor = new SumoFloor(0.5, 0.5, island);
        assertEquals(List.of(), floor.beyond(11.5), "a full party starts on the whole floor");
        // 2 players start on a disc of radius 6, and every step down to the minimum takes only what the rule says
        double radius = SumoFloor.startRadius(11.5, 2, 3.0);
        assertEquals(6.0, radius);
        floor.cut(radius);
        assertTrue(floor.size() < 421);
        while (radius > 3.0) {
            radius = SumoFloor.shrunk(radius, 3.0);
            floor.cut(radius);
        }
        assertEquals(29, floor.size());
    }

    @Test
    void theFloorStandsOnAPedestalThatTheShrinkLeavesAlone() {
        int pedestal = 0;
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                if (!v.isAir(x, UNDERSIDE - 1, z)) {
                    pedestal++;
                    assertTrue(x * x + z * z <= 3 * 3, "pedestal wider than the last floor " + x + " " + z);
                }
            }
        }
        assertTrue(pedestal >= 9);
    }

    @Test
    void spawnsStandOnTheFloorFaceTheMiddleAndRunRoundItInOrder() {
        List<Marker> spawns = map.markers("spawn");
        assertEquals(12, spawns.size());
        double previous = -1;
        for (Marker spawn : spawns) {
            int x = (int) Math.floor(spawn.x());
            int z = (int) Math.floor(spawn.z());
            assertTrue(Walk.standable(v, x, (int) spawn.y(), z), "spawn " + x + " " + z);
            assertTrue(onFloor(x, z) && box.minX() <= spawn.x() && spawn.x() <= box.maxX() + 1);
            double toX = 0.5 - spawn.x();
            double toZ = 0.5 - spawn.z();
            double facing = (-Math.sin(Math.toRadians(spawn.yaw())) * toX + Math.cos(Math.toRadians(spawn.yaw())) * toZ)
                    / Math.hypot(toX, toZ);
            assertTrue(facing > 0.999, "spawn does not face the middle " + x + " " + z);
            assertEquals(8.0, Math.hypot(toX, toZ), 0.2);
            double angle = Math.atan2(spawn.z() - 0.5, spawn.x() - 0.5);
            double turned = Math.floorMod(Math.round(Math.toDegrees(angle)), 360);
            assertTrue(turned > previous, "spawns are not in ring order");
            previous = turned;
        }
        // nobody starts on top of a neighbour
        for (Marker spawn : spawns) {
            assertTrue(spawns.stream().filter(o -> o != spawn)
                    .allMatch(o -> Math.hypot(o.x() - spawn.x(), o.z() - spawn.z()) > 3.5));
        }
    }

    @Test
    void walkingFromTheMiddleReachesEveryColumnOfTheFloorAndNothingElse() {
        Marker center = map.markers("center").getFirst();
        Set<Long> reach = Walk.reach(v, (int) Math.floor(center.x()), (int) center.y(), (int) Math.floor(center.z()));
        Set<Long> floor = new HashSet<>();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (onFloor(x, z)) {
                    floor.add(Walk.key(x, GROUND, z));
                }
            }
        }
        assertEquals(floor, reach);
        assertTrue(map.markers("spawn").stream().allMatch(s -> reach.contains(
                Walk.key((int) Math.floor(s.x()), (int) s.y(), (int) Math.floor(s.z())))));
    }

    @Test
    void aPlayerPushedOffTheRimFallsThroughTheFallHeightIntoDeepWater() {
        double fall = map.markers("fall").getFirst().y();
        assertEquals(UNDERSIDE - 1, fall);
        assertTrue(fall > box.minY(), "the clamp must not hold a faller above the fall height");
        // the water surface is the top of the highest water block, and the fall height is a block above it
        assertTrue(fall >= WATER + 2);
        for (int[] at : new int[][]{{14, 0}, {-14, 0}, {0, 14}, {0, -14}, {10, 10}, {-10, -10}, {12, 3}}) {
            int x = at[0];
            int z = at[1];
            assertFalse(onFloor(x, z));
            assertEquals("minecraft:water", v.get(x, WATER, z), "water at " + x + " " + z);
            assertEquals("minecraft:water", v.get(x, WATER - 5, z));
            assertTrue(v.isAir(x, WATER + 1, z) && v.isAir(x, UNDERSIDE - 1, z) && v.isAir(x, GROUND, z));
        }
        // under the rim the drop is water all the way to a bed that holds it
        assertTrue(!v.isAir(0, WATER - 8, 14) && !v.get(0, WATER - 8, 14).contains("water"));
    }

    @Test
    void theArenaBoxHoldsTheFloorAndLeavesRoomAboveItAndTheMarkersLieInsideIt() {
        assertEquals(0.5, box.spawnX());
        assertEquals(GROUND, box.spawnY());
        assertTrue(onFloor(0, 0));
        assertTrue(box.maxY() >= GROUND + 8, "air for ghosts above the floor");
        for (Marker marker : map.markers()) {
            assertTrue(box.minX() <= marker.x() && marker.x() <= box.maxX() + 1
                    && box.minZ() <= marker.z() && marker.z() <= box.maxZ() + 1
                    && box.minY() < marker.y() && marker.y() <= box.maxY(), marker.kind());
        }
        // a ghost flying to the clamp looks down onto water or land, never into the void
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                boolean held = false;
                for (int y = box.minY(); y <= GROUND && !held; y++) {
                    held = !v.isAir(x, y, z);
                }
                assertTrue(held, "nothing under " + x + " " + z);
            }
        }
    }

    @Test
    void withinShoveReachOnlyTheFloorAndLilyPadsStandAboveTheWater() {
        // a sprinting shove carries a player about seven blocks past the rim, so whatever stands above the water in
        // that reach would catch them above the fall height; lily pads sit below it, and so does the pedestal
        int lilies = 0;
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                if (Math.hypot(x, z) >= SumoRing.CLEAR) {
                    continue;
                }
                boolean floor = onFloor(x, z);
                for (int y = WATER + 1; y <= v.maxY(); y++) {
                    String block = v.get(x, y, z);
                    if (v.isAir(x, y, z)) {
                        continue;
                    }
                    if (y == WATER + 1 && block.equals("minecraft:lily_pad") && !floor) {
                        lilies++;
                        continue;
                    }
                    boolean allowed = floor && (y == SURFACE || y == UNDERSIDE
                            || y < UNDERSIDE && x * x + z * z <= SumoRing.LAST);
                    assertTrue(allowed, block + " above the water at " + x + " " + y + " " + z);
                }
                if (!floor) {
                    assertEquals("minecraft:water", v.get(x, WATER, z), "open water at " + x + " " + z);
                }
            }
        }
        assertTrue(lilies > 0, "the lily pads reach into the shove zone, so this test covers them");
    }

    @Test
    void theTopReadsAsARingWithTheLastFloorInItsCore() {
        int rim = (SumoRing.RADIUS - 1) * (SumoRing.RADIUS - 1) + (SumoRing.RADIUS - 1);
        Set<String> core = new HashSet<>();
        Set<String> edge = new HashSet<>();
        boolean band = false;
        for (int x = -SumoRing.RADIUS; x <= SumoRing.RADIUS; x++) {
            for (int z = -SumoRing.RADIUS; z <= SumoRing.RADIUS; z++) {
                int d = x * x + z * z;
                if (d > SumoRing.REACH) {
                    continue;
                }
                String top = v.get(x, SURFACE, z);
                // the shrink warning paints red concrete, which must stand out on every block of the top
                assertFalse(top.contains("red"), "red on the top at " + x + " " + z);
                if (d <= SumoRing.LAST) {
                    core.add(top);
                } else if (d > rim) {
                    edge.add(top);
                } else {
                    band |= top.contains("copper");
                }
            }
        }
        assertTrue(core.stream().allMatch(b -> b.contains("quartz")), "light core " + core);
        assertTrue(edge.stream().allMatch(b -> b.contains("mud")), "dark rim " + edge);
        assertTrue(band, "a coloured band between them");
    }

    @Test
    void theHillsCloseTheViewAllRound() {
        // from the floor every direction ends in land at least eight blocks above the walking level
        int lowest = Integer.MAX_VALUE;
        for (int degrees = 0; degrees < 360; degrees += 5) {
            double dx = Math.cos(Math.toRadians(degrees));
            double dz = Math.sin(Math.toRadians(degrees));
            int highest = Integer.MIN_VALUE;
            for (double r = SumoRing.CLEAR; r <= v.maxX(); r += 0.5) {
                int x = (int) Math.floor(0.5 + dx * r);
                int z = (int) Math.floor(0.5 + dz * r);
                if (!v.contains(x, GROUND, z)) {
                    break;
                }
                for (int y = v.maxY(); y > highest; y--) {
                    if (!v.isAir(x, y, z)) {
                        highest = y;
                        break;
                    }
                }
            }
            lowest = Math.min(lowest, highest);
        }
        assertTrue(lowest >= GROUND + 8, "lowest horizon " + lowest);
    }

    @Test
    void theHillsAreGrassOverRockOfTwoCloseTones() {
        // speckled faces came from mixing many stones; the land now shows stone and andesite only
        Set<String> banned = Set.of("minecraft:tuff", "minecraft:dripstone_block", "minecraft:cobblestone",
                "minecraft:mossy_cobblestone");
        int stone = 0;
        int andesite = 0;
        for (int x = v.minX(); x <= v.maxX(); x++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int y = v.minY(); y <= v.maxY(); y++) {
                    String block = v.get(x, y, z);
                    assertFalse(banned.contains(block), block + " at " + x + " " + y + " " + z);
                    stone += block.equals("minecraft:stone") ? 1 : 0;
                    andesite += block.equals("minecraft:andesite") ? 1 : 0;
                }
            }
        }
        assertTrue(stone > andesite && andesite > stone / 4, "beds of both tones " + stone + " " + andesite);
    }
}
