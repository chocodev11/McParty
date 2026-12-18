package dev.epicc.bot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plans walking routes with the pathfinder of a zombie that is never added to the world, so there is nothing to
 * see, tick or clean up beyond forgetting it when its world unloads. A zombie is as big as a player.
 * <p>
 * Planning runs on the main thread, so only a few routes are planned per tick across every bot of every match;
 * the others wait a tick, which also spreads bots that all start at once over several ticks.
 */
final class BotRouter {

    private static final int ROUTES_PER_TICK = 4;
    /**
     * Deepest drop a route may take. A mob without a target drops three, which keeps a bot on a ledge four above
     * where it wants to be, as on the Skywars forge; a player takes that drop for half a heart.
     */
    private static final int MAX_DROP = 4;
    /**
     * Longest walk a route may take. A zombie plans no farther than its follow range of 35, so a road that doubles
     * back round a hairpin, as on the Speed Race pass, never reached the next checkpoint and the route ended at the
     * bank between the two legs.
     */
    private static final float MAX_WALK = 96;

    private final Map<ServerLevel, Mob> planners = new ConcurrentHashMap<>();
    private int planned;

    void newTick() {
        planned = 0;
    }

    /**
     * Cell centres from the bot to a goal; a route that cannot reach it ends at the closest cell it could. Null when
     * this tick's share of planning is used up.
     */
    List<Vector> route(ServerPlayer bot, double x, double y, double z) {
        if (planned >= ROUTES_PER_TICK) {
            return null;
        }
        planned++;
        ServerLevel level = bot.level();
        Mob planner = planners.computeIfAbsent(level, world -> {
            Zombie zombie = new Zombie(EntityType.ZOMBIE, world) {
                @Override
                public int getMaxFallDistance() {
                    return MAX_DROP;
                }
            };
            zombie.getNavigation().setRequiredPathLength(MAX_WALK);
            return zombie;
        });
        planner.setPos(bot.getX(), bot.getY(), bot.getZ());
        planner.setOnGround(true);
        Path path = planner.getNavigation().createPath(BlockPos.containing(x, y, z), 1);
        if (path == null) {
            return List.of();
        }
        List<Vector> cells = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            cells.add(new Vector(node.x + 0.5, node.y, node.z + 0.5));
        }
        return cells;
    }

    void forget(ServerLevel level) {
        planners.remove(level);
    }
}
