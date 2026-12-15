package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
            assertEquals("real", registry.pickRandom().id());
        }
        // Dummies still feed the reveal roulette
        assertEquals(3, registry.displayNames().size());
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

        assertInstanceOf(DummyMinigame.class, registry.pickRandom());
        assertEquals(List.of("first", "second"), registry.rouletteNames());
    }

    @Test
    void rouletteNamesExcludesDummiesOnceRealGamesExist() {
        MinigameRegistry registry = new MinigameRegistry(dummy("dummy_one"));
        registry.register(dummy("dummy_two"));
        registry.register(new Minigame() {
            @Override public String id() { return "real_one"; }
            @Override public String displayName() { return "Real One"; }
            @Override public MinigameSession createSession() {
                return new MinigameSession() {
                    @Override public void start(MinigameContext context, Consumer<MinigameResult> done) {}
                    @Override public void cancel() {}
                };
            }
        });

        assertEquals(List.of("Real One"), registry.rouletteNames());
        assertEquals(3, registry.displayNames().size());
    }
}
