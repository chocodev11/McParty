package dev.epicc.minigame.skywars;

import dev.epicc.minigame.skywars.LootTable.Entry;
import dev.epicc.minigame.skywars.LootTable.Loot;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LootTableTest {

    @Test
    void readsStacksAmountsAndEnchantments() {
        assertEquals(new Loot("stone_sword", 1, null, 0), Loot.parse("stone_sword"));
        assertEquals(new Loot("bricks", 24, null, 0), Loot.parse(" bricks:24 "));
        assertEquals(new Loot("enchanted_book", 1, "fire_aspect", 1), Loot.parse("enchanted_book@fire_aspect:1"));
        assertEquals(new Entry(15, List.of(Loot.parse("bow@power:2"), Loot.parse("arrow:6"))),
                Entry.parse("15 bow@power:2, arrow:6"));
        for (String broken : List.of("stone_sword", "0 stone_sword", "x stone_sword", "5 Stone Sword", "5 bow@power",
                "5 arrow:", "5 ")) {
            assertThrows(IllegalArgumentException.class, () -> Entry.parse(broken), broken);
        }
    }

    @Test
    void rollsWithinTheRangeWithoutRepeatingAnEntry() {
        List<Entry> entries = List.of(Entry.parse("60 a"), Entry.parse("30 b"), Entry.parse("10 c"), Entry.parse("10 d"));
        LootTable table = new LootTable(2, 3, entries, List.of(Loot.parse("lapis_lazuli:4")));
        Map<String, Integer> seen = new HashMap<>();
        for (int seed = 0; seed < 3000; seed++) {
            List<Loot> loot = table.roll(new Random(seed));
            assertEquals(Loot.parse("lapis_lazuli:4"), loot.getFirst());
            List<Loot> rolled = loot.subList(1, loot.size());
            assertTrue(rolled.size() == 2 || rolled.size() == 3, rolled.toString());
            assertEquals(rolled.size(), new HashSet<>(rolled).size(), "no entry twice");
            rolled.forEach(item -> seen.merge(item.item(), 1, Integer::sum));
        }
        assertTrue(seen.get("a") > seen.get("b") && seen.get("b") > seen.get("c"), seen.toString());
        assertEquals(1, new LootTable(5, 5, entries.subList(0, 1), List.of()).roll(new Random(1)).size(),
                "a short table gives what it has");
    }
}
