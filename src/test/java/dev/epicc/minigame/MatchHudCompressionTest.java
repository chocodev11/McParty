package dev.epicc.minigame;

import net.kyori.adventure.text.Component;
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
            rows.add(new MatchHud.Row(new UUID(0L, i + 1L), Component.text(100 - i), i + 1, false));
        }
        return rows;
    }

    private static List<Integer> shownIndices(List<MatchHud.RankEntry> entries) {
        List<Integer> indices = new ArrayList<>();
        for (MatchHud.RankEntry entry : entries) {
            if (entry instanceof MatchHud.RankEntry.PlayerRow row) {
                indices.add(row.index());
            }
        }
        return indices;
    }

    @Test
    void upToSixRowsShowEveryone() {
        List<MatchHud.Row> rows = sampleRows(6);
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(5).playerId());
        assertEquals(List.of(0, 1, 2, 3, 4, 5), shownIndices(result));
        assertEquals(6, result.size());
    }

    @Test
    void viewerInTopFiveSeesTopFiveAndTheRestCounted() {
        List<MatchHud.Row> rows = sampleRows(10);
        for (int viewer = 0; viewer < 5; viewer++) {
            List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(viewer).playerId());
            assertEquals(List.of(0, 1, 2, 3, 4), shownIndices(result));
            assertEquals(new MatchHud.RankEntry.Hidden(5), result.getLast());
        }
    }

    @Test
    void lowerViewerSeesTopFourAndThemselves() {
        List<MatchHud.Row> rows = sampleRows(10);
        for (int viewer : new int[]{5, 7, 9}) {
            List<MatchHud.RankEntry> result = MatchHud.compressRanking(rows, rows.get(viewer).playerId());
            assertEquals(List.of(0, 1, 2, 3, viewer), shownIndices(result));
            assertEquals(new MatchHud.RankEntry.Hidden(5), result.getLast());
            assertInstanceOf(MatchHud.RankEntry.PlayerRow.class, result.get(4));
        }
    }

    @Test
    void spectatorSeesTopFive() {
        List<MatchHud.RankEntry> result = MatchHud.compressRanking(sampleRows(12), new UUID(9L, 9L));
        assertEquals(List.of(0, 1, 2, 3, 4), shownIndices(result));
        assertEquals(new MatchHud.RankEntry.Hidden(7), result.getLast());
    }
}
