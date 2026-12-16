package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Race hotbar and finish: a reset item back to the last checkpoint, a switch that hides the other racers, and a
 * short celebration before a finisher turns spectator. Use it with {@link MatchScope#lockInventory()}: the items are
 * told apart by their material.
 */
public final class RaceKit {

    private static final int TOGGLE_SLOT = 8;
    private static final long CELEBRATION_TICKS = 40L;
    private static final Title.Times TITLE_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1800), Duration.ofMillis(300));

    private final MatchScope scope;
    private final MessageService messages;
    private final Plugin plugin;
    private final int resetCooldownTicks;
    private final RacerSight sight;
    private final Map<UUID, RacerSight.Mode> modes = new HashMap<>();

    public RaceKit(MatchScope scope, MinigameContext context, int resetCooldownTicks) {
        this.scope = scope;
        this.messages = context.messages();
        this.plugin = context.plugin();
        this.resetCooldownTicks = resetCooldownTicks;
        this.sight = context.events().sight();
    }

    public void giveReset(Player player, int slot) {
        player.getInventory().setItem(slot, item(Material.LIME_DYE, "checkpoint_flag", "minigame.race-item-reset"));
    }

    public void giveToggle(Player player) {
        player.getInventory().setItem(TOGGLE_SLOT, toggleItem(base()));
    }

    /** Handles a click with one of the kit's items; {@code reset} runs when the reset item is ready. */
    public void onInteract(PlayerInteractEvent event, Consumer<Player> reset) {
        ItemStack item = event.getItem();
        if (item == null || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        switch (item.getType()) {
            case LIME_DYE -> {
                event.setCancelled(true);
                if (event.getAction().isRightClick() && !player.hasCooldown(Material.LIME_DYE)) {
                    player.setCooldown(Material.LIME_DYE, resetCooldownTicks);
                    reset.accept(player);
                }
            }
            case ENDER_EYE, PHANTOM_MEMBRANE, ENDER_PEARL -> {
                event.setCancelled(true);
                if (event.getAction().isRightClick()) {
                    toggle(player);
                }
            }
            default -> {
            }
        }
    }

    /** How the others look before the switch is used. */
    private RacerSight.Mode base() {
        return scope.faded() ? RacerSight.Mode.FADED : RacerSight.Mode.SHOWN;
    }

    /** Plain, translucent, hidden and round again; without PacketEvents only between the start look and hidden. */
    private RacerSight.Mode next(RacerSight.Mode mode) {
        if (!sight.canFade()) {
            return mode == RacerSight.Mode.HIDDEN ? base() : RacerSight.Mode.HIDDEN;
        }
        return switch (mode) {
            case SHOWN -> RacerSight.Mode.FADED;
            case FADED -> RacerSight.Mode.HIDDEN;
            case HIDDEN -> RacerSight.Mode.SHOWN;
        };
    }

    private void toggle(Player viewer) {
        RacerSight.Mode mode = next(modes.getOrDefault(viewer.getUniqueId(), base()));
        modes.put(viewer.getUniqueId(), mode);
        List<Player> racers = scope.onlinePlayers().stream()
                .filter(other -> other != viewer && !scope.spectating(other.getUniqueId()))
                .toList();
        sight.apply(plugin, viewer, racers, mode);
        viewer.getInventory().setItem(TOGGLE_SLOT, toggleItem(mode));
        viewer.playSound(viewer, Sound.UI_BUTTON_CLICK, 0.5f, mode == RacerSight.Mode.HIDDEN ? 0.8f : 1.2f);
    }

    /** Shows the current look; its name says what the next click does. */
    private ItemStack toggleItem(RacerSight.Mode mode) {
        String action = switch (next(mode)) {
            case SHOWN -> "minigame.race-item-show";
            case FADED -> "minigame.race-item-fade";
            case HIDDEN -> "minigame.race-item-hide";
        };
        return switch (mode) {
            case SHOWN -> item(Material.ENDER_EYE, "ui_players_shown", action);
            case FADED -> item(Material.PHANTOM_MEMBRANE, "ui_players_faded", action);
            case HIDDEN -> item(Material.ENDER_PEARL, "ui_players_hidden", action);
        };
    }

    /** Announces a finisher and lets them watch as a spectator after two seconds. */
    public void celebrate(Player player, int place, long ticks) {
        UUID id = player.getUniqueId();
        String time = RaceTracker.time(ticks);
        player.showTitle(Title.title(
                messages.get("minigame.race-finish-title", "place", Integer.toString(place)),
                messages.get("minigame.race-finish-subtitle", "time", time), TITLE_TIMES));
        Location at = player.getLocation().add(0.0, 1.2, 0.0);
        player.getWorld().spawnParticle(Particle.FIREWORK, at, 60, 0.3, 0.5, 0.3, 0.15);
        player.getWorld().playSound(at, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.0f, 1.0f);
        scope.broadcast("minigame.race-finished", MessageService.ph("player", player.getName()),
                MessageService.ph("place", place), MessageService.ph("time", time));
        scope.later(CELEBRATION_TICKS, () -> {
            if (scope.contains(id)) {
                scope.spectate(id);
            }
        });
    }

    private ItemStack item(Material material, String model, String nameKey) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.itemName(messages.get(nameKey));
            meta.setItemModel(new NamespacedKey("mcparty", model));
        });
        return item;
    }
}
