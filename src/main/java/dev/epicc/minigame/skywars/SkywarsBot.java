package dev.epicc.minigame.skywars;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotBridge;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Waits out the grace period, then bridges to the nearest opponent with its kit and cuts at them. */
final class SkywarsBot implements BotBrain {

    /** Kit slots, in the order the kit is handed out. */
    private static final int SWORD = 0;
    private static final int BLOCKS = 1;
    private static final int SWING_TICKS = 13;
    private static final double REACH = 3.2;

    private final Supplier<List<Player>> players;
    private final Predicate<UUID> alive;
    private final BooleanSupplier fighting;
    private final BotBridge bridge = new BotBridge(false);
    private int cooldown;

    SkywarsBot(Supplier<List<Player>> players, Predicate<UUID> alive, BooleanSupplier fighting) {
        this.players = players;
        this.alive = alive;
        this.fighting = fighting;
    }

    @Override
    public void tick(BotBody body) {
        if (cooldown > 0) {
            cooldown--;
        }
        Player me = body.player();
        Player target = fighting.getAsBoolean() ? nearest(me) : null;
        if (target == null) {
            body.stop();
            return;
        }
        if (me.getLocation().distanceSquared(target.getLocation()) <= REACH * REACH) {
            body.stop();
            body.select(SWORD);
            body.aim(target);
            if (cooldown == 0) {
                body.attack(target);
                cooldown = SWING_TICKS;
            }
            return;
        }
        body.select(BLOCKS);
        bridge.step(body, target.getX(), target.getY(), target.getZ());
    }

    private Player nearest(Player me) {
        return players.get().stream()
                .filter(other -> other != me && alive.test(other.getUniqueId()))
                .min(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(me.getLocation())))
                .orElse(null);
    }
}
