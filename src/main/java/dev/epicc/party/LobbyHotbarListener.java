package dev.epicc.party;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * Routes 3-phase hotbar interactions (Lobby, Board, Endgame) and handles custom Chest GUI menu
 * clicks ({@link StandingsMenu}, {@link MinigamesInfoMenu}, {@link ParkourLeaderboardMenu}).
 */
public final class LobbyHotbarListener implements Listener {

    private final LobbyHotbarService hotbar;
    private final PartyManager partyManager;

    public LobbyHotbarListener(LobbyHotbarService hotbar, PartyManager partyManager) {
        this.hotbar = hotbar;
        this.partyManager = partyManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() == Action.PHYSICAL) {
            return;
        }
        ItemStack stack = event.getItem();
        Optional<String> action = hotbar.actionOf(stack);
        if (action.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            triggerAction(event.getPlayer(), action.get());
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        Optional<String> action = hotbar.actionOf(player.getInventory().getItemInMainHand());
        if (action.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        triggerAction(player, action.get());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryHolder topHolder = event.getView().getTopInventory().getHolder(false);
        if (isPartyMenu(topHolder)) {
            event.setCancelled(true);
            if (!event.getView().getTopInventory().equals(event.getClickedInventory())) {
                return;
            }
            if (PartyMenuSupport.isActionSlot(event.getSlot())) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.75f, 1.1f);
                player.closeInventory();
                if (topHolder instanceof ParkourLeaderboardMenu) {
                    hotbar.warpToParkour(player);
                }
            }
            return;
        }

        if (hotbar.isLobbyItem(event.getCurrentItem()) || hotbar.isLobbyItem(event.getCursor())) {
            event.setCancelled(true);
            return;
        }
        if (event.getHotbarButton() >= 0
                && hotbar.isLobbyItem(player.getInventory().getItem(event.getHotbarButton()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (isPartyMenu(event.getView().getTopInventory().getHolder(false))
                || hotbar.isLobbyItem(event.getOldCursor())
                || hotbar.isLobbyItem(event.getCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (hotbar.isLobbyItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (hotbar.isLobbyItem(event.getMainHandItem()) || hotbar.isLobbyItem(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        hotbar.clearHotbar(event.getPlayer());
    }

    private void triggerAction(Player player, String action) {
        switch (action) {
            case LobbyHotbarService.ACTION_MINIGAMES -> hotbar.openMinigamesInfo(player);
            case LobbyHotbarService.ACTION_PARKOUR_TOP -> hotbar.openParkourTop(player);
            case LobbyHotbarService.ACTION_STANDINGS ->
                    partyManager.instanceOf(player.getUniqueId()).ifPresent(inst -> hotbar.openStandings(player, inst));
            case LobbyHotbarService.ACTION_PARKOUR -> hotbar.warpToParkour(player);
            case LobbyHotbarService.ACTION_START -> {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
                partyManager.start(player).ifPresent(player::sendMessage);
            }
            case LobbyHotbarService.ACTION_REQUEUE -> {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.25f);
                partyManager.requeuePlayer(player);
            }
            case LobbyHotbarService.ACTION_LEAVE -> {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 0.9f);
                partyManager.leave(player, false).ifPresent(player::sendMessage);
            }
            default -> {
            }
        }
    }

    private static boolean isPartyMenu(InventoryHolder holder) {
        return holder instanceof StandingsMenu
                || holder instanceof MinigamesInfoMenu
                || holder instanceof ParkourLeaderboardMenu;
    }
}
