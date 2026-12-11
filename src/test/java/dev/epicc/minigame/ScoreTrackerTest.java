package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ScoreTrackerTest {

    @Test
    void scoreThenHitsThenFewerTimesHitThenEarlierScore() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        UUID d = UUID.randomUUID();
        ScoreTracker scores = new ScoreTracker(List.of(a, b, c, d));

        scores.score(a, 3, 10);   // 3 points in one hit
        scores.score(b, 1, 5);
        scores.score(b, 2, 20);   // 3 points in two hits
        scores.score(c, 3, 30);
        scores.hitBy(c);          // like a, but hit once
        scores.score(d, 5, 1);
        scores.score(d, -2, 40);  // a penalty is no scoring hit

        assertEquals(List.of(b, d, a, c), scores.ranked());
        assertEquals(3, scores.score(d));
        assertEquals(1, scores.hits(d));
    }

    @Test
    void leaversKeepTheirScoreBelowEveryoneStillIn() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        ScoreTracker scores = new ScoreTracker(List.of(a, b, c));
        scores.score(a, 9, 1);
        scores.score(c, 4, 1);
        scores.leave(a);
        scores.score(a, 9, 2);    // ignored once gone

        assertEquals(List.of(c, b, a), scores.ranked());
        assertEquals(9, scores.score(a));
    }
}
