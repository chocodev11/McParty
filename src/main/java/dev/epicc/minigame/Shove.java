package dev.epicc.minigame;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** A flat push away from a point, for games whose damage protection also cancels vanilla knockback. */
public final class Shove {

    private Shove() {
    }

    /**
     * Sets the victim's velocity straight away from {@code from}, scaled by the match's knockback rules; a victim on
     * that very spot goes along +X. The victim flashes and tilts as if hit, which a cancelled hit would not show.
     */
    public static void push(MatchScope scope, Player victim, Location from, double push, double lift) {
        Vector away = victim.getLocation().toVector().subtract(from.toVector()).setY(0.0);
        if (away.lengthSquared() < 1.0E-4) {
            away = new Vector(1.0, 0.0, 0.0);
        }
        // Where the blow came from relative to the victim's facing: 0 front, 90 right, 180 behind
        float relative = (float) Math.toDegrees(Math.atan2(away.getX(), -away.getZ())) - victim.getYaw();
        MatchRules rules = scope.rules();
        victim.setVelocity(away.normalize().multiply(push * rules.knockbackHorizontal())
                .setY(lift * rules.knockbackVertical()));
        victim.playHurtAnimation((relative % 360.0f + 360.0f) % 360.0f);
    }
}
