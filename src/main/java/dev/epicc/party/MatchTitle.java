package dev.epicc.party;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * Podium titles of one match. A title goes to every player tied on the best tally, if that tally
 * reaches its minimum. Ids are stored in the stats file and name the {@code titles.<id>} messages.
 */
public enum MatchTitle {
    MINIGAME_KING("minigame-king", PartyPlayer::minigameWins, 2),
    MASTER_THIEF("master-thief", PartyPlayer::coinsStolen, 1),
    BOUNTY_HUNTER("bounty-hunter", PartyPlayer::bountyCoins, 1),
    UNLUCKIEST("unluckiest", PartyPlayer::misfortunes, 2);

    public record Award(MatchTitle title, UUID playerId, String playerName, int value) {
    }

    private final String id;
    private final ToIntFunction<PartyPlayer> tally;
    private final int minimum;

    MatchTitle(String id, ToIntFunction<PartyPlayer> tally, int minimum) {
        this.id = id;
        this.tally = tally;
        this.minimum = minimum;
    }

    public String id() {
        return id;
    }

    public static Optional<MatchTitle> byId(String id) {
        for (MatchTitle title : values()) {
            if (title.id.equals(id)) {
                return Optional.of(title);
            }
        }
        return Optional.empty();
    }

    /** Every title earned in a match, in declaration order, ties in {@code players} order. */
    public static List<Award> award(Collection<PartyPlayer> players) {
        List<Award> awards = new ArrayList<>();
        for (MatchTitle title : values()) {
            int best = players.stream().mapToInt(title.tally).max().orElse(0);
            if (best < title.minimum) {
                continue;
            }
            for (PartyPlayer player : players) {
                if (title.tally.applyAsInt(player) == best) {
                    awards.add(new Award(title, player.uuid(), player.name(), best));
                }
            }
        }
        return awards;
    }
}
