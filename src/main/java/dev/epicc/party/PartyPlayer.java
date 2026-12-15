package dev.epicc.party;

import java.util.Comparator;
import java.util.UUID;

public final class PartyPlayer {

    /** Match standing: stars, then board space, then coins. */
    public static final Comparator<PartyPlayer> STANDING = Comparator
            .comparingInt(PartyPlayer::stars).reversed()
            .thenComparing(Comparator.comparingInt(PartyPlayer::boardIndex).reversed())
            .thenComparing(Comparator.comparingInt(PartyPlayer::coins).reversed());

    private final UUID uuid;
    private final String name;
    private int coins;
    private int stars;
    private int boardIndex;
    private int minigameWins;

    public PartyPlayer(UUID uuid, String name, int startingCoins) {
        this.uuid = uuid;
        this.name = name;
        this.coins = startingCoins;
        this.stars = 0;
        this.boardIndex = 0;
        this.minigameWins = 0;
    }

    public UUID uuid() { return uuid; }
    public String name() { return name; }
    public int coins() { return coins; }
    public int stars() { return stars; }
    public int boardIndex() { return boardIndex; }
    public int minigameWins() { return minigameWins; }

    public void addMinigameWin() {
        minigameWins++;
    }

    public void addStars(int amount) {
        stars = Math.max(0, stars + amount);
    }

    public void addCoins(int amount) {
        coins = Math.max(0, coins + amount);
    }

    /** @return false, with nothing spent, when the player cannot afford {@code amount}. */
    public boolean spendCoins(int amount) {
        if (amount < 0 || coins < amount) {
            return false;
        }
        coins -= amount;
        return true;
    }

    public void setBoardIndex(int index) {
        boardIndex = Math.max(0, index);
    }
}
