package dev.epicc.minigame.lasertag;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import dev.epicc.minigame.MatchScope;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/** Stops to shoot the nearest player it can see, and roams the yard otherwise. */
final class LaserTagBot implements BotBrain {

    private final MatchScope scope;
    private final Predicate<Player> taggable;
    private final double range;
    private final BotRoamer roamer;

    LaserTagBot(MatchScope scope, Predicate<Player> taggable, double range, BotRoamer roamer) {
        this.scope = scope;
        this.taggable = taggable;
        this.range = range;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        Player me = body.player();
        Player target = null;
        double best = range * range;
        for (Player player : scope.onlinePlayers()) {
            double distance = player.getLocation().distanceSquared(me.getLocation());
            if (!player.equals(me) && distance < best && taggable.test(player) && me.hasLineOfSight(player)) {
                best = distance;
                target = player;
            }
        }
        if (target == null) {
            roamer.roam(body, true);
            return;
        }
        body.stop();
        // Eye to eye is the line that was checked; cover may still hide the rest of the target
        Location eye = target.getEyeLocation();
        body.face(eye.getX(), eye.getY(), eye.getZ());
        // Misses a few shots, like a person would
        if (ThreadLocalRandom.current().nextInt(4) != 0) {
            body.use();
        }
    }
}
