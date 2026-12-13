package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.WardenAncientCity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WardenLayoutTest {

    private static final GreyboxMap CITY = WardenAncientCity.build();
    private static final WardenLayout LAYOUT = WardenLayout.parse(ArenaMap.of(CITY)).orElseThrow();

    @Test
    void theDemoCityFitsTheGame() {
        assertEquals(12, LAYOUT.spawns().size());
        assertEquals(11, LAYOUT.shriekers().size());
        assertTrue(LAYOUT.coins().size() >= 12);
        assertTrue(LAYOUT.fallY() > CITY.arena().minY() + 1, "a fall is noticed before the arena wall stops it");
        for (Marker shrieker : LAYOUT.shriekers()) {
            String block = CITY.voxels().get((int) Math.floor(shrieker.x()), (int) shrieker.y(),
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

    /** Progress along the racing line only grows, and its end is the finish. */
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
        Marker finish = line.points().getLast();
        assertTrue(LAYOUT.finish().crossed(finish.x(), finish.y(), finish.z() - 1, finish.x(), finish.y(), finish.z() + 1));
    }

    /**
     * Sprinting without a break is faster than the Warden over the whole course, but not by much: it leaves a runner
     * some seconds for mistakes, and walking is never enough.
     */
    @Test
    void aSprintEscapesAndAWalkDoesNot() {
        WardenSettings settings = new WardenSettings(120, 90, 4.6, 6.2, 45, 30.0, 40, 200, 40, 1.1, 1, 5);
        assertTrue(spare(settings, 5.612) >= 3.0, "a sprinter has " + spare(settings, 5.612) + " s to spare");
        assertTrue(spare(settings, 5.612) <= 15.0, "a sprinter has " + spare(settings, 5.612) + " s to spare");
        assertTrue(spare(settings, 4.317) < 0.0, "walking is enough");
    }

    /** Seconds between a runner at this speed and the Warden at the finish, below 0 once it caught them. */
    private static double spare(WardenSettings settings, double blocksPerSecond) {
        ChaseLine line = LAYOUT.line();
        Marker spawn = LAYOUT.spawns().getFirst();
        double runner = line.progress(spawn.x(), spawn.y(), spawn.z());
        double warden = 0.0;
        double lead = runner;
        for (int tick = 0; runner < line.length(); tick++) {
            runner += blocksPerSecond / 20.0;
            if (tick > settings.headStartTicks()) {
                warden += settings.step(tick - settings.headStartTicks(), runner - warden, false);
            }
            lead = runner - warden;
            if (lead <= 2.5) {
                return -1.0;
            }
        }
        return lead / settings.topSpeed();
    }
}
