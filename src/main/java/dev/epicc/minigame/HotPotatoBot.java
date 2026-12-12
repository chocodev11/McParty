package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The holder runs at the nearest living player and throws the potato; everyone else keeps away from the holder. */
final class HotPotatoBot implements BotBrain {

    private static final double THROW_RANGE = 5.0;
    private static final int THROW_COOLDOWN_TICKS = 15;

    private final MatchScope scope;
    private final Predicate<UUID> alive;
    private final Supplier<UUID> holder;
    private final BotRoamer roamer;
    private int cooldown;

    HotPotatoBot(MatchScope scope, Predicate<UUID> alive, Supplier<UUID> holder, BotRoamer roamer) {
        this.scope = scope;
        this.alive = alive;
        this.holder = holder;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (cooldown > 0) {
            cooldown--;
        }
        UUID holderId = holder.get();
        if (me.getUniqueId().equals(holderId)) {
            Player target = nearestOther(me);
            if (target == null) {
                return;
            }
            double distance = body.walkTo(target.getX(), target.getZ(), true);
            if (distance < THROW_RANGE && cooldown == 0) {
                body.aim(target);
                body.use();
                cooldown = THROW_COOLDOWN_TICKS;
            }
            return;
        }
        Player carrier = holderId == null ? null : scope.onlinePlayers().stream()
                .filter(player -> player.getUniqueId().equals(holderId)).findFirst().orElse(null);
        if (carrier == null) {
            roamer.roam(body, false);
            return;
        }
        roamer.flee(body, carrier.getX(), carrier.getZ(), true);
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
