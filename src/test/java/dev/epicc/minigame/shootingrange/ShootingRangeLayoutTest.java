package dev.epicc.minigame.shootingrange;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.ShootingRangeFarm;
import dev.epicc.minigame.greybox.Voxels;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Band;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Rail;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ShootingRangeLayoutTest {

    private static final GreyboxMap FARM = ShootingRangeFarm.build();
    private static final ShootingRangeLayout LAYOUT = ShootingRangeLayout.parse(ArenaMap.of(FARM)).orElseThrow();

    @Test
    void theDemoFarmFitsTheGame() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(8, LAYOUT.pens().size());
        assertEquals(4, LAYOUT.goldens().size());
        assertEquals(4, LAYOUT.pickups().size());
        Map<Band, Long> bands = LAYOUT.rails().stream().collect(Collectors.groupingBy(Rail::band, Collectors.counting()));
        assertEquals(Map.of(Band.SWIM, 4L, Band.WALK, 6L, Band.FLY, 6L), bands);
    }

    @Test
    void theDeckHoldsTheMarksAndPadsButNotTheField() {
        List<Marker> standing = new ArrayList<>(LAYOUT.spawns());
        standing.addAll(LAYOUT.pickups());
        for (Marker marker : standing) {
            assertTrue(LAYOUT.deck().contains(marker.x(), marker.y(), marker.z()), marker + " on the deck");
        }
        Marker pen = LAYOUT.pens().getFirst();
        assertTrue(!LAYOUT.deck().contains(pen.x(), pen.y(), pen.z()), "pens are off the deck");
        Marker mark = LAYOUT.spawns().getFirst();
        assertTrue(!LAYOUT.deck().contains(mark.x(), mark.y() - 3.0, mark.z()), "the field below is off the deck");
    }

    /** Animals placed anywhere within their spread of a pen spot, widest body included, stand inside the fence. */
    @Test
    void penSpotsLeaveRoomForTheSpread() {
        Voxels voxels = FARM.voxels();
        double reach = ShootingRangeMinigame.PEN_SPREAD + 0.45;
        for (Marker pen : LAYOUT.pens()) {
            for (double dx = -reach; dx <= reach; dx += reach / 4) {
                for (double dz = -reach; dz <= reach; dz += reach / 4) {
                    int x = floor(pen.x() + dx);
                    int y = floor(pen.y());
                    int z = floor(pen.z() + dz);
                    assertTrue(voxels.isAir(x, y, z) && voxels.isAir(x, y + 1, z), "room at " + pen);
                    assertTrue(!voxels.isAir(x, y - 1, z), "floor under " + pen);
                }
            }
        }
    }

    /** Riders pass only through air or water, so none of them shows half inside a wall or a tree. */
    @Test
    void railsAndGoldenRunsAreClear() {
        Voxels voxels = FARM.voxels();
        List<Rail> paths = new ArrayList<>(LAYOUT.rails());
        for (Marker golden : LAYOUT.goldens()) {
            // the default half length of a run; the marker's yaw is the run's direction
            double yaw = Math.toRadians(golden.yaw());
            double dx = -Math.sin(yaw) * 5.0;
            double dz = Math.cos(yaw) * 5.0;
            paths.add(new Rail(new Marker("a", golden.x() - dx, golden.y(), golden.z() - dz, 0.0f),
                    new Marker("b", golden.x() + dx, golden.y(), golden.z() + dz, 0.0f), Band.WALK));
        }
        for (Rail rail : paths) {
            for (double p = 0.0; p <= 1.0; p += 0.05) {
                double x = rail.start().x() + (rail.end().x() - rail.start().x()) * p;
                double y = rail.start().y() + (rail.end().y() - rail.start().y()) * p;
                double z = rail.start().z() + (rail.end().z() - rail.start().z()) * p;
                // walkers are two blocks tall
                for (int dy = 0; dy <= (rail.band() == Band.WALK ? 1 : 0); dy++) {
                    String block = voxels.get(floor(x), floor(y) + dy, floor(z));
                    assertTrue(voxels.isAir(floor(x), floor(y) + dy, floor(z)) || block.endsWith(":water"),
                            rail + " runs into " + block + " at " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void unpairedRailsDoNotFit() {
        ArenaMap map = ArenaMap.of(FARM);
        List<Marker> markers = new ArrayList<>(map.markers());
        markers.remove(map.markers("rail_end").getFirst());
        assertTrue(ShootingRangeLayout.parse(new ArenaMap(map.id(), map.setupWorld(), map.arena(), markers)).isEmpty());
    }

    @Test
    void rollsStayInTheirBand() {
        SplittableRandom random = new SplittableRandom(7);
        Map<TargetKind, Band> homes = Map.of(TargetKind.CHICKEN, Band.PEN, TargetKind.COW, Band.PEN,
                TargetKind.ZOMBIE, Band.WALK, TargetKind.AXOLOTL, Band.SWIM, TargetKind.PARROT, Band.FLY);
        for (Band band : Band.values()) {
            for (int i = 0; i < 200; i++) {
                TargetKind kind = TargetKind.roll(band, 0, random);
                assertTrue(kind != TargetKind.VILLAGER && kind != TargetKind.GOLDEN_ZOMBIE);
                assertTrue(!homes.containsKey(kind) || homes.get(kind) == band, kind + " in " + band);
            }
        }
        Function<Band, TargetKind> alwaysPenalty = band -> TargetKind.roll(band, 100, random);
        assertEquals(TargetKind.VILLAGER, alwaysPenalty.apply(Band.PEN));
        assertEquals(TargetKind.VILLAGER, alwaysPenalty.apply(Band.WALK));
        assertTrue(alwaysPenalty.apply(Band.SWIM) != TargetKind.VILLAGER);
        assertTrue(alwaysPenalty.apply(Band.FLY) != TargetKind.VILLAGER);
    }

    @Test
    void rapidFireFillsTheBowInHalfTheTime() {
        assertEquals(1.0f, ShootingRangeMinigame.rapidForce(1.0f), 1e-6f);
        // half a draw is t = 0.5, vanilla force (0.25 + 1) / 3
        assertEquals(1.0f, ShootingRangeMinigame.rapidForce(1.25f / 3.0f), 1e-6f);
        // a quarter draw becomes a half draw
        assertEquals(1.25f / 3.0f, ShootingRangeMinigame.rapidForce((0.0625f + 0.5f) / 3.0f), 1e-6f);
        for (float force = 0.05f; force < 1.0f; force += 0.05f) {
            assertTrue(ShootingRangeMinigame.rapidForce(force) >= force);
        }
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
