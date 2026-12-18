package dev.epicc.minigame.sumo;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.SumoRing;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SumoLayoutTest {

    private static final ArenaMap DEMO = ArenaMap.of(SumoRing.build());

    /** The demo map with the markers of {@code kind} replaced by {@code replacements}. */
    private static ArenaMap with(String kind, Marker... replacements) {
        List<Marker> markers = new ArrayList<>(DEMO.markers().stream().filter(m -> !m.kind().equals(kind)).toList());
        markers.addAll(List.of(replacements));
        return new ArenaMap(DEMO.id(), DEMO.setupWorld(), DEMO.arena(), markers);
    }

    @Test
    void theDemoRingFitsTheGame() {
        SumoLayout layout = SumoLayout.parse(DEMO).orElseThrow();

        assertEquals(0.5, layout.center().x());
        assertEquals(11.5, layout.edgeRadius(), 1.0E-9);
        // one block under the underside of a floor two layers thick
        assertEquals(layout.center().y() - 3.0, layout.fallY());
        assertEquals(12, layout.spawns().size());
    }

    @Test
    void theSpawnsAreOptional() {
        Optional<SumoLayout> layout = SumoLayout.parse(with("spawn"));
        assertTrue(layout.orElseThrow().spawns().isEmpty());
    }

    @Test
    void aMapWithoutOneCentreEdgeAndFallDoesNotFit() {
        Marker center = DEMO.markers("center").getFirst();
        Marker edge = DEMO.markers("edge").getFirst();
        Marker fall = DEMO.markers("fall").getFirst();
        assertTrue(SumoLayout.parse(with("center")).isEmpty());
        assertTrue(SumoLayout.parse(with("edge")).isEmpty());
        assertTrue(SumoLayout.parse(with("fall")).isEmpty());
        assertTrue(SumoLayout.parse(with("center", center, center)).isEmpty());
        assertTrue(SumoLayout.parse(with("edge", edge, edge)).isEmpty());
        assertTrue(SumoLayout.parse(with("fall", fall, fall)).isEmpty());
    }

    @Test
    void aFallHeightThatEndsEveryoneAtOnceOrNeverDoesNotFit() {
        Marker center = DEMO.markers("center").getFirst();
        assertTrue(SumoLayout.parse(with("fall", Marker.at("fall", 0.5, center.y(), 0.5))).isEmpty());
        assertTrue(SumoLayout.parse(with("fall", Marker.at("fall", 0.5, center.y() + 2, 0.5))).isEmpty());
        // the arena clamp holds a player up at its lowest block, so a fall height under it could never be reached
        double bottom = DEMO.arena().minY();
        assertTrue(SumoLayout.parse(with("fall", Marker.at("fall", 0.5, bottom, 0.5))).isEmpty());
        assertTrue(SumoLayout.parse(with("fall", Marker.at("fall", 0.5, bottom + 1, 0.5))).isPresent());
    }

    @Test
    void anEdgeTooCloseToTheCentreDoesNotFit() {
        Marker center = DEMO.markers("center").getFirst();
        assertTrue(SumoLayout.parse(with("edge", Marker.at("edge", center.x() + 2.9, center.y(), center.z()))).isEmpty());
        SumoLayout layout = SumoLayout.parse(with("edge", Marker.at("edge", center.x(), center.y(), center.z() - 7.0)))
                .orElseThrow();
        assertEquals(7.0, layout.edgeRadius(), 1.0E-9);
    }

    @Test
    void spawnsAreFilteredByTheRadiusOfTheFloor() {
        SumoLayout layout = SumoLayout.parse(DEMO).orElseThrow();
        // the twelve demo spawns stand 8 from the middle, give or take the block they were rounded to
        assertEquals(12, layout.spawnsWithin(8.7).size());
        assertEquals(0, layout.spawnsWithin(7.0).size());
        assertEquals(layout.spawns().getFirst(), layout.spawnsWithin(9.0).getFirst(), "marker order is kept");
        assertEquals(0.0, layout.distanceSquared(0.5, 0.5));
        assertEquals(25.0, layout.distanceSquared(3.5, -3.5));
    }
}
