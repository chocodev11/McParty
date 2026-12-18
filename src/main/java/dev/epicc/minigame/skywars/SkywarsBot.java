package dev.epicc.minigame.skywars;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotBridge;
import dev.epicc.bot.BotMelee;
import dev.epicc.minigame.greybox.Marker;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Bridges to the nearest middle chest while nobody can be hurt, then to the nearest opponent, and cuts at them.
 * The sword comes out a little before the reach (see {@link BotMelee}), so the end of a bridge turns the bot round
 * to face the opponent instead of backing into them.
 */
final class SkywarsBot implements BotBrain {

    /** Kit slots, in the order the kit is handed out. */
    private static final int SWORD = 0;
    private static final int BLOCKS = 1;
    private static final int SWING_TICKS = 13;
    private static final double REACH = 3.2;
    /** This close to its middle chest it waits there for the fight. */
    private static final double ARRIVED = 2.0;

    private final Supplier<List<Player>> players;
    private final Predicate<UUID> alive;
    private final BooleanSupplier fighting;
    private final SkywarsLayout layout;
    private final BotBridge bridge = new BotBridge(false);
    private final BotMelee melee = new BotMelee(SWING_TICKS);

    SkywarsBot(Supplier<List<Player>> players, Predicate<UUID> alive, BooleanSupplier fighting, SkywarsLayout layout) {
        this.players = players;
        this.alive = alive;
        this.fighting = fighting;
        this.layout = layout;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        Player target = fighting.getAsBoolean() ? nearest(me) : null;
        if (target == null) {
            toMiddle(body);
            return;
        }
        if (melee.fight(body, target, REACH)) {
            body.select(SWORD);
            return;
        }
        body.select(BLOCKS);
        bridge.step(body, target.getX(), target.getY(), target.getZ());
    }

    /** The middle holds the better loot and is where the others go: wait there, near the border's centre. */
    private void toMiddle(BotBody body) {
        Player me = body.player();
        Marker chest = layout.middleChests().stream()
                .min(Comparator.comparingDouble(marker -> distanceSquared(me, marker.x(), marker.z())))
                .orElse(null);
        double x = chest != null ? chest.x() : layout.centerX();
        double y = chest != null ? chest.y() : layout.groundY();
        double z = chest != null ? chest.z() : layout.centerZ();
        if (distanceSquared(me, x, z) <= ARRIVED * ARRIVED) {
            body.stop();
            return;
        }
        body.select(BLOCKS);
        bridge.step(body, x, y, z);
    }

    private static double distanceSquared(Player me, double x, double z) {
        double dx = x - me.getX();
        double dz = z - me.getZ();
        return dx * dx + dz * dz;
    }

    private Player nearest(Player me) {
        return players.get().stream()
                .filter(other -> other != me && alive.test(other.getUniqueId()))
                .min(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(me.getLocation())))
                .orElse(null);
    }
}
