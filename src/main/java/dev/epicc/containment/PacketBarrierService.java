package dev.epicc.containment;

import dev.epicc.board.BoardSlot;
import dev.epicc.board.PathHopMover;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.math.Position;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PacketBarrierService implements Listener {

    private static final String BYPASS_PERMISSION = "mcparty.admin.bypass";

    private final JavaPlugin plugin;
    private final BlockData barrierData = Material.BARRIER.createBlockData();
    private final Map<UUID, ActiveBarrier> activeBarriers = new ConcurrentHashMap<>();
    /** Barrier blocks per board id, shared by every party and player on that board. */
    private final Map<String, Layout> layouts = new HashMap<>();

    public PacketBarrierService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void show(Player player, BoardSlot slot) {
        if (player == null || slot == null) {
            return;
        }
        clear(player);
        if (!player.isOnline() || player.hasPermission(BYPASS_PERMISSION) || !slot.isReady()
                || slot.world() == null || !slot.world().equals(player.getWorld())) {
            return;
        }

        List<Location> path = slot.path().points();
        double maxPathY = path.stream()
                .mapToDouble(Location::getY)
                .max()
                .orElse(slot.boundary().maxY());
        List<PacketBarrierGeometry.SlotCenter> centers = path.stream()
                .map(point -> new PacketBarrierGeometry.SlotCenter(
                        point.getBlockX(), point.getBlockZ(), point.getBlockY() - 1
                ))
                .toList();
        Shape shape = new Shape(
                centers,
                maxPathY + PathHopMover.TARGET_HEIGHT_OFFSET,
                slot.world().getMinHeight(),
                slot.world().getMaxHeight()
        );
        // An edited path gives a different shape, so the admin never has to clear anything
        Layout layout = layouts.get(slot.id());
        if (layout == null || !layout.shape().equals(shape)) {
            layout = new Layout(shape, PacketBarrierGeometry.byChunk(PacketBarrierGeometry.build(
                    shape.centers(), shape.highestHopY(), shape.minHeight(), shape.maxHeight())));
            layouts.put(slot.id(), layout);
        }
        if (layout.chunks().isEmpty()) {
            return;
        }

        ActiveBarrier active = new ActiveBarrier(slot.world(), layout.chunks());
        activeBarriers.put(player.getUniqueId(), active);
        sendBarriers(player, active);
    }

    public void clear(Player player) {
        if (player != null) {
            clear(player.getUniqueId());
        }
    }

    public void clear(UUID playerId) {
        ActiveBarrier active = activeBarriers.remove(playerId);
        if (active == null) {
            return;
        }
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null || !player.isOnline() || !active.world().equals(player.getWorld())) {
            return;
        }
        restoreActualBlocks(player, active);
    }

    public void clearAll() {
        for (UUID playerId : new ArrayList<>(activeBarriers.keySet())) {
            clear(playerId);
        }
        activeBarriers.clear();
    }

    @EventHandler
    public void onChunkLoad(PlayerChunkLoadEvent event) {
        Player player = event.getPlayer();
        ActiveBarrier active = activeBarriers.get(player.getUniqueId());
        if (active == null || !active.world().equals(event.getChunk().getWorld())) {
            return;
        }
        long chunkKey = PacketBarrierGeometry.chunkKey(event.getChunk().getX(), event.getChunk().getZ());
        List<PacketBarrierGeometry.BlockPosition> positions = active.chunks().get(chunkKey);
        if (positions == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (activeBarriers.get(player.getUniqueId()) == active && player.isOnline()
                    && active.world().equals(player.getWorld()) && player.isChunkSent(chunkKey)) {
                sendBarriers(player, active.world(), positions);
            }
        });
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ActiveBarrier active = activeBarriers.get(player.getUniqueId());
            if (active == null || !player.isOnline() || !active.world().equals(player.getWorld())) {
                return;
            }
            sendBarriers(player, active);
        });
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        ActiveBarrier active = activeBarriers.get(playerId);
        if (active != null && !active.world().equals(event.getPlayer().getWorld())) {
            activeBarriers.remove(playerId, active);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        activeBarriers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        if (event.isCancelled()) {
            return;
        }
        for (Map.Entry<UUID, ActiveBarrier> entry : new ArrayList<>(activeBarriers.entrySet())) {
            ActiveBarrier active = entry.getValue();
            if (!active.world().equals(event.getWorld())) {
                continue;
            }
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player != null && player.isOnline() && active.world().equals(player.getWorld())) {
                restoreActualBlocks(player, active);
            }
            activeBarriers.remove(entry.getKey(), active);
        }
    }

    /** Chunks the client does not have yet get their barriers from {@link #onChunkLoad}. */
    private void sendBarriers(Player player, ActiveBarrier active) {
        active.chunks().forEach((chunkKey, positions) -> {
            if (player.isChunkSent(chunkKey)) {
                sendBarriers(player, active.world(), positions);
            }
        });
    }

    private void sendBarriers(Player player, World world, List<PacketBarrierGeometry.BlockPosition> positions) {
        Map<Position, BlockData> changes = new HashMap<>();
        for (PacketBarrierGeometry.BlockPosition position : positions) {
            if (world.getBlockAt(position.x(), position.y(), position.z()).getType().isAir()) {
                changes.put(Position.block(position.x(), position.y(), position.z()), barrierData);
            }
        }
        if (!changes.isEmpty()) {
            player.sendMultiBlockChange(changes);
        }
    }

    private void restoreActualBlocks(Player player, ActiveBarrier active) {
        active.chunks().forEach((chunkKey, positions) -> {
            if (!player.isChunkSent(chunkKey)) {
                return;
            }
            Map<Position, BlockData> changes = new HashMap<>();
            for (PacketBarrierGeometry.BlockPosition position : positions) {
                changes.put(Position.block(position.x(), position.y(), position.z()),
                        active.world().getBlockAt(position.x(), position.y(), position.z()).getBlockData());
            }
            player.sendMultiBlockChange(changes);
        });
    }

    /** Everything the barrier blocks of a board depend on. */
    private record Shape(
            List<PacketBarrierGeometry.SlotCenter> centers,
            double highestHopY,
            int minHeight,
            int maxHeight
    ) {
    }

    private record Layout(Shape shape, Map<Long, List<PacketBarrierGeometry.BlockPosition>> chunks) {
    }

    private record ActiveBarrier(World world, Map<Long, List<PacketBarrierGeometry.BlockPosition>> chunks) {
    }
}
