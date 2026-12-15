package dev.epicc.board;

/** Star rules captured per party at start: the Star space price and the stars for reaching the finish. */
public record StarSettings(boolean enabled, int price, int finishBonus) {
}
