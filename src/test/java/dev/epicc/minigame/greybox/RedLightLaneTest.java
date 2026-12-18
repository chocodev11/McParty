package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.speedrace.SpeedRaceLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedLightLaneTest {

    private static final int GROUND = RedLightLane.GROUND;
    private static final double EYE = 1.62;

    private final GreyboxMap map = RedLightLane.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    private final SpeedRaceLayout layout = SpeedRaceLayout.parse(ArenaMap.of(map)).orElseThrow();
    private final Set<Long> reach = Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ()), 3);

    @Test
    void theMarkersAreThoseOfASpeedRaceWithNothingToJumpOrCollect() {
        assertEquals(12, layout.spawns().size());
        assertEquals(3, layout.poses().size());
        assertEquals(3, layout.gates().size());
        assertEquals(3, layout.kill().size());
        assertTrue(layout.barrier().isEmpty() && layout.coins().isEmpty() && layout.fans().isEmpty()
                && layout.trampolines().isEmpty() && layout.boosts().isEmpty());
        assertEquals("red_light", map.id());
        assertEquals("red_light_arena", map.template());
    }

    @Test
    void theRoadIsSixteenWideAndNinetyLongWithAYellowKerbEitherSide() {
        assertEquals(16, RedLightLane.RIGHT - RedLightLane.LEFT + 1);
        assertEquals(90, RedLightLane.FINISH - RedLightLane.START);
        for (int z = RedLightLane.START; z <= RedLightLane.FINISH; z++) {
            for (int x = RedLightLane.LEFT; x <= RedLightLane.RIGHT; x++) {
                assertFalse(Walk.passable(v, x, GROUND - 1, z), "floor at " + x + " " + z);
            }
            for (int x : new int[]{RedLightLane.KERB_WEST, RedLightLane.KERB_EAST}) {
                assertTrue(v.get(x, GROUND - 1, z).contains("yellow"), "kerb at " + x + " " + z);
            }
        }
        assertEquals(RedLightLane.CHECKPOINTS[0], cell(layout.poses().get(0).z()));
        assertEquals(RedLightLane.CHECKPOINTS[1], cell(layout.poses().get(1).z()));
        assertEquals(RedLightLane.FINISH, cell(layout.poses().get(2).z()));
    }

    @Test
    void twelveRacersWaitInTwoRowsOfSixBehindTheStartLineFacingTheRoad() {
        assertEquals(12, layout.spawns().stream().map(spawn -> spawn.x() + "," + spawn.z()).distinct().count());
        for (Marker spawn : layout.spawns()) {
            assertEquals(0.0f, spawn.yaw());
            assertTrue(spawn.z() < RedLightLane.START - 1, "behind the line");
            assertTrue(standable(spawn), "on the floor");
            assertTrue(inside(spawn));
        }
        assertEquals(2, layout.spawns().stream().map(Marker::z).distinct().count());
        assertEquals(6, layout.spawns().stream().map(Marker::x).distinct().count());
        assertTrue(standable(arena.spawnX(), arena.spawnY(), arena.spawnZ()));
    }

    @Test
    void everyPoseStandsOnItsOwnPlaneAcrossTheWholeRoad() {
        List<Marker> poses = layout.poses();
        for (int i = 0; i < poses.size(); i++) {
            Marker pose = poses.get(i);
            assertTrue(standable(pose), "pose " + i);
            assertTrue(layout.gates().get(i).crossed(pose.x(), pose.y(), pose.z() - 1, pose.x(), pose.y(), pose.z() + 1)
                    || layout.gates().get(i).crossed(pose.x(), pose.y(), pose.z() - 0.5, pose.x(), pose.y(), pose.z() + 0.5));
            for (double x = RedLightLane.KERB_WEST + 0.5; x <= RedLightLane.KERB_EAST + 0.5; x += 1.0) {
                assertTrue(layout.gates().get(i).crossed(x, GROUND + 3, pose.z() - 1, x, GROUND + 3, pose.z() + 1),
                        "gap in plane " + i + " at x " + x);
            }
            assertFalse(layout.gates().get(i).crossed(pose.x(), pose.y(), pose.z(), pose.x(), pose.y(), pose.z() + 1),
                    "respawning does not pass it again");
            assertTrue(layout.kill().get(i) > arena.minY() && layout.kill().get(i) < GROUND - 1,
                    "a fall height above the floor of the box and under the road");
        }
    }

    @Test
    void everyPlaceRacersCanReachIsInsideTheBoxAndTheFinishIsReachableOnFoot() {
        for (long key : reach) {
            int x = (short) (key >> 32);
            int y = (short) (key >> 16);
            int z = (short) key;
            assertTrue(x >= arena.minX() && x <= arena.maxX() && z >= arena.minZ() && z <= arena.maxZ()
                    && y >= arena.minY() && y <= arena.maxY(), "reach out of the box at " + x + " " + y + " " + z);
            assertTrue(y <= GROUND + 1, "no climbing the scenery: " + y);
        }
        Set<Long> onFoot = Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ()));
        for (Marker pose : layout.poses()) {
            assertTrue(onFoot.contains(Walk.key(cell(pose.x()), GROUND, cell(pose.z()))), "pose out of reach " + pose);
        }
        assertTrue(arena.maxY() >= GROUND + 1 + 4, "air above the barriers");
        assertTrue(onFoot.size() > 16 * 90 * 0.8, "most of the road is walkable: " + onFoot.size());
    }

    /** Every row leaves two gaps of at least three, so low barriers cost a hop and tall ones a detour, never a wall. */
    @Test
    void everyRowOfBarriersLeavesTwoWayPastOfThreeOrMore() {
        for (int[] row : RedLightLane.ROWS) {
            for (int z : new int[]{row[0], row[0] + 1}) {
                int wide = 0;
                int run = 0;
                for (int x = RedLightLane.LEFT; x <= RedLightLane.RIGHT + 1; x++) {
                    if (x <= RedLightLane.RIGHT && Walk.passable(v, x, GROUND, z) && Walk.passable(v, x, GROUND + 1, z)) {
                        run++;
                        continue;
                    }
                    if (run >= 3) {
                        wide++;
                    }
                    run = 0;
                }
                assertTrue(wide >= 2, "row " + row[0] + " at z " + z + " has " + wide + " wide gaps");
            }
            assertTrue(row[1] == 1 || row[1] == 2);
        }
        assertEquals(6, RedLightLane.ROWS.length);
    }

    @Test
    void thereIsHeadroomUnderEveryGantryAndBanner() {
        int[] gantries = {RedLightLane.START, RedLightLane.CHECKPOINTS[0], RedLightLane.CHECKPOINTS[1], RedLightLane.FINISH};
        for (int z : gantries) {
            for (int dz = 0; dz < 2; dz++) {
                for (int x = RedLightLane.LEFT; x <= RedLightLane.RIGHT; x++) {
                    for (int y = GROUND; y <= GROUND + 5; y++) {
                        assertTrue(Walk.passable(v, x, y, z + dz), "blocked at " + x + " " + y + " " + (z + dz));
                    }
                }
            }
        }
    }

    @Test
    void theLightsAreOneLensOnTheTowerAndALightBarOnEachCheckpointGantry() {
        List<Marker> lights = map.markers("light");
        int lens = 0;
        int bars = 0;
        for (Marker light : lights) {
            assertEquals("minecraft:lime_concrete", v.get(cell(light.x()), cell(light.y()), cell(light.z())));
            if (cell(light.z()) == RedLightLane.LENS_Z) {
                lens++;
            } else {
                bars++;
                assertTrue(cell(light.z()) == RedLightLane.CHECKPOINTS[0] - 1 || cell(light.z()) == RedLightLane.CHECKPOINTS[1] - 1);
            }
        }
        assertTrue(lens > 60, "lens " + lens);
        assertEquals(48, bars);
        assertEquals(lights.size(), lights.stream().map(light -> light.x() + "," + light.y() + "," + light.z()).distinct().count());
    }

    /** The lens is what everyone watches: from the grid and along the road a third of it at least must be in view. */
    @Test
    void theLensCanBeSeenFromTheGridAndFromAlongTheRoad() {
        List<double[]> eyes = new ArrayList<>();
        for (Marker spawn : layout.spawns()) {
            eyes.add(new double[]{spawn.x(), GROUND + EYE, spawn.z()});
        }
        for (int z : new int[]{5, 15, 25, 45, 56, 70}) {
            for (double x : new double[]{-6.5, 0.5, 6.5}) {
                eyes.add(new double[]{x, GROUND + EYE, z + 0.5});
            }
        }
        for (double[] eye : eyes) {
            int visible = 0;
            int samples = 0;
            for (double dx = -3; dx <= 3; dx += 1.5) {
                for (double dy = -4; dy <= 4; dy += 1.0) {
                    if (Math.hypot(dx, dy) > 4.5) {
                        continue;
                    }
                    samples++;
                    if (clear(eye, new double[]{dx, RedLightLane.LENS_Y + dy, RedLightLane.LENS_Z})) {
                        visible++;
                    }
                }
            }
            assertTrue(visible >= samples / 3, "only " + visible + " of " + samples + " points of the lens in view from "
                    + eye[0] + " " + eye[2]);
        }
    }

    /** Straight line through the voxels, stopping just short of the target. */
    private boolean clear(double[] from, double[] to) {
        double length = Math.sqrt(Math.pow(to[0] - from[0], 2) + Math.pow(to[1] - from[1], 2) + Math.pow(to[2] - from[2], 2));
        int steps = (int) (length / 0.1);
        for (int i = 1; i < steps - 3; i++) {
            double t = (double) i / steps;
            int x = (int) Math.floor(from[0] + (to[0] - from[0]) * t);
            int y = (int) Math.floor(from[1] + (to[1] - from[1]) * t);
            int z = (int) Math.floor(from[2] + (to[2] - from[2]) * t);
            if (!Walk.passable(v, x, y, z) && !v.get(x, y, z).contains("glass")) {
                return false;
            }
        }
        return true;
    }

    private boolean standable(Marker marker) {
        return standable(marker.x(), marker.y(), marker.z());
    }

    private boolean standable(double x, double y, double z) {
        return Walk.standable(v, cell(x), cell(y), cell(z));
    }

    private boolean inside(Marker marker) {
        return cell(marker.x()) >= arena.minX() && cell(marker.x()) <= arena.maxX()
                && cell(marker.z()) >= arena.minZ() && cell(marker.z()) <= arena.maxZ();
    }

    private static int cell(double at) {
        return (int) Math.floor(at);
    }
}
