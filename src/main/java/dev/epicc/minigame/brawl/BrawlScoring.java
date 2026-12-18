package dev.epicc.minigame.brawl;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Points of Brawl, with no server in it. A kill is worth one point, plus the pit bonus when the victim stood in the
 * pit, plus one for ending a streak of at least {@code streakBounty} kills. Dying costs nothing but the streak.
 */
public final class BrawlScoring {

    /**
     * @param broken the streak the victim had, which the kill ended
     * @param streak the killer's streak with this kill
     */
    public record Kill(int points, boolean pit, boolean bounty, int broken, int streak) {
    }

    private final int pitBonus;
    private final int streakBounty;
    private final Map<UUID, Integer> streaks = new HashMap<>();

    public BrawlScoring(int pitBonus, int streakBounty) {
        this.pitBonus = pitBonus;
        this.streakBounty = streakBounty;
    }

    public Kill kill(UUID killer, UUID victim, boolean inPit) {
        int broken = streaks.getOrDefault(victim, 0);
        boolean bounty = broken >= streakBounty;
        boolean pit = inPit && pitBonus > 0;
        int points = 1 + (pit ? pitBonus : 0) + (bounty ? 1 : 0);
        streaks.remove(victim);
        return new Kill(points, pit, bounty, broken, streaks.merge(killer, 1, Integer::sum));
    }

    /** A death nobody gets credit for still ends the victim's streak. */
    public void died(UUID victim) {
        streaks.remove(victim);
    }

    public int streak(UUID player) {
        return streaks.getOrDefault(player, 0);
    }
}
