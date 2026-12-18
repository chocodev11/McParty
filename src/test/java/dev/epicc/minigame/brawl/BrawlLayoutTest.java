package dev.epicc.minigame.brawl;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.BrawlPit;
import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BrawlLayoutTest {

    private final ArenaMap map = ArenaMap.of(BrawlPit.build());

    private ArenaMap with(List<Marker> markers) {
        return new ArenaMap(map.id(), map.setupWorld(), map.arena(), markers);
    }

    private List<Marker> spawns(int count) {
        return map.markers("spawn").subList(0, count);
    }

    @Test
    void theDemoPitFitsTheGame() {
        BrawlLayout layout = BrawlLayout.parse(map).orElseThrow();
        assertEquals(8, layout.spawns().size());
        assertTrue(layout.pit().isPresent());
        assertEquals(Double.NEGATIVE_INFINITY, layout.fallY());
    }

    @Test
    void fewerThanFourSpawnsDoNotFit() {
        assertTrue(BrawlLayout.parse(with(spawns(3))).isEmpty());
        assertTrue(BrawlLayout.parse(with(spawns(4))).isPresent());
    }

    @Test
    void thePitIsOptionalButNotTwice() {
        List<Marker> markers = new ArrayList<>(spawns(4));
        assertTrue(BrawlLayout.parse(with(markers)).orElseThrow().pit().isEmpty());
        markers.add(Marker.at("pit", 0.5, 62, 0.5));
        markers.add(Marker.at("pit", 8.5, 62, 0.5));
        assertTrue(BrawlLayout.parse(with(markers)).isEmpty());
    }

    @Test
    void aFallMarkerSetsTheDeathHeightAndOnlyOneIsAllowed() {
        List<Marker> markers = new ArrayList<>(spawns(4));
        markers.add(Marker.at("fall", 0.5, 40, 0.5));
        assertEquals(40.0, BrawlLayout.parse(with(markers)).orElseThrow().fallY());
        markers.add(Marker.at("fall", 2.5, 38, 0.5));
        assertTrue(BrawlLayout.parse(with(markers)).isEmpty());
    }

    @Test
    void theRadiusAroundThePitMarkerDecidesWhoIsInIt() {
        BrawlLayout layout = BrawlLayout.parse(map).orElseThrow();
        Marker pit = layout.pit().orElseThrow();
        assertTrue(layout.inPit(pit.x() + 4.0, pit.z(), 4.5));
        assertFalse(layout.inPit(pit.x() + 5.0, pit.z(), 4.5));
        assertFalse(new BrawlLayout(layout.spawns(), java.util.Optional.empty(), 0).inPit(0, 0, 100));
    }
}
