package dev.epicc.board;

/**
 * Board special-space settings captured per party at start. {@code paintPads} recolours the pads of special
 * spaces in the party's own board clone (never in a permanent world).
 */
public record BoardSpaceSettings(
        boolean enabled,
        int coinMin,
        int coinMax,
        int trapCoins,
        boolean paintPads
) {
    public static BoardSpaceSettings disabled() {
        return new BoardSpaceSettings(false, 5, 10, 6, false);
    }
}
