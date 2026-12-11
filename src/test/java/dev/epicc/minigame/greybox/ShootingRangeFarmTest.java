package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShootingRangeFarmTest {

    private static final int GROUND = ShootingRangeFarm.GROUND;
    private static final int DECK = ShootingRangeFarm.DECK;
    /** A spot counts as playable when at least this many of the twelve marks can shoot it. */
    private static final int MOST = 9;

    private final GreyboxMap map = ShootingRangeFarm.build();
    private final Voxels v = map.voxels();
    private final Sight sight = new Sight(v);
    private final List<Marker> marks = map.markers("spawn");

    /** Depth bands of the gallery with the mob each one is judged by: the smallest that lives there. */
    private enum Band {
        NEAR(10, 18, 0.4, 0.7), WATER(18, 22, 0.75, 0.4), MID(22, 34, 0.6, 1.95), FAR(36, 50, 0.5, 0.9);

        final double from;
        final double to;
        final double width;
        final double height;

        Band(double from, double to, double width, double height) {
            this.from = from;
            this.to = to;
            this.width = width;
            this.height = height;
        }

        static Band of(Marker spot) {
            for (Band band : values()) {
                if (-spot.z() >= band.from && -spot.z() <= band.to) {
                    return band;
                }
            }
            throw new AssertionError("in no band: " + spot);
        }
    }

    @Test
    void twelveMarksStandTwoApartAndFaceTheField() {
        assertEquals(26, ShootingRangeFarm.RIGHT - ShootingRangeFarm.LEFT + 1);
        assertEquals(4, ShootingRangeFarm.BACK + 1);
        assertEquals(12, marks.size());
        List<Marker> line = marks.stream().sorted(Comparator.comparingDouble(Marker::x)).toList();
        for (int i = 0; i < line.size(); i++) {
            Marker mark = line.get(i);
            assertEquals(DECK, mark.y());
            assertEquals(180.0f, mark.yaw(), "looks north into the field");
            for (double side : new double[]{-0.3, 0.3}) {
                assertTrue(Walk.standable(v, floor(mark.x() + side), DECK, floor(mark.z())), "mark " + i);
            }
            // the board painted under a mark is centred on it
            assertEquals(v.get(floor(mark.x()) - 1, DECK - 1, 0), v.get(floor(mark.x()), DECK - 1, 0), "mark " + i);
            if (i > 0) {
                assertEquals(2.0, mark.x() - line.get(i - 1).x(), 1e-9);
                assertEquals(line.get(i - 1).z(), mark.z(), 1e-9);
            }
        }
        // a game that hands marks out in order keeps any even party mirrored about the middle
        for (int players = 2; players <= marks.size(); players += 2) {
            List<Marker> taken = marks.subList(0, players);
            assertEquals(0.0, taken.stream().mapToDouble(Marker::x).sum(), 1e-9, players + " players");
            double widest = taken.stream().mapToDouble(mark -> Math.abs(mark.x())).max().orElseThrow();
            assertEquals(players - 1.0, widest, 1e-9, players + " players");
        }
        MinigameArenaSpec arena = map.arena();
        assertTrue(Walk.standable(v, floor(arena.spawnX()), (int) arena.spawnY(), floor(arena.spawnZ())));
    }

    @Test
    void theDeckCanBeWalkedButNotLeft() {
        Voxels solid = tallFences(v);
        int deck = (ShootingRangeFarm.RIGHT - ShootingRangeFarm.LEFT + 1) * (ShootingRangeFarm.BACK + 1);
        Set<Long> walk = Walk.reach(solid, 0, DECK, 0);
        for (int x = ShootingRangeFarm.LEFT; x <= ShootingRangeFarm.RIGHT; x++) {
            for (int z = 0; z <= ShootingRangeFarm.BACK; z++) {
                assertTrue(walk.contains(Walk.key(x, DECK, z)), "cut off: " + x + " " + z);
            }
        }
        assertEquals(deck, walk.size(), "walked off the deck");
        assertEquals(deck, Walk.reach(solid, 0, DECK, 0, 3).size(), "jumped off the deck");
    }

    @Test
    void everyTargetSpotSitsInItsBand() {
        List<Marker> pens = map.markers("target");
        List<Marker> starts = map.markers("rail_start");
        List<Marker> ends = map.markers("rail_end");
        assertEquals(starts.size(), ends.size());
        assertTrue(pens.size() + starts.size() >= 16 && pens.size() + starts.size() <= 24);

        Map<Band, Integer> count = new EnumMap<>(Band.class);
        for (Marker spot : joined(pens, starts)) {
            count.merge(Band.of(spot), 1, Integer::sum);
        }
        assertTrue(count.get(Band.NEAR) >= 4 && count.get(Band.WATER) >= 2, count.toString());
        assertTrue(count.get(Band.MID) >= 4 && count.get(Band.FAR) >= 4, count.toString());
        for (int i = 0; i < starts.size(); i++) {
            assertEquals(Band.of(starts.get(i)), Band.of(ends.get(i)), "rail " + i + " changes band");
        }

        for (Marker spot : joined(joined(pens, starts), ends)) {
            assertTrue(Math.abs(spot.x()) <= 22, "outside the 44 wide field: " + spot);
            switch (Band.of(spot)) {
                case NEAR -> assertEquals(GROUND, spot.y(), spot.toString());
                case WATER -> {
                    assertTrue(spot.y() > GROUND - 1 && spot.y() + Band.WATER.height < GROUND, spot.toString());
                    assertEquals("minecraft:water", v.get(floor(spot.x()), floor(spot.y()), floor(spot.z())));
                }
                case MID -> assertTrue(spot.y() == GROUND + 3 || spot.y() == GROUND + 6, spot.toString());
                case FAR -> assertTrue(spot.y() >= GROUND + 8 && spot.y() <= GROUND + 14, spot.toString());
            }
        }
    }

    @Test
    void pensHoldTheirAnimals() {
        Voxels solid = tallFences(v);
        for (Marker spot : map.markers("target")) {
            Set<Long> roam = Walk.reach(solid, floor(spot.x()), (int) spot.y(), floor(spot.z()));
            assertTrue(roam.size() >= 15 && roam.size() <= 32, roam.size() + " cells from " + spot);
        }
    }

    /** Animals wander the whole pen, so judge every place in it, not only the spawn spot. */
    @Test
    void penAnimalsStayInReachAlsoAStepBehindTheMarks() {
        Voxels solid = tallFences(v);
        Set<Long> pens = new HashSet<>();
        for (Marker spot : map.markers("target")) {
            pens.addAll(Walk.reach(solid, floor(spot.x()), (int) spot.y(), floor(spot.z())));
        }
        // width, height, then the share wanted from the mark, half a block behind it and mid deck
        double[][] animals = {{0.4, 0.7, 0.70, 0.70, 0.30}, {0.9, 0.9, 0.88, 0.88, 0.45}, {0.9, 1.4, 0.97, 0.97, 0.70}};
        double[] stands = {marks.getFirst().z(), 0.7, 1.5};
        for (double[] animal : animals) {
            List<double[]> places = new ArrayList<>();
            for (int x = -23; x <= 22; x++) {
                for (int z = -22; z <= -1; z++) {
                    if (!pens.contains(Walk.key(x, GROUND, z))) {
                        continue;
                    }
                    for (double dx : new double[]{0.25, 0.75}) {
                        for (double dz : new double[]{0.25, 0.75}) {
                            double[] at = {x + dx, GROUND, z + dz};
                            if (sight.free(at, animal[0], animal[1])) {
                                places.add(at);
                            }
                        }
                    }
                }
            }
            for (int i = 0; i < stands.length; i++) {
                double stand = stands[i];
                long hits = 0;
                for (Marker mark : marks) {
                    Marker from = new Marker("spawn", mark.x(), mark.y(), stand, mark.yaw());
                    hits += places.stream().filter(at -> sight.canHit(from, at, animal[0], animal[1])).count();
                }
                double share = (double) hits / (places.size() * marks.size());
                assertTrue(share >= animal[2 + i],
                        "only " + share + " of a " + animal[1] + " tall animal's pen from z " + stand);
            }
        }
    }

    @Test
    void swimmersStayInReachFromTheFrontThreeRowsOfTheDeck() {
        List<Marker> starts = map.markers("rail_start");
        List<Marker> ends = map.markers("rail_end");
        for (int i = 0; i < starts.size(); i++) {
            if (Band.of(starts.get(i)) != Band.WATER) {
                continue;
            }
            for (double[] at : path(starts.get(i), ends.get(i), 1.0)) {
                for (double stand : new double[]{marks.getFirst().z(), 1.5, 2.5}) {
                    long hits = marks.stream()
                            .map(mark -> new Marker("spawn", mark.x(), mark.y(), stand, mark.yaw()))
                            .filter(from -> sight.canHit(from, at, Band.WATER.width, Band.WATER.height))
                            .count();
                    assertTrue(hits >= MOST, hits + " reach the swimmer at " + point(at) + " from z " + stand);
                }
            }
        }
    }

    @Test
    void movingTargetsHaveClearPathsAndWalkersHaveAFloor() {
        List<Marker> starts = map.markers("rail_start");
        List<Marker> ends = map.markers("rail_end");
        for (int i = 0; i < starts.size(); i++) {
            Band band = Band.of(starts.get(i));
            for (double[] at : path(starts.get(i), ends.get(i), 0.25)) {
                assertTrue(sight.free(at, band.width, band.height), "blocked rail " + i + " at " + point(at));
                if (band == Band.MID) {
                    assertTrue(!v.isAir(floor(at[0]), floor(at[1] - 0.5), floor(at[2])), "no floor, rail " + i);
                }
                if (band == Band.WATER) {
                    assertEquals("minecraft:water", v.get(floor(at[0]), floor(at[1]), floor(at[2])));
                }
            }
        }
    }

    @Test
    void goldenTargetsHaveARunOfFourBlocksEachWay() {
        List<Marker> golden = map.markers("golden");
        assertTrue(golden.size() >= 2);
        for (Marker spot : golden) {
            double dx = -Math.sin(Math.toRadians(spot.yaw()));
            double dz = Math.cos(Math.toRadians(spot.yaw()));
            for (double step = -4.0; step <= 4.0; step += 0.25) {
                double[] at = {spot.x() + dx * step, spot.y(), spot.z() + dz * step};
                assertTrue(sight.free(at, Band.MID.width, Band.MID.height), "blocked run at " + point(at));
                assertTrue(!v.isAir(floor(at[0]), floor(at[1] - 0.5), floor(at[2])), "no floor at " + point(at));
            }
        }
    }

    @Test
    void everySpotIsInSightOfMostMarks() {
        for (Marker spot : shotSpots()) {
            double[] aim = aim(spot);
            long seen = marks.stream().filter(mark -> sight.sees(mark, aim)).count();
            assertTrue(seen >= MOST, seen + " marks see " + spot);
        }
    }

    @Test
    void aFullDrawArrowReachesEverySpotFromMostMarks() {
        for (Marker spot : shotSpots()) {
            double[] aim = aim(spot);
            long hits = marks.stream().filter(mark -> sight.arrowBlocker(mark, aim) == null).count();
            assertTrue(hits >= MOST, hits + " marks can hit " + spot);
        }
    }

    @Test
    void treesArchesAndWindmillsCutSightlinesWithoutBlindingTheLine() {
        List<Marker> starts = map.markers("rail_start");
        List<Marker> ends = map.markers("rail_end");
        Set<String> cutBy = new HashSet<>();
        int timed = 0;
        for (int i = 0; i < starts.size(); i++) {
            Band band = Band.of(starts.get(i));
            boolean window = false;
            for (double[] at : path(starts.get(i), ends.get(i), 1.0)) {
                double[] aim = {at[0], at[1] + band.height / 2, at[2]};
                int seen = 0;
                for (Marker mark : marks) {
                    String blocker = sight.blocker(mark, aim);
                    if (blocker == null) {
                        seen++;
                    } else {
                        cutBy.add(blocker);
                        window = true;
                    }
                }
                assertTrue(seen >= 5, "only " + seen + " marks see rail " + i + " at " + point(at));
            }
            if (window) {
                timed++;
            }
        }
        // each of these blocks belongs to one kind of occluder only
        assertTrue(cutBy.contains("oak_leaves"), "no tree is in the way: " + cutBy);
        assertTrue(cutBy.contains("birch_fence"), "no arch is in the way: " + cutBy);
        assertTrue(cutBy.contains("white_wool"), "no windmill sail is in the way: " + cutBy);
        assertTrue(timed >= starts.size() / 3, "only " + timed + " paths have a timing window");
    }

    @Test
    void noLevelOrDownwardLookFromAMarkRunsOffTheMap() {
        for (Marker mark : marks) {
            for (int yaw = 0; yaw < 360; yaw++) {
                for (int pitch = 0; pitch >= -60; pitch -= 3) {
                    double flat = Math.cos(Math.toRadians(pitch)) / 4;
                    double dx = Math.sin(Math.toRadians(yaw)) * flat;
                    double dy = Math.sin(Math.toRadians(pitch)) / 4;
                    double dz = Math.cos(Math.toRadians(yaw)) * flat;
                    String seen = "air";
                    for (int i = 1; seen.equals("air") || seen.equals("barrier"); i++) {
                        int x = floor(mark.x() + dx * i);
                        int y = floor(mark.y() + 1.62 + dy * i);
                        int z = floor(mark.z() + dz * i);
                        assertTrue(v.contains(x, y, z), "open at yaw " + yaw + " pitch " + pitch + " from " + mark);
                        seen = id(v.get(x, y, z));
                    }
                }
            }
        }
    }

    @Test
    void leftAndRightMirrorEachOther() {
        for (int x = v.minX(); x < 0; x++) {
            for (int y = v.minY(); y <= v.maxY(); y++) {
                for (int z = v.minZ(); z <= v.maxZ(); z++) {
                    assertEquals(flipped(v.get(x, y, z)), properties(v.get(-1 - x, y, z)), x + " " + y + " " + z);
                }
            }
        }
        for (Marker marker : map.markers()) {
            assertTrue(map.markers(marker.kind()).stream().anyMatch(other -> mirrored(marker, other)),
                    "no twin for " + marker);
        }
        // a mark and a spot see each other exactly when their mirror images do
        for (Marker spot : shotSpots()) {
            Marker twin = shotSpots().stream().filter(other -> mirrored(spot, other)).findFirst().orElseThrow();
            for (Marker mark : marks) {
                Marker other = marks.stream().filter(m -> mirrored(mark, m)).findFirst().orElseThrow();
                assertEquals(sight.sees(mark, aim(spot)), sight.sees(other, aim(twin)), mark + " " + spot);
            }
        }
    }

    @Test
    void fourLitPickupPadsClearOfTheMarksAndCloseToEveryOne() {
        List<Marker> pickups = map.markers("pickup");
        assertEquals(4, pickups.size());
        for (Marker pickup : pickups) {
            assertTrue(pickup.x() > ShootingRangeFarm.LEFT && pickup.x() < ShootingRangeFarm.RIGHT + 1);
            assertTrue(pickup.z() > 0 && pickup.z() < ShootingRangeFarm.BACK + 1);
            assertTrue(Walk.standable(v, floor(pickup.x()), DECK, floor(pickup.z())), pickup.toString());
            // the pad is two lit blocks centred on the pickup
            for (int x = floor(pickup.x()) - 1; x <= floor(pickup.x()); x++) {
                assertEquals("sea_lantern", id(v.get(x, DECK - 1, floor(pickup.z()))), pickup.toString());
            }
            for (Marker mark : marks) {
                assertTrue(Math.hypot(pickup.x() - mark.x(), pickup.z() - mark.z()) >= 2.0,
                        "taken without a step: " + pickup);
            }
        }
        // no mark is left with a long run to the nearest power-up
        for (Marker mark : marks) {
            double nearest = pickups.stream()
                    .mapToDouble(pickup -> Math.hypot(pickup.x() - mark.x(), pickup.z() - mark.z()))
                    .min().orElseThrow();
            assertTrue(nearest <= 3.1, nearest + " to the nearest pickup from " + mark);
        }
    }

    @Test
    void theWaterIsWalledIn() {
        v.forEach((x, y, z, state) -> {
            if (!state.equals("minecraft:water")) {
                return;
            }
            int[][] around = {{x - 1, y, z}, {x + 1, y, z}, {x, y, z - 1}, {x, y, z + 1}, {x, y - 1, z}};
            for (int[] side : around) {
                String next = id(v.get(side[0], side[1], side[2]));
                assertTrue(!next.equals("air") && !next.equals("wheat") && !next.equals("carrots"),
                        "water spills at " + x + " " + y + " " + z);
            }
        });
    }

    /** Painted without physics, so whatever needs support or open air must already have it. */
    @Test
    void nothingWouldPopOffOnABlockUpdate() {
        v.forEach((x, y, z, state) -> {
            String at = id(state) + " at " + x + " " + y + " " + z;
            assertTrue(!id(state).endsWith("_leaves") || state.contains("persistent=true"), "decays: " + at);
            switch (id(state)) {
                case "wheat", "carrots" -> assertEquals("farmland", id(v.get(x, y - 1, z)), at);
                case "farmland", "dirt_path" -> assertTrue(Walk.passable(v, x, y + 1, z)
                        || Set.of("wheat", "carrots").contains(id(v.get(x, y + 1, z))), at);
                case "lantern" -> assertTrue(!v.isAir(x, state.contains("hanging=true") ? y + 1 : y - 1, z), at);
                case "poppy", "cornflower", "pink_petals" -> assertTrue(
                        Set.of("grass_block", "moss_block", "dirt", "coarse_dirt").contains(id(v.get(x, y - 1, z))), at);
                case "vine" -> assertTrue(!v.isAir(state.contains("west=true") ? x - 1 : x + 1, y, z), at);
                // every ladder here faces south, onto the wall to its north
                case "ladder" -> assertTrue(state.contains("facing=south") && !v.isAir(x, y, z - 1), at);
                default -> {
                    // everything else stands without support
                }
            }
        });
    }

    @Test
    void everyMarkerIsInsideTheArenaAndTheTemplateStaysSmall() {
        MinigameArenaSpec arena = map.arena();
        assertTrue(arena.isValid());
        assertEquals(ShootingRangeFarm.TEMPLATE, map.template());
        for (Marker m : map.markers()) {
            assertTrue(m.x() >= arena.minX() && m.x() < arena.maxX() + 1
                    && m.y() >= arena.minY() && m.y() < arena.maxY() + 1
                    && m.z() >= arena.minZ() && m.z() < arena.maxZ() + 1, "outside: " + m);
        }
        assertTrue(v.count() < 150_000, v.count() + " blocks");
    }

    /** Every place a target is spawned at: pens, both ends of every path, golden runs. */
    private List<Marker> shotSpots() {
        return joined(joined(map.markers("target"), map.markers("golden")),
                joined(map.markers("rail_start"), map.markers("rail_end")));
    }

    private static double[] aim(Marker spot) {
        double height = spot.kind().equals("golden") ? Band.MID.height : Band.of(spot).height;
        return new double[]{spot.x(), spot.y() + height / 2, spot.z()};
    }

    private static List<Marker> joined(List<Marker> a, List<Marker> b) {
        List<Marker> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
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

    private static boolean mirrored(Marker a, Marker b) {
        return Math.abs(a.x() + b.x()) < 1e-9 && a.y() == b.y() && a.z() == b.z();
    }

    private static Set<String> properties(String state) {
        Set<String> parts = new HashSet<>(Arrays.asList(state.split("[\\[\\],]")));
        parts.remove("");
        return parts;
    }

    /** The properties a block should have on the other side of the axis. */
    private static Set<String> flipped(String state) {
        return properties(state.replace("east", "#").replace("west", "east").replace("#", "west"));
    }

    private static String point(double[] p) {
        return String.format("%.1f %.1f %.1f", p[0], p[1], p[2]);
    }

    private static int floor(double c) {
        return (int) Math.floor(c);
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
        /** Arrows fly through water, crops and flowers. */
        private static final Set<String> NO_COLLISION = Set.of("water", "wheat", "carrots", "poppy", "cornflower",
                "pink_petals");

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
            if (id.equals("ladder")) {
                return new double[][]{{0, 0, 0, 1, 1, 0.1875}};
            }
            if (id.equals("farmland") || id.equals("dirt_path")) {
                return new double[][]{{0, 0, 0, 1, 0.9375, 1}};
            }
            if (id.equals("lantern")) {
                return new double[][]{{0.3125, 0.0625, 0.3125, 0.6875, 0.625, 0.6875}};
            }
            if (id.equals("lightning_rod")) {
                return new double[][]{{0.375, 0, 0.375, 0.625, 1, 0.625}};
            }
            return CUBE;
        }
    }
}
