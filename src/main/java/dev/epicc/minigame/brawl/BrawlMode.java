package dev.epicc.minigame.brawl;

import java.util.Locale;
import java.util.Random;

/** Which kit a Brawl match plays with; {@link #RANDOM} is only a setting and draws one of the other two per match. */
public enum BrawlMode {
    RANDOM,
    /** Iron sword and a leather chestplate, about four blows to kill; the bow is a side arm with a few arrows. */
    SWORD,
    /** Wooden sword and no armour: an arrow that hits kills, a kill earns arrows and a miss costs one. */
    BOW;

    /** Fewest arrows a bow match leaves a player with. */
    private static final int MIN_BOW_ARROWS = 1;

    public static BrawlMode parse(String value, BrawlMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    public BrawlMode resolve(Random random) {
        return this != RANDOM ? this : random.nextBoolean() ? SWORD : BOW;
    }

    /** Arrows in hand after a respawn: the sword kit starts over, the bow kit keeps what is left but never none. */
    public int arrowsOnRespawn(int held, int swordArrows) {
        return this == BOW ? Math.max(held, MIN_BOW_ARROWS) : swordArrows;
    }

    /** Arrows a kill brings: only a bow match hands them out. */
    public int arrowsForKill(int killArrows) {
        return this == BOW ? killArrows : 0;
    }
}
