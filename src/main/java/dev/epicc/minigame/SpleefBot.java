package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/** Closes in on the nearest living player and digs out the floor under their feet. */
final class SpleefBot implements BotBrain {

    private static final double DIG_RANGE = 3.8;
    private static final int DIG_COOLDOWN_TICKS = 5;
    private static final double DIG_AIMED = 15.0;

    private final MatchScope scope;
    private final Predicate<UUID> alive;
    private final BotRoamer roamer;
    private int cooldown;

    SpleefBot(MatchScope scope, Predicate<UUID> alive, BotRoamer roamer) {
        this.scope = scope;
        this.alive = alive;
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
        double distance = Math.hypot(target.getX() - me.getX(), target.getZ() - me.getZ());
        if (distance > DIG_RANGE - 1) {
            body.walkTo(target.getX(), target.getZ(), false);
        } else {
            body.stop();
        }
        Block floor = target.getLocation().subtract(0, 0.5, 0).getBlock();
        if (distance <= DIG_RANGE && floor.getType() != Material.AIR) {
            body.face(floor.getX() + 0.5, floor.getY() + 0.5, floor.getZ() + 0.5);
            if (cooldown == 0 && body.aimed(DIG_AIMED)) {
                body.dig(floor);
                cooldown = DIG_COOLDOWN_TICKS + ThreadLocalRandom.current().nextInt(body.style().clickJitter() + 1);
            }
        }
    }

    private Player nearestOther(Player me) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player player : scope.onlinePlayers()) {
            if (player.equals(me) || !alive.test(player.getUniqueId())) {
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
