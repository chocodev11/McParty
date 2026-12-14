package dev.epicc.party;

import dev.epicc.config.MessageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Custom 36-slot Chest GUI showing every player's board ranking, coins, space, and minigame wins. */
public final class StandingsMenu implements InventoryHolder {

    private static final Comparator<PartyPlayer> RANKING = Comparator
            .comparingInt(PartyPlayer::boardIndex).reversed()
            .thenComparing(Comparator.comparingInt(PartyPlayer::coins).reversed());

    private final Inventory inventory;

    private StandingsMenu(Component title) {
        this.inventory = Bukkit.createInventory(this, PartyMenuSupport.SIZE, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static StandingsMenu build(MessageService messages, PartyInstance instance, UUID viewerId) {
        StandingsMenu menu = new StandingsMenu(messages.guiTitle("gui_menu_bg", messages.get("menu.standings-title")));
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        ranked.sort(RANKING);

        int lastIndex = instance.slot() != null && !instance.slot().path().isEmpty()
                ? instance.slot().path().size() - 1
                : 0;
        int selfRank = 1;
        PartyPlayer self = null;

        int limit = Math.min(ranked.size(), PartyMenuSupport.GRID_SLOTS.length);
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer pp = ranked.get(i);
            int place = i + 1;
            if (pp.uuid().equals(viewerId)) {
                selfRank = place;
                self = pp;
            }
            if (i >= limit) {
                continue;
            }
            List<Component> lore = List.of(
                    messages.get("menu.standings-space",
                            "space", Integer.toString(pp.boardIndex()),
                            "total", Integer.toString(lastIndex)),
                    messages.get("menu.standings-coins", "coins", Integer.toString(pp.coins())),
                    messages.get("menu.standings-wins", "wins", Integer.toString(pp.minigameWins()))
            );
            menu.inventory.setItem(
                    PartyMenuSupport.GRID_SLOTS[i],
                    PartyMenuSupport.playerSkull(
                            pp.uuid(),
                            messages.get("menu.standings-entry",
                                    "place", Integer.toString(place),
                                    "player", pp.name()),
                            lore
                    )
            );
        }

        Component infoTitle = self == null
                ? messages.get("menu.standings-title")
                : messages.get("menu.standings-self",
                        "place", Integer.toString(selfRank),
                        "coins", Integer.toString(self.coins()));
        List<Component> infoLore = self == null
                ? List.of()
                : List.of(messages.get("menu.standings-space",
                        "space", Integer.toString(self.boardIndex()),
                        "total", Integer.toString(lastIndex)));
        PartyMenuSupport.addCloseButton(menu.inventory, messages, infoTitle, infoLore);
        return menu;
    }

    public static void open(Player player, MessageService messages, PartyInstance instance) {
        player.openInventory(build(messages, instance, player.getUniqueId()).getInventory());
    }
}
