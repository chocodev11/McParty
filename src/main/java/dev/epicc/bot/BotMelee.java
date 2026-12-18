package dev.epicc.bot;

import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Close combat as people play it: keep the crosshair on the target, circle it with a strafe key that switches
 * every second or so (never towards a drop), press in while out of reach, and swing once the weapon is ready
 * and the target sits under the crosshair.
 * <p>
 * The fight starts a little before the reach and lets go a little past it, so a target that steps in and out of
 * reach does not flip the bot between its walk and the fight, nor turn its head away and back. A target that stays
 * just out of reach, across a gap or behind a wall, is given up after a while and taken again once in reach. Each
 * time the fight starts, the bot first waits out its reaction time.
 */
public final class BotMelee {

    /** The crosshair must be this close to the target's middle for a swing. */
    private static final double AIMED = 12.0;
    /** It presses in only once the head is round this far, or it would walk away from the target while turning. */
    private static final double TURNED = 45.0;
    /** Inside this share of the reach it stops pressing in and only circles. */
    private static final double CLOSE = 0.6;
    /** Blocks past the reach the fight still holds, with the head on the target. */
    private static final double FOLLOW = 2.0;
    /** Ticks spent past the reach, since the target was last in reach, before giving it up to the caller. */
    private static final int PATIENCE = 30;

    private final int swingTicks;
    private int cooldown;
    private int react;
    private int strafeTicks;
    private boolean strafeLeft;
    private int waited;
    private boolean engaged;
    private Player last;

    /** @param swingTicks the weapon's cooldown, which a swing waits out plus a little of the bot's own */
    public BotMelee(int swingTicks) {
        this.swingTicks = swingTicks;
    }

    /** @return false when the target is out of the fight, leaving the bot's movement to the caller */
    public boolean fight(BotBody body, Player target, double reach) {
        if (cooldown > 0) {
            cooldown--;
        }
        Player me = body.player();
        double distance = me.getLocation().distance(target.getLocation());
        boolean inReach = distance <= reach;
        if (target != last) {
            last = target;
            engaged = false;
            waited = 0;
        }
        if (inReach) {
            waited = 0;
        } else if (distance <= reach + FOLLOW) {
            waited++;
        }
        if (!inReach && (distance > reach + FOLLOW || waited > PATIENCE)) {
            engaged = false;
            return false;
        }
        if (!engaged) {
            engaged = true;
            react = body.style().reaction();
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        body.aim(target);
        if (--strafeTicks <= 0) {
            strafeLeft = random.nextBoolean();
            strafeTicks = random.nextInt(10, 30);
        }
        boolean left = strafeLeft && body.groundBeside(-90F);
        boolean right = !strafeLeft && body.groundBeside(90F);
        // A target across a gap is not worth walking off the edge for
        boolean press = distance > reach * CLOSE && body.aimed(TURNED) && !body.atEdge();
        body.keys(press, false, left, right, false, false);
        body.sprint(press);
        if (react > 0) {
            react--;
            return true;
        }
        if (inReach && cooldown == 0 && body.aimed(AIMED)) {
            body.attack(target);
            cooldown = swingTicks + random.nextInt(body.style().clickJitter() + 1);
        }
        return true;
    }
}
