package dev.epicc.minigame.greybox;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.lasertag.LaserTagLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaserTagShipyardTest {

    private static final int GROUND = LaserTagShipyard.GROUND;
    private static final int DECK = LaserTagShipyard.DECK;
    private static final int TOP = LaserTagShipyard.TOP;
    private static final double EYE = 1.62;
    /** Launch speeds of {@code minigame.laser_tag.jump-pad} in the default config. */
    private static final double PAD_FORWARD = 0.6;
    private static final double PAD_UP = 0.95;
    /** Speed a sprinting player adds in the air each tick while holding forward. */
    private static final double AIR_FORWARD = 0.0255;
    private static final List<String> EMITTERS = List.of("shroomlight", "froglight", "sea_lantern");

    private final GreyboxMap map = LaserTagShipyard.build();
    private final Voxels v = map.voxels();
    private final MinigameArenaSpec arena = map.arena();
    /** Everywhere a player gets to on foot, jumping gaps of up to three blocks. */
    private final Set<Long> reach = Walk.reach(v, cell(arena.spawnX()), GROUND, cell(arena.spawnZ()), 3);

    @Test
    void theMarkersFitTheGame() {
        ArenaMap arenaMap = ArenaMap.of(map);
        LaserTagLayout layout = LaserTagLayout.parse(arenaMap).orElseThrow();
        assertTrue(layout.spawns().size() >= 16, "spawns " + layout.spawns().size());
        assertTrue(layout.jumpPads().size() >= 4 && layout.jumpPads().size() <= 8);
        assertEquals("laser_tag@shipyard", map.id());
        assertEquals("laser_tag_shipyard", map.template());
        for (Marker marker : map.markers()) {
            assertTrue(arena.minX() <= marker.x() && marker.x() <= arena.maxX() + 1 && arena.minZ() <= marker.z()
                    && marker.z() <= arena.maxZ() + 1 && arena.minY() <= marker.y() && marker.y() <= arena.maxY(),
                    marker + " outside the box");
        }
    }

    @Test
    void theYardIsSixtyFourWideAndNobodyLeavesIt() {
        assertEquals(64, LaserTagShipyard.HIGH - LaserTagShipyard.LOW + 1);
        int highest = 0;
        for (int[] at : cells(reach)) {
            assertTrue(at[0] >= LaserTagShipyard.LOW && at[0] <= LaserTagShipyard.HIGH && at[2] >= LaserTagShipyard.LOW
                    && at[2] <= LaserTagShipyard.HIGH, "a way out at " + Arrays.toString(at));
            highest = Math.max(highest, at[1]);
        }
        assertTrue(arena.minX() < LaserTagShipyard.LOW && arena.maxX() > LaserTagShipyard.HIGH);
        assertTrue(arena.minZ() < LaserTagShipyard.LOW && arena.maxZ() > LaserTagShipyard.HIGH);
        assertTrue(arena.maxY() >= highest + 4, "no air over " + highest);
        assertTrue(level(reach, GROUND).size() > 1500, "ground " + level(reach, GROUND).size());
        assertTrue(level(reach, DECK).size() > 500, "deck " + level(reach, DECK).size());
        assertTrue(level(reach, TOP).size() > 300, "runs " + level(reach, TOP).size());
    }

    /**
     * Wide means that a 3x3 square fits. On every level each cell lies in one, except the steps of a flight, which a
     * test of its own checks; the squares lead everywhere, and the runs join the deck through the catwalks.
     */
    @Test
    void noWayIsNarrowerThanThree() {
        Set<Long> runs = runs();
        for (Set<Long> level : List.of(level(reach, GROUND), deck(), runs)) {
            Set<Long> centres = new HashSet<>();
            Set<Long> wide = new HashSet<>();
            for (int[] at : cells(level)) {
                if (around(at).stream().allMatch(level::contains)) {
                    centres.add(key(at));
                    wide.addAll(around(at));
                }
            }
            List<String> narrow = cells(level).stream()
                    .filter(at -> !wide.contains(key(at)) && !v.get(at[0], at[1] - 1, at[2]).contains("stairs"))
                    .map(Arrays::toString).toList();
            assertTrue(narrow.isEmpty(), "narrow at " + narrow);
            // one square on overlaps the next, also diagonally; the two runs are joined through the deck, below
            if (level.equals(runs)) {
                continue;
            }
            Set<Long> joined = flood9(centres, centres.iterator().next());
            assertEquals(centres.size(), joined.size(), "a narrow way near "
                    + Arrays.toString(position(centres.stream().filter(c -> !joined.contains(c)).findFirst().orElse(0L))));
        }
        // the two runs are only joined by the deck: take the deck and the runs together and they are one piece
        Set<Long> upper = upper();
        Set<Long> centres = new HashSet<>();
        for (int[] at : cells(upper)) {
            if (around(at).stream().allMatch(upper::contains)) {
                centres.add(key(at));
            }
        }
        assertEquals(centres.size(), flood9(centres, centres.iterator().next()).size(), "the runs are cut off the deck");
    }

    /** Take any 3x3 spot away: a few cells behind a lamp or a cover do not make a dead end, but no part is cut off. */
    @Test
    void noSpotIsTheOnlyWayToAnother() {
        Set<Long> ground = level(reach, GROUND);
        // the hop onto a plinth is a step on the way, not a wall
        cells(level(reach, GROUND + 1)).forEach(at -> ground.add(Walk.key(at[0], GROUND, at[2])));
        for (Set<Long> level : List.of(ground, upper())) {
            for (int[] at : cells(level)) {
                if (at[0] % 2 != 0 || at[2] % 2 != 0) {
                    continue;
                }
                Set<Long> rest = new HashSet<>(level);
                around(at).forEach(rest::remove);
                int cutOff = rest.size() - flood(rest, largestStart(rest, at)).size();
                assertTrue(cutOff <= 3, cutOff + " cells have their only way past " + Arrays.toString(at));
            }
        }
    }

    /** The top of the bulwark is a ledge nobody has to use: the hull's own footprint is not a walkway. */
    private static boolean onHull(int x, int z) {
        int beam = LaserTagShipyard.beam(z);
        return beam >= 0 && x >= -beam - 1 && x <= beam;
    }

    /** The tops of the two runs, bulwark ledges left out. */
    private Set<Long> runs() {
        Set<Long> runs = new HashSet<>();
        for (int[] at : cells(level(reach, TOP))) {
            if (!onHull(at[0], at[2])) {
                runs.add(key(at));
            }
        }
        return runs;
    }

    /** The deck, with the landing stages one step under it drawn on its level: a step of one is no wall. */
    private Set<Long> deck() {
        Set<Long> deck = new HashSet<>(level(reach, DECK));
        for (int[] at : cells(level(reach, DECK - 1))) {
            if (!v.get(at[0], at[1] - 1, at[2]).contains("stairs")) {
                deck.add(Walk.key(at[0], DECK, at[2]));
            }
        }
        return deck;
    }

    /** Deck and runs together, drawn on one level, because a catwalk is a step of one between them. */
    private Set<Long> upper() {
        Set<Long> upper = deck();
        cells(runs()).forEach(at -> upper.add(Walk.key(at[0], DECK, at[2])));
        return upper;
    }

    @Test
    void sixFlightsLeadUpFromTheGround() {
        Set<Long> steps = new HashSet<>();
        for (int[] at : cells(reach)) {
            if (v.get(at[0], at[1] - 1, at[2]).contains("stairs")) {
                steps.add(key(at));
            }
        }
        int flights = 0;
        while (!steps.isEmpty()) {
            List<int[]> flight = new ArrayList<>();
            ArrayDeque<Long> queue = new ArrayDeque<>(Set.of(steps.iterator().next()));
            Set<Long> seen = new HashSet<>(queue);
            while (!queue.isEmpty()) {
                int[] at = position(queue.poll());
                flight.add(at);
                for (Facing facing : Facing.values()) {
                    for (int dy = -1; dy <= 1; dy++) {
                        long next = Walk.key(at[0] + facing.dx(), at[1] + dy, at[2] + facing.dz());
                        if (steps.contains(next) && seen.add(next)) {
                            queue.add(next);
                        }
                    }
                }
            }
            steps.removeAll(seen);
            int minX = flight.stream().mapToInt(at -> at[0]).min().orElseThrow();
            int maxX = flight.stream().mapToInt(at -> at[0]).max().orElseThrow();
            int minZ = flight.stream().mapToInt(at -> at[2]).min().orElseThrow();
            int maxZ = flight.stream().mapToInt(at -> at[2]).max().orElseThrow();
            assertTrue(Math.min(maxX - minX, maxZ - minZ) >= 2, "a flight narrower than three at " + minX + " " + minZ);
            int top = flight.stream().mapToInt(at -> at[1]).max().orElseThrow();
            assertTrue(top == DECK || top == TOP, "a flight to nowhere at " + minX + " " + minZ);
            flights++;
        }
        assertEquals(6, flights);
    }

    /**
     * The pad is a 2x2 of sea lanterns round the marker, flush with the floor so that walking over it launches (the
     * session fires when the feet are level with the marker), and it throws a runner onto the dock steps and from there
     * to the deck, whether he holds forward in the air or lets go.
     */
    @Test
    void everyJumpPadThrowsARunnerOntoTheDeck() {
        List<Marker> pads = map.markers("jump_pad");
        assertEquals(6, pads.size());
        for (Marker pad : pads) {
            assertEquals(GROUND, pad.y(), 0.0);
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    String cell = v.get((int) pad.x() + dx, GROUND - 1, (int) pad.z() + dz);
                    assertTrue(cell.contains("sea_lantern"), pad + " has no pad at " + dx + " " + dz);
                    assertTrue(Walk.standable(v, (int) pad.x() + dx, GROUND, (int) pad.z() + dz),
                            pad + " is not walked over at " + dx + " " + dz);
                }
            }
            // holding forward, and with no input in the air at all
            for (double air : new double[]{AIR_FORWARD, 0.0}) {
                for (double side : new double[]{-0.9, 0.0, 0.9}) {
                    for (double back : new double[]{-0.9, 0.0, 0.9}) {
                        double[] landing = fly(pad, side, back, air);
                        assertTrue(landing[1] >= DECK - 3 && landing[1] <= DECK, pad + " from " + side + " " + back
                                + " with " + air + " lands at " + Arrays.toString(landing));
                        assertTrue(reach.contains(Walk.key(cell(landing[0]), (int) landing[1], cell(landing[2]))),
                                pad + " lands off the deck at " + Arrays.toString(landing));
                        assertTrue(stepsUpToTheDeck(cell(landing[0]), (int) landing[1], cell(landing[2])),
                                pad + " lands on steps that do not lead to the deck at " + Arrays.toString(landing));
                    }
                }
            }
        }
    }

    /** Hops up one block at a time, without ever setting foot on the ground, until the deck is reached. */
    private boolean stepsUpToTheDeck(int x, int y, int z) {
        Set<Long> seen = new HashSet<>(Set.of(Walk.key(x, y, z)));
        ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{x, y, z}));
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (at[1] == DECK) {
                return true;
            }
            for (Facing facing : Facing.values()) {
                int nx = at[0] + facing.dx();
                int nz = at[2] + facing.dz();
                for (int dy = 1; dy >= 0; dy--) {
                    boolean room = dy == 0 || Walk.passable(v, at[0], at[1] + 2, at[2]);
                    if (room && Walk.standable(v, nx, at[1] + dy, nz) && seen.add(Walk.key(nx, at[1] + dy, nz))) {
                        queue.add(new int[]{nx, at[1] + dy, nz});
                    }
                }
            }
        }
        return false;
    }

    /** One rust family and one light neutral for the containers; no teal, purple or navy anywhere. */
    @Test
    void theContainersKeepToOneFamilyAndALightNeutral() {
        Set<String> blocks = new HashSet<>();
        v.forEach((x, y, z, state) -> blocks.add(state));
        for (String block : blocks) {
            for (String stray : List.of("warped", "prismarine", "blue_", "purple", "cyan", "magenta", "green", "lime")) {
                assertFalse(block.contains(stray), "a stray colour " + block);
            }
        }
        assertTrue(blocks.contains("minecraft:orange_terracotta") && blocks.contains("minecraft:calcite"));
    }

    /**
     * The walls of the south-east and north-west corner drop to one container so that the ship shows over them; a
     * runner on a stack next to them meets two bars on the inner row, so nobody gets out that way.
     */
    @Test
    void theCornerGapsAreLowAndFenced() {
        int low = GROUND + 3;
        int tall = GROUND + 9;
        // outer row of the wall: the gap corners one container, the others three
        assertEquals(low, topAt(LaserTagShipyard.HIGH + 3, 20), "east wall at the south-east corner");
        assertEquals(low, topAt(20, LaserTagShipyard.HIGH + 3), "south wall at the south-east corner");
        assertEquals(low, topAt(LaserTagShipyard.LOW - 3, -20), "west wall at the north-west corner");
        assertEquals(low, topAt(-20, LaserTagShipyard.LOW - 3), "north wall at the north-west corner");
        assertEquals(tall, topAt(LaserTagShipyard.HIGH + 3, -20), "east wall at the north-east corner");
        assertEquals(tall, topAt(-20, LaserTagShipyard.HIGH + 3), "south wall at the south-west corner");
        // two bars on the inner row, so that no stack beside it can be climbed or jumped from
        for (int[] at : new int[][]{{20, LaserTagShipyard.HIGH + 1}, {LaserTagShipyard.HIGH + 1, 20},
                {-20, LaserTagShipyard.LOW - 1}, {LaserTagShipyard.LOW - 1, -20}}) {
            assertEquals("iron_bars", v.get(at[0], low, at[1]).replace("minecraft:", ""));
            assertEquals("iron_bars", v.get(at[0], low + 1, at[1]).replace("minecraft:", ""));
        }
    }

    /** Height of the first free cell over the highest block of a column. */
    private int topAt(int x, int z) {
        int y = v.maxY();
        while (v.isAir(x, y, z)) {
            y--;
        }
        return y + 1;
    }

    @Test
    void spawnsAreApartAndOutOfSight() {
        List<Marker> spawns = map.markers("spawn");
        assertTrue(spawns.size() >= 16);
        int ground = 0;
        int deck = 0;
        int runs = 0;
        List<String> problems = new ArrayList<>();
        for (Marker from : spawns) {
            int level = (int) from.y();
            ground += level == GROUND ? 1 : 0;
            deck += level == DECK ? 1 : 0;
            runs += level == TOP ? 1 : 0;
            if (!reach.contains(Walk.key(cell(from.x()), level, cell(from.z())))) {
                problems.add("cut off: " + from);
            }
            for (double ahead = 0; ahead <= 4; ahead += 0.5) {
                int x = cell(from.x() - Math.sin(Math.toRadians(from.yaw())) * ahead);
                int z = cell(from.z() + Math.cos(Math.toRadians(from.yaw())) * ahead);
                if (!Walk.standable(v, x, level, z)) {
                    problems.add(from + " looks at a wall");
                    break;
                }
            }
            for (Marker to : spawns) {
                if (from == to) {
                    continue;
                }
                if (Math.hypot(from.x() - to.x(), from.z() - to.z()) < 14) {
                    problems.add(from + " next to " + to);
                }
                boolean seen = false;
                for (double dx : new double[]{-0.5, 0, 0.5}) {
                    for (double dz : new double[]{-0.5, 0, 0.5}) {
                        for (double dy : new double[]{0.2, 1.0, 1.8}) {
                            seen |= sees(from.x(), from.y() + EYE, from.z(), to.x() + dx, to.y() + dy, to.z() + dz);
                        }
                    }
                }
                if (seen) {
                    problems.add(from + " sees " + to);
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
        assertTrue(ground >= 10 && deck >= 2 && runs >= 2, ground + " " + deck + " " + runs);
        // the first ones are what a small party gets
        assertTrue(Math.hypot(spawns.get(0).x() - spawns.get(1).x(), spawns.get(0).z() - spawns.get(1).z()) >= 30);
    }

    /** Duels happen over 10 to 25 blocks: the long views are rare slits, and none crosses the yard. */
    @Test
    void sightlinesAreShort() {
        List<int[]> spots = cells(reach).stream()
                .filter(at -> (at[1] == GROUND || at[1] == DECK || at[1] == TOP) && at[0] % 3 == 0 && at[2] % 3 == 0)
                .toList();
        int views = 0;
        int far = 0;
        int longest = 0;
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                int[] a = spots.get(i);
                int[] b = spots.get(j);
                if (sees(a[0] + 0.5, a[1] + EYE, a[2] + 0.5, b[0] + 0.5, b[1] + EYE, b[2] + 0.5)) {
                    double distance = Math.hypot(a[0] - b[0], a[2] - b[2]);
                    longest = Math.max(longest, (int) distance);
                    views++;
                    far += distance > 25 ? 1 : 0;
                }
            }
        }
        assertTrue(longest < 50, "a view of " + longest);
        assertTrue(far < 0.1 * views, far + " of " + views + " views are longer than 25");
    }

    /**
     * Whoever steps off the deck, a catwalk or a run lands within six blocks on solid floor, and from a cover walks
     * down to the ground; the dock floor is whole under the whole box.
     */
    @Test
    void thereIsNoDeathDrop() {
        Set<Long> checked = new HashSet<>();
        for (int[] at : cells(reach)) {
            if (at[1] == GROUND) {
                continue;
            }
            for (Facing facing : Facing.values()) {
                int x = at[0] + facing.dx();
                int z = at[2] + facing.dz();
                if (!Walk.passable(v, x, at[1], z) || !Walk.passable(v, x, at[1] + 1, z)) {
                    continue;
                }
                int y = at[1];
                while (Walk.passable(v, x, y - 1, z) && y > arena.minY()) {
                    y--;
                }
                String floor = v.get(x, y - 1, z);
                assertTrue(at[1] - y <= 6, "a fall of " + (at[1] - y) + " beside " + Arrays.toString(at));
                assertTrue(y >= GROUND && !floor.contains("lava") && !floor.contains("water"),
                        "a bad landing " + floor + " at " + x + " " + y + " " + z);
                if (y > GROUND && checked.add(Walk.key(x, y, z))) {
                    assertTrue(Walk.standable(v, x, y, z), "no room to stand at " + x + " " + y + " " + z);
                    assertTrue(walksDown(x, y, z), "no way down from " + x + " " + y + " " + z);
                }
            }
        }
        for (int x = LaserTagShipyard.LOW; x <= LaserTagShipyard.HIGH; x++) {
            for (int z = LaserTagShipyard.LOW; z <= LaserTagShipyard.HIGH; z++) {
                String floor = v.get(x, GROUND - 1, z);
                assertFalse(Walk.passable(v, x, GROUND - 1, z), "no floor at " + x + " " + z);
                assertFalse(floor.contains("lava") || floor.contains("water"), floor + " at " + x + " " + z);
            }
        }
        assertTrue(arena.minY() < GROUND - 1);
    }

    /** Steps down from a landing, as a bot would take them, until a way leads to the ground; fails on a dead end. */
    private boolean walksDown(int x, int y, int z) {
        Set<Long> seen = new HashSet<>(Set.of(Walk.key(x, y, z)));
        ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{x, y, z}));
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (at[1] == GROUND) {
                return true;
            }
            for (Facing facing : Facing.values()) {
                int nx = at[0] + facing.dx();
                int nz = at[2] + facing.dz();
                if (!Walk.passable(v, nx, at[1], nz) || !Walk.passable(v, nx, at[1] + 1, nz)) {
                    continue;
                }
                for (int drop = 0; drop <= 4; drop++) {
                    if (Walk.standable(v, nx, at[1] - drop, nz) && seen.add(Walk.key(nx, at[1] - drop, nz))) {
                        queue.add(new int[]{nx, at[1] - drop, nz});
                        break;
                    }
                }
            }
        }
        return false;
    }

    /** The bulwark is one block high: deck and lanes see one another, so the deck is high ground and not a roof. */
    @Test
    void theDeckIsContested() {
        int mutual = 0;
        int fromDeck = 0;
        for (int[] deck : cells(level(reach, DECK))) {
            if (deck[0] % 3 != 0 || deck[2] % 3 != 0 || !onHull(deck[0], deck[2])) {
                continue;
            }
            for (int[] ground : cells(level(reach, GROUND))) {
                if (ground[0] % 3 != 0 || ground[2] % 3 != 0
                        || Math.hypot(deck[0] - ground[0], deck[2] - ground[2]) > 25) {
                    continue;
                }
                boolean down = sees(deck[0] + 0.5, DECK + EYE, deck[2] + 0.5, ground[0] + 0.5, GROUND + 1.0, ground[2] + 0.5);
                boolean up = sees(ground[0] + 0.5, GROUND + EYE, ground[2] + 0.5, deck[0] + 0.5, DECK + 1.0, deck[2] + 0.5);
                fromDeck += down ? 1 : 0;
                mutual += down && up ? 1 : 0;
            }
        }
        assertTrue(fromDeck >= 100, "the deck sees the lanes from " + fromDeck + " pairs");
        assertTrue(mutual >= 40, "only " + mutual + " pairs see each other both ways");
    }

    /** No lane lies in the dark: lamps, lit doors, hanging lights and hidden light blocks reach the floor itself. */
    @Test
    void theLanesAreLit() {
        int[][][] lit = light();
        int dark = 0;
        int cells = 0;
        List<String> dim = new ArrayList<>();
        for (Set<Long> level : List.of(level(reach, GROUND), deck(), runs())) {
            for (int[] at : cells(level)) {
                cells++;
                int got = lit[at[0] - v.minX()][at[1] - v.minY()][at[2] - v.minZ()];
                assertTrue(got >= 4, "dark at " + Arrays.toString(at) + ": " + got);
                dark += got < 8 ? 1 : 0;
                if (got < 8) {
                    dim.add(at[0] + "," + at[1] + "," + at[2]);
                }
            }
        }
        assertTrue(dark < 0.05 * cells, dark + " of " + cells + " cells are dim: " + dim);
    }

    /** Block light as the game spreads it: a source gives its level and each step through open cells loses one. */
    private int[][][] light() {
        int[][][] level = new int[v.maxX() - v.minX() + 1][v.maxY() - v.minY() + 1][v.maxZ() - v.minZ() + 1];
        List<int[]> sources = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            int emit = state.startsWith("minecraft:light[level=")
                    ? Integer.parseInt(state.substring("minecraft:light[level=".length(), state.length() - 1))
                    : EMITTERS.stream().anyMatch(state::contains) ? 15 : 0;
            if (emit > 0) {
                level[x - v.minX()][y - v.minY()][z - v.minZ()] = emit;
                sources.add(new int[]{x, y, z});
            }
        });
        ArrayDeque<int[]> queue = new ArrayDeque<>(sources);
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            int here = level[at[0] - v.minX()][at[1] - v.minY()][at[2] - v.minZ()];
            if (here <= 1) {
                continue;
            }
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int x = at[0] + d[0];
                int y = at[1] + d[1];
                int z = at[2] + d[2];
                if (!v.contains(x, y, z) || !(Walk.passable(v, x, y, z) || v.get(x, y, z).contains("iron_bars"))) {
                    continue;
                }
                if (level[x - v.minX()][y - v.minY()][z - v.minZ()] < here - 1) {
                    level[x - v.minX()][y - v.minY()][z - v.minZ()] = here - 1;
                    queue.add(new int[]{x, y, z});
                }
            }
        }
        return level;
    }

    /** Blocks are painted without physics, so whatever obeys gravity has to lie on something already. */
    @Test
    void nothingWouldFall() {
        v.forEach((x, y, z, state) -> {
            assertFalse(state.endsWith("_powder") && v.isAir(x, y - 1, z), state + " hangs at " + x + " " + y + " " + z);
            assertFalse(state.contains("torch") || state.contains("lantern") && !state.contains("sea_")
                    && !state.contains("hanging"), state + " at " + x + " " + y + " " + z);
        });
    }

    /**
     * Where a player lands who runs over the pad: x, feet height, z. {@code air} is the speed gained each tick in the
     * air by holding forward, 0 for letting go; a wall only stops the run.
     */
    private double[] fly(Marker pad, double side, double back, double air) {
        double dx = -Math.sin(Math.toRadians(pad.yaw()));
        double dz = Math.cos(Math.toRadians(pad.yaw()));
        double x = pad.x() + side * dz - back * dx;
        double z = pad.z() + side * dx - back * dz;
        double y = pad.y();
        double up = PAD_UP;
        // the first tick still has the friction of the ground
        double run = PAD_FORWARD + 0.1;
        double friction = 0.546;
        for (int tick = 0; tick < 60; tick++) {
            double nextY = y + up;
            if (up < 0 && !Walk.passable(v, cell(x), cell(nextY), cell(z))) {
                return new double[]{x, Math.floor(nextY) + 1, z};
            }
            y = nextY;
            // 0.3 ahead is the front of the player
            int aheadX = cell(x + dx * (run + 0.3));
            int aheadZ = cell(z + dz * (run + 0.3));
            if (bodyClear(aheadX, y, aheadZ)) {
                x += dx * run;
                z += dz * run;
            } else {
                run = 0;
            }
            up = (up - 0.08) * 0.98;
            run = run * friction + air;
            friction = 0.91;
        }
        return new double[]{x, y, z};
    }

    /** Feet, knees, waist and head of the player in one column: a step is a wall to all of them. */
    private boolean bodyClear(int x, double feet, int z) {
        for (double at : new double[]{0, 0.6, 1.2, 1.8}) {
            if (!Walk.passable(v, x, cell(feet + at), z)) {
                return false;
            }
        }
        return true;
    }

    private boolean sees(double ax, double ay, double az, double bx, double by, double bz) {
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = (int) (length * 5);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            if (!Walk.passable(v, cell(ax + (bx - ax) * t), cell(ay + (by - ay) * t), cell(az + (bz - az) * t))) {
                return false;
            }
        }
        return true;
    }

    private static int cell(double at) {
        return (int) Math.floor(at);
    }

    private static long key(int[] at) {
        return Walk.key(at[0], at[1], at[2]);
    }

    private static List<int[]> cells(Set<Long> keys) {
        return keys.stream().map(LaserTagShipyardTest::position).toList();
    }

    /** The inverse of {@link Walk#key}. */
    private static int[] position(long key) {
        return new int[]{(short) (key >> 32), (short) (key >> 16), (short) key};
    }

    private static Set<Long> level(Set<Long> from, int y) {
        Set<Long> level = new HashSet<>();
        for (int[] at : cells(from)) {
            if (at[1] == y) {
                level.add(key(at));
            }
        }
        return level;
    }

    private static List<Long> around(int[] at) {
        List<Long> square = new ArrayList<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                square.add(Walk.key(at[0] + dx, at[1], at[2] + dz));
            }
        }
        return square;
    }

    /** A cell well away from the closed spot, so that the flood starts on the main part of the level. */
    private static long largestStart(Set<Long> cells, int[] closed) {
        long start = 0;
        double best = -1;
        for (int[] at : cells(cells)) {
            double distance = Math.hypot(at[0] - closed[0], at[2] - closed[2]);
            if (distance > best && cells.containsAll(around(at))) {
                best = distance;
                start = key(at);
            }
        }
        return start;
    }

    /** Like {@link #flood}, but squares that touch at a corner hang together too. */
    private static Set<Long> flood9(Set<Long> cells, long start) {
        Set<Long> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Long> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            for (long next : around(position(queue.poll()))) {
                if (cells.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    /** The part of {@code cells} on one level that hangs together with {@code start}. */
    private static Set<Long> flood(Set<Long> cells, long start) {
        Set<Long> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Long> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            int[] at = position(queue.poll());
            for (Facing facing : Facing.values()) {
                long next = Walk.key(at[0] + facing.dx(), at[1], at[2] + facing.dz());
                if (cells.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
