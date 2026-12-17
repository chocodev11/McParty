package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Closes in on the nearest living player it can get at and digs out the floor under their feet. A player on a lower
 * layer it follows by digging through its own floor; one on a higher layer is out of reach and ignored.
 */
final class SpleefBot implements BotBrain {

    private static final double DIG_RANGE = 3.8;
    private static final int DIG_COOLDOWN_TICKS = 5;
    private static final double DIG_AIMED = 15.0;
    /** Further apart in height than this stands on another layer (layers lie ten blocks apart, a jump is 1.25). */
    private static final double SAME_LAYER = 1.5;
    private static final double HALF_WIDTH = 0.3;
    /** Below the feet, then below a jumping player's feet. */
    private static final double[] PROBES = {0.5, 1.5};

    private final MatchScope scope;
    private final Predicate<UUID> alive;
    private final Predicate<Block> breakable;
    private final BotRoamer roamer;
    private int cooldown;

    SpleefBot(MatchScope scope, Predicate<UUID> alive, Predicate<Block> breakable, BotRoamer roamer) {
        this.scope = scope;
        this.alive = alive;
        this.breakable = breakable;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (cooldown > 0) {
            cooldown--;
        }
        Player target = nearestOther(me);
        if (target == null) {
            roamer.roam(body, false);
            return;
        }
        if (target.getY() < me.getY() - SAME_LAYER) {
            body.stop();
            dig(body, support(me));
            return;
        }
        double distance = Math.hypot(target.getX() - me.getX(), target.getZ() - me.getZ());
        Block floor = support(target);
        if (distance > DIG_RANGE - 1) {
            body.walkTo(target.getX(), target.getZ(), false);
        } else if (floor == null) {
            // Standing on something that does not break: look elsewhere instead of waiting beside them
            roamer.roam(body, false);
            return;
        } else {
            body.stop();
        }
        if (distance <= DIG_RANGE) {
            dig(body, floor);
        }
    }

    private void dig(BotBody body, Block block) {
        if (block == null) {
            return;
        }
        body.face(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5);
        if (cooldown == 0 && body.aimed(DIG_AIMED)) {
            body.dig(block);
            cooldown = DIG_COOLDOWN_TICKS + ThreadLocalRandom.current().nextInt(body.style().clickJitter() + 1);
        }
    }

    /** The breakable block holding a player up: under their middle, else under a corner of their feet. */
    private Block support(Player player) {
        Location feet = player.getLocation();
        for (double probe : PROBES) {
            int y = (int) Math.floor(feet.getY() - probe);
            Block middle = player.getWorld().getBlockAt(feet.getBlockX(), y, feet.getBlockZ());
            if (breakable.test(middle)) {
                return middle;
            }
            for (double dx = -HALF_WIDTH; dx <= HALF_WIDTH; dx += 2 * HALF_WIDTH) {
                for (double dz = -HALF_WIDTH; dz <= HALF_WIDTH; dz += 2 * HALF_WIDTH) {
                    Block corner = player.getWorld().getBlockAt((int) Math.floor(feet.getX() + dx), y,
                            (int) Math.floor(feet.getZ() + dz));
                    if (breakable.test(corner)) {
                        return corner;
                    }
                }
            }
        }
        return null;
    }

    /** The nearest living rival on its own layer, or standing on a lower one; a falling one is left alone. */
    private Player nearestOther(Player me) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player player : scope.onlinePlayers()) {
            double rise = player.getY() - me.getY();
            if (player.equals(me) || !alive.test(player.getUniqueId()) || rise > SAME_LAYER
                    || rise < -SAME_LAYER && support(player) == null) {
                continue;
            }
            double distance = player.getLocation().distanceSquared(me.getLocation());
            if (distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }
}
