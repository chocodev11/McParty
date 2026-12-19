package dev.epicc.minigame.lasertag;

import dev.epicc.bot.BotBody;
import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotRoamer;
import dev.epicc.minigame.MatchScope;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Plays like a casual player: it looks around for rivals only every few ticks, takes its reaction time and a moment
 * to settle before the first shot, aims at the body with a hand that sways, and pulls the trigger only once the
 * crosshair is roughly on target, so shots at far or moving rivals often miss and cost the long miss cooldown. It
 * strafes while it shoots and roams the yard otherwise.
 */
final class LaserTagBot implements BotBrain {

    /** Ticks between looks around; a look casts a ray at every rival in range. */
    private static final int SCAN_TICKS = 5;
    /** Out of sight this long, a target is given up. */
    private static final int LOST_TICKS = 15;
    /** Settling time before the first shot at a new target, on top of the bot's reaction. */
    private static final int SETTLE_MIN = 6;
    private static final int SETTLE_MAX = 16;
    /** Fires only with the crosshair this close to the aim point, and then not on every tick. */
    private static final double TRIGGER_ANGLE = 3.5;
    private static final double TRIGGER_CHANCE = 0.3;
    /** How far from the middle of the target the aim point wanders. */
    private static final double SWAY = 0.45;

    private final MatchScope scope;
    private final Predicate<Player> taggable;
    /** No smoke cloud between the two players. */
    private final BiPredicate<Player, Player> clearOfSmoke;
    private final double range;
    private final BotRoamer roamer;
    private Player target;
    private int scan = ThreadLocalRandom.current().nextInt(SCAN_TICKS);
    private int react;
    private int unseen;
    private int swayTicks;
    private double swayX;
    private double swayY;
    private double swayZ;
    private int strafeTicks;
    private int strafe;

    LaserTagBot(MatchScope scope, Predicate<Player> taggable, BiPredicate<Player, Player> clearOfSmoke, double range,
                BotRoamer roamer) {
        this.scope = scope;
        this.taggable = taggable;
        this.clearOfSmoke = clearOfSmoke;
        this.range = range;
        this.roamer = roamer;
    }

    @Override
    public void tick(BotBody body) {
        if (--scan <= 0) {
            scan = SCAN_TICKS;
            lookAround(body);
        }
        if (target == null || !target.isValid() || !taggable.test(target)) {
            target = null;
            roamer.roam(body, true);
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (--swayTicks <= 0) {
            swayTicks = random.nextInt(8, 20);
            swayX = random.nextDouble(-SWAY, SWAY);
            swayY = random.nextDouble(-SWAY, SWAY) * 0.6;
            swayZ = random.nextDouble(-SWAY, SWAY);
        }
        Vector center = target.getBoundingBox().getCenter();
        body.face(center.getX() + swayX, center.getY() + swayY, center.getZ() + swayZ);
        strafe(body, random);
        if (react > 0) {
            react--;
            return;
        }
        if (unseen == 0 && body.aimed(TRIGGER_ANGLE) && random.nextDouble() < TRIGGER_CHANCE) {
            body.use();
        }
    }

    private boolean sees(Player me, Player other) {
        return me.hasLineOfSight(other) && clearOfSmoke.test(me, other);
    }

    /** Sticks with a target while it stays in sight; only then looks for the nearest other one. */
    private void lookAround(BotBody body) {
        Player me = body.player();
        if (target != null && target.isValid() && taggable.test(target)
                && target.getLocation().distanceSquared(me.getLocation()) < range * range && sees(me, target)) {
            unseen = 0;
            return;
        }
        Player seen = null;
        double best = range * range;
        for (Player player : scope.onlinePlayers()) {
            double distance = player.getLocation().distanceSquared(me.getLocation());
            if (!player.equals(me) && distance < best && taggable.test(player) && sees(me, player)) {
                best = distance;
                seen = player;
            }
        }
        if (seen == null) {
            unseen += SCAN_TICKS;
            if (unseen >= LOST_TICKS) {
                target = null;
            }
            return;
        }
        unseen = 0;
        if (seen != target) {
            target = seen;
            react = body.style().reaction() + ThreadLocalRandom.current().nextInt(SETTLE_MIN, SETTLE_MAX + 1);
        }
    }

    /** Steps left, right or holds still, a second or so at a time, closing in on a far target. */
    private void strafe(BotBody body, ThreadLocalRandom random) {
        if (--strafeTicks <= 0) {
            strafeTicks = random.nextInt(10, 30);
            strafe = random.nextInt(3);
        }
        boolean far = target.getLocation().distanceSquared(body.player().getLocation()) > range * range * 0.36;
        body.keys(far, false, strafe == 0 && body.groundBeside(-90F), strafe == 1 && body.groundBeside(90F),
                false, false);
        body.sprint(false);
    }
}
