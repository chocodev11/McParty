package dev.epicc.minigame.brawl;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBow;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotMelee;
import dev.epicc.bot.BotPath;
import dev.epicc.bot.BotRoamer;
import dev.epicc.minigame.MatchScope;
import org.bukkit.entity.Player;

import java.util.function.Predicate;

/**
 * Hunts the nearest rival: from further than a few blocks, with the arrows it has left and a clear line, it draws the
 * bow; otherwise it walks up and trades blows with the sword.
 */
final class BrawlBot implements BotBrain {

    private static final double REACH = 3.0;
    private static final int SWING_TICKS = 13;
    /** Closer than this a bow is no use, further than this a lead is a guess. */
    private static final double SHOOT_MIN = 8.0;
    private static final double SHOOT_MAX = 35.0;

    private final MatchScope scope;
    private final Predicate<Player> fightable;
    private final BotRoamer roamer;
    private final BotMelee melee = new BotMelee(SWING_TICKS);
    private final BotBow bow = new BotBow();
    private final BotPath path = new BotPath();

    BrawlBot(MatchScope scope, Predicate<Player> fightable, BotRoamer roamer) {
        this.scope = scope;
        this.fightable = fightable;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (scope.held(me.getUniqueId())) {
            body.stop();
            return;
        }
        Player rival = nearest(me);
        Player shot = bow.ready() && rival != null && inBowRange(me, rival) ? rival : null;
        boolean shooting = bow.drawing() || bow.ready() && shot != null;
        if (shooting) {
            body.select(BrawlMinigame.BOW_SLOT);
            body.stop();
        }
        bow.tick(body, () -> shot);
        if (shooting) {
            return;
        }
        body.select(BrawlMinigame.SWORD_SLOT);
        if (rival == null) {
            roamer.roam(body, true);
        } else if (!melee.fight(body, rival, REACH)) {
            path.follow(body, rival.getX(), rival.getY(), rival.getZ(), true, false);
        }
    }

    private static boolean inBowRange(Player me, Player rival) {
        double distance = me.getLocation().distanceSquared(rival.getLocation());
        return BrawlMinigame.arrows(me) > 0 && distance > SHOOT_MIN * SHOOT_MIN && distance < SHOOT_MAX * SHOOT_MAX
                && me.hasLineOfSight(rival);
    }

    private Player nearest(Player me) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player player : scope.onlinePlayers()) {
            double distance = player.getLocation().distanceSquared(me.getLocation());
            if (!player.equals(me) && distance < best && fightable.test(player)) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }
}
