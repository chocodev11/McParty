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
import java.util.concurrent.ThreadLocalRandom;

/**
 * The hands and feet of a bot. Every action goes through the packet handler a client would reach, so the events,
 * range checks and cooldowns of a real player apply and no game needs a bot-only path.
 * <p>
 * A brain says where to look and where to go; once it is done, {@link #tick()} turns the head there with
 * {@link BotAim} and only then picks the movement keys, relative to where the head points. A bot that glances aside
 * or is still turning therefore walks on with a strafe key held, as people do.
 */
public final class BotBody {

    private static final double DIAGONAL = Math.sqrt(0.5);
    /** A sprint jump needs the head this close to the way it runs. */
    private static final double HOP_ALIGNED = 15.0;
    /** Walking keeps half the measured pitch swing of a player, who in a minigame looks ahead more than around. */
    private static final double PITCH_SWING = 0.5;
    private static final double PITCH_SWING_MAX = 10.0;

    private final Player player;
    private final ServerPlayer handle;
    private final BotRouter router;
    private final BotMotion motion;
    private final BotStyle style;
    private final BotAim aim;
    /** Whether the brain gave a direction to walk in rather than keys. */
    private boolean toward;
    private float moveYaw;
    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jump;
    private boolean sneak;
    private boolean sprint;
    private Input sent = Input.EMPTY;
    private float lastYaw = Float.NaN;
    private float lastPitch;
    private double pitchSwing;
    private int pitchSwingTicks;

    BotBody(Player player, BotRouter router, BotMotion motion, BotStyle style) {
        this.player = player;
        this.handle = ((CraftPlayer) player).getHandle();
        this.router = router;
        this.motion = motion;
        this.style = style;
        this.aim = new BotAim(motion, style, ThreadLocalRandom.current());
    }

    public Player player() {
        return player;
    }

    public BotStyle style() {
        return style;
    }

    /** A draw from what real players were measured doing; see {@link BotMotion}. */
    double measured(String key) {
        return motion.sample(key, ThreadLocalRandom.current());
    }

    /** Turns to look at a point, at the speed and with the misses of a hand on a mouse. */
    public void face(double x, double y, double z) {
        Vec3 eye = handle.getEyePosition();
        double dx = x - eye.x;
        double dz = z - eye.z;
        aim.goal(yawTo(dx, dz), (float) -Math.toDegrees(Math.atan2(y - eye.y, Math.hypot(dx, dz))));
    }

    public void look(float yaw, float pitch) {
        aim.goal(yaw, pitch);
    }

    /** Looks at the middle of an entity. */
    public void aim(Entity target) {
        Vector center = target.getBoundingBox().getCenter();
        face(center.getX(), center.getY(), center.getZ());
    }

    /** Whether the head has come within this many degrees of where it was told to look. */
    public boolean aimed(double degrees) {
        return aim.error() <= degrees;
    }

    /** Turns the head away from the way it walks, for this tick; call after {@code walkTo}. */
    public void glance(float degrees) {
        aim.goal(moveYaw + degrees, walkPitch());
    }

    /** A walkable route to a point, as cell centres; see {@link BotPath}. Null while planning is busy this tick. */
    List<Vector> route(double x, double y, double z) {
        return router.route(handle, x, y, z);
    }

    /** Holds these movement keys, relative to where the head points, until told otherwise. */
    public void keys(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean sneak) {
        this.toward = false;
        this.forward = forward;
        this.backward = backward;
        this.left = left;
        this.right = right;
        this.jump = jump;
        this.sneak = sneak;
    }

    /** Sprints whenever the forward key is held without sneaking. */
    public void sprint(boolean on) {
        sprint = on;
    }

    public boolean onGround() {
        return handle.onGround();
    }

    /** Whether the ground ends right in front of the bot's feet. */
    public boolean atEdge() {
        return groundGone(handle.getYRot());
    }

    /** Whether there is ground to step on to the side: negative degrees to the left of where the head points. */
    public boolean groundBeside(float degrees) {
        return !groundGone(handle.getYRot() + degrees);
    }

    private boolean groundGone(float yaw) {
        Vec3 step = Vec3.directionFromRotation(0F, yaw).scale(0.7);
        return player.getLocation().add(step.x, -0.5, step.z).getBlock().isPassable();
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
        toward = true;
        moveYaw = yawTo(dx, dz);
        aim.goal(moveYaw, walkPitch());
        this.sprint = sprint && !sneak;
        this.sneak = sneak;
        jump = handle.onGround() && (handle.horizontalCollision || leap && groundGone(moveYaw));
        return distance;
    }

