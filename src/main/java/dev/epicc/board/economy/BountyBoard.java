package dev.epicc.board.economy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coins put on players' heads. A pot is settled by the next minigame that places its target: whoever
 * places above the target splits it, the best placed taking the remainder; a target nobody beats keeps
 * the pot. Bukkit-free so the rules are unit-testable.
 */
public final class BountyBoard {

    /** How one pot was settled: coins per hunter, or kept by the target when {@code shares} is empty. */
    public record Claim(UUID target, int pot, Map<UUID, Integer> shares) {
        public boolean kept() {
            return shares.isEmpty();
        }
    }

    private final Map<UUID, Integer> pots = new LinkedHashMap<>();
    /** Round in which each player last placed a bounty. */
    private final Map<UUID, Integer> placedRound = new HashMap<>();

    public int pot(UUID target) {
        return pots.getOrDefault(target, 0);
    }

    public Map<UUID, Integer> pots() {
        return Map.copyOf(pots);
    }

    public boolean placedIn(UUID placer, int round) {
        return placedRound.getOrDefault(placer, -1) == round;
    }

    /** A player's bounty for this round: at most one, never on themselves. */
    public boolean place(UUID placer, UUID target, int coins, int round) {
        if (placer.equals(target) || coins <= 0 || placedIn(placer, round)) {
            return false;
        }
        placedRound.put(placer, round);
        add(target, coins);
        return true;
    }

    /** Coins the board itself puts on a head (the finale leader). */
    public void add(UUID target, int coins) {
        if (coins > 0) {
            pots.merge(target, coins, Integer::sum);
        }
    }

    /** Drops the pot of a player who left; nobody can win it any more. */
    public void remove(UUID player) {
        pots.remove(player);
        placedRound.remove(player);
    }

    /**
     * Settles every pot whose target {@code placements} ranks, if it ranks at least two players. Pots of
     * targets it does not rank wait for the next minigame.
     */
    public List<Claim> settle(Map<UUID, Integer> placements) {
        if (placements.size() < 2) {
            return List.of();
        }
        List<Claim> claims = new ArrayList<>();
        for (UUID target : List.copyOf(pots.keySet())) {
            Integer targetPlace = placements.get(target);
            if (targetPlace == null) {
                continue;
            }
            int pot = pots.remove(target);
            List<Map.Entry<UUID, Integer>> hunters = placements.entrySet().stream()
                    .filter(entry -> entry.getValue() < targetPlace)
                    .sorted(Map.Entry.comparingByValue(Comparator.naturalOrder()))
                    .toList();
            Map<UUID, Integer> shares = new LinkedHashMap<>();
            if (!hunters.isEmpty()) {
                int share = pot / hunters.size();
                int remainder = pot - share * hunters.size();
                for (int i = 0; i < hunters.size(); i++) {
                    int coins = share + (i == 0 ? remainder : 0);
                    if (coins > 0) {
                        shares.put(hunters.get(i).getKey(), coins);
                    }
                }
            }
            claims.add(new Claim(target, pot, shares));
        }
        return claims;
    }
}
