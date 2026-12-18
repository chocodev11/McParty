package dev.epicc.minigame.chairs;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.ChairHall;
import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChairsLayoutTest {

    private static ArenaMap with(ArenaMap map, List<Marker> markers) {
        return new ArenaMap(map.id(), map.setupWorld(), map.arena(), markers);
    }

    @Test
    void theDemoHallFitsTheGame() {
        ChairsLayout layout = ChairsLayout.parse(ArenaMap.of(ChairHall.build())).orElseThrow();

        assertEquals(16, layout.seats().size());
        assertTrue(layout.spawns().size() >= 12, "a spawn for every player of a full party");
        assertEquals(Double.NEGATIVE_INFINITY, layout.fallY());
    }

    @Test
    void aMapNeedsTwoSeats() {
        ArenaMap map = ArenaMap.of(ChairHall.build());
        assertTrue(ChairsLayout.parse(with(map, List.of(map.markers("seat").getFirst()))).isEmpty());
        assertTrue(ChairsLayout.parse(with(map, List.of())).isEmpty());
    }

    @Test
    void spawnsAndFallAreOptional() {
        ArenaMap map = ArenaMap.of(ChairHall.build());
        ArenaMap bare = with(map, map.markers("seat"));
        ChairsLayout layout = ChairsLayout.parse(bare).orElseThrow();
        assertTrue(layout.spawns().isEmpty());
        assertEquals(Double.NEGATIVE_INFINITY, layout.fallY());

        List<Marker> withFall = new ArrayList<>(map.markers("seat"));
        withFall.add(Marker.at("fall", 0, 58, 0));
        assertEquals(58.0, ChairsLayout.parse(with(map, withFall)).orElseThrow().fallY());
    }

    @Test
    void twoFallHeightsAreAnAmbiguousMap() {
        ArenaMap map = ArenaMap.of(ChairHall.build());
        List<Marker> twice = new ArrayList<>(map.markers("seat"));
        twice.add(Marker.at("fall", 0, 58, 0));
        twice.add(Marker.at("fall", 0, 50, 0));
        assertTrue(ChairsLayout.parse(with(map, twice)).isEmpty());
    }
}
