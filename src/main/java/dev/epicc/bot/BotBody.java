package dev.epicc.bot;

import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * The hands and feet of a bot. Every action goes through the packet handler a client would reach, so the events,
 * range checks and cooldowns of a real player apply and no game needs a bot-only path.
 */
public final class BotBody {

    private final Player player;
    private final ServerPlayer handle;

    BotBody(Player player) {
        this.player = player;
        this.handle = ((CraftPlayer) player).getHandle();
    }

    public Player player() {
        return player;
    }

    /** Turns to look at a point; the head follows at once, as a mouse would. */
    public void face(double x, double y, double z) {
        Vec3 eye = handle.getEyePosition();
        double dx = x - eye.x;
        double dz = z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(y - eye.y, Math.hypot(dx, dz)));
        handle.setYRot(yaw);
        handle.setXRot(pitch);
        handle.setYHeadRot(yaw);
    }

    /**
     * Holds the movement keys for the following ticks. The server never reads the keys of a client, since a client
     * reports where it ended up, so the bot's own impulses are set the way the client's input would set them.
     */
    public void keys(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean sneak) {
        handle.connection.handlePlayerInput(new ServerboundPlayerInputPacket(
                new Input(forward, backward, left, right, jump, sneak, handle.isSprinting())));
        float slow = sneak ? 0.3F : 1F;
        handle.zza = forward == backward ? 0F : forward ? slow : -slow;
        handle.xxa = left == right ? 0F : left ? slow : -slow;
        handle.setJumping(jump);
    }

    public void sprint(boolean on) {
        if (handle.isSprinting() != on) {
            handle.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(handle, on
                    ? ServerboundPlayerCommandPacket.Action.START_SPRINTING
                    : ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }
    }

    /** Heads for a point on the ground, hopping over whatever blocks the way. Returns the distance left. */
    public double walkTo(double x, double z, boolean sprint) {
        double dx = x - handle.getX();
        double dz = z - handle.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance < 0.3) {
            stop();
            return distance;
        }
        face(x, handle.getEyeY(), z);
        handle.setXRot(0F);
        sprint(sprint);
        keys(true, false, false, false, handle.horizontalCollision && handle.onGround(), false);
        return distance;
    }

    public void stop() {
        sprint(false);
        keys(false, false, false, false, false, false);
    }

    /** Right click with the held item. */
    public void use() {
        handle.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0,
                handle.getYRot(), handle.getXRot()));
    }

    public void swing() {
        handle.connection.handleAnimate(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
    }

    /** Left click on an entity; out of reach, the server drops it as it would for a client. */
    public void attack(Entity target) {
        swing();
        handle.connection.handleAttack(new ServerboundAttackPacket(target.getEntityId()));
    }
}
