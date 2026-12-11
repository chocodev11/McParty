package dev.epicc.slime;

import dev.epicc.minigame.MinigameEventBus;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * No fall damage inside McParty slime instance worlds (hops, pads, mis-jumps), except in a minigame that wants it.
 */
public final class SlimeFallDamageListener implements Listener {

    private final SlimeWorldService slime;
    private final MinigameEventBus minigameEvents;

    public SlimeFallDamageListener(SlimeWorldService slime, MinigameEventBus minigameEvents) {
        this.slime = slime;
        this.minigameEvents = minigameEvents;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!slime.isInstanceWorld(player.getWorld()) || minigameEvents.allowsFallDamage(player)) {
            return;
        }
        event.setCancelled(true);
        player.setFallDistance(0f);
    }
}
