package dev.epicc.party;

import dev.epicc.config.PluginConfig;
import dev.epicc.minigame.MatchRules;
import dev.epicc.minigame.MinigameEventBus;
import dev.epicc.slime.SlimeWorldService;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

/**
 * Outside a match nobody gets hurt or hungry and nobody changes the map: in the hub, the lobby, on the board and in
 * an arena before its match starts and after it ends. Inside a match its {@link MatchRules} decide instead.
 */
public final class PartyProtectionListener implements Listener {

    private static final String BYPASS_PERMISSION = "mcparty.admin.bypass";

    private final LobbyMatchmaker lobbyMatchmaker;
    private final PartyManager parties;
    private final SlimeWorldService slime;
    private final MinigameEventBus matches;
    private final PluginConfig config;

    public PartyProtectionListener(
            LobbyMatchmaker lobbyMatchmaker,
            PartyManager parties,
            SlimeWorldService slime,
            MinigameEventBus matches,
            PluginConfig config
    ) {
        this.lobbyMatchmaker = lobbyMatchmaker;
        this.parties = parties;
        this.slime = slime;
        this.matches = matches;
        this.config = config;
    }

    private boolean guarded(Player player) {
        if (player == null || matches.inMatch(player)
                || player.getGameMode() == GameMode.CREATIVE && player.hasPermission(BYPASS_PERMISSION)) {
            return false;
        }
        World world = player.getWorld();
        return slime.isInstanceWorld(world)
                || world.getName().equals(config.fallbackWorld())
                || lobbyMatchmaker.isLobbyWorld(world)
                || parties.inPlayArea(player);
    }

    private void deny(Player player, Cancellable event) {
        if (guarded(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent hit) {
            deny(playerBehind(hit.getDamager()), event);
        }
        // The void and /kill still work, or a player under the hub would fall forever
        if (event.getEntity() instanceof Player player && event.getCause() != DamageCause.VOID
                && event.getCause() != DamageCause.KILL && guarded(player)) {
            event.setCancelled(true);
            player.setFallDistance(0.0f);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player player) {
            deny(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && event.getFoodLevel() < player.getFoodLevel()) {
            deny(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        deny(playerBehind(event.getEntity()), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        deny(event.getPlayer(), event);
    }

    /** Doors, chests, levers and tables stay shut. Plates still work, since the lobby parkour runs on them. */
    @SuppressWarnings("deprecation") // isInteractable misses item-driven uses, which are not block use anyway
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) {
            return;
        }
        Material type = event.getClickedBlock().getType();
        boolean denied = event.getAction() == Action.PHYSICAL
                ? type == Material.FARMLAND || type == Material.TURTLE_EGG
                : event.getAction() == Action.RIGHT_CLICK_BLOCK && type.isInteractable();
        if (denied && guarded(event.getPlayer())) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        deny(playerBehind(event.getRemover()), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        deny(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            deny(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        deny(event.getPlayer(), event);
    }

    /** The player who caused something done by {@code entity}: itself, or the shooter of a projectile. */
    private static Player playerBehind(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        return entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                ? shooter : null;
    }
}
