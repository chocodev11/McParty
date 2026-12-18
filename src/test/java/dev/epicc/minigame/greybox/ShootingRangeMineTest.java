package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Band;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Rail;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShootingRangeMineTest {

    private static final int GROUND = ShootingRangeMine.GROUND;
    private static final int DECK = ShootingRangeMine.DECK;
    /** A spot counts as playable when at least this many of the twelve marks can shoot it. */
    private static final int MOST = 9;
    /** What a pen floor is made of: green soil, so the pens read as vegetation and not as brown squares. */
    private static final Set<String> BEDS = Set.of("moss_block", "grass_block", "podzol", "rooted_dirt");

    private static final GreyboxMap MAP = ShootingRangeMine.build();
    private static final Voxels V = MAP.voxels();
    private static final Sight SIGHT = new Sight(V);
    private static final List<Marker> MARKS = MAP.markers("spawn");

    /** The mob each kind of spot is judged by: the smallest one that lives there. */
    private record Body(double width, double height) {

        static final Body PEN = new Body(0.4, 0.7);
        static final Body SWIM = new Body(0.75, 0.42);
        static final Body WALK = new Body(0.6, 1.95);
        static final Body FLY = new Body(0.5, 0.9);

        static Body of(Band band) {
            return switch (band) {
                case PEN -> PEN;
                case SWIM -> SWIM;
                case WALK -> WALK;
                case FLY -> FLY;
            };
        }
    }

    private static ShootingRangeLayout layout() {
        return ShootingRangeLayout.parse(ArenaMap.of(MAP)).orElseThrow();
    }

    @Test
    void theMarkersParseIntoAGalleryWithFourKindsOfTarget() {
        ShootingRangeLayout layout = layout();
        assertEquals(12, layout.spawns().size());
        assertEquals(9, layout.pens().size());
        assertEquals(4, layout.goldens().size());
        assertEquals(4, layout.pickups().size());
        Map<Band, Integer> bands = new HashMap<>();
        for (Rail rail : layout.rails()) {
            bands.merge(rail.band(), 1, Integer::sum);
        }
        assertEquals(2, bands.get(Band.SWIM), bands.toString());
        assertEquals(3, bands.get(Band.WALK), bands.toString());
        assertEquals(3, bands.get(Band.FLY), bands.toString());
        int spots = layout.pens().size() + layout.rails().size();
        assertTrue(spots >= 16 && spots <= 24, spots + " spots");
        // every shooter and pad lies on the deck rectangle the game keeps players in
        for (Marker mark : MARKS) {
            assertTrue(layout.deck().contains(mark.x(), mark.y(), mark.z()), mark.toString());
        }
        // the pens are the lowest places there are: the lake and every rail are classed against them, so the lowest
        // pen must stay at or under the trestle deck (GROUND + 3) while the pens climb in terraces
        double lowest = layout.pens().stream().mapToDouble(Marker::y).min().orElseThrow();
        double highest = layout.pens().stream().mapToDouble(Marker::y).max().orElseThrow();
        assertTrue(lowest >= GROUND + 1 && lowest <= GROUND + 3, "lowest pen at " + lowest);
        assertTrue(highest <= GROUND + 6 && highest - lowest >= 2, "highest pen at " + highest);
        long levels = layout.pens().stream().mapToDouble(Marker::y).distinct().count();
        assertTrue(levels >= 3, levels + " pen levels");
    }

    /** The grid is broken: pens differ in size and no two share a shape. */
    @Test
    void thePensDifferInSizeAndShape() {
        Voxels solid = tallFences(V);
        Set<Integer> sizes = new HashSet<>();
        Set<Set<Long>> shapes = new HashSet<>();
        int smallest = Integer.MAX_VALUE;
        int largest = 0;
        for (Marker spot : MAP.markers("target")) {
            Set<Long> roam = Walk.reach(solid, floor(spot.x()), (int) spot.y(), floor(spot.z()));
            sizes.add(roam.size());
            smallest = Math.min(smallest, roam.size());
            largest = Math.max(largest, roam.size());
            int x0 = Integer.MAX_VALUE;
            int z0 = Integer.MAX_VALUE;
            for (long key : roam) {
                x0 = Math.min(x0, cellX(key));
                z0 = Math.min(z0, cellZ(key));
            }
            Set<Long> shape = new HashSet<>();
            for (long key : roam) {
                shape.add(Walk.key(cellX(key) - x0, 0, cellZ(key) - z0));
            }
            shapes.add(shape);
        }
        assertTrue(sizes.size() >= 6, "sizes " + sizes);
        assertEquals(MAP.markers("target").size(), shapes.size(), "two pens share one outline");
        assertTrue(largest >= smallest * 1.4, smallest + " to " + largest + " cells");
    }

    /**
     * The match is 60 s with arrows that drop: the bow range of the farm is 9 to 15 blocks for pens and about 50 for
     * the far flyers; here nothing is farther than a full-draw arrow flies in about 15 ticks.
     */
    @Test
    void everySpotIsWithinEasyBowRange() {
        double[] fromMiddle = {0.5, DECK, 0.0};
        for (Marker pen : MAP.markers("target")) {
            double d = Math.hypot(pen.x() - fromMiddle[0], pen.z() - fromMiddle[2]);
            assertTrue(d >= 11 && d <= 26, d + " to pen " + pen);
        }
        for (Rail rail : layout().rails()) {
            for (Marker end : new Marker[]{rail.start(), rail.end()}) {
                double d = Math.hypot(end.x() - fromMiddle[0], end.z() - fromMiddle[2]);
                double limit = switch (rail.band()) {
                    case SWIM -> 22;
                    case FLY -> 36;
                    default -> 42;
                };
                assertTrue(d <= limit, d + " to the end of a " + rail.band() + " rail at " + end);
            }
        }
        for (Marker spot : MAP.markers("golden")) {
            double dx = -Math.sin(Math.toRadians(spot.yaw())) * 5.0;
            double dz = Math.cos(Math.toRadians(spot.yaw())) * 5.0;
            for (int end : new int[]{-1, 1}) {
                double d = Math.hypot(spot.x() + end * dx - fromMiddle[0], spot.z() + end * dz - fromMiddle[2]);
                assertTrue(d <= 40, d + " to a golden run end at " + spot);
            }
        }
    }

    /** The dome is closed: only the three shafts let the daylight in, so the lanterns carry the lighting. */
    @Test
    void theDomeIsClosedExceptForThreeShafts() {
        MinigameArenaSpec arena = MAP.arena();
        int open = 0;
        int cavern = 0;
        for (int x = arena.minX(); x <= arena.maxX(); x++) {
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                if (V.isAir(x, GROUND + 4, z) || id(V.get(x, GROUND + 4, z)).equals("water")) {
                    cavern++;
                    if (openToSky(x, z)) {
                        open++;
                    }
                }
            }
        }
        assertTrue(cavern > 1800, cavern + " columns of cavern");
        assertTrue(open > 0 && open < cavern * 0.12, open + " of " + cavern + " columns see the sky");
    }

    private static boolean openToSky(int x, int z) {
        for (int y = GROUND + 5; y <= V.maxY(); y++) {
            if (!V.isAir(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    @Test
    void twelveMarksStandTwoApartAndFaceTheCavern() {
        assertEquals(25, ShootingRangeMine.RIGHT - ShootingRangeMine.LEFT + 1);
        assertEquals(0.5, (ShootingRangeMine.LEFT + ShootingRangeMine.RIGHT + 1) / 2.0, "the gallery is centred on the marks");
        assertEquals(12, MARKS.size());
        List<Marker> line = MARKS.stream().sorted(Comparator.comparingDouble(Marker::x)).toList();
        for (int i = 0; i < line.size(); i++) {
            Marker mark = line.get(i);
            assertEquals(DECK, mark.y());
            assertEquals(180.0f, mark.yaw(), "looks north into the cavern");
            for (double side : new double[]{-0.3, 0.3}) {
                assertTrue(Walk.standable(V, floor(mark.x() + side), DECK, floor(mark.z())), "mark " + i);
            }
            assertTrue(mark.x() - floor(mark.x()) == 0.5, "a mark stands on the middle of its board");
            if (i > 0) {
                assertEquals(2.0, mark.x() - line.get(i - 1).x(), 1e-9);
                assertEquals(line.get(i - 1).z(), mark.z(), 1e-9);
            }
        }
        // a game that hands marks out in order keeps any even party mirrored about the middle
        for (int players = 2; players <= MARKS.size(); players += 2) {
            List<Marker> taken = MARKS.subList(0, players);
            assertEquals(players * 0.5, taken.stream().mapToDouble(Marker::x).sum(), 1e-9, players + " players");
            double widest = taken.stream().mapToDouble(mark -> Math.abs(mark.x() - 0.5)).max().orElseThrow();
            assertEquals(players - 1.0, widest, 1e-9, players + " players");
        }
        MinigameArenaSpec arena = MAP.arena();
        assertTrue(Walk.standable(V, floor(arena.spawnX()), (int) arena.spawnY(), floor(arena.spawnZ())));
        assertEquals(level(arena.spawnZ()), arena.spawnY(), "the spawn stands on its row of the gallery");
    }

    /**
     * Walking keeps to the three rows. A jump from a raised row can land on top of the front rail (which is no higher
     * than the rows behind it), but nothing is reachable beyond the rail, over a wall or outside the deck the game
     * keeps the players on.
     */
    @Test
    void theGalleryCanBeWalkedButNotLeft() {
        Voxels solid = tallFences(V);
        int deck = (ShootingRangeMine.RIGHT - ShootingRangeMine.LEFT + 1) * (ShootingRangeMine.BACK + 1);
        Set<Long> walk = Walk.reach(solid, 0, DECK, 0);
        for (int x = ShootingRangeMine.LEFT; x <= ShootingRangeMine.RIGHT; x++) {
            for (int z = 0; z <= ShootingRangeMine.BACK; z++) {
                assertTrue(walk.contains(Walk.key(x, level(z), z)), "cut off: " + x + " " + z);
                for (int up = 0; up < 4; up++) {
                    assertTrue(Walk.passable(V, x, level(z) + up, z), "no room over " + x + " " + z);
                }
            }
        }
        assertEquals(deck, walk.size(), "walked off the gallery");
        Set<Long> jump = Walk.reach(solid, 0, DECK, 0, 3);
        ShootingRangeLayout.Deck bounds = layout().deck();
        int rail = 0;
        for (int x = V.minX(); x <= V.maxX(); x++) {
            for (int z = -8; z <= ShootingRangeMine.BACK + 8; z++) {
                for (int y = GROUND; y <= DECK + 12; y++) {
                    if (!jump.contains(Walk.key(x, y, z))) {
                        continue;
                    }
                    assertTrue(bounds.contains(x + 0.5, y, z + 0.5) && z >= -1, "jumped off to " + x + " " + y + " " + z);
                    if (z == -1) {
                        rail++;
                    }
                }
            }
        }
        assertEquals(ShootingRangeMine.RIGHT - ShootingRangeMine.LEFT + 1, rail, "only the rail row can be mounted");
        assertEquals(deck + rail, jump.size(), "jumped off the gallery");
    }

    @Test
    void pensStandOnBedsAndHoldTheirAnimals() {
        Voxels solid = tallFences(V);
        Set<Long> all = new HashSet<>();
        for (Marker spot : MAP.markers("target")) {
            int x = floor(spot.x());
            int z = floor(spot.z());
            assertTrue(BEDS.contains(id(V.get(x, (int) spot.y() - 1, z))), "no bed under " + spot);
            Set<Long> roam = Walk.reach(solid, x, (int) spot.y(), z);
            assertTrue(roam.size() >= 15 && roam.size() <= 36, roam.size() + " cells from " + spot);
            for (long cell : roam) {
                assertTrue(BEDS.contains(id(V.get(cellX(cell), cellY(cell) - 1, cellZ(cell)))),
                        "a pen cell without a bed at " + cellX(cell) + " " + cellZ(cell));
            }
            int before = all.size();
            all.addAll(roam);
            assertEquals(before + roam.size(), all.size(), "two pens share cells at " + spot);
        }
    }

    /**
     * Animals wander the whole pen, so judge every place in it, not only the spawn spot. From the marks every pen is
     * judged alone; from a step behind and from the raised rows the field as a whole is, as the near shore pens
     * lie in the blind zone of the front rail there.
     */
    @Test
    void penAnimalsStayInReachAcrossTheirWholeBed() {
        Voxels solid = tallFences(V);
        // width, height, then the share wanted per pen from the mark, and over all pens from each stand behind it
        double[][] animals = {{0.4, 0.7, 0.65, 0.56, 0.70, 0.70}, {0.9, 0.9, 0.78, 0.70, 0.84, 0.84},
                {0.9, 1.4, 0.86, 0.84, 0.93, 0.93}};
        double[] stands = {MARKS.getFirst().z(), 0.7, 1.5, 2.5};
        for (double[] animal : animals) {
            long[] allHits = new long[stands.length];
            long allPlaces = 0;
            for (Marker spot : MAP.markers("target")) {
                Set<Long> roam = Walk.reach(solid, floor(spot.x()), (int) spot.y(), floor(spot.z()));
                List<double[]> places = new ArrayList<>();
                for (int x = floor(spot.x()) - 8; x <= floor(spot.x()) + 8; x++) {
                    for (int z = floor(spot.z()) - 8; z <= floor(spot.z()) + 8; z++) {
                        if (!roam.contains(Walk.key(x, (int) spot.y(), z))) {
                            continue;
                        }
                        for (double dx : new double[]{0.25, 0.75}) {
                            double[] at = {x + dx, spot.y(), z + 0.5};
                            if (SIGHT.free(at, animal[0], animal[1])) {
                                places.add(at);
                            }
                        }
                    }
                }
                allPlaces += places.size();
                for (int i = 0; i < stands.length; i++) {
                    double stand = stands[i];
                    long hits = 0;
                    for (Marker mark : MARKS) {
                        Marker from = new Marker("spawn", mark.x(), level(stand), stand, mark.yaw());
                        hits += places.stream().filter(at -> SIGHT.canHit(from, at, animal[0], animal[1])).count();
                    }
                    allHits[i] += hits;
                    if (i == 0) {
                        double share = (double) hits / (places.size() * MARKS.size());
                        assertTrue(share >= animal[2], "only " + share + " of a " + animal[1]
                                + " tall animal's bed at " + spot + " from the marks");
                    }
                }
            }
            double[] shares = new double[stands.length];
            for (int i = 1; i < stands.length; i++) {
                shares[i] = (double) allHits[i] / (allPlaces * MARKS.size());
            }
            for (int i = 1; i < stands.length; i++) {
                assertTrue(shares[i] >= animal[2 + i], "only " + shares[i] + " of the beds of " + animal[1]
                        + " tall animals from z " + stands[i]);
            }
        }
    }

    @Test
    void swimmersStayInWaterAndInReachFromTheMarks() {
        ShootingRangeLayout layout = layout();
        for (Rail rail : layout.rails()) {
            if (rail.band() != Band.SWIM) {
                continue;
            }
            assertTrue(rail.start().y() > GROUND - 1 && rail.start().y() + Body.SWIM.height() < GROUND, rail.toString());
            for (double[] at : path(rail.start(), rail.end(), 1.0)) {
                assertEquals("minecraft:water", V.get(floor(at[0]), floor(at[1]), floor(at[2])), point(at));
                for (double stand : new double[]{MARKS.getFirst().z(), 1.5, 2.5}) {
                    long hits = MARKS.stream()
                            .map(mark -> new Marker("spawn", mark.x(), level(stand), stand, mark.yaw()))
                            .filter(from -> SIGHT.canHit(from, at, Body.SWIM.width(), Body.SWIM.height()))
                            .count();
                    assertTrue(hits >= MOST,
                            hits + " reach the swimmer at " + point(at) + " from z " + stand);
                }
            }
        }
    }

    @Test
    void railsAreClearWalkersHaveAFloorAndFlyersHaveAir() {
        for (Rail rail : layout().rails()) {
            Body body = Body.of(rail.band());
            for (double[] at : path(rail.start(), rail.end(), 0.25)) {
                assertTrue(SIGHT.free(at, body.width(), body.height()), "blocked " + rail.band() + " at " + point(at));
                switch (rail.band()) {
                    case WALK -> {
                        assertTrue(id(V.get(floor(at[0]), floor(at[1] - 0.5), floor(at[2]))).endsWith("_planks")
                                || id(V.get(floor(at[0]), floor(at[1] - 0.5), floor(at[2]))).contains("log"),
                                "no deck under " + point(at));
                        assertEquals("rail", id(V.get(floor(at[0]), floor(at[1]), floor(at[2]))), point(at));
                    }
                    case FLY -> assertTrue(at[1] >= GROUND + 8.0 && at[1] <= GROUND + 15.0, point(at));
                    default -> {
                    }
                }
            }
        }
    }

    @Test
    void goldenTargetsHaveARunOfFiveBlocksEachWay() {
        List<Marker> golden = MAP.markers("golden");
        for (Marker spot : golden) {
            double dx = -Math.sin(Math.toRadians(spot.yaw()));
            double dz = Math.cos(Math.toRadians(spot.yaw()));
            for (double step = -5.0; step <= 5.0; step += 0.25) {
                double[] at = {spot.x() + dx * step, spot.y(), spot.z() + dz * step};
                assertTrue(SIGHT.free(at, Body.WALK.width(), Body.WALK.height()), "blocked run at " + point(at));
                assertTrue(!V.isAir(floor(at[0]), floor(at[1] - 0.5), floor(at[2])), "no floor at " + point(at));
            }
            // seen along the whole run from most marks
            for (double step = -5.0; step <= 5.0; step += 1.0) {
                double[] aim = {spot.x() + dx * step, spot.y() + Body.WALK.height() / 2, spot.z() + dz * step};
                long seen = MARKS.stream().filter(mark -> SIGHT.sees(mark, aim)).count();
                assertTrue(seen >= MOST - 2, seen + " marks see the run at " + point(aim));
            }
        }
    }

    @Test
    void everySpotIsInSightOfMostMarks() {
        for (Marker spot : shotSpots()) {
            double[] aim = aim(spot);
            long seen = MARKS.stream().filter(mark -> SIGHT.sees(mark, aim)).count();
            assertTrue(seen >= MOST, seen + " marks see " + spot);
        }
    }

    @Test
    void aFullDrawArrowReachesEverySpotFromMostMarks() {
        for (Marker spot : shotSpots()) {
            double[] aim = aim(spot);
            long hits = MARKS.stream().filter(mark -> SIGHT.arrowBlocker(mark, aim) == null).count();
            assertTrue(hits >= MOST, hits + " marks can hit " + spot);
        }
    }

    /**
     * Players aim at the body, not the head: every pen must be shootable at chest height of each animal that lives
     * there, from most marks, with no fence of its own in the way, at its spot and across the bed.
     */
    @Test
    void everyPenCanBeShotAtTheBodyNotOnlyTheHead() {
        Voxels solid = tallFences(V);
        for (Marker spot : MAP.markers("target")) {
            for (double height : new double[]{0.7, 0.9, 1.4}) {
                double[] chest = {spot.x(), spot.y() + height * 0.45, spot.z()};
                long seen = MARKS.stream().filter(mark -> SIGHT.sees(mark, chest)).count();
                long hits = MARKS.stream().filter(mark -> SIGHT.arrowBlocker(mark, chest) == null).count();
                assertTrue(seen >= MOST, seen + " marks see the body of a " + height + " tall animal at " + spot);
                assertTrue(hits >= MOST, hits + " marks hit the body of a " + height + " tall animal at " + spot);
            }
            Set<Long> roam = Walk.reach(solid, floor(spot.x()), (int) spot.y(), floor(spot.z()));
            long places = 0;
            long hits = 0;
            for (long cell : roam) {
                double[] chest = {cellX(cell) + 0.5, cellY(cell) + 0.9 * 0.45, cellZ(cell) + 0.5};
                places++;
                hits += MARKS.stream().filter(mark -> SIGHT.arrowBlocker(mark, chest) == null).count();
            }
            double share = (double) hits / (places * MARKS.size());
            assertTrue(share >= 0.6, "only " + share + " of the bed at " + spot + " can be hit in the body");
        }
    }

    /** A mob on a rail is hit anywhere along it, not only at its ends: arrows must find most of every path. */
    @Test
    void aFullDrawArrowFindsEveryStretchOfEveryPath() {
        for (Rail rail : layout().rails()) {
            Body body = Body.of(rail.band());
            int points = 0;
            int hard = 0;
            for (double[] at : path(rail.start(), rail.end(), 1.0)) {
                double[] aim = {at[0], at[1] + body.height() / 2, at[2]};
                long hits = MARKS.stream().filter(mark -> SIGHT.arrowBlocker(mark, aim) == null).count();
                points++;
                assertTrue(hits >= 4, "only " + hits + " marks can hit a " + rail.band() + " at " + point(at));
                if (hits < MOST) {
                    hard++;
                }
            }
            assertTrue(hard <= points / 4, hard + " of " + points + " points of a " + rail.band() + " path are hard");
        }
        for (Marker spot : MAP.markers("golden")) {
            double dx = -Math.sin(Math.toRadians(spot.yaw()));
            double dz = Math.cos(Math.toRadians(spot.yaw()));
            for (double step = -5.0; step <= 5.0; step += 1.0) {
                double[] aim = {spot.x() + dx * step, spot.y() + Body.WALK.height() / 2, spot.z() + dz * step};
                long hits = MARKS.stream().filter(mark -> SIGHT.arrowBlocker(mark, aim) == null).count();
                assertTrue(hits >= MOST - 2, hits + " marks can hit the golden run at " + point(aim));
            }
        }
    }

    @Test
    void trestlesAndPostsCutOnlyShortStretchesOfTheRails() {
        Set<String> cutBy = new HashSet<>();
        for (Rail rail : layout().rails()) {
            Body body = Body.of(rail.band());
            int points = 0;
            int hidden = 0;
            for (double[] at : path(rail.start(), rail.end(), 1.0)) {
                double[] aim = {at[0], at[1] + body.height() / 2, at[2]};
                int seen = 0;
                for (Marker mark : MARKS) {
                    String blocker = SIGHT.blocker(mark, aim);
                    if (blocker == null) {
                        seen++;
                    } else {
                        cutBy.add(blocker);
                    }
                }
                points++;
                assertTrue(seen >= 4, "only " + seen + " marks see " + rail.band() + " at " + point(at));
                if (seen < MOST) {
                    hidden++;
                }
            }
            assertTrue(hidden <= points / 4, hidden + " of " + points + " points of a " + rail.band() + " path hide");
        }
        assertTrue(cutBy.isEmpty() || cutBy.stream().anyMatch(b -> b.contains("log") || b.endsWith("fence")
                || b.equals("rock") || b.contains("deepslate") || b.contains("stone") || b.contains("planks")
                || b.contains("tuff") || b.contains("andesite") || b.contains("cobble") || BEDS.contains(b)
                || b.endsWith("_leaves") || b.equals("lantern") || b.equals("iron_chain")), cutBy.toString());
    }

    @Test
    void noLevelOrDownwardLookFromAMarkRunsOffTheMap() {
        for (Marker mark : MARKS) {
            for (int yaw = 0; yaw < 360; yaw++) {
                for (int pitch = 0; pitch >= -60; pitch -= 3) {
                    double flat = Math.cos(Math.toRadians(pitch)) / 4;
                    double dx = Math.sin(Math.toRadians(yaw)) * flat;
                    double dy = Math.sin(Math.toRadians(pitch)) / 4;
                    double dz = Math.cos(Math.toRadians(yaw)) * flat;
                    String seen = "air";
                    for (int i = 1; seen.equals("air") || seen.equals("barrier") || seen.equals("light"); i++) {
                        int x = floor(mark.x() + dx * i);
                        int y = floor(mark.y() + 1.62 + dy * i);
                        int z = floor(mark.z() + dz * i);
                        assertTrue(V.contains(x, y, z), "open at yaw " + yaw + " pitch " + pitch + " from " + mark);
                        seen = id(V.get(x, y, z));
                    }
                }
            }
        }
    }

    @Test
    void fourLitPickupPadsClearOfTheMarksAndCloseToEveryOne() {
        List<Marker> pickups = MAP.markers("pickup");
        assertEquals(4, pickups.size());
        for (Marker pickup : pickups) {
            assertTrue(pickup.x() > ShootingRangeMine.LEFT && pickup.x() < ShootingRangeMine.RIGHT + 1);
            assertTrue(pickup.z() > 0 && pickup.z() < ShootingRangeMine.BACK + 1);
            assertEquals(level(pickup.z()), pickup.y(), pickup.toString());
            assertTrue(Walk.standable(V, floor(pickup.x()), (int) pickup.y(), floor(pickup.z())), pickup.toString());
            // the pad is the lit block under the pickup
            assertEquals("shroomlight", id(V.get(floor(pickup.x()), (int) pickup.y() - 1, floor(pickup.z()))),
                    pickup.toString());
            for (Marker mark : MARKS) {
                assertTrue(Math.hypot(pickup.x() - mark.x(), pickup.z() - mark.z()) >= 1.3,
                        "taken without a step: " + pickup);
            }
        }
        // no mark is left with a long run to the nearest power-up
        for (Marker mark : MARKS) {
            double nearest = pickups.stream()
                    .mapToDouble(pickup -> Math.hypot(pickup.x() - mark.x(), pickup.z() - mark.z()))
                    .min().orElseThrow();
            assertTrue(nearest <= 2.6, nearest + " to the nearest pickup from " + mark);
        }
    }

    /**
     * Still water is walled in. A waterfall is the state vanilla settles into: a source sunk in the wall, a flowing
     * block in front of it and falling water that always lands in a source pool, so nothing flows once it runs.
     */
    @Test
    void theWaterIsWalledInAndEveryFallLandsInAPool() {
        int[] falling = {0};
        V.forEach((x, y, z, state) -> {
            if (!id(state).equals("water")) {
                return;
            }
            String at = state + " at " + x + " " + y + " " + z;
            if (state.equals("minecraft:water")) {
                int[][] around = {{x - 1, y, z}, {x + 1, y, z}, {x, y, z - 1}, {x, y, z + 1}, {x, y - 1, z}};
                for (int[] side : around) {
                    assertTrue(!V.isAir(side[0], side[1], side[2]), "water spills at " + x + " " + y + " " + z);
                }
                return;
            }
            // a flowing block over air or over its own column would drain away
            assertTrue(!V.isAir(x, y - 1, z), "flowing water over air at " + at);
            if (state.contains("level=8")) {
                falling[0]++;
                String below = V.get(x, y - 1, z);
                assertTrue(below.equals("minecraft:water") || below.contains("level=8"),
                        "a fall ends on " + below + " at " + at);
            }
        });
        assertTrue(falling[0] >= 20, falling[0] + " blocks of falling water");
    }

    /** Painted without physics, so whatever needs support or open air must already have it. */
    @Test
    void nothingWouldPopOffOnABlockUpdate() {
        V.forEach((x, y, z, state) -> {
            String id = id(state);
            String at = id + " at " + x + " " + y + " " + z;
            assertTrue(!id.equals("lava") && !id.equals("bedrock"), at);
            // leaves without persistent=true decay in a world with random ticks off only if a tick checks them
            assertTrue(!id.endsWith("_leaves") || state.contains("persistent=true"), at);
            String below = id(V.get(x, y - 1, z));
            String above = id(V.get(x, y + 1, z));
            switch (id) {
                case "lantern" -> assertTrue(!V.isAir(x, state.contains("hanging=true") ? y + 1 : y - 1, z), at);
                case "rail", "powered_rail" -> assertTrue(!V.isAir(x, y - 1, z) && !below.equals("water"), at);
                case "iron_chain" -> assertTrue(!V.isAir(x, y + 1, z), at);
                case "sand", "gravel", "red_sand" -> assertTrue(!V.isAir(x, y - 1, z), at);
                case "short_grass", "tall_grass", "fern", "large_fern", "poppy", "red_tulip", "pink_tulip", "peony",
                     "rose_bush", "lilac", "dandelion", "cornflower", "azure_bluet", "allium", "oxeye_daisy" ->
                        assertTrue(!state.contains("half=upper") ? SOIL.contains(below) : below.equals(id), at);
                case "pink_petals", "azalea", "flowering_azalea", "moss_carpet" -> assertTrue(SOIL.contains(below), at);
                case "lily_pad" -> assertTrue(below.equals("water"), at);
                case "glow_lichen", "vine" -> assertTrue(clings(x, y, z, state), at);
                case "cave_vines", "cave_vines_plant" -> assertTrue(
                        above.equals("cave_vines_plant") || above.equals("cave_vines") || solidBlock(above), at);
                default -> {
                    // everything else stands without support
                }
            }
        });
    }

    private static final Set<String> SOIL = Set.of("moss_block", "grass_block", "podzol", "rooted_dirt", "dirt");

    private static boolean solidBlock(String id) {
        return !id.equals("air") && !id.equals("water") && !id.equals("light") && !id.endsWith("_leaves")
                && !id.contains("vine") && !id.equals("glow_lichen") && !id.equals("lantern");
    }

    /** A multiface plant keeps only the faces it is painted on, each of which needs a solid block behind it. */
    private static boolean clings(int x, int y, int z, String state) {
        int[][] faces = {{0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
        String[] names = {"up", "down", "north", "south", "west", "east"};
        boolean any = false;
        for (int i = 0; i < faces.length; i++) {
            if (!state.contains(names[i] + "=true")) {
                continue;
            }
            any = true;
            if (!solidBlock(id(V.get(x + faces[i][0], y + faces[i][1], z + faces[i][2])))) {
                return false;
            }
        }
        return any;
    }

    @Test
    void everyMarkerIsInsideTheArenaAndTheTemplateStaysSmall() {
        MinigameArenaSpec arena = MAP.arena();
        assertTrue(arena.isValid());
        assertEquals(ShootingRangeMine.TEMPLATE, MAP.template());
        assertEquals("shooting_range@mine", MAP.id());
        assertEquals("Hầm Mỏ", MAP.name());
        for (Marker m : MAP.markers()) {
            assertTrue(m.x() >= arena.minX() && m.x() < arena.maxX() + 1
                    && m.y() >= arena.minY() && m.y() < arena.maxY() + 1
                    && m.z() >= arena.minZ() && m.z() < arena.maxZ() + 1, "outside: " + m);
        }
        assertTrue(arena.minY() < GROUND - 1 && arena.maxY() >= DECK + 2 + 4);
        assertTrue(V.count() < 100_000, V.count() + " blocks");
    }

    @Test
    void theRockIsPatchedOreAndLanternsLightIt() {
        Map<String, Integer> count = new HashMap<>();
        V.forEach((x, y, z, state) -> count.merge(id(state), 1, Integer::sum));
        assertTrue(count.getOrDefault("deepslate", 0) > 3000 && count.getOrDefault("stone", 0) > 3000
                && count.getOrDefault("tuff", 0) > 1500, count.toString());
        int ore = 0;
        for (Map.Entry<String, Integer> e : count.entrySet()) {
            if (e.getKey().endsWith("_ore")) {
                ore += e.getValue();
            }
        }
        assertTrue(ore >= 150, ore + " ore blocks");
        assertTrue(count.getOrDefault("lantern", 0) >= 30, count.getOrDefault("lantern", 0) + " lanterns");
        // the cavern is green and blue: moss and grass floors, azalea trees, flowers, water
        int leaves = count.getOrDefault("azalea_leaves", 0) + count.getOrDefault("flowering_azalea_leaves", 0);
        int flowers = 0;
        for (String flower : List.of("poppy", "red_tulip", "pink_tulip", "pink_petals", "peony", "rose_bush")) {
            flowers += count.getOrDefault(flower, 0);
        }
        assertTrue(count.getOrDefault("moss_block", 0) >= 800, count.getOrDefault("moss_block", 0) + " moss blocks");
        assertTrue(count.getOrDefault("grass_block", 0) >= 200, count.getOrDefault("grass_block", 0) + " grass blocks");
        assertTrue(leaves >= 600, leaves + " azalea leaves");
        assertTrue(flowers >= 40, flowers + " flowers");
        assertTrue(count.getOrDefault("water", 0) >= 1500, count.getOrDefault("water", 0) + " water");
        assertTrue(count.getOrDefault("glow_lichen", 0) >= 100, count.getOrDefault("glow_lichen", 0) + " glow lichen");
        // every light source of the cavern: lamps and the glow of berries, lichen and the trees
        List<int[]> lamps = new ArrayList<>();
        List<int[]> plants = new ArrayList<>();
        int[] berries = {0};
        V.forEach((x, y, z, state) -> {
            switch (id(state)) {
                case "lantern", "shroomlight" -> lamps.add(new int[]{x, y, z});
                case "cave_vines", "cave_vines_plant" -> {
                    if (state.contains("berries=true")) {
                        berries[0]++;
                        plants.add(new int[]{x, y, z});
                    }
                }
                case "glow_lichen", "light" -> plants.add(new int[]{x, y, z});
                default -> {
                    // gives no light
                }
            }
        });
        assertTrue(berries[0] >= 100, berries[0] + " glow berries");
        List<int[]> glows = new ArrayList<>(lamps);
        glows.addAll(plants);
        List<Marker> lit = new ArrayList<>(MAP.markers("target"));
        lit.addAll(MARKS);
        lit.addAll(MAP.markers("rail_start"));
        lit.addAll(MAP.markers("rail_end"));
        for (Marker spot : lit) {
            assertTrue(near(glows, spot, 9.0), "dark spot " + spot);
        }
        // the colour of the light comes from the plants as well as from the lamps
        for (Marker pen : MAP.markers("target")) {
            assertTrue(near(plants, pen, 9.0), "a pen lit by lamps only: " + pen);
        }
    }

    private static boolean near(List<int[]> lights, Marker spot, double reach) {
        return lights.stream().anyMatch(l -> Math.sqrt(Math.pow(l[0] - spot.x(), 2)
                + Math.pow(l[1] - spot.y(), 2) + Math.pow(l[2] - spot.z(), 2)) <= reach);
    }

    @Test
    void buildingTwiceGivesTheSameMap() {
        GreyboxMap again = ShootingRangeMine.build();
        assertEquals(V.count(), again.voxels().count());
        assertEquals(MAP.markers(), again.markers());
        long[] sums = new long[2];
        V.forEach((x, y, z, state) -> sums[0] += state.hashCode() * 31L + x * 7L + y * 13L + z * 17L);
        again.voxels().forEach((x, y, z, state) -> sums[1] += state.hashCode() * 31L + x * 7L + y * 13L + z * 17L);
        assertEquals(sums[0], sums[1]);
    }

    /** Every place a target is spawned at: pens, both ends of every path, golden runs. */
    private static List<Marker> shotSpots() {
        List<Marker> all = new ArrayList<>(MAP.markers("target"));
        all.addAll(MAP.markers("golden"));
        all.addAll(MAP.markers("rail_start"));
        all.addAll(MAP.markers("rail_end"));
        return all;
    }

    /** The middle of what is shot at; for a pen animal its head, since the fence of its own pen covers its feet. */
    private static double[] aim(Marker spot) {
        double up = switch (spot.kind()) {
            case "target" -> Body.PEN.height() * 0.85;
            case "golden" -> Body.WALK.height() / 2;
            default -> Body.of(bandOf(spot)).height() / 2;
        };
        return new double[]{spot.x(), spot.y() + up, spot.z()};
    }

    private static Band bandOf(Marker spot) {
        for (Rail rail : layout().rails()) {
            if (rail.start().equals(spot) || rail.end().equals(spot)) {
                return rail.band();
            }
        }
        throw new AssertionError("on no rail: " + spot);
    }

    private static List<double[]> path(Marker a, Marker b, double step) {
        double length = Math.sqrt(Math.pow(b.x() - a.x(), 2) + Math.pow(b.y() - a.y(), 2)
                + Math.pow(b.z() - a.z(), 2));
        int steps = (int) Math.ceil(length / step);
        List<double[]> points = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            points.add(new double[]{a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t,
                    a.z() + (b.z() - a.z()) * t});
        }
        return points;
    }

    private static String point(double[] p) {
        return String.format("%.1f %.1f %.1f", p[0], p[1], p[2]);
    }

    /** Walking level of the gallery at depth z: the first row is at {@link #DECK}, each row behind it one higher. */
    private static int level(double z) {
        return DECK + Math.max(0, floor(z));
    }

    private static int floor(double c) {
        return (int) Math.floor(c);
    }

    /** X and Z of a {@link Walk#key} cell. */
    private static int cellX(long key) {
        return (short) (key >> 32);
    }

    private static int cellY(long key) {
        return (short) (key >> 16);
    }

    private static int cellZ(long key) {
        return (short) key;
    }

    private static String id(String state) {
        int bracket = state.indexOf('[');
        return state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
    }

    /** Fences collide 1.5 blocks high, which {@link Walk} would otherwise hop like a full block. */
    private static Voxels tallFences(Voxels from) {
        Voxels copy = new Voxels(from.minX(), from.minY(), from.minZ(), from.maxX(), from.maxY(), from.maxZ());
        from.forEach(copy::set);
        from.forEach((x, y, z, state) -> {
            if (id(state).endsWith("_fence") && from.isAir(x, y + 1, z)) {
                copy.set(x, y + 1, z, "barrier");
            }
        });
        return copy;
    }

    /** Lines of sight and arrow flights over the collision shapes of the painted blocks. */
    static final class Sight {

        private static final double[][] NONE = {};
        private static final double[][] CUBE = {{0, 0, 0, 1, 1, 1}};
        /** Arrows fly through water and rails, and light blocks have no shape. */
        private static final Set<String> NO_COLLISION = Set.of("water", "rail", "powered_rail", "light",
                "short_grass", "tall_grass", "fern", "large_fern", "poppy", "dandelion", "cornflower", "azure_bluet",
                "allium", "oxeye_daisy", "red_tulip", "pink_tulip", "pink_petals", "peony", "rose_bush", "lilac",
                "glow_lichen", "vine", "cave_vines", "cave_vines_plant", "moss_carpet", "lily_pad", "hanging_roots");

        private final Map<Long, String> blocks = new HashMap<>();

        Sight(Voxels v) {
            v.forEach((x, y, z, state) -> blocks.put(Walk.key(x, y, z), state));
        }

        boolean sees(Marker mark, double[] to) {
            return blocker(mark, to) == null;
        }

        /** Id of the first block between the eyes on this mark and the point, or null. */
        String blocker(Marker mark, double[] to) {
            return clip(new double[]{mark.x(), mark.y() + 1.62, mark.z()}, to);
        }

        /** Whether a full-draw arrow can be put into some part of a mob of this size standing at {@code at}. */
        boolean canHit(Marker mark, double[] at, double width, double height) {
            for (double up : new double[]{0.5, 0.85, 0.2}) {
                for (double side : new double[]{0.0, -0.4, 0.4}) {
                    double[] point = {at[0] + side * width, at[1] + up * height, at[2]};
                    if (arrowBlocker(mark, point) == null) {
                        return true;
                    }
                }
            }
            return false;
        }

        /**
         * Same for a full-draw arrow. Vanilla 26.1: it leaves 0.1 under the eyes at 3 blocks a tick, and each
         * tick moves, then keeps 99% of its speed, then loses 0.05 to gravity.
         */
        String arrowBlocker(Marker mark, double[] to) {
            double[] from = {mark.x(), mark.y() + 1.52, mark.z()};
            double dx = to[0] - from[0];
            double dz = to[2] - from[2];
            double flat = Math.hypot(dx, dz);
            double low = -Math.PI / 3;
            double high = Math.PI / 4;
            for (int i = 0; i < 40; i++) {
                double mid = (low + high) / 2;
                if (rise(mid, flat) < to[1] - from[1]) {
                    low = mid;
                } else {
                    high = mid;
                }
            }
            double speed = 3.0 * Math.cos(low);
            double climb = 3.0 * Math.sin(low);
            double gone = 0;
            double y = from[1];
            while (gone < flat) {
                double part = Math.min(1.0, (flat - gone) / speed);
                double next = gone + speed * part;
                String hit = clip(new double[]{from[0] + dx * gone / flat, y, from[2] + dz * gone / flat},
                        new double[]{from[0] + dx * next / flat, y + climb * part, from[2] + dz * next / flat});
                if (hit != null) {
                    return hit;
                }
                gone = next;
                y += climb * part;
                speed *= 0.99;
                climb = climb * 0.99 - 0.05;
            }
            return null;
        }

        /** Height gained by the time the arrow has covered {@code flat} blocks. */
        private static double rise(double pitch, double flat) {
            double speed = 3.0 * Math.cos(pitch);
            double climb = 3.0 * Math.sin(pitch);
            double gone = 0;
            double y = 0;
            for (int tick = 0; tick < 200 && gone + speed < flat; tick++) {
                gone += speed;
                y += climb;
                speed *= 0.99;
                climb = climb * 0.99 - 0.05;
            }
            return y + climb * (flat - gone) / speed;
        }

        /** Whether a mob of this size standing at {@code at} overlaps no block. */
        boolean free(double[] at, double width, double height) {
            double[] mob = {at[0] - width / 2, at[1], at[2] - width / 2,
                    at[0] + width / 2, at[1] + height, at[2] + width / 2};
            for (int x = floor(mob[0]); x <= floor(mob[3]); x++) {
                for (int y = floor(mob[1]) - 1; y <= floor(mob[4]); y++) {
                    for (int z = floor(mob[2]); z <= floor(mob[5]); z++) {
                        for (double[] box : shape(blocks.get(Walk.key(x, y, z)))) {
                            if (x + box[0] < mob[3] && x + box[3] > mob[0] && y + box[1] < mob[4]
                                    && y + box[4] > mob[1] + 0.07 && z + box[2] < mob[5] && z + box[5] > mob[2]) {
                                return false;
                            }
                        }
                    }
                }
            }
            return true;
        }

        /**
         * Walks the cells the segment passes through, as vanilla block clipping does, and tests each one's
         * shape against the whole segment.
         */
        private String clip(double[] from, double[] to) {
            int[] cell = {floor(from[0]), floor(from[1]), floor(from[2])};
            int[] step = new int[3];
            double[] next = new double[3];
            double[] delta = new double[3];
            for (int a = 0; a < 3; a++) {
                double d = to[a] - from[a];
                step[a] = (int) Math.signum(d);
                delta[a] = step[a] == 0 ? Double.MAX_VALUE : Math.abs(1 / d);
                next[a] = step[a] == 0 ? Double.MAX_VALUE
                        : delta[a] * (step[a] > 0 ? cell[a] + 1 - from[a] : from[a] - cell[a]);
            }
            while (true) {
                String state = blocks.get(Walk.key(cell[0], cell[1], cell[2]));
                for (double[] box : shape(state)) {
                    if (crosses(from, to, cell, box)) {
                        return id(state);
                    }
                }
                int a = next[0] < next[1] ? (next[0] < next[2] ? 0 : 2) : (next[1] < next[2] ? 1 : 2);
                if (next[a] > 1) {
                    return null;
                }
                cell[a] += step[a];
                next[a] += delta[a];
            }
        }

        private static boolean crosses(double[] from, double[] to, int[] cell, double[] box) {
            double enter = 0;
            double leave = 1;
            for (int a = 0; a < 3; a++) {
                double d = to[a] - from[a];
                double min = cell[a] + box[a];
                double max = cell[a] + box[a + 3];
                if (d == 0) {
                    if (from[a] < min || from[a] > max) {
                        return false;
                    }
                    continue;
                }
                double t0 = (min - from[a]) / d;
                double t1 = (max - from[a]) / d;
                enter = Math.max(enter, Math.min(t0, t1));
                leave = Math.min(leave, Math.max(t0, t1));
            }
            return enter <= leave;
        }

        /** Collision boxes as min x, y, z and max x, y, z for the shapes this map uses. */
        private static double[][] shape(String state) {
            if (state == null) {
                return NONE;
            }
            String id = id(state);
            if (NO_COLLISION.contains(id)) {
                return NONE;
            }
            if (id.endsWith("_fence")) {
                List<double[]> boxes = new ArrayList<>(5);
                boxes.add(new double[]{0.375, 0, 0.375, 0.625, 1.5, 0.625});
                if (state.contains("north=true")) {
                    boxes.add(new double[]{0.375, 0, 0, 0.625, 1.5, 0.375});
                }
                if (state.contains("south=true")) {
                    boxes.add(new double[]{0.375, 0, 0.625, 0.625, 1.5, 1});
                }
                if (state.contains("west=true")) {
                    boxes.add(new double[]{0, 0, 0.375, 0.375, 1.5, 0.625});
                }
                if (state.contains("east=true")) {
                    boxes.add(new double[]{0.625, 0, 0.375, 1, 1.5, 0.625});
                }
                return boxes.toArray(double[][]::new);
            }
            if (id.endsWith("_slab")) {
                boolean top = state.contains("type=top");
                return new double[][]{{0, top ? 0.5 : 0, 0, 1, top ? 1 : 0.5, 1}};
            }
            if (id.equals("azalea") || id.equals("flowering_azalea")) {
                return new double[][]{{0, 0.5, 0, 1, 1, 1}, {0.4375, 0, 0.4375, 0.5625, 0.5, 0.5625}};
            }
            if (id.equals("lantern")) {
                return new double[][]{{0.3125, 0.0625, 0.3125, 0.6875, 0.625, 0.6875}};
            }
            if (id.equals("iron_chain")) {
                return new double[][]{{0.40625, 0, 0.40625, 0.59375, 1, 0.59375}};
            }
            return CUBE;
        }
    }
}
