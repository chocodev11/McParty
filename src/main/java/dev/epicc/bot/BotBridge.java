package dev.epicc.bot;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Walks to a point like {@link BotPath}, and where the walkable route ends in a gap bridges over it the way most
 * players do: back turned to the gap, crouched, looking steeply down past its feet, it backs out to the edge and
 * places a block against the side of the one it stands on whenever the crouch stops it. It keeps one heading
 * until that leg is done, so a bridge to a point off to the side is an L rather than a staircase.
 */
public final class BotBridge {

    /** Blocks of its own it remembers, to tell its bridge from the land it is heading for. */
    private static final int REMEMBERED = 32;
    /** A leg is done once the goal is less than this far ahead along it. */
    private static final double LEG_DONE = 0.5;
    /** Stopped at the edge this long without the leaning check firing: place anyway. */
    private static final int STALLED_TICKS = 6;
    private static final double AIMED = 6.0;
    private static final double HALF_WIDTH = 0.3;
    /** Backing up only starts once the bot has mostly turned round, or it would back away from the gap. */
    private static final double TURNED = 45.0;

    private final BotPath path = new BotPath(true);
    private final boolean offHand;
    private final Deque<Block> placed = new ArrayDeque<>();
    private boolean bridging;
    private BlockFace leg;
    private int wait;
    private int stalled;
    private double lastX = Double.NaN;
    private double lastZ;

    /** @param offHand whether the blocks to lay are in the off hand; otherwise the bot has them selected already */
    public BotBridge(boolean offHand) {
        this.offHand = offHand;
    }

    public void step(BotBody body, double x, double y, double z) {
        wait--;
        if (!bridging && path.advance(body, x, y, z, false, false)) {
            leg = null;
            return;
        }
        Player me = body.player();
        BlockFace face = heading(x - me.getX(), z - me.getZ());
        Block support = me.getLocation().add(0, -0.5, 0).getBlock();
        Block front = support.getRelative(face);
        boolean leaning = false;
        if (support.isPassable()) {
            // The crouch lets the bot hang over an edge, in whatever way it was heading: fill the gap under it from
            // the block it still stands on before starting a new leg
            Block held = holding(me, support);
            if (held == null) {
                body.keys(false, false, false, false, false, true);
                return;
            }
            leaning = true;
            front = support;
            face = held.getFace(support);
            support = held;
        }
        if (!front.isPassable() && !placed.contains(front)) {
            // Land ahead: walk on to it facing forward again
            bridging = false;
            body.walkTo(front.getX() + 0.5, front.getZ() + 0.5, false, true);
            return;
        }
        if (!bridging) {
            bridging = true;
            wait = body.style().reaction();
        }
        BotStyle style = body.style();
        body.look(yawOf(face.getOppositeFace()) + (float) style.bridgeYaw(), (float) style.bridgePitch());
        body.keys(false, body.aimed(TURNED), false, false, false, true);
        boolean still = Math.abs(me.getX() - lastX) + Math.abs(me.getZ() - lastZ) < 0.01;
        lastX = me.getX();
        lastZ = me.getZ();
        stalled = still ? stalled + 1 : 0;
        if (!front.isPassable() || wait > 0 || !body.aimed(AIMED) || !leaning && stalled < STALLED_TICKS) {
            return;
        }
        body.place(support, face, offHand);
        if (!front.isPassable()) {
            placed.addLast(front);
            if (placed.size() > REMEMBERED) {
                placed.removeFirst();
            }
        }
        wait = (int) Math.round(body.measured("place.gap"));
    }

    /** A solid block beside the one under the bot's middle that its feet still overlap, or null. */
    private static Block holding(Player me, Block under) {
        double inX = me.getX() - under.getX();
        double inZ = me.getZ() - under.getZ();
        int sideX = inX < HALF_WIDTH ? -1 : inX > 1.0 - HALF_WIDTH ? 1 : 0;
        int sideZ = inZ < HALF_WIDTH ? -1 : inZ > 1.0 - HALF_WIDTH ? 1 : 0;
        Block alongX = under.getRelative(sideX, 0, 0);
        if (sideX != 0 && !alongX.isPassable()) {
            return alongX;
        }
        Block alongZ = under.getRelative(0, 0, sideZ);
        return sideZ != 0 && !alongZ.isPassable() ? alongZ : null;
    }

    /** The heading of the current leg, kept until the goal no longer lies ahead along it. */
    private BlockFace heading(double dx, double dz) {
        if (leg != null && leg.getModX() * dx + leg.getModZ() * dz > LEG_DONE) {
            return leg;
        }
        leg = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0 ? BlockFace.EAST : BlockFace.WEST)
                : (dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH);
        return leg;
    }

    private static float yawOf(BlockFace face) {
        return switch (face) {
            case SOUTH -> 0F;
            case WEST -> 90F;
            case NORTH -> 180F;
            default -> -90F;
        };
    }
}
