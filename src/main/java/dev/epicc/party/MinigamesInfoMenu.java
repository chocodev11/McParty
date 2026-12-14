package dev.epicc.party;

import dev.epicc.board.economy.PrepItems;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Custom 36-slot Chest GUI listing active minigames and concise rule summaries. */
public final class MinigamesInfoMenu implements InventoryHolder {

    private final Inventory inventory;

    private MinigamesInfoMenu(Component title) {
        this.inventory = Bukkit.createInventory(this, PartyMenuSupport.SIZE, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static MinigamesInfoMenu build(MessageService messages, MinigameRegistry registry) {
        MinigamesInfoMenu menu = new MinigamesInfoMenu(
                messages.guiTitle("gui_menu_bg", messages.get("menu.minigames-title"))
        );
        List<Minigame> games = registry.realGames();
        int limit = Math.min(games.size(), PartyMenuSupport.GRID_SLOTS.length);
        for (int i = 0; i < limit; i++) {
            Minigame game = games.get(i);
            ItemStack item = new ItemStack(Material.PAPER);
            String modelId = messages.hasImage("mg_" + game.id()) ? "mg_" + game.id() : "ui_gamepad";
            item.editMeta(meta -> {
                meta.setItemModel(new NamespacedKey("mcparty", modelId));
                meta.displayName(PrepItems.line(messages.get("menu.minigame-name", "name", game.displayName())));
                String infoKey = "minigame.info." + game.id();
                String rawInfo = messages.raw(infoKey, "");
                Component desc = rawInfo.isEmpty() ? messages.get("menu.minigame-default-lore") : messages.get(infoKey);
                meta.lore(List.of(PrepItems.line(desc)));
            });
            menu.inventory.setItem(PartyMenuSupport.GRID_SLOTS[i], item);
        }

        PartyMenuSupport.addCloseButton(
                menu.inventory,
                messages,
                messages.get("menu.minigames-count", "count", Integer.toString(games.size())),
                List.of(messages.get("menu.minigames-hint"))
        );
        return menu;
    }

    public static void open(Player player, MessageService messages, MinigameRegistry registry) {
        player.openInventory(build(messages, registry).getInventory());
    }
}
