package dev.epicc.minigame;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single Bukkit listener shared by every running minigame. Events are routed to the
 * {@link MatchScope} that owns the player, so a server with many concurrent parties keeps
 * one handler per event type instead of one per session.
 */
public final class MinigameEventBus implements Listener {

    private final Map<UUID, MatchScope> byPlayer = new ConcurrentHashMap<>();
    /** Match-spawned entities (creepers, primed TNT) whose events belong to one scope. */
    private final Map<UUID, MatchScope> byEntity = new ConcurrentHashMap<>();

    private final RacerSight sight;

    public MinigameEventBus(RacerSight sight) {
        this.sight = sight;
    }

    public RacerSight sight() {
        return sight;
    }

    void register(MatchScope scope, Collection<UUID> playerIds) {
        for (UUID id : playerIds) {
            byPlayer.put(id, scope);
        }
    }

    void track(Entity entity, MatchScope scope) {
        byEntity.put(entity.getUniqueId(), scope);
    }

    void unregister(MatchScope scope) {
        byPlayer.values().removeIf(known -> known == scope);
        byEntity.values().removeIf(known -> known == scope);
    }

    void unregister(Player player, MatchScope scope) {
        byPlayer.remove(player.getUniqueId(), scope);
    }

    public void detach(Player player) {
        MatchScope scope = scopeOf(player);
        if (scope != null) scope.detach(player);
    }

    /** Fall damage is off in party worlds unless the player's match asked for it. */
    public boolean allowsFallDamage(Player player) {
        MatchScope scope = scopeOf(player);
        return scope != null && scope.fallDamageAllowed();
    }

    private MatchScope scopeOf(Player player) {
        return player == null ? null : byPlayer.get(player.getUniqueId());
    }

    /** The scope this player is playing in right now: none while it is frozen (INTRO, END) or once they spectate. */
    private MatchScope liveScopeOf(Player player) {
        MatchScope scope = scopeOf(player);
        return scope == null || scope.frozen() || scope.spectating(player.getUniqueId()) ? null : scope;
    }

    /** {@link #liveScopeOf(Player)}, swallowing the input of a match player who may not act. */
    private MatchScope liveScopeOf(Player player, Cancellable event) {
        MatchScope scope = liveScopeOf(player);
        if (scope == null && scopeOf(player) != null) {
            event.setCancelled(true);
        }
        return scope;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        MatchScope owner = scopeOf(event.getPlayer());
        if (owner != null && owner.spectating(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            owner.spectators().onInteract(event);
            return;
        }
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            scope.listener().onInteract(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            scope.listener().onDropItem(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            scope.listener().onBlockBreak(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        MatchScope scope = liveScopeOf(player, event);
        if (scope != null) {
            scope.listener().onPickupItem(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player shooter)) {
            return;
        }
        MatchScope scope = scopeOf(shooter);
        if (scope != null && !scope.frozen()) {
            scope.listener().onProjectileHit(shooter, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            MatchScope owner = byEntity.get(event.getEntity().getUniqueId());
            if (owner != null) {
                owner.listener().onTrackedDamage(event);
            }
            return;
        }
        MatchScope scope = scopeOf(victim);
        if (scope == null) {
            return;
        }
        if (liveScopeOf(victim, event) == null) {
            return;
        }
        scope.listener().onDamaged(victim, event);
        if (scope.damageProtected()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }
        MatchScope scope = liveScopeOf(attacker, event);
        if (scope != null) {
            scope.listener().onDamageByEntity(attacker, event);
            if (scope.damageProtected()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && scopeOf(player) != null) {
            event.setCancelled(true);
        }
    }

    /** Frozen and held players stand still by themselves ({@link PlayerRoots}); this stops a client that walks on. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFrozenMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) {
            return;
        }
        MatchScope scope = scopeOf(event.getPlayer());
        Location spot = scope == null ? null : scope.strayedFrom(event.getPlayer(), to);
        if (spot != null) {
            event.setTo(new Location(to.getWorld(), spot.getX(), to.getY(), spot.getZ(), to.getYaw(), to.getPitch()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null) {
            scope.teleported(event.getPlayer(), event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null) {
            scope.spectators().onStopWatching(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        MatchScope scope = liveScopeOf(event.getPlayer());
        if (scope != null) {
            scope.listener().onMove(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        MatchScope scope = byEntity.remove(event.getEntity().getUniqueId());
        if (scope == null) {
            return;
        }
        if (scope.frozen()) {
            // No session filter runs while frozen, so an unhandled blast would eat the scenery
            event.setCancelled(true);
            return;
        }
        scope.listener().onEntityExplode(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            scope.listener().onBlockPlace(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) {
            return;
        }
        MatchScope scope = liveScopeOf(shooter, event);
        if (scope != null) {
            scope.listener().onShootBow(shooter, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        MatchScope owner = byEntity.get(event.getEntity().getUniqueId());
        if (owner != null) {
            owner.listener().onTrackedTarget(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        MatchScope owner = byEntity.get(event.getEntity().getUniqueId());
        if (owner != null) {
            owner.listener().onTrackedCombust(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null && (scope.inventoryLocked() || scope.spectating(event.getPlayer().getUniqueId()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            MatchScope scope = scopeOf(player);
            if (scope == null) {
                return;
            }
            boolean spectating = scope.spectating(player.getUniqueId());
            if (spectating || scope.inventoryLocked()) {
                event.setCancelled(true);
            }
            if (spectating) {
                scope.spectators().onClick(player, event);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        detach(event.getPlayer());
    }
}
