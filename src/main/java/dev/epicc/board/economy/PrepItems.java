package dev.epicc.board.economy;

import dev.epicc.board.dice.DiceItems;
import dev.epicc.config.MessageService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Prep-phase hotbar items. They only mirror {@link BoardEconomy} state, so every tagged stack is
 * thrown away when the phase ends; nothing is ever read back from the inventory but the action.
 */
public final class PrepItems {

    private static final String KEY_ACTION = "board_prep_action";
    public static final String READY = "ready";
    static final String SHOP = "shop";
    static final String BOUNTY = "bounty";
    static final String USE_PREFIX = "use:";

    private PrepItems() {
    }

    public static ItemStack ready(Plugin plugin, MessageService messages, boolean done) {
        ItemStack stack = new ItemStack(done ? Material.GRAY_DYE : Material.LIME_DYE);
        stack.editMeta(meta -> {
            meta.displayName(line(messages.get(done ? "shop.item-ready-done" : "shop.item-ready")));
            meta.setItemModel(new NamespacedKey("mcparty", done ? "ui_ready_done" : "ui_ready"));
        });
        return tag(plugin, stack, READY);
    }

    public static ItemStack shop(Plugin plugin, MessageService messages) {
        ItemStack stack = new ItemStack(Material.EMERALD);
        stack.editMeta(meta -> {
            meta.displayName(line(messages.get("shop.item-shop")));
            meta.setItemModel(new NamespacedKey("mcparty", "ui_shop"));
        });
        return tag(plugin, stack, SHOP);
    }

    /** Puts this round's bounty on an opponent; greyed out once placed. */
    public static ItemStack bounty(Plugin plugin, MessageService messages, int price, boolean placed) {
        ItemStack stack = new ItemStack(placed ? Material.PAPER : Material.NAME_TAG);
        stack.editMeta(meta -> {
            meta.displayName(line(messages.get(placed ? "shop.item-bounty-done" : "shop.item-bounty",
                    "price", Integer.toString(price))));
            meta.lore(List.of(line(messages.get("shop.descriptions.bounty", "price", Integer.toString(price)))));
        });
        return tag(plugin, stack, BOUNTY);
    }

    /** Held units of {@code item}; right-click uses one. */
    public static ItemStack held(Plugin plugin, MessageService messages, ShopItem item, int usable, int locked) {
        ItemStack stack = icon(messages, item);
        stack.setAmount(Math.clamp(usable + locked, 1, stack.getMaxStackSize()));
        stack.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(4);
            lore.add(line(messages.get("shop.descriptions." + item.id())));
            lore.add(line(messages.get("shop.lore-owned", MessageService.ph("count", usable))));
            if (locked > 0) {
                lore.add(line(messages.get("shop.lore-locked", MessageService.ph("count", locked))));
            }
            if (usable > 0) {
                lore.add(line(messages.get("shop.lore-click-use")));
            }
            meta.lore(lore);
        });
        return tag(plugin, stack, USE_PREFIX + item.id());
    }

    /** Untagged stack with the item's look and name, shared by the hotbar and the shop menu. */
    public static ItemStack icon(MessageService messages, ShopItem item) {
        ItemStack stack = switch (item) {
            case DOUBLE_COINS -> {
                ItemStack s = new ItemStack(Material.GOLD_NUGGET);
                s.editMeta(meta -> meta.setItemModel(new NamespacedKey("mcparty", "ui_double_coins")));
                yield s;
            }
            case WARP_PIPE -> {
                ItemStack s = new ItemStack(Material.ENDER_PEARL);
                s.editMeta(meta -> meta.setItemModel(new NamespacedKey("mcparty", "ui_warp_pipe")));
                yield s;
            }
            case THIEF -> new ItemStack(Material.SHEARS);
            default -> item.die()
                    .map(skin -> DiceItems.face(skin, skin.maxFace()))
                    .orElseGet(() -> new ItemStack(Material.PAPER));
        };
        stack.editMeta(meta -> meta.displayName(line(messages.get("shop.names." + item.id()))));
        return stack;
    }

    /** Transparent clickable item sitting over painted regions of a custom GUI overlay. */
    public static ItemStack invisibleButton(Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("mcparty", "ui_blank"));
            meta.displayName(line(name == null ? Component.empty() : name));
            if (lore != null && !lore.isEmpty()) {
                List<Component> cleaned = new ArrayList<>(lore.size());
                for (Component c : lore) {
                    cleaned.add(line(c));
                }
                meta.lore(cleaned);
            }
        });
        return stack;
    }

    public static Optional<String> action(Plugin plugin, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING));
    }

    public static boolean isTagged(Plugin plugin, ItemStack stack) {
        return action(plugin, stack).isPresent();
    }

    /** Remove every prep item from storage, armour, off-hand and the cursor. */
    public static void strip(Plugin plugin, Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isTagged(plugin, contents[i])) {
                inventory.setItem(i, null);
            }
        }
        if (isTagged(plugin, player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
    }

    public static Component line(Component text) {
        return text.decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack tag(Plugin plugin, ItemStack stack, String action) {
        stack.editPersistentDataContainer(pdc -> pdc.set(key(plugin), PersistentDataType.STRING, action));
        return stack;
    }

    private static NamespacedKey key(Plugin plugin) {
        return new NamespacedKey(plugin, KEY_ACTION);
    }
}
