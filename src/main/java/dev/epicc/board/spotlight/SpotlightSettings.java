package dev.epicc.board.spotlight;

/**
 * Board spotlight config captured when a party starts.
 *
 * @param camera     film the spotlight through a packet-only camera rig; off keeps only the pacing and titles
 * @param beatTicks  length of one spotlight on a notable landing
 * @param quickTicks length of one spotlight on an ordinary landing (mode ALL only)
 */
public record SpotlightSettings(SpotlightMode mode, boolean camera, int beatTicks, int quickTicks) {

    public static SpotlightSettings off() {
        return new SpotlightSettings(SpotlightMode.OFF, false, 0, 0);
    }
}
