package dev.epicc.minigame;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** A flat push away from a point, for games whose damage protection also cancels vanilla knockback. */
public final class Shove {

    private Shove() {
    }

    /** Sets the victim's velocity straight away from {@code from}; a victim on that very spot goes along +X. */
    public static void push(Player victim, Location from, double push, double lift) {
        Vector away = victim.getLocation().toVector().subtract(from.toVector()).setY(0.0);
        if (away.lengthSquared() < 1.0E-4) {
            away = new Vector(1.0, 0.0, 0.0);
        }
        victim.setVelocity(away.normalize().multiply(push).setY(lift));
    }
}
