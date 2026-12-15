package dev.epicc.party;

import dev.epicc.board.economy.PrepItems;
import dev.epicc.config.MessageService;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Cauldron worn for a whole match by the last player of their previous one. */
public final class PunishmentHat {

    private static final String KEY = "punishment_hat";

    private PunishmentHat() {
    }

    /** Puts the hat on, unless the player already wears something. */
    public static boolean equip(Plugin plugin, MessageService messages, Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack worn = inventory.getHelmet();
        if (worn != null && !worn.isEmpty()) {
            return false;
        }
        ItemStack hat = new ItemStack(Material.CAULDRON);
        hat.editMeta(meta -> {
            meta.displayName(PrepItems.line(messages.get("punishment.hat-name")));
            meta.lore(messages.lore("punishment.hat-lore"));
        });
        hat.editPersistentDataContainer(pdc -> pdc.set(key(plugin), PersistentDataType.BYTE, (byte) 1));
        inventory.setHelmet(hat);
        return true;
    }

    public static boolean is(Plugin plugin, ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getPersistentDataContainer().has(key(plugin));
    }

    public static void strip(Plugin plugin, Player player) {
        if (is(plugin, player.getInventory().getHelmet())) {
            player.getInventory().setHelmet(null);
        }
    }

    private static NamespacedKey key(Plugin plugin) {
        return new NamespacedKey(plugin, KEY);
    }
}
