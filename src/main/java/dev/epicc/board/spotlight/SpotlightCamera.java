package dev.epicc.board.spotlight;

import dev.epicc.sound.SoundService;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Packet-only camera rig: an Interaction entity that exists only on its viewers' clients. A client looks
 * through any entity a camera packet names, in every game mode, and while it does it ignores movement
 * keys and stops sending its position, so the viewer's body stays on its pad. The rig is never added to
 * the world, so no tracking range can remove it mid-shot.
 *
 * <p>A client keeps a removed camera entity, so a viewer always gets their own camera back before the
 * rig is removed from their client.
 *
 * <p>A client draws its first-person hand and hotbar whatever entity it looks through, unless it is in
 * spectator mode, so each viewer's client alone is told it spectates while on the rig. The server keeps
 * their real game mode and sends it back, with their abilities, when the camera returns.
 */
public final class SpotlightCamera {

    /** Eye height 0.85 × 1.9 = 1.615, a standing player's, so a cut to or from the rig does not slide the view. */
    private static final float RIG_HEIGHT = 1.9f;
    static final double EYE_HEIGHT = RIG_HEIGHT * 0.85;

    private final SoundService sounds;
    private final Set<UUID> viewers = new HashSet<>();
    private Interaction rig;
    private UUID worldId;

    public SpotlightCamera(SoundService sounds) {
        this.sounds = sounds;
    }

    boolean isViewing(UUID playerId) {
        return viewers.contains(playerId);
    }

    boolean hasViewers() {
        return !viewers.isEmpty();
    }

    /** Looks through the rig from now on, creating it at {@code pose} in the player's world if needed. */
    public void add(Player player, ShotPath.Pose pose) {
        if (viewers.contains(player.getUniqueId())) {
            return;
        }
        World world = player.getWorld();
        if (rig == null || !world.getUID().equals(worldId)) {
            removeAll();
            rig = new Interaction(EntityType.INTERACTION, ((CraftWorld) world).getHandle());
            rig.setWidth(0f);
            rig.setHeight(RIG_HEIGHT);
            worldId = world.getUID();
            place(pose);
        }
        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        handle.connection.send(new ClientboundAddEntityPacket(rig.getId(), rig.getUUID(), rig.getX(), rig.getY(),
                rig.getZ(), rig.getXRot(), rig.getYRot(), rig.getType(), 0, Vec3.ZERO, rig.getYHeadRot()));
        List<SynchedEntityData.DataValue<?>> data = rig.getEntityData().getNonDefaultValues();
        if (data != null) {
            handle.connection.send(new ClientboundSetEntityDataPacket(rig.getId(), data));
        }
        handle.connection.send(new ClientboundSetCameraPacket(rig));
        handle.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE,
                GameType.SPECTATOR.getId()));
        viewers.add(player.getUniqueId());
        hearFromRig(player.getUniqueId());
    }

    void move(ShotPath.Pose pose) {
        if (rig == null) {
            return;
        }
        place(pose);
        ClientboundEntityPositionSyncPacket packet = ClientboundEntityPositionSyncPacket.of(rig);
        viewers.removeIf(id -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                sounds.hearFromSelf(id);
                return true;
            }
            ((CraftPlayer) player).getHandle().connection.send(packet);
            hearFromRig(id);
            return false;
        });
    }

    /** Gives the player their own camera back. */
    public void remove(Player player) {
        if (!viewers.remove(player.getUniqueId()) || rig == null) {
            return;
        }
        sounds.hearFromSelf(player.getUniqueId());
        if (!player.isOnline()) {
            return;
        }
        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        handle.connection.send(new ClientboundSetCameraPacket(handle));
        handle.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE,
                handle.gameMode.getGameModeForPlayer().getId()));
        // The client reset flying and may-fly for the mode it was told; the server's abilities win
        handle.onUpdateAbilities();
        handle.connection.send(new ClientboundRemoveEntitiesPacket(rig.getId()));
    }

    void removeAll() {
        for (UUID id : List.copyOf(viewers)) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                remove(player);
            }
            sounds.hearFromSelf(id);
        }
        viewers.clear();
        rig = null;
        worldId = null;
    }

    private void hearFromRig(UUID id) {
        sounds.hearFrom(id, rig.getX(), rig.getY() + EYE_HEIGHT, rig.getZ());
    }

    private void place(ShotPath.Pose pose) {
        rig.snapTo(pose.x(), pose.y() - EYE_HEIGHT, pose.z(), pose.yaw(), pose.pitch());
        rig.setYHeadRot(pose.yaw());
    }
}
