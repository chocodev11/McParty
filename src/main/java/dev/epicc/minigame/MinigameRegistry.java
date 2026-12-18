package dev.epicc.minigame;

import java.util.ArrayList;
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

    /** The game with this id (all of its maps), or one map by its {@code <id>@<variant>} key. */
    public Optional<Minigame> get(String key) {
        if (key == null) {
            return Optional.empty();
        }
        return key.indexOf(ArenaMap.VARIANT) < 0 ? Optional.ofNullable(byId.get(key.toLowerCase())) : map(key);
    }

    /** The map with this key; a plain id names the first map of its game. */
    public Optional<Minigame> map(String key) {
        Minigame game = key == null ? null : byId.get(ArenaMap.gameId(key).toLowerCase());
        if (game == null) {
            return Optional.empty();
        }
        return game.maps().stream().filter(map -> map.mapKey().equalsIgnoreCase(key)).findFirst();
    }

    /** Every game id, then the key of each further map of that game; the dummy only while no real game exists. */
    public List<String> ids() {
        List<String> ids = new ArrayList<>(byId.size());
        for (Minigame game : realGames()) {
            ids.add(game.id());
            for (Minigame map : game.maps()) {
                if (!map.mapKey().equalsIgnoreCase(game.id())) {
                    ids.add(map.mapKey());
                }
            }
        }
        return ids;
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

    /**
     * A real game not in {@code played}; dummies are picked only when nothing else exists. Once every game has been
     * played, any game except {@code last}, so a new cycle does not open with the game that closed the old one.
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
