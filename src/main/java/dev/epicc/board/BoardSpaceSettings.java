package dev.epicc.board;

/** Board special-space settings captured per party at start. */
public record BoardSpaceSettings(
        boolean enabled,
        int coinMin,
        int coinMax,
        int trapCoins
) {
    public static BoardSpaceSettings disabled() {
        return new BoardSpaceSettings(false, 5, 10, 6);
    }
}
