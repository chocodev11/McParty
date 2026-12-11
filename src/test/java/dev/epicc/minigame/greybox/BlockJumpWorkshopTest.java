package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockJumpWorkshopTest {

    private static final int GROUND = BlockJumpWorkshop.GROUND;
    private static final int LOW = BlockJumpWorkshop.LOW;
    private static final int HIGH = BlockJumpWorkshop.HIGH;
    private static final int RADIUS = BlockJumpWorkshop.START_RADIUS;
    private static final int TICKS = BlockJumpWorkshop.TICKS;
    private static final List<String> PARTIAL = List.of(
            "slab", "stairs", "carpet", "fence", "wall", "pane", "bars", "trapdoor", "water", "lava");
    private static final String TICK = "minecraft:polished_deepslate";
    /** The brass band of the start dial and the ticks across it. */
    private static final Set<String> DIAL = Set.of("minecraft:waxed_cut_copper", TICK);
    /** What only the compass rose and the ticks use inside the band: hub, light halves, centre lines, ink. */
    private static final Set<String> ROSE = Set.of(TICK, "minecraft:waxed_copper_block",
            "minecraft:stripped_birch_wood", "minecraft:stripped_oak_wood");

    private final GreyboxMap map = BlockJumpWorkshop.build();
    private final Voxels v = map.voxels();

    @Test
    void theArenaIsNinetySixSquareAndAtLeastSixtyHigh() {
        MinigameArenaSpec arena = map.arena();
        assertEquals(96, arena.maxX() - arena.minX() + 1);
        assertEquals(96, arena.maxZ() - arena.minZ() + 1);
        assertEquals(LOW, arena.minX());
        assertEquals(LOW, arena.minZ());
        assertTrue(arena.maxY() - GROUND + 1 >= 60, "only " + (arena.maxY() - GROUND + 1) + " high");
        assertTrue(Walk.standable(v, (int) Math.floor(arena.spawnX()), (int) arena.spawnY(),
                (int) Math.floor(arena.spawnZ())));
        for (Marker m : map.markers()) {
            assertTrue(m.x() >= arena.minX() && m.x() < arena.maxX() + 1
                    && m.z() >= arena.minZ() && m.z() < arena.maxZ() + 1
                    && m.y() >= arena.minY() && m.y() <= arena.maxY(), m.toString());
        }
    }

    @Test
    void theFallPlaneIsAFullSolidFloorAcrossThePlaySquare() {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                String floor = v.get(x, GROUND - 1, z);
                assertTrue(Walk.standable(v, x, GROUND, z), "no floor at " + x + " " + z);
                assertTrue(PARTIAL.stream().noneMatch(floor::contains), floor + " at " + x + " " + z);
            }
        }
    }

    @Test
    void nothingStandsInThePlayVolumeAboveTheFloor() {
        for (int y = GROUND; y <= v.maxY(); y++) {
            for (int x = LOW; x <= HIGH; x++) {
                for (int z = LOW; z <= HIGH; z++) {
                    assertTrue(v.isAir(x, y, z), v.get(x, y, z) + " at " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void twentyFourStartSpotsStandOnTheTicksOfTheStartCircle() {
        List<Marker> spots = map.markers("spawn");
        assertEquals(TICKS, spots.size());
        assertEquals(List.of(Marker.at("center", 0.0, GROUND, 0.0)), map.markers("center"));
        for (int i = 0; i < spots.size(); i++) {
            Marker spot = spots.get(i);
            // listed clockwise from east, every 360 / 24 degrees: n players take every (24 / n)-th spot
            double angle = Math.toRadians(360.0 * i / TICKS);
            assertEquals(RADIUS * Math.cos(angle), spot.x(), 0.5 + 1e-9, "spot " + i + " is not on its angle");
            assertEquals(RADIUS * Math.sin(angle), spot.z(), 0.5 + 1e-9, "spot " + i + " is not on its angle");
            // the middle of a block, so flooring the marker names the same start block for every player
            assertEquals(0.5, spot.x() - Math.floor(spot.x()), 1e-9, "spot " + i);
            assertEquals(0.5, spot.z() - Math.floor(spot.z()), 1e-9, "spot " + i);
            assertEquals(GROUND, spot.y());
            int x = (int) Math.floor(spot.x());
            int z = (int) Math.floor(spot.z());
            assertTrue(Walk.standable(v, x, GROUND, z), "spot " + i);
            assertEquals(TICK, v.get(x, GROUND - 1, z), "spot " + i + " is not on its tick");
        }
    }

    @Test
    void everySpotFacesClockwiseAlongTheCircle() {
        for (Marker spot : map.markers("spawn")) {
            double radius = Math.hypot(spot.x(), spot.z());
            double outX = spot.x() / radius;
            double outZ = spot.z() / radius;
            double yaw = Math.toRadians(spot.yaw());
            double lookX = -Math.sin(yaw);
            double lookZ = Math.cos(yaw);
            assertEquals(0.0, lookX * outX + lookZ * outZ, 0.01, "looks in or out at " + spot);
            assertTrue(outX * lookZ - outZ * lookX > 0.99, "looks the other way round at " + spot);
        }
    }

    @Test
    void aStartAnywhereOnTheCircleIsOnTheDial() {
        // the game turns its layout by 360 / players for any party size, so any angle has to work
        for (int tenth = 0; tenth < 3600; tenth++) {
            double angle = Math.toRadians(tenth / 10.0);
            for (double radius : new double[]{RADIUS - 0.5, RADIUS, RADIUS + 0.5}) {
                int x = (int) Math.floor(radius * Math.cos(angle));
                int z = (int) Math.floor(radius * Math.sin(angle));
                String floor = v.get(x, GROUND - 1, z);
                assertTrue(DIAL.contains(floor), floor + " under the start at " + tenth / 10.0 + " degrees");
                assertTrue(Walk.standable(v, x, GROUND, z), "start at " + tenth / 10.0 + " degrees");
            }
        }
    }

    @Test
    void theDialAndItsRoseAreTheSameFromEveryQuarter() {
        // a quarter turn about the corner point (0, 0) takes the block (x, z) to (-z - 1, x)
        for (int x = -RADIUS - 3; x < RADIUS + 3; x++) {
            for (int z = -RADIUS - 3; z < RADIUS + 3; z++) {
                double r = Math.hypot(x + 0.5, z + 0.5);
                String here = v.get(x, GROUND - 1, z);
                String turned = v.get(-z - 1, GROUND - 1, x);
                if (r >= RADIUS - 2.5 && r <= RADIUS + 2.5) {
                    assertEquals(here, turned, "band at " + x + " " + z);
                } else if (r < RADIUS - 2.5) {
                    // inside the band the rose lies on the boards, which run one way only
                    assertEquals(rosePart(here), rosePart(turned), "rose at " + x + " " + z);
                }
            }
        }
    }

    @Test
    void everySideHasABackdropOfItsOwnAndTheLampTowersOverTheirCorner() {
        // the top of the scenery behind each of the 96 columns along a side; the corners count for no side
        Map<Facing, int[]> tops = new EnumMap<>(Facing.class);
        for (Facing side : Facing.values()) {
            int[] top = new int[HIGH - LOW + 1];
            Arrays.fill(top, -1);
            tops.put(side, top);
        }
        int[] lamp = {-1};
        v.forEach((x, y, z, state) -> {
            if (y < GROUND) {
                return;
            }
            int height = y - GROUND;
            boolean alongX = x >= LOW && x <= HIGH;
            boolean alongZ = z >= LOW && z <= HIGH;
            if (alongX && z < LOW) {
                raise(tops.get(Facing.NORTH), x - LOW, height);
            } else if (alongX && z > HIGH) {
                raise(tops.get(Facing.SOUTH), x - LOW, height);
            } else if (alongZ && x < LOW) {
                raise(tops.get(Facing.WEST), z - LOW, height);
            } else if (alongZ && x > HIGH) {
                raise(tops.get(Facing.EAST), z - LOW, height);
            } else if (x > HIGH && z < LOW) {
                lamp[0] = Math.max(lamp[0], height);
            }
        });
        for (Map.Entry<Facing, int[]> side : tops.entrySet()) {
            int[] top = side.getValue();
            // over eye height of a player on the early, low jumps for two thirds of the side
            long screened = Arrays.stream(top).filter(height -> height >= 12).count();
            assertTrue(screened >= 64, side.getKey() + ": only " + screened + " of 96 columns screened");
            // and one piece that still shows from the top of the volume
            int tallest = Arrays.stream(top).max().orElse(-1);
            assertTrue(tallest >= 30, side.getKey() + ": tallest piece " + tallest);
        }
        assertTrue(lamp[0] >= 55, "the lamp reaches " + lamp[0]);
    }

    @Test
    void theLeavesNeverDecay() {
        v.forEach((x, y, z, state) -> assertFalse(state.contains("leaves") && !state.contains("persistent=true"),
                state + " at " + x + " " + y + " " + z));
    }

    @Test
    void noSceneryUsesTheBlocksTheChainsAreMadeOf() {
        // personal concrete, the faded stained glass behind it and the gold finish platform
        v.forEach((x, y, z, state) -> assertFalse(state.contains("_concrete") || state.contains("stained_glass")
                || state.contains("gold_block"), state + " at " + x + " " + y + " " + z));
    }

    @Test
    void theTemplateStaysCheapToClone() {
        assertTrue(v.count() < 150_000, v.count() + " blocks");
    }

    private static void raise(int[] top, int column, int height) {
        top[column] = Math.max(top[column], height);
    }

    /** The block if only the rose and the ticks use it, else "boards"; dark oak is also the seam of the boards. */
    private static String rosePart(String floor) {
        return ROSE.contains(floor) ? floor : "boards";
    }
}