    /** Asks for a sprint jump on a clear straight; how often one comes is the bot's own habit. */
    public void hop() {
        if (toward && sprint && handle.onGround() && aim.error() < HOP_ALIGNED
                && ThreadLocalRandom.current().nextDouble() < style.jumpChance()) {
            jump = true;
        }
    }

    public void stop() {
        keys(false, false, false, false, false, false);
        sprint = false;
    }

    /** Where it looks while walking: its own habit, drifting a little now and then. */
    private float walkPitch() {
        if (--pitchSwingTicks <= 0) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            pitchSwingTicks = random.nextInt(40, 120);
            pitchSwing = Math.clamp(motion.sample("walk.drift", random) * PITCH_SWING, -PITCH_SWING_MAX, PITCH_SWING_MAX);
        }
        return (float) (style.walkPitch() + pitchSwing);
    }

    /** Switches the held hotbar slot (0-8); holding it already sends nothing. */
    public void select(int slot) {
        if (handle.getInventory().getSelectedSlot() != slot) {
            handle.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(slot));
        }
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

    /**
     * Right click on the upper half of one face of a block with the item in a hand; a block there lands next to it.
     * The head is not turned: the caller looks where it wants first. Placing swings the arm, which a client does by
     * itself since the server only swings for actions it marks as its own.
     */
    public void place(Block against, BlockFace face, boolean offHand) {
        Direction side = CraftBlock.blockFaceToNotch(face);
        BlockPos pos = new BlockPos(against.getX(), against.getY(), against.getZ());
        double rise = side.getAxis() == Direction.Axis.Y ? 0.0 : ThreadLocalRandom.current().nextDouble(0.1, 0.4);
        Vec3 hit = Vec3.atCenterOf(pos).add(side.getStepX() * 0.5, side.getStepY() * 0.5 + rise, side.getStepZ() * 0.5);
        InteractionHand hand = offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ServerboundUseItemOnPacket click = new ServerboundUseItemOnPacket(hand, new BlockHitResult(hit, side, pos, false), 0);
        click.timestamp = System.currentTimeMillis();
        handle.connection.handleUseItemOn(click);
        if (!against.getRelative(face).isPassable()) {
            handle.connection.handleAnimate(new ServerboundSwingPacket(hand));
        }
    }

    public void swing() {
        handle.connection.handleAnimate(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
    }

    /**
     * Left click on an entity; out of reach, the server drops it as it would for a client. The swing comes after the
     * attack, as a client sends them, since the server resets the attack strength on a swing.
     */
    public void attack(Entity target) {
        handle.connection.handleAttack(new ServerboundAttackPacket(target.getEntityId()));
        swing();
    }

    /** Runs after the brain: turns the head one tick's worth, then presses the keys for the way it was told to go. */
    void tick() {
        if (handle.getYRot() != lastYaw || handle.getXRot() != lastPitch) {
            aim.reset(handle.getYRot(), handle.getXRot());
        }
        aim.step();
        handle.setYRot(aim.yaw());
        handle.setXRot(aim.pitch());
        handle.setYHeadRot(aim.yaw());
        lastYaw = handle.getYRot();
        lastPitch = handle.getXRot();
        if (toward) {
            int sector = Math.round(BotAim.wrap(moveYaw - aim.yaw()) / 45F);
            forward = Math.abs(sector) <= 1;
            backward = Math.abs(sector) >= 3;
            left = sector <= -1 && sector >= -3;
            right = sector >= 1 && sector <= 3;
        }
        boolean sprinting = sprint && forward && !sneak;
        if (handle.isSprinting() != sprinting) {
            handle.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(handle, sprinting
                    ? ServerboundPlayerCommandPacket.Action.START_SPRINTING
                    : ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }
        Input input = new Input(forward, backward, left, right, jump, sneak, sprinting);
        if (!input.equals(sent)) {
            handle.connection.handlePlayerInput(new ServerboundPlayerInputPacket(input));
            sent = input;
        }
        float scale = sneak ? 0.3F : 1F;
        float ahead = forward == backward ? 0F : forward ? 1F : -1F;
        float aside = left == right ? 0F : left ? 1F : -1F;
        if (ahead != 0F && aside != 0F) {
            scale *= (float) DIAGONAL;
        }
        handle.zza = ahead * scale;
        handle.xxa = aside * scale;
        handle.setJumping(jump);
    }

    private static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
