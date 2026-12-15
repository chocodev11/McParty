package dev.epicc.party;

import dev.epicc.board.economy.PrepItems;
import dev.epicc.config.MessageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.UUID;

/** Shared slot coordinates and skull rendering helpers for 36-slot {@code menu_bg} Chest GUIs. */
public final class PartyMenuSupport {

    public static final int SIZE = 36;
    static final int INFO_SLOT_START = 28;
    static final int INFO_SLOT_END = 31;
    static final int ACTION_SLOT_START = 33;
    static final int ACTION_SLOT_END = 34;

    public static final int[] GRID_SLOTS = {
            1, 2, 3, 4, 5, 6, 7,
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    private PartyMenuSupport() {
    }

    public static boolean isActionSlot(int slot) {
        return slot >= ACTION_SLOT_START && slot <= ACTION_SLOT_END;
    }

    public static void fillFooter(
            Inventory inventory,
            Component infoTitle,
            List<Component> infoLore,
            Component actionTitle,
            List<Component> actionLore
    ) {
        ItemStack infoBtn = PrepItems.invisibleButton(infoTitle, infoLore);
        for (int slot = INFO_SLOT_START; slot <= INFO_SLOT_END; slot++) {
            inventory.setItem(slot, infoBtn);
        }
        ItemStack actionBtn = PrepItems.invisibleButton(actionTitle, actionLore);
        for (int slot = ACTION_SLOT_START; slot <= ACTION_SLOT_END; slot++) {
            inventory.setItem(slot, actionBtn);
        }
    }

    public static ItemStack playerSkull(UUID playerId, Component displayName, List<Component> lore) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        skull.editMeta(SkullMeta.class, meta -> {
            Player online = Bukkit.getPlayer(playerId);
            if (online != null) {
                meta.setPlayerProfile(online.getPlayerProfile());
            } else {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(playerId));
            }
            meta.displayName(PrepItems.line(displayName));
            if (lore != null && !lore.isEmpty()) {
                meta.lore(lore.stream().map(PrepItems::line).toList());
            }
        });
        return skull;
    }

    static void addCloseButton(Inventory inventory, MessageService messages, Component infoTitle, List<Component> infoLore) {
        fillFooter(
                inventory,
                infoTitle,
                infoLore,
                messages.get("menu.close"),
                List.of(messages.get("menu.close-lore"))
        );
    }
}
