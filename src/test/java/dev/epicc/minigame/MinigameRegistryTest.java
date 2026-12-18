package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MinigameRegistryTest {

    private static DummyMinigame dummy(String id) {
        return new DummyMinigame(id, id, 5, List.of(10));
    }

    @Test
    void realGamesAreAlwaysPickedOverDummies() {
        MinigameRegistry registry = new MinigameRegistry(dummy("first"));
        registry.register(dummy("second"));
        registry.register(new Minigame() {
            @Override public String id() { return "real"; }
            @Override public MinigameSession createSession() {
                return new MinigameSession() {
                    @Override public void start(MinigameContext context, Consumer<MinigameResult> done) {}
                    @Override public void cancel() {}
                };
            }
        });

        for (int i = 0; i < 50; i++) {
            assertEquals("real", registry.pickFresh(Set.of(), null).id());
        }
        assertEquals(List.of("real"), registry.ids());
    }

    private static Minigame real(String id) {
        return new Minigame() {
            @Override public String id() { return id; }
            @Override public MinigameSession createSession() {
                return new MinigameSession() {
                    @Override public void start(MinigameContext context, Consumer<MinigameResult> done) {}
                    @Override public void cancel() {}
                };
            }
        };
    }

    @Test
    void pickFreshSkipsPlayedGamesAndNeverOpensACycleWithTheLastOne() {
        MinigameRegistry registry = new MinigameRegistry(dummy("dummy"));
        registry.register(real("a"));
        registry.register(real("b"));
        registry.register(real("c"));

        for (int run = 0; run < 50; run++) {
            Set<String> played = new HashSet<>();
            for (int i = 0; i < 3; i++) {
                assertTrue(played.add(registry.pickFresh(played, null).id()));
            }
            assertNotEquals("b", registry.pickFresh(played, "b").id());
        }
    }

    @Test
    void dummiesAreTheFallbackWhenNoRealGameIsRegistered() {
        MinigameRegistry registry = new MinigameRegistry(dummy("first"));
        registry.register(dummy("second"));

        assertInstanceOf(DummyMinigame.class, registry.pickFresh(Set.of(), null));
        assertEquals(List.of("first", "second"), registry.ids());
    }

    private static Minigame map(String key, String name) {
        ArenaMap map = ArenaMap.empty(key, "build", key.replace('@', '_')).withName(name);
        return new MapVariant(real(ArenaMap.gameId(key)), map);
    }

    @Test
    void aGameWithSeveralMapsIsOneEntryAndEachMapHasItsOwnKey() {
        MinigameRegistry registry = new MinigameRegistry(dummy("dummy"));
        Minigame yard = map("laser_tag", "Yard");
        Minigame shipyard = map("laser_tag@shipyard", "Shipyard");
        registry.register(MapRotation.of(List.of(yard, shipyard)));
        registry.register(real("b"));

        assertEquals(2, registry.realGames().size());
        assertEquals(List.of(yard, shipyard), registry.get("laser_tag").orElseThrow().maps());
        assertEquals(shipyard, registry.get("Laser_Tag@Shipyard").orElseThrow());
        // A plain id names the whole game for get, but the first map for map(), which records use
        assertEquals(yard, registry.map("laser_tag").orElseThrow());
        assertTrue(registry.get("laser_tag@rooftops").isEmpty());
        assertEquals(List.of("laser_tag", "laser_tag@shipyard", "b"), registry.ids());

        // Two maps never let a match play the game twice in one cycle
        Set<String> played = new HashSet<>();
        assertTrue(played.add(registry.pickFresh(played, null).id()));
        assertTrue(played.add(registry.pickFresh(played, null).id()));
        assertEquals(Set.of("laser_tag", "b"), played);
    }

    @Test
    void aSingleMapIsRegisteredAsItselfAndMapsOfTwoGamesDoNotMix() {
        Minigame only = map("hot_potato@pier", "Pier");
        assertEquals(only, MapRotation.of(List.of(only)));
        assertEquals("hot_potato@pier", only.mapKey());
        assertEquals("Pier", only.mapName());
        assertThrows(IllegalArgumentException.class,
                () -> MapRotation.of(List.of(only, map("spleef@sky", "Sky"))));
        Minigame rotation = MapRotation.of(List.of(only, map("hot_potato@rink", "Rink")));
        assertThrows(UnsupportedOperationException.class, rotation::createSession);
    }
}
