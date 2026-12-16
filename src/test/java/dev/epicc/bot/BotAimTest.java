package dev.epicc.bot;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BotAimTest {

    private static final BotStyle STYLE = new BotStyle(15.0, 0.01, 1.0, 1.0, 5, 2, 80.0, 0.0);
    private static BotMotion motion;

    @BeforeAll
    static void load() throws Exception {
        try (InputStream in = Files.newInputStream(Path.of("src/main/resources/bot-motion.txt"))) {
            motion = BotMotion.load(in);
        }
    }

    @Test
    void sampleStaysBetweenTheMeasuredEnds() throws Exception {
        BotMotion table = BotMotion.load(new ByteArrayInputStream(
                "# comment\nx=0 1 2 3 4 5 6 7 8 9 10\none=0.25\n".getBytes(StandardCharsets.UTF_8)));
        SplittableRandom random = new SplittableRandom(1);
        double sum = 0;
        for (int i = 0; i < 10_000; i++) {
            double value = table.sample("x", random);
            assertTrue(value >= 0 && value <= 10);
            sum += value;
        }
        assertEquals(5.0, sum / 10_000, 0.15);
        assertEquals(0.25, table.value("one"));
    }

    @Test
    void largeTurnLandsOnTheGoal() {
        for (int seed = 0; seed < 200; seed++) {
            BotAim aim = new BotAim(motion, STYLE, new SplittableRandom(seed));
            aim.reset(0F, 0F);
            aim.goal(135F, 40F);
            aim.step();
            // One tick is never the whole of a large turn
            assertTrue(aim.error() > 20.0, "seed " + seed);
            for (int tick = 0; tick < 80; tick++) {
                aim.step();
            }
            assertTrue(aim.error() < 2.0, "seed " + seed + " error " + aim.error());
        }
    }

    @Test
    void heldCameraMostlyStaysStill() {
        BotAim aim = new BotAim(motion, STYLE, new SplittableRandom(3));
        aim.reset(30F, 10F);
        int moved = 0;
        float last = aim.yaw();
        for (int tick = 0; tick < 4000; tick++) {
            aim.step();
            if (aim.yaw() != last) {
                moved++;
            }
            last = aim.yaw();
            assertTrue(aim.error() < 2.0, "error " + aim.error());
        }
        assertTrue(moved < 4000 * 0.3, "moved on " + moved + " ticks");
    }

    @Test
    void tracksAMovingGoal() {
        BotAim aim = new BotAim(motion, STYLE, new SplittableRandom(5));
        aim.reset(0F, 0F);
        for (int tick = 0; tick < 200; tick++) {
            aim.goal(tick * 2F, 0F);
            aim.step();
        }
        assertTrue(aim.error() < 12.0, "error " + aim.error());
    }

    @Test
    void wrapKeepsYawInOneTurn() {
        assertEquals(-170F, BotAim.wrap(190F));
        assertEquals(170F, BotAim.wrap(-190F));
        assertEquals(-180F, BotAim.wrap(180F));
    }
}
