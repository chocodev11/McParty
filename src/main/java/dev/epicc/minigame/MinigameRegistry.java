package dev.epicc.minigame;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class MinigameRegistry {

    private final Map<String, Minigame> byId = new LinkedHashMap<>();
    private final Minigame fallback;

    public MinigameRegistry(Minigame fallback) {
        this.fallback = fallback;
        register(fallback);
    }

    public void register(Minigame minigame) {
        byId.put(minigame.id().toLowerCase(), minigame);
    }

    public void unregister(String id) {
        if (id != null) byId.remove(id.toLowerCase());
    }

    public Optional<Minigame> get(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id.toLowerCase()));
    }

    public Collection<Minigame> all() {
        return List.copyOf(byId.values());
    }

    public List<String> ids() {
        return new ArrayList<>(byId.keySet());
    }

    public List<String> displayNames() {
        List<String> names = new ArrayList<>(byId.size());
        for (Minigame m : byId.values()) {
            names.add(m.displayName());
        }
        return names;
    }

    /** Names shown on the reveal roulette: excludes dummy placeholders once real games exist. */
    public List<String> rouletteNames() {
        List<String> real = new ArrayList<>(byId.size());
        for (Minigame m : byId.values()) {
            if (!(m instanceof DummyMinigame)) {
                real.add(m.displayName());
            }
        }
        return real.isEmpty() ? displayNames() : real;
    }

    /** Active minigame definitions (falls back to all registered definitions if only dummies exist). */
    public List<Minigame> realGames() {
        List<Minigame> real = new ArrayList<>(byId.size());
        for (Minigame m : byId.values()) {
            if (!(m instanceof DummyMinigame)) {
                real.add(m);
            }
        }
        return real.isEmpty() ? List.copyOf(byId.values()) : real;
    }

    /** Real games only; dummies stay roulette names and are picked just when nothing else exists. */
    public Minigame pickRandom() {
        return pickFresh(Set.of(), null);
    }

    /**
     * Like {@link #pickRandom()}, but never a game in {@code played}. Once every game has been played,
     * any game except {@code last}, so a new cycle does not open with the game that closed the old one.
     */
    public Minigame pickFresh(Set<String> played, String last) {
        List<Minigame> pool = realGames();
        if (pool.isEmpty()) {
            return fallback;
        }
        List<Minigame> fresh = pool.stream().filter(m -> !played.contains(m.id())).toList();
        if (fresh.isEmpty()) {
            fresh = pool.stream().filter(m -> !m.id().equals(last)).toList();
        }
        List<Minigame> from = fresh.isEmpty() ? pool : fresh;
        return from.get(ThreadLocalRandom.current().nextInt(from.size()));
    }
}
