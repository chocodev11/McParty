package dev.epicc.minigame.kingofthehill;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotBridge;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.kingofthehill.HillLayout.Checkpoint;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** Climbs island by island, bridging every gap with its wool, then holds the hill and punches whoever else is up. */
final class HillBot implements BotBrain {

    private static final int PUNCH_TICKS = 12;
    private static final double PUNCH_RANGE = 3.0;
    /** This close to a point there is nothing left to bridge, only a step or two up. */
    private static final double ARRIVING = 4.0;

    private final HillLayout layout;
    private final ToIntFunction<UUID> stages;
    private final BotBridge bridge = new BotBridge(true);
    private int cooldown;

    HillBot(HillLayout layout, ToIntFunction<UUID> stages) {
        this.layout = layout;
        this.stages = stages;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (cooldown > 0) {
            cooldown--;
        }
        if (layout.onSummit(me.getX(), me.getY(), me.getZ()) && punch(body)) {
            return;
        }
        if (layout.onHill(me.getX(), me.getY(), me.getZ())) {
            body.stop();
            return;
        }
        Marker goal = goal(me);
        if (distance(me, goal) < ARRIVING * ARRIVING) {
            body.walkTo(goal.x(), goal.z(), false);
            return;
        }
        bridge.step(body, goal.x(), goal.y(), goal.z());
    }

    /** The next island of the climb, the nearer one where there are two, and the hill after the last. */
    private Marker goal(Player me) {
        int next = stages.applyAsInt(me.getUniqueId()) + 1;
        return layout.checkpoints().stream()
                .filter(checkpoint -> checkpoint.stage() == next)
                .min(Comparator.comparingDouble(checkpoint -> distance(me, checkpoint.pose())))
                .map(Checkpoint::pose)
                .orElse(layout.hill());
    }

    private static double distance(Player me, Marker point) {
        double dx = point.x() - me.getX();
        double dz = point.z() - me.getZ();
        return dx * dx + dz * dz;
    }

    private boolean punch(BotBody body) {
        Player me = body.player();
        for (Entity entity : me.getNearbyEntities(PUNCH_RANGE, 1.5, PUNCH_RANGE)) {
            if (!(entity instanceof Player other) || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            body.stop();
            body.aim(other);
            if (cooldown == 0) {
                body.attack(other);
                cooldown = PUNCH_TICKS;
            }
            return true;
        }
        return false;
    }
}
