package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

final class MatchHudCompressionTest {

    private static List<MatchHud.Row> sampleRows(int count) {
        List<MatchHud.Row> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new MatchHud.Row(new UUID(0L, i + 1L), Integer.toString(100 - i), i + 1, false));
        }
        return rows;
    }

    @Test
    void smallRoomsShowAllRowsWithoutTruncation() {
        List<MatchHud.Row> rows = sampleRows(5);
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(4).playerId());
        assertEquals(5, result.size());
        for (int i = 0; i < 5; i++) {
            MatchHud.RankEntry.PlayerRow pr = assertInstanceOf(MatchHud.RankEntry.PlayerRow.class, result.get(i));
            assertEquals(i, pr.index());
        }
    }

    @Test
    void topFourViewerShowsFourPlusBelowCount() {
        List<MatchHud.Row> rows = sampleRows(10);
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(2).playerId());
        assertEquals(5, result.size());
        assertEquals(new MatchHud.RankEntry.Hidden(false, 6), result.get(4));
    }

    @Test
    void midRankedViewerShowsTopThreeAboveGapSelfAndBelowGap() {
        List<MatchHud.Row> rows = sampleRows(10);
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(5).playerId());
        assertEquals(6, result.size());
        assertEquals(0, ((MatchHud.RankEntry.PlayerRow) result.get(0)).index());
        assertEquals(1, ((MatchHud.RankEntry.PlayerRow) result.get(1)).index());
        assertEquals(2, ((MatchHud.RankEntry.PlayerRow) result.get(2)).index());
        assertEquals(new MatchHud.RankEntry.Hidden(true, 2), result.get(3));
        assertEquals(5, ((MatchHud.RankEntry.PlayerRow) result.get(4)).index());
        assertEquals(new MatchHud.RankEntry.Hidden(false, 4), result.get(5));
    }

    @Test
    void lastPlaceViewerOmitsTrailingHiddenFooter() {
        List<MatchHud.Row> rows = sampleRows(10);
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(9).playerId());
        assertEquals(5, result.size());
        assertEquals(new MatchHud.RankEntry.Hidden(true, 6), result.get(3));
        assertEquals(9, ((MatchHud.RankEntry.PlayerRow) result.get(4)).index());
    }
}
