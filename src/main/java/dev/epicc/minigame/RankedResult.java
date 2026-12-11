package dev.epicc.minigame;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Turns a finished ranking into the result: placements 1..n, table coins by place, and capped bonus coins. */
public final class RankedResult {

    private RankedResult() {
    }

    /**
     * @param ranked    best first, every participant exactly once
     * @param coinTable placement coins; ranks beyond it get 1
     * @param bonus     in-game coins per player, cut to {@code bonusCap}
     */
    public static MinigameResult of(List<UUID> ranked, List<Integer> coinTable, Map<UUID, Integer> bonus, int bonusCap) {
        MinigameResult result = new MinigameResult();
        for (int i = 0; i < ranked.size(); i++) {
            UUID id = ranked.get(i);
            int placementCoins = i < coinTable.size() ? coinTable.get(i) : 1;
            int bonusCoins = Math.clamp(bonus.getOrDefault(id, 0), 0, Math.max(0, bonusCap));
            result.setPlacement(id, i + 1);
            result.setCoins(id, placementCoins + bonusCoins);
        }
        return result;
    }
}
