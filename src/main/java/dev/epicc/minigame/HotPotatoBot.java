package dev.epicc.minigame;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/** A holder runs at the nearest player without a potato and throws; everyone else keeps away from the nearest holder. */
final class HotPotatoBot implements BotBrain {

    private static final double THROW_RANGE = 9.0;
    private static final int THROW_COOLDOWN_TICKS = 15;
    private static final double THROW_AIMED = 10.0;
    private static final double HOP_ROOM = 5.0;

    private final MatchScope scope;
    private final Predicate<UUID> alive;
    private final Predicate<UUID> holds;
    private final BotRoamer roamer;
    private int cooldown;

    HotPotatoBot(MatchScope scope, Predicate<UUID> alive, Predicate<UUID> holds, BotRoamer roamer) {
        this.scope = scope;
        this.alive = alive;
        this.holds = holds;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (cooldown > 0) {
            cooldown--;
        }
        if (holds.test(me.getUniqueId())) {
            Player target = nearest(me, false);
            if (target == null) {
                return;
            }
            double distance = body.walkTo(target.getX(), target.getZ(), true);
            if (distance > HOP_ROOM) {
                body.hop();
            }
            if (distance < THROW_RANGE) {
                body.aim(target);
                if (cooldown == 0 && body.aimed(THROW_AIMED)) {
                    body.use();
                    cooldown = THROW_COOLDOWN_TICKS + ThreadLocalRandom.current().nextInt(body.style().clickJitter() + 1);
                }
            }
            return;
        }
        Player carrier = nearest(me, true);
        if (carrier == null) {
            roamer.roam(body, false);
            return;
        }
        roamer.flee(body, carrier.getX(), carrier.getZ(), true);
    }

    private Player nearest(Player me, boolean holder) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (player.equals(me) || !alive.test(id) || holds.test(id) != holder) {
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
