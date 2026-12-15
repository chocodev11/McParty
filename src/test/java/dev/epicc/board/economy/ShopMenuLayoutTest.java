package dev.epicc.board.economy;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ShopMenuLayoutTest {

    @Test
    void catalogAndFooterSlotsAreDistinctAndComplete() {
        Set<Integer> used = new HashSet<>();
        Set<ShopItem> items = new HashSet<>();

        for (int slot = ShopMenu.FIRST_CATALOG_SLOT; slot < ShopMenu.FIRST_CATALOG_SLOT + ShopItem.values().length; slot++) {
            Optional<ShopItem> item = ShopMenu.catalogItemAt(slot);
            assertTrue(item.isPresent(), "Expected item at catalog slot " + slot);
            assertTrue(items.add(item.get()), "Duplicate shop item " + item.get());
            assertTrue(used.add(slot));
        }
        assertEquals(ShopItem.values().length, items.size());
        assertTrue(ShopMenu.catalogItemAt(0).isEmpty());
        assertTrue(ShopMenu.catalogItemAt(8).isEmpty());

        for (int slot = ShopMenu.BALANCE_SLOT_START; slot <= ShopMenu.BALANCE_SLOT_END; slot++) {
            assertTrue(ShopMenu.isBalanceSlot(slot));
            assertFalse(ShopMenu.isConfirmSlot(slot));
            assertTrue(used.add(slot));
        }

        for (int slot = ShopMenu.CONFIRM_SLOT_START; slot <= ShopMenu.CONFIRM_SLOT_END; slot++) {
            assertTrue(ShopMenu.isConfirmSlot(slot));
            assertFalse(ShopMenu.isBalanceSlot(slot));
            assertTrue(used.add(slot));
        }
    }
}
