package dev.epicc.minigame.speedrace;

import dev.epicc.minigame.greybox.Marker;

import java.util.List;

/**
 * What turns a {@link SpeedRaceMinigame} into Red Light: moving under a red light sends a racer back to the last
 * checkpoint. Shared by every session of the game; the state of a match is a {@link LightRun}.
 *
 * @param lamps the {@code light} blocks of the map, one marker per block, repainted with the colour of the light
 */
public record LightRule(RedLightSettings settings, List<Marker> lamps) {

    public static final String ID = "red_light";
    public static final String NAME = "Đèn Đỏ Đèn Xanh";
}
