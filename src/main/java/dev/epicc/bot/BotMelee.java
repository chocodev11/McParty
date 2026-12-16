package dev.epicc.bot;

import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Close combat as people play it: keep the crosshair on the target, circle it with a strafe key that switches
 * every second or so (never towards a drop), press in while out of reach, and swing once the weapon is ready
 * and the target sits under the crosshair. A new target is only hit after the bot's reaction time.
 */
public final class BotMelee {

    /** The crosshair must be this close to the target's middle for a swing. */
    private static final double AIMED = 12.0;
    /** Inside this share of the reach it stops pressing in and only circles. */
    private static final double CLOSE = 0.6;

    private final int swingTicks;
    private int cooldown;
    private int react;
    private int strafeTicks;
    private boolean strafeLeft;
    private Player last;

    /** @param swingTicks the weapon's cooldown, which a swing waits out plus a little of the bot's own */
    public BotMelee(int swingTicks) {
        this.swingTicks = swingTicks;
    }

    /** @return false when the target is out of reach, leaving the bot's movement to the caller */
    public boolean fight(BotBody body, Player target, double reach) {
        if (cooldown > 0) {
            cooldown--;
        }
        Player me = body.player();
        double distance = me.getLocation().distance(target.getLocation());
        if (distance > reach) {
            last = null;
            return false;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (target != last) {
            last = target;
            react = body.style().reaction();
        }
        body.aim(target);
        if (--strafeTicks <= 0) {
            strafeLeft = random.nextBoolean();
            strafeTicks = random.nextInt(10, 30);
        }
        boolean left = strafeLeft && body.groundBeside(-90F);
        boolean right = !strafeLeft && body.groundBeside(90F);
        // A target across a gap is not worth walking off the edge for
        boolean press = distance > reach * CLOSE && !body.atEdge();
        body.keys(press, false, left, right, false, false);
        body.sprint(press);
        if (react > 0) {
            react--;
            return true;
        }
        if (cooldown == 0 && body.aimed(AIMED)) {
            body.attack(target);
            cooldown = swingTicks + random.nextInt(body.style().clickJitter() + 1);
        }
        return true;
    }
}
