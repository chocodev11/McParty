package dev.epicc.minigame;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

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
    private final OwnFire ownFire;

    public MinigameEventBus(boolean packetEvents) {
        this.sight = new RacerSight(packetEvents);
        this.ownFire = new OwnFire(packetEvents);
        if (packetEvents) {
            EntityFlagsListener.register(sight, ownFire);
        }
    }

    public RacerSight sight() {
        return sight;
    }

    OwnFire ownFire() {
        return ownFire;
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
        return scope != null && scope.rules().fallDamage();
    }

    /** Whether a match owns this player, its INTRO and END phases included. */
    public boolean inMatch(Player player) {
        return scopeOf(player) != null;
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
            denyBlockUse(scope.rules(), event);
            scope.listener().onInteract(event);
        }
    }

    /**
     * Doors, chests, levers and tables, and plates under foot, unless the match allows block use. Only the block's
     * own use is denied: the event still runs, so a held blaster or potato fires through the session's hook.
     */
    @SuppressWarnings("deprecation") // isInteractable misses item-driven uses, which are not block use anyway
    private static void denyBlockUse(MatchRules rules, PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            Material type = block.getType();
            if (!rules.blockUse() || type == Material.FARMLAND || type == Material.TURTLE_EGG) {
                event.setUseInteractedBlock(Event.Result.DENY);
            }
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && !rules.blockUse() && block.getType().isInteractable()) {
            // Also stops placing against that block, which a building game can live with
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    /** A denied drop still reaches the session: Hot Potato throws on the drop key. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            if (!scope.rules().drops()) {
                event.setCancelled(true);
            }
            scope.listener().onDropItem(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope == null) {
            return;
        }
        if (!scope.rules().breaking() || scope.outsideArena(event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        scope.listener().onBlockBreak(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        MatchScope scope = liveScopeOf(player, event);
        if (scope == null) {
            return;
        }
        if (!scope.rules().pickups()) {
            event.setCancelled(true);
            return;
        }
        scope.listener().onPickupItem(player, event);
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
            } else if (event instanceof EntityDamageByEntityEvent hit && scopeOf(playerBehind(hit.getDamager())) != null) {
                // Item frames, armour stands and other scenery of the map
                event.setCancelled(true);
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
        if (!scope.rules().damage()) {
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
            if (!scope.rules().damage()) {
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

    /** A denied placement still reaches the session: Antwar primes the TNT a player tries to place. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null) {
            if (!scope.rules().placing() || scope.outsideArena(event.getBlock())) {
                event.setCancelled(true);
            }
            scope.listener().onBlockPlace(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null && (!scope.rules().placing() || scope.outsideArena(event.getBlock()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        MatchScope scope = liveScopeOf(event.getPlayer(), event);
        if (scope != null && (!scope.rules().placing() || scope.outsideArena(event.getBlock()))) {
            event.setCancelled(true);
        }
    }

    /** Vanilla knockback (combat games) scaled by the match; players bumping into each other are left alone. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getCause() == EntityKnockbackEvent.Cause.PUSH) {
            return;
        }
        MatchScope scope = scopeOf(player);
        if (scope == null) {
            return;
        }
        MatchRules rules = scope.rules();
        if (rules.knockbackHorizontal() != 1.0 || rules.knockbackVertical() != 1.0) {
            Vector knockback = event.getKnockback();
            event.setKnockback(new Vector(knockback.getX() * rules.knockbackHorizontal(),
                    knockback.getY() * rules.knockbackVertical(), knockback.getZ() * rules.knockbackHorizontal()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegainHealth(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        EntityRegainHealthEvent.RegainReason reason = event.getRegainReason();
        if (reason != EntityRegainHealthEvent.RegainReason.SATIATED && reason != EntityRegainHealthEvent.RegainReason.REGEN) {
            return;
        }
        MatchScope scope = scopeOf(player);
        if (scope != null && !scope.rules().regen()) {
            event.setCancelled(true);
        }
    }

    /** Item frames, armour stands, boats and the like belong to the map unless the match spawned them. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        denyScenery(event.getPlayer(), event.getRightClicked(), event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        denyScenery(event.getPlayer(), event.getRightClicked(), event);
    }

    private void denyScenery(Player player, Entity target, Cancellable event) {
        if (!(target instanceof Player) && !byEntity.containsKey(target.getUniqueId()) && scopeOf(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (scopeOf(playerBehind(event.getRemover())) != null) {
            event.setCancelled(true);
        }
    }

    /** Match mobs and match players' arrows neither trample crops nor press buttons and plates. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityInteract(EntityInteractEvent event) {
        if (fromMatch(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (fromMatch(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    private boolean fromMatch(Entity entity) {
        return byEntity.containsKey(entity.getUniqueId())
                || entity instanceof Projectile && scopeOf(playerBehind(entity)) != null;
    }

    /** The player who caused something done by {@code entity}: itself, or the shooter of a projectile. */
    private static Player playerBehind(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        return entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                ? shooter : null;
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
        if (scope != null && (scope.rules().inventoryLocked() || scope.spectating(event.getPlayer().getUniqueId()))) {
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
            if (spectating || scope.rules().inventoryLocked()) {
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
