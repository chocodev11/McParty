package dev.epicc.minigame.antwar;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotMelee;
import dev.epicc.minigame.greybox.Marker;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Tunnels to the nearest diamond while the burrows are sealed, then to the nearest enemy queen, and fights whoever
 * gets in reach on the way.
 */
final class AntwarBot implements BotBrain {

    /** Hotbar slots of the kit. */
    private static final int SWORD = 0;
    private static final int PICKAXE = 1;
    private static final int SWING_TICKS = 13;
    private static final double REACH = 3.2;
    private static final double CORE_REACH = 4.0;
    /** Half a swing animation: a new swing sooner would not restart it. */
    private static final int SWING_EVERY = 3;
    /** A block that has not broken after this long is clicked again. */
    private static final int GIVE_UP_TICKS = 200;

    private final Supplier<List<Player>> players;
    private final Predicate<UUID> alive;
    private final BooleanSupplier sealed;
    private final List<Marker> diamonds;
    private final Function<UUID, List<Marker>> cores;
    private final BotMelee melee = new BotMelee(SWING_TICKS);
    private Block mining;
    private int spent;
    private int cooldown;

    AntwarBot(Supplier<List<Player>> players, Predicate<UUID> alive, BooleanSupplier sealed, List<Marker> diamonds,
              Function<UUID, List<Marker>> cores) {
        this.players = players;
        this.alive = alive;
        this.sealed = sealed;
        this.diamonds = diamonds;
        this.cores = cores;
    }

    @Override
    public void tick(BotBody body) {
        if (cooldown > 0) {
            cooldown--;
        }
        Player me = body.player();
        boolean hunting = !sealed.getAsBoolean();
        if (hunting && fight(body)) {
            return;
        }
        Block goal = goal(me, hunting);
        if (goal == null) {
            body.stop();
            return;
        }
        if (hunting && goal.getLocation().add(0.5, 0.5, 0.5).distanceSquared(me.getEyeLocation())
                <= CORE_REACH * CORE_REACH) {
            body.stop();
            if (cooldown == 0) {
                body.dig(goal);
                cooldown = SWING_TICKS;
            }
            return;
        }
        tunnel(body, goal);
    }

    private boolean fight(BotBody body) {
        Player me = body.player();
        for (Player other : players.get()) {
            if (other != me && alive.test(other.getUniqueId())
                    && other.getLocation().distanceSquared(me.getLocation()) <= REACH * REACH
                    && me.hasLineOfSight(other)) {
                body.select(SWORD);
                return melee.fight(body, other, REACH);
            }
        }
        return false;
    }

    private Block goal(Player me, boolean hunting) {
        return (hunting ? cores.apply(me.getUniqueId()) : diamonds).stream()
                .map(marker -> me.getWorld().getBlockAt((int) Math.floor(marker.x()), (int) Math.floor(marker.y()),
                        (int) Math.floor(marker.z())))
                .filter(block -> hunting || block.getType() == Material.DIAMOND_ORE
                        || block.getType() == Material.DEEPSLATE_DIAMOND_ORE)
                .min(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(me.getLocation())))
                .orElse(null);
    }

    /** Digs a two-high passage towards the goal, one stair step up or down at a time, and walks into it. */
    private void tunnel(BotBody body, Block goal) {
        body.select(PICKAXE);
        if (mining != null && !mining.isPassable() && spent++ < GIVE_UP_TICKS) {
            body.stop();
            // A client swings all the while the button is held on a block
            if (spent % SWING_EVERY == 0) {
                body.swing();
            }
            return;
        }
        Block feet = body.player().getLocation().add(0.0, 0.1, 0.0).getBlock();
        int dx = goal.getX() - feet.getX();
        int dz = goal.getZ() - feet.getZ();
        BlockFace way = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0 ? BlockFace.EAST : BlockFace.WEST)
                : (dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH);
        Block ahead = feet.getRelative(way);
        int rise = Integer.signum(goal.getY() - feet.getY());
        // Climbing keeps the block ahead as the step and clears the room to jump onto it
        List<Block> room = rise > 0 && !ahead.isPassable()
                ? List.of(feet.getRelative(0, 2, 0), ahead.getRelative(0, 1, 0), ahead.getRelative(0, 2, 0))
                : rise < 0
                ? List.of(ahead.getRelative(BlockFace.UP), ahead, ahead.getRelative(BlockFace.DOWN))
                : List.of(ahead.getRelative(BlockFace.UP), ahead);
        for (Block block : room) {
            if (!block.isPassable()) {
                mining = block;
                spent = 0;
                body.stop();
                body.dig(block);
                return;
            }
        }
        mining = null;
        body.walkTo(ahead.getX() + 0.5, ahead.getZ() + 0.5, false);
    }
}
