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
 * until that leg is done, so a bridge to a point off to the side is an L rather than a staircase. A wall in the way
 * it pillars up beside, one jump and one block under its feet at a time, until it can step over.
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
    /** A block to fill must lie this far below the feet, or the bot stands in its way. */
    private static final double FEET_CLEAR = 0.01;
    /** Straight down, where a pillar's next block goes. */
    private static final float DOWN = 90F;

    /** The solid block a hanging bot lays against, and the gap block it fills. */
    private record Hold(Block against, Block fill) {
    }

    private final BotPath path = new BotPath(true);
    private final boolean offHand;
    private final Deque<Block> placed = new ArrayDeque<>();
    private boolean bridging;
    private BlockFace leg;
    private int wait;
    private int stalled;
    private double lastX = Double.NaN;
    private double lastZ;
    /** The block it jumped from while pillaring, or null. */
    private Block pillarBase;

    /** @param offHand whether the blocks to lay are in the off hand; otherwise the bot has them selected already */
    public BotBridge(boolean offHand) {
        this.offHand = offHand;
    }

    public void step(BotBody body, double x, double y, double z) {
        wait--;
        if (pillarBase != null && pillar(body)) {
            return;
        }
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
            Hold hold = holding(me, support);
            if (hold == null) {
                body.keys(false, false, false, false, false, true);
                return;
            }
            if (hold.fill().getY() + 1 > me.getY() + FEET_CLEAR) {
                // It stands on something lower than a block (a chest, a slab) and its feet fill part of the gap,
                // where the server will not put a block: jump and lay it from the air
                body.keys(false, false, false, false, true, true);
                return;
            }
            leaning = true;
            front = hold.fill();
            face = hold.against().getFace(hold.fill());
            support = hold.against();
        }
        Block feet = front.getRelative(BlockFace.UP);
        // Along its own bridge it backs on, unless something on it blocks the way, which only a walk forward climbs
        if (!front.isPassable() && (!placed.contains(front) || !feet.isPassable())) {
            bridging = false;
            if (!feet.isPassable() && !feet.getRelative(BlockFace.UP).isPassable()) {
                // A wall: walking into it would only hop in place
                pillarBase = support;
                pillar(body);
                return;
            }
            // Land or a step ahead: walk on to it facing forward again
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

    /**
     * One jump of a pillar: looking straight down, it jumps from the base and lays a block on it once its feet have
     * risen past that block. False once it stands somewhere else, where the walk resumes.
     */
    private boolean pillar(BotBody body) {
        Player me = body.player();
        Block top = pillarBase.getRelative(BlockFace.UP);
        body.look(me.getYaw(), DOWN);
        if (body.onGround()) {
            if (!me.getLocation().add(0, -0.5, 0).getBlock().equals(pillarBase)) {
                pillarBase = null;
                return false;
            }
            body.keys(false, false, false, false, body.aimed(AIMED), false);
            return true;
        }
        body.keys(false, false, false, false, false, false);
        if (top.isPassable() && me.getY() >= top.getY() + 1 && body.aimed(AIMED)) {
            body.place(pillarBase, BlockFace.UP, offHand);
        }
        return true;
    }

    /**
     * The solid block beside the one under the bot's middle that its feet still overlap, and the gap to fill
     * against it, or null. Off the corner of an L only the diagonal block holds it, which shares no face with the
     * gap: then the block beside both is laid first.
     */
    private static Hold holding(Player me, Block under) {
        double inX = me.getX() - under.getX();
        double inZ = me.getZ() - under.getZ();
        int sideX = inX < HALF_WIDTH ? -1 : inX > 1.0 - HALF_WIDTH ? 1 : 0;
        int sideZ = inZ < HALF_WIDTH ? -1 : inZ > 1.0 - HALF_WIDTH ? 1 : 0;
        Block alongX = under.getRelative(sideX, 0, 0);
        if (sideX != 0 && !alongX.isPassable()) {
            return new Hold(alongX, under);
        }
        Block alongZ = under.getRelative(0, 0, sideZ);
        if (sideZ != 0 && !alongZ.isPassable()) {
            return new Hold(alongZ, under);
        }
        Block corner = under.getRelative(sideX, 0, sideZ);
        return sideX != 0 && sideZ != 0 && !corner.isPassable() ? new Hold(corner, alongX) : null;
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
