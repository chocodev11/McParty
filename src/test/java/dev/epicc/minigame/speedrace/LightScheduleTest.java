package dev.epicc.minigame.speedrace;

import dev.epicc.minigame.speedrace.LightSchedule.Phase;
import dev.epicc.minigame.speedrace.LightSchedule.Span;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LightScheduleTest {

    private static RedLightSettings settings(double fakeChance) {
        return new RedLightSettings(90, 40, 120, fakeChance, 12, 40, 80, 10, 0.25);
    }

    private static List<Span> spans(RedLightSettings settings, long seed, int count) {
        LightSchedule schedule = new LightSchedule(settings, seed);
        List<Span> spans = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            spans.add(schedule.next());
        }
        return spans;
    }

    @Test
    void theSameSeedPlaysTheSameMatch() {
        assertEquals(spans(settings(0.2), 7L, 300), spans(settings(0.2), 7L, 300));
        assertNotEquals(spans(settings(0.2), 7L, 300), spans(settings(0.2), 8L, 300));
    }

    @Test
    void theMatchOpensWithAGreenThatIsNeverAFakeEvenWhenEveryGreenWouldBe() {
        for (long seed = 0; seed < 200; seed++) {
            Span first = spans(settings(1.0), seed, 1).getFirst();
            assertEquals(Phase.GREEN, first.phase());
            assertFalse(first.fake());
            assertTrue(first.ticks() >= 40 && first.ticks() <= 120, "first green " + first.ticks());
        }
    }

    @Test
    void lightsGoGreenAmberRedInThatOrderAndEveryRedIsAnnounced() {
        Phase[] order = {Phase.GREEN, Phase.AMBER, Phase.RED};
        for (long seed = 0; seed < 50; seed++) {
            List<Span> spans = spans(settings(0.2), seed, 90);
            for (int i = 0; i < spans.size(); i++) {
                assertEquals(order[i % 3], spans.get(i).phase(), "span " + i + " of seed " + seed);
                if (spans.get(i).phase() == Phase.RED) {
                    assertEquals(Phase.AMBER, spans.get(i - 1).phase());
                }
            }
        }
    }

    @Test
    void everyPhaseKeepsToItsLengths() {
        for (long seed = 0; seed < 50; seed++) {
            for (Span span : spans(settings(0.3), seed, 300)) {
                switch (span.phase()) {
                    case GREEN -> {
                        int min = span.fake() ? LightSchedule.FAKE_MIN : 40;
                        int max = span.fake() ? LightSchedule.FAKE_MAX : 120;
                        assertTrue(span.ticks() >= min && span.ticks() <= max, span.toString());
                    }
                    case AMBER -> assertEquals(12, span.ticks());
                    case RED -> assertTrue(span.ticks() >= 40 && span.ticks() <= 80, span.toString());
                }
            }
        }
    }

    @Test
    void bothEndsOfARangeAreReached() {
        RedLightSettings narrow = new RedLightSettings(90, 5, 7, 0.0, 3, 9, 11, 10, 0.25);
        Set<Integer> greens = new HashSet<>();
        Set<Integer> reds = new HashSet<>();
        for (Span span : spans(narrow, 3L, 600)) {
            (span.phase() == Phase.GREEN ? greens : reds).add(span.ticks());
        }
        assertTrue(greens.containsAll(Set.of(5, 6, 7)), greens.toString());
        assertTrue(reds.containsAll(Set.of(9, 10, 11)), reds.toString());
    }

    @Test
    void aFakeGreenIsAShortFlashAndHappensAtTheConfiguredRate() {
        int greens = 0;
        int fakes = 0;
        for (Span span : spans(settings(0.2), 42L, 30000)) {
            if (span.phase() != Phase.GREEN) {
                continue;
            }
            greens++;
            if (span.fake()) {
                fakes++;
                assertTrue(span.ticks() <= LightSchedule.FAKE_MAX);
            }
        }
        double rate = (double) fakes / (greens - 1);
        assertTrue(rate > 0.18 && rate < 0.22, "rate " + rate);
    }

    @Test
    void theChanceOfZeroAndOneAreTakenLiterally() {
        assertTrue(spans(settings(0.0), 1L, 600).stream().noneMatch(Span::fake));
        List<Span> all = spans(settings(1.0), 1L, 600);
        assertTrue(all.stream().filter(span -> span.phase() == Phase.GREEN).skip(1).allMatch(Span::fake));
    }
}
