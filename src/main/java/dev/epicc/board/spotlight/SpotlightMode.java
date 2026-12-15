package dev.epicc.board.spotlight;

import java.util.Locale;

/** Which landings the board resolves one at a time, with everyone watching. */
public enum SpotlightMode {
    /** Everyone's space resolves the moment they land, as before. */
    OFF,
    /** Hops stay concurrent; landings on a special space, a Star, the finish or a move back resolve in turn. */
    EVENTS,
    /** Players hop one at a time, filmed, and every landing resolves in turn. */
    ALL;

    public static SpotlightMode parse(String value, SpotlightMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}
