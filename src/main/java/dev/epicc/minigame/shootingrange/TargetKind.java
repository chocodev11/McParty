package dev.epicc.minigame.shootingrange;

import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Band;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/** What can stand on a pen spot or ride a rail, with the points it is worth unless the config says otherwise. */
public enum TargetKind {
    CHICKEN(Band.PEN, 1),
    SHEEP(Band.PEN, 1),
    COLORED_SHEEP(Band.PEN, 2),
    PIG(Band.PEN, 2),
    COW(Band.PEN, 2),
    ZOMBIE(Band.WALK, 3),
    SKELETON(Band.WALK, 3),
    AXOLOTL(Band.SWIM, 5),
    TROPICAL_FISH(Band.SWIM, 5),
    BAT(Band.FLY, 6),
    PARROT(Band.FLY, 8),
    /** Spawned on a golden run only. */
    GOLDEN_ZOMBIE(null, 5),
    /** Penalty target, rolled on pens and walkways. */
    VILLAGER(null, -5);

    private final Band band;
    private final int defaultPoints;

    TargetKind(Band band, int defaultPoints) {
        this.band = band;
        this.defaultPoints = defaultPoints;
    }

    /** Config key under {@code points}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int defaultPoints() {
        return defaultPoints;
    }

    /** A kind for a free spot of {@code band}; pens and walkways turn into a penalty target {@code penaltyPercent}% of the time. */
    public static TargetKind roll(Band band, int penaltyPercent, RandomGenerator random) {
        if ((band == Band.PEN || band == Band.WALK) && random.nextInt(100) < penaltyPercent) {
            return VILLAGER;
        }
        List<TargetKind> pool = Arrays.stream(values()).filter(kind -> kind.band == band).toList();
        return pool.get(random.nextInt(pool.size()));
    }
}
