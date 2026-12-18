package dev.epicc.minigame.chairs;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotPath;
import dev.epicc.bot.BotRoamer;
import dev.epicc.minigame.greybox.Marker;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Walks about while the music plays. When the chairs appear it takes a few ticks to notice, then runs for the nearest
 * free one and picks another as soon as somebody sits on its own.
 */
final class ChairsBot implements BotBrain {

    private static final int REACT_MIN = 4;
    private static final int REACT_MAX = 12;

    private final ChairsMinigame game;
    private final BotRoamer roamer;
    private final BotPath path = new BotPath();
    private Marker goal;
    private int react = -1;

    ChairsBot(ChairsMinigame game, BotRoamer roamer) {
        this.game = game;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        if (game.isSeated(me.getUniqueId())) {
            body.stop();
            return;
        }
        if (!game.claimOpen()) {
            react = -1;
            goal = null;
            roamer.roam(body, true);
            return;
        }
        if (react < 0) {
            react = ThreadLocalRandom.current().nextInt(REACT_MIN, REACT_MAX + 1);
        }
        if (react > 0) {
            react--;
            roamer.roam(body, true);
            return;
        }
        List<Marker> free = game.freeSeats();
        if (goal == null || !free.contains(goal)) {
            goal = nearest(free, me);
        }
        if (goal == null) {
            body.stop();
            return;
        }
        path.follow(body, goal.x(), goal.y(), goal.z(), true, false);
    }

    private static Marker nearest(List<Marker> seats, Player me) {
        Marker nearest = null;
        double best = Double.MAX_VALUE;
        for (Marker seat : seats) {
            double dx = seat.x() - me.getX();
            double dz = seat.z() - me.getZ();
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = seat;
            }
        }
        return nearest;
    }
}
