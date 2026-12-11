package dev.epicc.minigame;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.entity.WardenAngerChangeEvent;
import org.bukkit.GameMode;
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
import org.bukkit.event.block.BlockReceiveGameEvent;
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

    /** The player's scope while gameplay is live; a frozen scope (INTRO, END) swallows the input. */
    private MatchScope liveScopeOf(Player player, Cancellable event) {
        MatchScope scope = scopeOf(player);
        if (scope == null) {
            return null;
        }
        if (scope.frozen()) {
            event.setCancelled(true);
            return null;
        }
        return scope;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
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
        if (scope.frozen()) {
            event.setCancelled(true);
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

    /** Frozen players keep their X/Z but may still look around and fall. Teleports are separate events. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFrozenMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) {
            return;
        }
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope == null || event.getPlayer().getGameMode() == GameMode.SPECTATOR
                || !scope.frozen() && !scope.held(event.getPlayer().getUniqueId())) {
            return;
        }
        Location held = to.clone();
        held.setX(from.getX());
        held.setZ(from.getZ());
        event.setTo(held);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null && !scope.frozen()) {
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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null && !scope.frozen()) {
            scope.listener().onJump(event);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameEvent(BlockReceiveGameEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        MatchScope scope = scopeOf(player);
        if (scope != null && !scope.frozen()) {
            scope.listener().onGameEvent(player, event);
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
    public void onWardenAnger(WardenAngerChangeEvent event) {
        MatchScope owner = byEntity.get(event.getEntity().getUniqueId());
        if (owner != null) {
            owner.listener().onWardenAnger(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        MatchScope scope = scopeOf(event.getPlayer());
        if (scope != null && scope.inventoryLocked()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            MatchScope scope = scopeOf(player);
            if (scope != null && scope.inventoryLocked()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        detach(event.getPlayer());
    }
}
