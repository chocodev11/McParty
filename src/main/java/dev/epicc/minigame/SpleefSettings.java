package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import org.bukkit.Material;

import java.util.List;
import java.util.Optional;

/** Parsed {@code minigame.spleef} config; values are already clamped by {@code PluginConfig}. */
public record SpleefSettings(
        int timeoutSeconds,
        double fallY,
        double spawnRadius,
        MinigameArenaSpec arena,
        List<Material> floorMaterials,
        SpleefPlatform platform,
        double knockback,
        int powerupSpawnSeconds,
        int powerupMaxActive,
        int creeperSpawnSeconds,
        int creeperMaxAlive,
        int creeperExplosionRadius,
        int creeperFuseTicks,
        int creeperIgniteSeconds
) {
    public boolean isValid() {
        return arena.isValid() && Double.isFinite(fallY) && fallY > arena.minY();
    }

    /**
     * These rules on a stored map: its arena, the height of its one {@code fall} marker, and one {@code floor}
     * marker at the block height of each evenly spaced floor, which ranks survivors by floor at the timeout.
     * Empty when the markers do not fit.
     */
    public Optional<SpleefSettings> on(ArenaMap map) {
        List<Marker> falls = map.markers("fall");
        List<Integer> floors = map.markers("floor").stream().map(floor -> (int) Math.floor(floor.y()))
                .distinct().sorted().toList();
        if (falls.size() != 1 || floors.isEmpty()) {
            return Optional.empty();
        }
        MinigameArenaSpec box = map.arena();
        int bottom = floors.getFirst();
        int gap = floors.size() == 1 ? box.maxY() - box.minY() + 1
                : (floors.getLast() - bottom) / (floors.size() - 1);
        // Reaches every edge of the box from the spawn; floor picks are clamped to the box anyway
        int reach = Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ());
        SpleefPlatform floorsOfMap = new SpleefPlatform((int) Math.floor(box.spawnX()), (int) Math.floor(box.spawnZ()),
                reach, bottom, gap, floors.size(), platform.material());
        SpleefSettings settings = new SpleefSettings(timeoutSeconds, falls.getFirst().y(), spawnRadius, box,
                floorMaterials, floorsOfMap, knockback, powerupSpawnSeconds, powerupMaxActive, creeperSpawnSeconds,
                creeperMaxAlive, creeperExplosionRadius, creeperFuseTicks, creeperIgniteSeconds);
        return settings.isValid() ? Optional.of(settings) : Optional.empty();
    }
}
