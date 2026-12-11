package dev.epicc.minigame.speedrace;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.TrackProgress;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.SpeedRaceCanyon;
import dev.epicc.minigame.speedrace.SpeedRaceLayout.Fan;
import dev.epicc.minigame.speedrace.SpeedRaceLayout.Pad;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SpeedRaceLayoutTest {

    private static final ArenaMap CANYON = ArenaMap.of(SpeedRaceCanyon.build());
    private static final SpeedRaceLayout LAYOUT = SpeedRaceLayout.parse(CANYON).orElseThrow();

    @Test
    void theDemoCanyonFitsTheGame() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(11, LAYOUT.poses().size());
        assertEquals(11, LAYOUT.gates().size());
        assertEquals(3, LAYOUT.trampolines().size());
        assertEquals(3, LAYOUT.boosts().size());
        assertEquals(1, LAYOUT.fans().size());
        assertTrue(LAYOUT.coins().size() >= 25 && LAYOUT.coins().size() <= 40);
        assertEquals(27, LAYOUT.barrier().size());
    }

    /** The respawn pose lies on its own plane, so running on from it can only count the next one. */
    @Test
    void everyPoseIsCrossedForwardOnceAndOnlyOnItsOwnPlane() {
        for (int i = 0; i < LAYOUT.poses().size(); i++) {
            Marker pose = LAYOUT.poses().get(i);
            double yaw = Math.toRadians(pose.yaw());
            double dx = -Math.sin(yaw);
            double dz = Math.cos(yaw);
            for (int gate = 0; gate < LAYOUT.gates().size(); gate++) {
                assertEquals(gate == i, LAYOUT.gates().get(gate).crossed(pose.x() - dx, pose.y(), pose.z() - dz,
                        pose.x() + dx, pose.y(), pose.z() + dz), "pose " + i + " through plane " + gate);
            }
            assertFalse(LAYOUT.gates().get(i).crossed(pose.x(), pose.y(), pose.z(), pose.x() + dx, pose.y(),
                    pose.z() + dz), "respawning does not pass it again");
        }
    }

    @Test
    void noPoseIsBelowTheFallHeightThatAppliesThere() {
        for (Marker spawn : LAYOUT.spawns()) {
            assertTrue(spawn.y() > LAYOUT.kill().getFirst());
        }
        for (int i = 0; i < LAYOUT.poses().size() - 1; i++) {
            assertTrue(LAYOUT.poses().get(i).y() > LAYOUT.kill().get(i + 1), "pose " + i);
        }
    }

    @Test
    void smallPartiesStartInTheMiddleOfTheFrontRow() {
        List<Marker> front = LAYOUT.spawns().subList(0, 6);
        assertTrue(front.stream().allMatch(spawn -> spawn.z() == front.getFirst().z()), "front row first");
        assertTrue(Math.abs(front.get(0).x() - LAYOUT.poses().getFirst().x()) <= 1.0);
        assertTrue(Math.abs(front.get(1).x() - LAYOUT.poses().getFirst().x()) <= 1.0);
    }

    @Test
    void padsPushAlongTheTrackFromAnywhereOnThem() {
        for (Pad pad : LAYOUT.trampolines()) {
            assertEquals(1.0, pad.dirZ(), 1e-9);
            assertTrue(pad.contains(pad.x() + 1.4, pad.y(), pad.z() - 2.4, 0.1));
            assertFalse(pad.contains(pad.x(), pad.y(), pad.z() - 3.0, 0.1), "not before the cap");
            assertFalse(pad.contains(pad.x(), pad.y() + 0.5, pad.z(), 0.1), "not in the air over it");
        }
        Fan fan = LAYOUT.fans().getFirst();
        assertTrue(fan.contains(fan.x(), fan.bottom(), fan.z()));
        assertFalse(fan.contains(fan.x(), fan.top(), fan.z()));
    }

    @Test
    void theTrackIsMeasuredFromTheStart() {
        TrackProgress progress = new TrackProgress(LAYOUT.poses());
        Marker start = LAYOUT.spawns().getFirst();
        double length = progress.remaining(0, start.x(), start.y(), start.z());
        assertTrue(length > 280 && length < 450, "length " + length);
    }

    @Test
    void aTrackWithAMissingPlaneCornerDoesNotFit() {
        List<Marker> markers = new ArrayList<>(CANYON.markers());
        markers.remove(CANYON.markers("plane").getLast());
        assertTrue(SpeedRaceLayout.parse(new ArenaMap(CANYON.id(), CANYON.setupWorld(), CANYON.arena(), markers)).isEmpty());
    }
}
