package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;

/**
 * Arenas of the marker-driven minigames and further maps of Hot Potato and Spleef in {@code minigame-maps.yml},
 * keyed by minigame id or {@code <minigame>@<variant>}. Written by {@code /partyadmin greybox} and the
 * {@code /partyadmin map} setup commands.
 */
public final class ArenaMapStore {

    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, ArenaMap> maps = new LinkedHashMap<>();

    public ArenaMapStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "minigame-maps.yml");
    }

    public void load() {
        maps.clear();
        if (!file.exists()) {
            return;
        }
        ConfigurationSection root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("maps");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section != null) {
                maps.put(id.toLowerCase(Locale.ROOT), read(id.toLowerCase(Locale.ROOT), section));
            }
        }
        plugin.getLogger().info("Loaded " + maps.size() + " minigame map(s)");
    }

    public void save() {
        FileConfiguration config = new YamlConfiguration();
        for (ArenaMap map : maps.values()) {
            String base = "maps." + map.id();
            MinigameArenaSpec arena = map.arena();
            config.set(base + ".setup-world", map.setupWorld());
            if (!map.name().isEmpty()) {
                config.set(base + ".name", map.name());
            }
            config.set(base + ".template", arena.template());
            config.set(base + ".spawn.x", arena.spawnX());
            config.set(base + ".spawn.y", arena.spawnY());
            config.set(base + ".spawn.z", arena.spawnZ());
            config.set(base + ".spawn.yaw", arena.spawnYaw());
            config.set(base + ".spawn.pitch", arena.spawnPitch());
            config.set(base + ".boundary.minX", arena.minX());
            config.set(base + ".boundary.minY", arena.minY());
            config.set(base + ".boundary.minZ", arena.minZ());
            config.set(base + ".boundary.maxX", arena.maxX());
            config.set(base + ".boundary.maxY", arena.maxY());
            config.set(base + ".boundary.maxZ", arena.maxZ());
            List<Map<String, Object>> markers = new ArrayList<>(map.markers().size());
            for (Marker marker : map.markers()) {
                markers.add(Map.of("kind", marker.kind(), "x", marker.x(), "y", marker.y(), "z", marker.z(),
                        "yaw", (double) marker.yaw()));
            }
            config.set(base + ".markers", markers);
        }
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Could not create data folder for minigame maps");
            }
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save minigame-maps.yml", exception);
        }
    }

    public Optional<ArenaMap> get(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(maps.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<ArenaMap> all() {
        return List.copyOf(maps.values());
    }

    /** Every map of one minigame, its first map before its variants. */
    public List<ArenaMap> variants(String gameId) {
        return maps.values().stream()
                .filter(map -> map.gameId().equals(gameId))
                .sorted((a, b) -> Boolean.compare(!a.variant().isEmpty(), !b.variant().isEmpty()))
                .toList();
    }

    /** Adds the map, or replaces the one with the same key. */
    public void put(ArenaMap map) {
        maps.put(map.id().toLowerCase(Locale.ROOT), map);
        save();
    }

    public boolean delete(String id) {
        if (id == null || maps.remove(id.toLowerCase(Locale.ROOT)) == null) {
            return false;
        }
        save();
        return true;
    }

    private static ArenaMap read(String id, ConfigurationSection section) {
        MinigameArenaSpec arena = new MinigameArenaSpec(
                section.getString("template", ""),
                section.getDouble("spawn.x", Double.NaN),
                section.getDouble("spawn.y", Double.NaN),
                section.getDouble("spawn.z", Double.NaN),
                (float) section.getDouble("spawn.yaw", 0.0),
                (float) section.getDouble("spawn.pitch", 0.0),
                section.getInt("boundary.minX", Integer.MAX_VALUE),
                section.getInt("boundary.minY", Integer.MAX_VALUE),
                section.getInt("boundary.minZ", Integer.MAX_VALUE),
                section.getInt("boundary.maxX", Integer.MIN_VALUE),
                section.getInt("boundary.maxY", Integer.MIN_VALUE),
                section.getInt("boundary.maxZ", Integer.MIN_VALUE)
        );
        List<Marker> markers = new ArrayList<>();
        for (Object entry : section.getList("markers", List.of())) {
            if (!(entry instanceof Map<?, ?> map) || !(map.get("kind") instanceof String kind)) {
                continue;
            }
            double x = number(map.get("x"));
            double y = number(map.get("y"));
            double z = number(map.get("z"));
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
                float yaw = map.get("yaw") instanceof Number number ? number.floatValue() : 0.0f;
                markers.add(new Marker(kind, x, y, z, yaw));
            }
        }
        return new ArenaMap(id, section.getString("setup-world", ""), arena, markers, section.getString("name", ""));
    }

    private static double number(Object value) {
        return value instanceof Number number ? number.doubleValue() : Double.NaN;
    }
}
