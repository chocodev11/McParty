package dev.epicc.board.economy;

import java.util.Map;

/**
 * Board economy config captured when a party starts, so a reload never changes a running game.
 *
 * @param bountyPrice coins one bounty puts on a head; 0 turns bounties off
 * @param thiefCoins  most coins one Thief takes
 */
public record EconomySettings(
        boolean placementBonusDice,
        boolean shopEnabled,
        int prepSeconds,
        int priceIncreasePercent,
        int maxPurchasesPerRound,
        int maxUsesPerRound,
        boolean usableSameRound,
        Map<ShopItem, Integer> prices,
        int bountyPrice,
        int thiefCoins
) {
    public EconomySettings(
            boolean placementBonusDice,
            boolean shopEnabled,
            int prepSeconds,
            int priceIncreasePercent,
            int maxPurchasesPerRound,
            int maxUsesPerRound,
            Map<ShopItem, Integer> prices
    ) {
        this(placementBonusDice, shopEnabled, prepSeconds, priceIncreasePercent, maxPurchasesPerRound, maxUsesPerRound,
                false, prices);
    }

    public EconomySettings(
            boolean placementBonusDice,
            boolean shopEnabled,
            int prepSeconds,
            int priceIncreasePercent,
            int maxPurchasesPerRound,
            int maxUsesPerRound,
            boolean usableSameRound,
            Map<ShopItem, Integer> prices
    ) {
        this(placementBonusDice, shopEnabled, prepSeconds, priceIncreasePercent, maxPurchasesPerRound, maxUsesPerRound,
                usableSameRound, prices, 0, 0);
    }

    public EconomySettings {
        prices = Map.copyOf(prices);
    }

    /** Base price, or 0 when the item is not offered. */
    public int basePrice(ShopItem item) {
        return Math.max(0, prices.getOrDefault(item, 0));
    }
}
