package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.WardenRun;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WardenLayoutTest {

    private static final GreyboxMap RUN = WardenRun.build();
    private static final WardenLayout LAYOUT = WardenLayout.parse(ArenaMap.of(RUN)).orElseThrow();

    @Test
    void theDemoRunFitsTheGame() {
        assertEquals(16, LAYOUT.spawns().size());
        assertTrue(LAYOUT.shriekers().size() >= 8 && LAYOUT.shriekers().size() <= 12, LAYOUT.shriekers().size()
                + " shriekers");
        assertTrue(LAYOUT.coins().size() >= 20, LAYOUT.coins().size() + " shards");
        assertTrue(LAYOUT.fallY() > RUN.arena().minY() + 1, "a fall is noticed before the arena wall stops it");
        for (Marker shrieker : LAYOUT.shriekers()) {
            String block = RUN.voxels().get((int) Math.floor(shrieker.x()), (int) shrieker.y(),
                    (int) Math.floor(shrieker.z()));
            assertTrue(block.startsWith("minecraft:sculk_shrieker"), block);
        }
    }

    @Test
    void everyoneStartsWellAheadOfTheWarden() {
        for (Marker spawn : LAYOUT.spawns()) {
            double ahead = LAYOUT.line().progress(spawn.x(), spawn.y(), spawn.z());
            assertTrue(ahead >= 8.0 && ahead <= 30.0, ahead + " blocks ahead at " + spawn);
        }
    }

    /** Progress along the racing line only grows. */
    @Test
    void progressGrowsAlongTheRacingLine() {
        ChaseLine line = LAYOUT.line();
        double last = -1.0;
        for (double at = 0.0; at <= line.length(); at += 0.5) {
            ChaseLine.Spot spot = line.at(at);
            double progress = line.progress(spot.x(), spot.y(), spot.z());
            assertEquals(at, progress, 0.01, "at " + spot);
            assertTrue(progress > last);
            last = progress;
        }
    }

    /**
     * Nobody escapes: the Warden catches a walker early, a sprinter later and a sprint jumper last. Sprint jumping is
     * the best anyone keeps up on flat ground; with feather boosts on top, even 8 blocks a second is caught well
     * before the road runs out.
     */
    @Test
    void theWardenCatchesEveryoneBeforeTheRoadEnds() {
        WardenSettings settings = new WardenSettings(150, 90, 4.6, 11.0, 90, 30.0, 40, 200, 40, 1.1, 1, 5, 1, 30, 6.0);
        assertCaught(settings, 4.317, 20, 40);
        assertCaught(settings, 5.612, 35, 60);
        assertCaught(settings, 7.1, 55, 85);
        assertCaught(settings, 8.0, 60, settings.timeoutSeconds());
    }

    private static void assertCaught(WardenSettings settings, double blocksPerSecond, double from, double to) {
        double seconds = caughtAfter(settings, blocksPerSecond);
        assertTrue(seconds >= from && seconds <= to, blocksPerSecond + " b/s is caught after " + seconds + " s");
    }

    /** Seconds until a runner at this steady speed is caught, or infinity once they reach the end of the road. */
    private static double caughtAfter(WardenSettings settings, double blocksPerSecond) {
        ChaseLine line = LAYOUT.line();
        Marker spawn = LAYOUT.spawns().getFirst();
        double runner = line.progress(spawn.x(), spawn.y(), spawn.z());
        double warden = 0.0;
        for (int tick = 0; runner < line.length(); tick++) {
            runner += blocksPerSecond / 20.0;
            if (tick > settings.headStartTicks()) {
                warden += settings.step(tick - settings.headStartTicks(), runner - warden, false);
            }
            if (runner - warden <= 2.5) {
                return tick / 20.0;
            }
        }
        return Double.POSITIVE_INFINITY;
    }
}
