package dev.epicc.board;

/**
 * The finale: the last {@code rounds} rounds of a match with a round limit.
 *
 * @param spaceMultiplier coins won or lost on special spaces are multiplied by this
 * @param leaderBounty    coins the board puts on the leader's head before each finale minigame
 * @param spotlightAll    players hop one at a time, filmed, and every landing gets a spotlight
 * @param catchUpItem     the last player gets a free item when the finale starts
 */
public record FinaleSettings(int rounds, int spaceMultiplier, int leaderBounty, boolean spotlightAll,
                             boolean catchUpItem) {

    public static FinaleSettings off() {
        return new FinaleSettings(0, 1, 0, false, false);
    }

    /** Whether the round after {@code completedRounds} minigames is a finale round. */
    public boolean active(int completedRounds, int maxRounds) {
        return rounds > 0 && maxRounds > 0 && completedRounds >= Math.max(0, maxRounds - rounds);
    }

    /** Whether the round after {@code completedRounds} minigames opens the finale. */
    public boolean opens(int completedRounds, int maxRounds) {
        return active(completedRounds, maxRounds) && completedRounds == Math.max(0, maxRounds - rounds);
    }

    public int multiplier(int completedRounds, int maxRounds) {
        return active(completedRounds, maxRounds) ? Math.max(1, spaceMultiplier) : 1;
    }
}
