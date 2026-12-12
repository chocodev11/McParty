package dev.epicc.bot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * The hands and feet of a bot. Every action goes through the packet handler a client would reach, so the events,
 * range checks and cooldowns of a real player apply and no game needs a bot-only path.
 */
public final class BotBody {

    private final Player player;
    private final ServerPlayer handle;
    private final BotRouter router;

    BotBody(Player player, BotRouter router) {
        this.player = player;
        this.handle = ((CraftPlayer) player).getHandle();
        this.router = router;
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

    /** A walkable route to a point, as cell centres; see {@link BotPath}. */
    List<Vector> route(double x, double y, double z) {
        return router.route(handle, x, y, z);
    }

    /** Looks at the middle of an entity. */
    public void aim(Entity target) {
        org.bukkit.util.Vector center = target.getBoundingBox().getCenter();
        face(center.getX(), center.getY(), center.getZ());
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

    public boolean onGround() {
        return handle.onGround();
    }

    /** Whether the ground ends right in front of the bot's feet. */
    public boolean atEdge() {
        Vec3 look = Vec3.directionFromRotation(0F, handle.getYRot()).scale(0.7);
        return player.getLocation().add(look.x, -0.5, look.z).getBlock().isPassable();
    }

    /** Heads for a point on the ground, hopping over whatever blocks the way. Returns the distance left. */
    public double walkTo(double x, double z, boolean sprint) {
        return walkTo(x, z, sprint, false);
    }

    /** As {@link #walkTo(double, double, boolean)}; a sneaking bot is slow and never steps off an edge. */
    public double walkTo(double x, double z, boolean sprint, boolean sneak) {
        return walkTo(x, z, sprint, sneak, false);
    }

    /** As above; a leaping bot jumps off the last bit of solid ground, to clear a gap. */
    public double walkTo(double x, double z, boolean sprint, boolean sneak, boolean leap) {
        double dx = x - handle.getX();
        double dz = z - handle.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance < 0.3) {
            stop();
            return distance;
        }
        face(x, handle.getEyeY(), z);
        handle.setXRot(0F);
        sprint(sprint && !sneak);
        keys(true, false, false, false, handle.onGround() && (handle.horizontalCollision || leap && atEdge()), sneak);
        return distance;
    }

    public void stop() {
        sprint(false);
        keys(false, false, false, false, false, false);
    }

    /** Switches the held hotbar slot (0-8). */
    public void select(int slot) {
        handle.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(slot));
    }

    /**
     * Left clicks a block and leaves the server to break it: stopping at once makes it finish the block after the
     * time the held tool needs. Calling this again for the same block starts over.
     */
    public void dig(Block block) {
        face(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5);
        swing();
        BlockPos pos = new BlockPos(block.getX(), block.getY(), block.getZ());
        handle.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, Direction.UP));
        handle.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, pos, Direction.UP));
    }

    /** Lets go of the right button: a drawn bow shoots. */
    public void release() {
        handle.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));
    }

    /** Right click with the held item. */
    public void use() {
        ServerboundUseItemPacket click = new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0,
                handle.getYRot(), handle.getXRot());
        // Paper rate limits clicks by this stamp, which only a packet read off the network carries
        click.timestamp = System.currentTimeMillis();
        handle.connection.handleUseItem(click);
    }

    /** Right click on one face of a block with the item in a hand; a block there lands next to it. */
    public void place(Block against, BlockFace face, boolean offHand) {
        Direction side = CraftBlock.blockFaceToNotch(face);
        BlockPos pos = new BlockPos(against.getX(), against.getY(), against.getZ());
        Vec3 hit = Vec3.atCenterOf(pos).add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5);
        face(hit.x, hit.y, hit.z);
        ServerboundUseItemOnPacket click = new ServerboundUseItemOnPacket(
                offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, new BlockHitResult(hit, side, pos, false), 0);
        click.timestamp = System.currentTimeMillis();
        handle.connection.handleUseItemOn(click);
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
