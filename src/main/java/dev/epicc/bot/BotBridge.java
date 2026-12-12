package dev.epicc.bot;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** Walks to a point like {@link BotPath}, and where the walkable route ends in a gap lays blocks over it. */
public final class BotBridge {

    /** Ticks a bot keeps sneaking after its last block, so it never walks off the end of its own bridge. */
    private static final int CAUTIOUS_TICKS = 60;
    /** A bot stays this far behind a player who is ahead of it. */
    private static final double ROOM = 2.5;

    private final BotPath path = new BotPath(true);
    private final boolean offHand;
    private int cautious;

    /** @param offHand whether the blocks to lay are in the off hand; otherwise the bot has them selected already */
    public BotBridge(boolean offHand) {
        this.offHand = offHand;
    }

    public void step(BotBody body, double x, double y, double z) {
        if (givesWay(body, x, z)) {
            return;
        }
        if (path.advance(body, x, y, z, false, cautious-- > 0)) {
            return;
        }
        Player me = body.player();
        double dx = x - me.getX();
        double dz = z - me.getZ();
        BlockFace face = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0 ? BlockFace.EAST : BlockFace.WEST)
                : (dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH);
        Block support = me.getLocation().add(0, -0.5, 0).getBlock();
        if (support.isPassable()) {
            // A sneaking bot can lean out over the drop; it still stands on the block behind
            support = support.getRelative(face.getOppositeFace());
            if (support.isPassable()) {
                body.stop();
                return;
            }
        }
        Block front = support.getRelative(face);
        if (front.isPassable()) {
            body.keys(false, false, false, false, false, true);
            body.place(support, face, offHand);
            cautious = CAUTIOUS_TICKS;
            return;
        }
        body.walkTo(front.getX() + 0.5, front.getZ() + 0.5, false, true);
    }

    /** Games forbid building beside a player, so two bots in one lane would hold each other up for good. */
    private boolean givesWay(BotBody body, double x, double z) {
        Player me = body.player();
        double mine = Math.hypot(x - me.getX(), z - me.getZ());
        for (Entity entity : me.getNearbyEntities(ROOM, 2.0, ROOM)) {
            if (entity instanceof Player other && other.getGameMode() != GameMode.SPECTATOR) {
                double theirs = Math.hypot(x - other.getX(), z - other.getZ());
                if (theirs < mine || theirs == mine && other.getEntityId() < me.getEntityId()) {
                    body.walkTo(2 * me.getX() - other.getX(), 2 * me.getZ() - other.getZ(), false, true);
                    return true;
                }
            }
        }
        return false;
    }
}
