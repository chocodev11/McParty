package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Players who are out or done, as ghosts: they fly, see each other and faded racers translucent, and are hidden from
 * everyone still playing, so they cannot stop an arrow or block a bridge. Their compass lists the players left; a
 * click puts the camera behind that player's eyes and sneaking brings the ghost back.
 */
final class Spectators {

    private static final int COMPASS_SLOT = 0;
    private static final NamespacedKey COMPASS_MODEL = new NamespacedKey("mcparty", "spectate_compass");
    /** A ghost this far below the nearest player fell out of the arena and starts beside that player instead. */
    private static final double SUNK = 4.0;

    /** The open player list; the slot of a head is its index. */
    private static final class Menu implements InventoryHolder {
        private final List<UUID> targets;
        private final Inventory inventory;

        private Menu(Plugin plugin, List<Player> players, MessageService messages) {
            targets = players.stream().map(Player::getUniqueId).toList();
            inventory = plugin.getServer().createInventory(this, Math.ceilDiv(players.size(), 9) * 9,
                    messages.get("minigame.spectate-menu"));
            for (Player player : players) {
                inventory.addItem(head(player, messages));
            }
        }

        private static ItemStack head(Player player, MessageService messages) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(SkullMeta.class, meta -> {
                meta.setPlayerProfile(player.getPlayerProfile());
                meta.customName(messages.get("minigame.spectate-target", "player", player.getName())
                        .decoration(TextDecoration.ITALIC, false));
            });
            return head;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MatchScope scope;
    private final Plugin plugin;
    private final MessageService messages;
    private final Set<UUID> ghosts = new HashSet<>();
    /** The bar that names the watched player, for ghosts behind somebody's eyes. */
    private final Map<UUID, BossBar> watching = new HashMap<>();

    Spectators(MatchScope scope, Plugin plugin, MessageService messages) {
        this.scope = scope;
        this.plugin = plugin;
        this.messages = messages;
    }

    boolean contains(UUID playerId) {
        return ghosts.contains(playerId);
    }

    void add(Player player, boolean bot) {
        if (!ghosts.add(player.getUniqueId())) {
            return;
        }
        player.closeInventory();
        player.getInventory().clear();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        for (Player other : scope.onlinePlayers()) {
            if (other == player) {
                continue;
            }
            player.showPlayer(plugin, other);
            if (contains(other.getUniqueId())) {
                other.showPlayer(plugin, player);
                if (other.getGameMode() == GameMode.SPECTATOR && other.getSpectatorTarget() == player) {
                    other.setSpectatorTarget(null);
                }
            } else {
                other.hidePlayer(plugin, player);
            }
        }
        if (bot) {
            player.setGameMode(GameMode.SPECTATOR);
            return;
        }
        fade(player);
        player.setInvulnerable(true);
        player.setCollidable(false);
        player.setFireTicks(0);
        player.setHealth(player.getMaxHealth());
        player.setVelocity(new Vector());
        player.teleport(lookout(player));
        haunt(player);
    }

    /** Invisible, which the shared team of the HUD turns into translucent for everyone in the match. */
    static void fade(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0,
                false, false, false));
    }

    private void haunt(Player player) {
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(true);
        player.setFlying(true);
        ItemStack compass = new ItemStack(Material.COMPASS);
        compass.editMeta(meta -> {
            meta.itemName(messages.get("minigame.spectate-item"));
            meta.setItemModel(COMPASS_MODEL);
        });
        player.getInventory().setItem(COMPASS_SLOT, compass);
        player.getInventory().setHeldItemSlot(COMPASS_SLOT);
    }

    /** Where a new ghost starts: where they went out, unless that is in a pit below the others or inside a block. */
    private Location lookout(Player player) {
        Location at = player.getLocation();
        living().stream().map(Player::getLocation).min(Comparator.comparingDouble(at::distanceSquared))
                .filter(nearest -> at.getY() < nearest.getY() - SUNK)
                .ifPresent(nearest -> at.set(nearest.getX(), nearest.getY() + 2.0, nearest.getZ()));
        while (at.getY() < at.getWorld().getMaxHeight()
                && !(at.getBlock().isPassable() && at.clone().add(0.0, 1.0, 0.0).getBlock().isPassable())) {
            at.add(0.0, 1.0, 0.0);
        }
        return at;
    }

    private List<Player> living() {
        return scope.onlinePlayers().stream().filter(player -> !contains(player.getUniqueId())).toList();
    }

    void onInteract(PlayerInteractEvent event) {
        List<Player> living = living();
        if (event.getAction().isRightClick() && event.getMaterial() == Material.COMPASS && !living.isEmpty()) {
            event.getPlayer().openInventory(new Menu(plugin, living, messages).getInventory());
        }
    }

    void onClick(Player ghost, InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Menu menu) || event.getRawSlot() < 0
                || event.getRawSlot() >= menu.targets.size()) {
            return;
        }
        UUID targetId = menu.targets.get(event.getRawSlot());
        // closing an inventory is not allowed inside its own click
        scope.later(1L, () -> {
            ghost.closeInventory();
            living().stream().filter(player -> player.getUniqueId().equals(targetId)).findFirst()
                    .ifPresent(target -> watch(ghost, target));
        });
    }

    private void watch(Player ghost, Player target) {
        ghost.setGameMode(GameMode.SPECTATOR);
        ghost.setSpectatorTarget(target);
        BossBar bar = BossBar.bossBar(messages.get("minigame.spectate-bar", "player", target.getName()), 1.0f,
                BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        watching.put(ghost.getUniqueId(), bar);
        ghost.showBossBar(bar);
    }

    /** The camera is about to leave the watched player, by sneaking or because they are gone. */
    void onStopWatching(Player ghost) {
        BossBar bar = watching.remove(ghost.getUniqueId());
        if (bar == null) {
            return;
        }
        ghost.hideBossBar(bar);
        scope.later(1L, () -> {
            if (contains(ghost.getUniqueId()) && ghost.isOnline()) {
                haunt(ghost);
            }
        });
    }

    /** {@code player} leaves the match: nobody keeps watching them, and a ghost becomes solid again. */
    void remove(Player player) {
        for (Player other : scope.onlinePlayers()) {
            if (watching.containsKey(other.getUniqueId()) && player.equals(other.getSpectatorTarget())) {
                other.setSpectatorTarget(null);
            }
        }
        if (!ghosts.remove(player.getUniqueId())) {
            return;
        }
        BossBar bar = watching.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
        player.setInvulnerable(false);
        player.setCollidable(true);
    }
}
