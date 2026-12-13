package dev.epicc.minigame;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ElytraDemoCourseTest {

    private static final ElytraCourse COURSE = ElytraDemoCourse.course();
    private static final List<ElytraRing> RINGS = COURSE.rings();
    private static final int LINES = 100;

    @Test
    void courseIsReadyAndInsideTheDesignContract() {
        assertTrue(COURSE.isReady());
        assertEquals(ElytraDemoCourse.RING_COUNT, RINGS.size());
        assertTrue(RINGS.size() >= 14 && RINGS.size() <= 20);

        ElytraRing last = RINGS.getLast();
        double length = last.z() - COURSE.arenaSpec().spawnZ();
        double drop = COURSE.arenaSpec().spawnY() - last.y();
        assertTrue(length >= 600.0 && length <= 900.0, "length " + length);
        assertTrue(drop >= 100.0 && drop <= 160.0, "drop " + drop);

        for (int i = 1; i < RINGS.size(); i++) {
            ElytraRing a = RINGS.get(i - 1);
            ElytraRing b = RINGS.get(i);
            double gap = Math.sqrt(sq(b.x() - a.x()) + sq(b.y() - a.y()) + sq(b.z() - a.z()));
            assertTrue(gap >= 25.0 && gap <= 60.0, "ring " + (i + 1) + " is " + gap + " from the one before");
            if (i >= 2) {
                ElytraRing before = RINGS.get(i - 2);
                double turn = Math.atan2(b.x() - a.x(), b.z() - a.z()) - Math.atan2(a.x() - before.x(), a.z() - before.z());
                assertTrue(Math.abs(Math.toDegrees(turn)) <= 60.0, "turn at ring " + i);
            }
        }
        for (ElytraRing ring : RINGS) {
            assertEquals(1.0, Math.sqrt(sq(ring.normalX()) + sq(ring.normalY()) + sq(ring.normalZ())), 1.0e-9);
        }
    }

    @Test
    void noTwoMatchesFlyTheSameLine() {
        for (int i = 1; i < RINGS.size() - 1; i++) {
            ElytraRing home = RINGS.get(i);
            double lowest = Double.MAX_VALUE;
            double highest = -Double.MAX_VALUE;
            for (long line = 0; line < LINES; line++) {
                ElytraGate gate = ElytraGate.draw(RINGS, new Random(line)).get(i);
                for (int tick = 0; tick < 200; tick += 5) {
                    ElytraRing at = gate.at(tick);
                    double off = Math.sqrt(sq(at.x() - home.x()) + sq(at.y() - home.y()) + sq(at.z() - home.z()));
                    assertTrue(off <= home.shift() + 1.0e-9, "ring " + (i + 1) + " drifts " + off);
                }
                lowest = Math.min(lowest, gate.home().y() - home.y());
                highest = Math.max(highest, gate.home().y() - home.y());
            }
            assertTrue(highest - lowest >= home.shift(), "ring " + (i + 1) + " hardly moves");
        }
    }

    @Test
    void firstAndFinishRingStayWhereTheMapShowsThem() {
        List<ElytraGate> gates = ElytraGate.draw(RINGS, new Random(1));
        assertEquals(RINGS.getFirst(), gates.getFirst().at(50));
        assertEquals(RINGS.getLast(), gates.getLast().at(50));
    }

    /** Every drawn line can be flown: whatever the rings do, a decent pilot gets home within the time. */
    @Test
    void everyDrawnLineCanBeFlown() {
        for (long line = 0; line < LINES; line++) {
            int finished = 0;
            for (long seed = 0; seed < 6; seed++) {
                if (GlidePilot.fly(line, 0.0, 1.5, new Random(line * 31 + seed)).finished()) {
                    finished++;
                }
            }
            assertTrue(finished >= 4, "line " + line + " is finished " + finished + " of 6 times");
        }
    }

    /** Hard enough to come back for: most flights miss a ring or two, few are clean, hardly any is hopeless. */
    @Test
    void aDecentPilotMissesARingNowAndThen() {
        int clean = 0;
        int retries = 0;
        int ticks = 0;
        for (long line = 0; line < LINES; line++) {
            GlidePilot.Flight flight = GlidePilot.fly(line, 0.0, 1.5, new Random(line));
            clean += flight.retries() == 0 ? 1 : 0;
            retries += flight.retries();
            ticks += flight.path().size();
        }
        double seconds = ticks / 20.0 / LINES;
        assertTrue(clean >= LINES / 10 && clean <= LINES / 2, clean + " of " + LINES + " flights are clean");
        assertTrue(retries <= 3 * LINES, retries + " retries in " + LINES + " flights");
        assertTrue(seconds >= 30.0 && seconds <= 60.0, "a flight takes " + seconds + " s");
    }

    private static double sq(double value) {
        return value * value;
    }
}
