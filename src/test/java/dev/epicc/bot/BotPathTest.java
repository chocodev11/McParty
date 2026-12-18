package dev.epicc.bot;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class BotPathTest {

    @Test
    void aLevelRouteGoesDownStairsButStopsBeforeADrop() {
        List<Vector> stairs = List.of(new Vector(0.5, 76, 0.5), new Vector(1.5, 75, 0.5), new Vector(2.5, 74, 0.5),
                new Vector(3.5, 73, 0.5), new Vector(4.5, 72, 0.5));
        assertEquals(stairs, BotPath.withoutDrops(stairs, 76));

        List<Vector> ledge = List.of(new Vector(0.5, 64, 0.5), new Vector(1.5, 64, 0.5), new Vector(2.5, 62, 0.5),
                new Vector(3.5, 62, 0.5));
        assertEquals(ledge.subList(0, 2), BotPath.withoutDrops(ledge, 64));
    }
}
