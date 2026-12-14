package dev.epicc.party;

import dev.epicc.board.economy.PrepItems;
import dev.epicc.config.MessageService;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.lobby.parkour.ParkourLeaderboardEntry;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.OptionalLong;

/** Custom 36-slot Chest GUI showing Lobby Parkour Top 5 player heads, personal best, and quick start warp. */
public final class ParkourLeaderboardMenu implements InventoryHolder {

    private static final int[] PODIUM_SLOTS = {11, 12, 13, 14, 15};

    private final Inventory inventory;

    private ParkourLeaderboardMenu(Component title) {
        this.inventory = Bukkit.createInventory(this, PartyMenuSupport.SIZE, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static ParkourLeaderboardMenu build(
            MessageService messages,
            LobbyParkourService lobbyParkour,
            Player viewer
    ) {
        ParkourLeaderboardMenu menu = new ParkourLeaderboardMenu(
                messages.guiTitle("gui_menu_bg", messages.get("menu.parkour-title"))
        );
        List<ParkourLeaderboardEntry> top = lobbyParkour.cachedTop();
        for (int i = 0; i < PODIUM_SLOTS.length; i++) {
            int slot = PODIUM_SLOTS[i];
            if (i < top.size()) {
                ParkourLeaderboardEntry entry = top.get(i);
                String timeText = LobbyParkourService.formatTime(entry.bestTimeMs());
                menu.inventory.setItem(slot, PartyMenuSupport.playerSkull(
                        entry.playerId(),
                        messages.get("menu.parkour-entry",
                                "place", Integer.toString(i + 1),
                                "player", entry.playerName()),
                        List.of(messages.get("menu.parkour-time", "time", timeText))
                ));
            } else {
                menu.inventory.setItem(slot, PrepItems.invisibleButton(
                        messages.get("menu.parkour-empty", "place", Integer.toString(i + 1)),
                        List.of()
                ));
            }
        }

        OptionalLong best = lobbyParkour.cachedBestMs(viewer.getUniqueId());
        Component infoTitle = best.isPresent()
                ? messages.get("menu.parkour-self", "time", LobbyParkourService.formatTime(best.getAsLong()))
                : messages.get("menu.parkour-self-none");
        PartyMenuSupport.fillFooter(
                menu.inventory,
                infoTitle,
                List.of(),
                messages.get("menu.parkour-warp"),
                List.of(messages.get("menu.parkour-warp-lore"))
        );
        return menu;
    }

    public static void open(Player player, MessageService messages, LobbyParkourService lobbyParkour) {
        lobbyParkour.refreshLeaderboardCache();
        player.openInventory(build(messages, lobbyParkour, player).getInventory());
    }
}
