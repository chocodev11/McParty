package dev.epicc.minigame.kingofthehill;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.SummitRuins;
import dev.epicc.minigame.kingofthehill.HillLayout.Checkpoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HillLayoutTest {

    private static final GreyboxMap RUINS = SummitRuins.build();
    private static final HillLayout LAYOUT = HillLayout.parse(ArenaMap.of(RUINS)).orElseThrow();

    @Test
    void theDemoRuinsFitTheGame() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(17, LAYOUT.corridors().size());
        assertEquals(List.of(1, 1, 2, 3, 4), LAYOUT.checkpoints().stream().map(Checkpoint::stage).toList(),
                "both gates are the first stage");
        assertTrue(LAYOUT.fallY() > RUINS.arena().minY() + 1, "a fall is noticed before the arena wall stops it");
        for (Marker spawn : LAYOUT.spawns()) {
            String floor = RUINS.voxels().get((int) Math.floor(spawn.x()), (int) spawn.y() - 1,
                    (int) Math.floor(spawn.z()));
            assertTrue(floor.endsWith("_wool"), "the launch gives the player a colour: " + floor);
        }
    }

    @Test
    void everyPoseIsItsOwnCheckpointAndNoneOfTheOthers() {
        for (Checkpoint standing : LAYOUT.checkpoints()) {
            Marker pose = standing.pose();
            for (Checkpoint other : LAYOUT.checkpoints()) {
                assertEquals(other == standing, other.reached(pose.x(), pose.y(), pose.z()));
            }
            assertFalse(LAYOUT.onSummit(pose.x(), pose.y(), pose.z()));
        }
    }

    @Test
    void launchCorridorsArePrivateAndTheClimbIsShared() {
        HillLayout.Box mine = LAYOUT.corridors().getFirst();
        assertTrue(LAYOUT.buildable(0, mine.minX(), mine.minY(), mine.minZ()));
        assertFalse(LAYOUT.buildable(1, mine.minX(), mine.minY(), mine.minZ()));
        HillLayout.Box shared = LAYOUT.corridors().getLast();
        for (int launch = 0; launch < 12; launch++) {
            assertTrue(LAYOUT.buildable(launch, shared.maxX(), shared.maxY(), shared.maxZ()));
            assertFalse(LAYOUT.buildable(launch, shared.maxX() + 1, shared.maxY(), shared.maxZ()));
        }
    }

    @Test
    void nobodyCanBuildOnTheHill() {
        Marker hill = LAYOUT.hill();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    for (int launch = 0; launch < 12; launch++) {
                        assertFalse(LAYOUT.buildable(launch, (int) Math.floor(hill.x()) + dx, (int) hill.y() + dy,
                                (int) Math.floor(hill.z()) + dz));
                    }
                }
            }
        }
        assertTrue(LAYOUT.onHill(hill.x() + 2.4, hill.y(), hill.z() - 2.4));
        assertFalse(LAYOUT.onHill(hill.x() + 2.6, hill.y(), hill.z()));
        assertTrue(LAYOUT.onSummit(hill.x() + 7, hill.y() - 2, hill.z()));
    }
}
