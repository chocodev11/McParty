package dev.epicc.board.economy;

import dev.epicc.config.MessageService;
import dev.epicc.party.PartyPlayer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Custom 36-slot Coin Shop ("Extras") aligned to {@code gui/shop_bg.png}.
 * Row 0 (slots 1–7) shows purchasable items, row 1 (slots 10–16) previews held items,
 * and row 3 exposes clickable overlay buttons for the dark balance bar and green confirm/ready button.
 */
public final class ShopMenu implements InventoryHolder {

    public static final int SIZE = 36;
    public static final int FIRST_CATALOG_SLOT = 1;
    public static final int FIRST_OWNED_SLOT = 10;
    public static final int BALANCE_SLOT_START = 28;
    public static final int BALANCE_SLOT_END = 31;
    public static final int CONFIRM_SLOT_START = 32;
    public static final int CONFIRM_SLOT_END = 34;

    private static final ShopItem[] CATALOG = {
            ShopItem.BRONZE_DIE,
            ShopItem.SILVER_DIE,
            ShopItem.GOLD_DIE,
            ShopItem.CHAOS_DIE,
            ShopItem.DOUBLE_COINS,
            ShopItem.WARP_PIPE,
            ShopItem.THIEF
    };

    private final UUID partyId;
    private final int round;
    private final Inventory inventory;
    private ShopItem selected;

    public ShopMenu(UUID partyId, int round, Component title) {
        this.partyId = partyId;
        this.round = round;
        this.inventory = Bukkit.createInventory(this, SIZE, title);
    }

    public UUID partyId() {
        return partyId;
    }

    public int round() {
        return round;
    }

    public ShopItem selected() {
        return selected;
    }

    public void select(ShopItem item) {
        this.selected = item;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void render(MessageService messages, BoardEconomy economy, PartyPlayer player) {
        inventory.clear();

        UUID id = player.uuid();
        int purchasesLeft = economy.purchasesLeft(id, round);
        int maxPurchases = Math.max(1, economy.settings().maxPurchasesPerRound());
        int purchasesUsed = Math.max(0, maxPurchases - purchasesLeft);

        for (int i = 0; i < CATALOG.length; i++) {
            ShopItem item = CATALOG[i];
            if (!economy.offered(item)) {
                continue;
            }
            int price = economy.price(id, item);
            int usable = economy.usable(id, item, round);
            int locked = economy.locked(id, item, round);
            int owned = usable + locked;
            boolean isSelected = item == selected;
            String hint = isSelected ? "shop.lore-selected-buy"
                    : purchasesLeft == 0 ? "shop.lore-limit"
                    : player.coins() < price ? "shop.lore-not-enough"
                    : "shop.lore-click-buy";

            ItemStack icon = PrepItems.icon(messages, item);
            icon.editMeta(meta -> {
                if (isSelected) {
                    meta.setEnchantmentGlintOverride(true);
                }
                List<Component> lore = new ArrayList<>(8);
                lore.add(Component.empty());
                lore.add(PrepItems.line(messages.get("shop.descriptions." + item.id())));
                if (item == ShopItem.CHAOS_DIE || item == ShopItem.WARP_PIPE) {
                    lore.add(PrepItems.line(messages.get("shop.warnings." + item.id())));
                }
                lore.add(Component.empty());
                lore.add(PrepItems.line(messages.get("shop.lore-price", MessageService.ph("price", price))));
                if (owned > 0) {
                    lore.add(PrepItems.line(messages.get("shop.lore-owned", MessageService.ph("count", owned))));
                }
                lore.add(Component.empty());
                lore.add(PrepItems.line(messages.get(hint)));
                meta.lore(lore);
            });
            inventory.setItem(FIRST_CATALOG_SLOT + i, icon);

            if (owned > 0) {
                ItemStack heldPreview = PrepItems.icon(messages, item);
                heldPreview.setAmount(Math.clamp(owned, 1, heldPreview.getMaxStackSize()));
                heldPreview.editMeta(meta -> {
                    List<Component> lore = new ArrayList<>(3);
                    lore.add(PrepItems.line(messages.get("shop.lore-owned", MessageService.ph("count", usable))));
                    if (locked > 0) {
                        lore.add(PrepItems.line(messages.get("shop.lore-locked", MessageService.ph("count", locked))));
                    }
                    meta.lore(lore);
                });
                inventory.setItem(FIRST_OWNED_SLOT + i, heldPreview);
            }
        }

        ItemStack balanceBtn = buildBalanceButton(messages, economy, player, purchasesUsed, maxPurchases);
        for (int slot = BALANCE_SLOT_START; slot <= BALANCE_SLOT_END; slot++) {
            inventory.setItem(slot, balanceBtn);
        }

        ItemStack confirmBtn = buildConfirmButton(messages, economy, player);
        for (int slot = CONFIRM_SLOT_START; slot <= CONFIRM_SLOT_END; slot++) {
            inventory.setItem(slot, confirmBtn);
        }
    }

    private ItemStack buildBalanceButton(
            MessageService messages,
            BoardEconomy economy,
            PartyPlayer player,
            int purchasesUsed,
            int maxPurchases
    ) {
        if (selected != null) {
            int price = economy.price(player.uuid(), selected);
            return PrepItems.invisibleButton(
                    messages.get("shop.bar-selected-price", MessageService.ph("price", price)),
                    List.of(
                            messages.get("shop.info-coins", MessageService.ph("coins", player.coins())),
                            messages.get("shop.bar-purchases",
                                    MessageService.ph("used", purchasesUsed),
                                    MessageService.ph("max", maxPurchases))
                    )
            );
        }
        return PrepItems.invisibleButton(
                messages.get("shop.info-coins", MessageService.ph("coins", player.coins())),
                List.of(
                        messages.get("shop.bar-purchases",
                                MessageService.ph("used", purchasesUsed),
                                MessageService.ph("max", maxPurchases)),
                        messages.get("shop.bar-select-hint")
                )
        );
    }

    private ItemStack buildConfirmButton(MessageService messages, BoardEconomy economy, PartyPlayer player) {
        if (selected != null) {
            int price = economy.price(player.uuid(), selected);
            return PrepItems.invisibleButton(
                    messages.get("shop.menu-confirm", MessageService.ph("item", messages.get("shop.names." + selected.id()))),
                    List.of(messages.get("shop.lore-price", MessageService.ph("price", price)))
            );
        }
        return PrepItems.invisibleButton(
                messages.get("shop.menu-ready"),
                List.of(messages.get("shop.menu-ready-lore"))
        );
    }

    public static Optional<ShopItem> catalogItemAt(int slot) {
        int index = slot - FIRST_CATALOG_SLOT;
        return index >= 0 && index < CATALOG.length ? Optional.of(CATALOG[index]) : Optional.empty();
    }

    public static boolean isConfirmSlot(int slot) {
        return slot >= CONFIRM_SLOT_START && slot <= CONFIRM_SLOT_END;
    }

    public static boolean isBalanceSlot(int slot) {
        return slot >= BALANCE_SLOT_START && slot <= BALANCE_SLOT_END;
    }

    public static ShopItem[] catalog() {
        return CATALOG.clone();
    }
}
