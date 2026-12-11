package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CheckpointGate;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.WardenAncientCity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WardenLayoutTest {

    private static final GreyboxMap CITY = WardenAncientCity.build();
    private static final WardenLayout LAYOUT = WardenLayout.parse(ArenaMap.of(CITY)).orElseThrow();

    @Test
    void theDemoCityFitsTheGame() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(6, LAYOUT.gates().size());
        assertEquals(3, LAYOUT.lairs().size());
        assertEquals(11, LAYOUT.shriekers().size());
        assertTrue(LAYOUT.coins().size() >= 12);
        assertTrue(LAYOUT.fallY() > CITY.arena().minY() + 1, "a fall is noticed before the arena wall stops it");
        for (Marker shrieker : LAYOUT.shriekers()) {
            String block = CITY.voxels().get((int) Math.floor(shrieker.x()), (int) shrieker.y(),
                    (int) Math.floor(shrieker.z()));
            assertTrue(block.startsWith("minecraft:sculk_shrieker"), block);
        }
    }

    /** Along the racing line every gate is passed exactly once, in order. */
    @Test
    void theRacingLinePassesEveryGateInOrder() {
        List<Marker> route = new ArrayList<>(ArenaMap.of(CITY).markers("route"));
        Marker finish = LAYOUT.poses().getLast();
        route.add(new Marker("route", finish.x(), finish.y(), finish.z() + 2, 0.0f));
        int next = 0;
        for (int i = 1; i < route.size(); i++) {
            Marker from = route.get(i - 1);
            Marker to = route.get(i);
            for (int g = 0; g < LAYOUT.gates().size(); g++) {
                CheckpointGate gate = LAYOUT.gates().get(g);
                if (gate.crossed(from.x(), from.y(), from.z(), to.x(), to.y(), to.z())) {
                    assertEquals(next, g);
                    next++;
                }
            }
        }
        assertEquals(LAYOUT.gates().size(), next);
    }

    @Test
    void wardensSleepAwayFromTheStart() {
        for (WardenLayout.Lair lair : LAYOUT.lairs()) {
            assertEquals(4, lair.patrol().size());
            for (Marker spawn : LAYOUT.spawns()) {
                assertFalse(Math.abs(spawn.z() - lair.spawn().z()) < 32, "a Warden hears the start");
            }
        }
    }
}
