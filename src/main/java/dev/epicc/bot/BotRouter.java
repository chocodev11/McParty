package dev.epicc.bot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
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
 */
final class BotRouter {

    private final Map<ServerLevel, Mob> planners = new ConcurrentHashMap<>();

    /** Cell centres from the bot to a goal; a route that cannot reach it ends at the closest cell it could. */
    List<Vector> route(ServerPlayer bot, double x, double y, double z) {
        ServerLevel level = bot.level();
        Mob planner = planners.computeIfAbsent(level,
                world -> (Mob) EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND));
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
