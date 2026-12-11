package dev.epicc.minigame;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.entity.WardenAngerChangeEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * Gameplay hooks a session receives from {@link MinigameEventBus} through its {@link MatchScope}.
 * Sessions never register their own Bukkit listener; the bus routes by player so one handler
 * per event type serves every running match.
 * <p>
 * Add a hook here (and a matching handler on the bus) when a new minigame needs another event.
 */
public interface MatchListener {

    /** For sessions that need no gameplay events. */
    MatchListener NONE = new MatchListener() {
    };

    /** Called when a player disconnects or leaves the owning party. */
    default void onQuit(Player player) {
    }

    default void onInteract(PlayerInteractEvent event) {
    }

    default void onDropItem(PlayerDropItemEvent event) {
    }

    default void onBlockBreak(BlockBreakEvent event) {
    }

    default void onPickupItem(Player player, EntityPickupItemEvent event) {
    }

    /** {@code attacker} is the match player who caused the entity damage. */
    default void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
    }

    /** {@code shooter} is the match player who fired the projectile. */
    default void onProjectileHit(Player shooter, ProjectileHitEvent event) {
    }

    default void onMove(PlayerMoveEvent event) {
    }

    /** The exploding entity was spawned by this match and registered with {@link MatchScope#track}. */
    default void onEntityExplode(EntityExplodeEvent event) {
    }

    default void onBlockPlace(BlockPlaceEvent event) {
    }

    /**
     * Any damage to a match player, also while {@link MatchScope#protectFromDamage()} is on: the protection
     * cancels it afterwards. Check {@code event.isCancelled()} where another rule may already have stopped it.
     */
    default void onDamaged(Player victim, EntityDamageEvent event) {
    }

    default void onShootBow(Player shooter, EntityShootBowEvent event) {
    }

    default void onJump(PlayerJumpEvent event) {
    }

    /** A vibration (sculk sensor, Warden) caused by {@code player}. */
    default void onGameEvent(Player player, BlockReceiveGameEvent event) {
    }

    /** Damage to an entity registered with {@link MatchScope#track}. */
    default void onTrackedDamage(EntityDamageEvent event) {
    }

    /** A tracked mob picks or drops a target. */
    default void onTrackedTarget(EntityTargetEvent event) {
    }

    default void onTrackedCombust(EntityCombustEvent event) {
    }

    /** A tracked Warden's anger toward an entity changes. */
    default void onWardenAnger(WardenAngerChangeEvent event) {
    }
}
