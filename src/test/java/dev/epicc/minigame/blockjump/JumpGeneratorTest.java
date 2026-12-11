package dev.epicc.minigame.blockjump;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.blockjump.JumpGenerator.Cell;
import dev.epicc.minigame.blockjump.JumpGenerator.Shape;
import dev.epicc.minigame.greybox.BlockJumpWorkshop;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JumpGeneratorTest {

    private static final int JUMPS = 24;
    private static final int HEIGHT = 12;
    private static final int SEEDS = 60;
    private static final ArenaMap WORKSHOP = ArenaMap.of(BlockJumpWorkshop.build());
    private static final BlockJumpLayout LAYOUT = BlockJumpLayout.parse(WORKSHOP).orElseThrow();

    private static List<List<Cell>> chains(int players, long seed) {
        BlockJumpLayout.Field field = LAYOUT.field(players, HEIGHT);
        return JumpGenerator.chains(seed, JUMPS, field.starts(), field.wedges());
    }

    @Test
    void everyPartySizeGetsACompleteChainInsideTheArena() {
        MinigameArenaSpec arena = WORKSHOP.arena();
        for (int players = 1; players <= 12; players++) {
            for (long seed = 0; seed < SEEDS; seed++) {
                List<List<Cell>> chains = chains(players, seed);
                assertEquals(players, chains.size(), players + " players, seed " + seed);
                for (List<Cell> chain : chains) {
                    assertEquals(JUMPS + 1, chain.size());
                    for (Cell cell : chain) {
                        assertTrue(cell.x() > arena.minX() + 1 && cell.x() < arena.maxX() - 1
                                && cell.z() > arena.minZ() + 1 && cell.z() < arena.maxZ() - 1, cell.toString());
                        assertTrue(cell.y() < arena.maxY() - 4, "high enough for a jump: " + cell);
                        // a fall of six blocks is caught before the floor stops it
                        assertTrue(cell.y() + 1 - 6 > arena.spawnY(), "too low: " + cell);
                    }
                }
            }
        }
    }

    @Test
    void everyoneJumpsTheSameShapes() {
        for (long seed = 0; seed < SEEDS; seed++) {
            List<List<Integer>> measured = new ArrayList<>();
            for (List<Cell> chain : chains(7, seed)) {
                List<Integer> steps = new ArrayList<>();
                for (int i = 1; i < chain.size(); i++) {
                    int dx = Math.abs(chain.get(i).x() - chain.get(i - 1).x());
                    int dz = Math.abs(chain.get(i).z() - chain.get(i - 1).z());
                    steps.add(Math.max(dx, dz) * 100 + Math.min(dx, dz) * 10 + chain.get(i).y() - chain.get(i - 1).y());
                }
                measured.add(steps);
            }
            assertEquals(1, new HashSet<>(measured).size(), "seed " + seed);
        }
    }

    @Test
    void chainsOfDifferentPlayersNeverComeClose() {
        for (int players = 2; players <= 12; players++) {
            for (long seed = 0; seed < SEEDS; seed++) {
                List<List<Cell>> chains = chains(players, seed);
                for (int a = 0; a < chains.size(); a++) {
                    for (int b = 0; b < a; b++) {
                        for (Cell one : chains.get(a)) {
                            for (Cell two : chains.get(b)) {
                                assertTrue(Math.max(Math.abs(one.x() - two.x()), Math.abs(one.z() - two.z())) >= 2,
                                        one + " and " + two + " with " + players + " players, seed " + seed);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void nothingAlreadyPlacedIsInTheWayOfAJump() {
        for (long seed = 0; seed < SEEDS; seed++) {
            for (List<Cell> chain : chains(12, seed)) {
                for (int i = 1; i < chain.size() - 1; i++) {
                    Cell from = chain.get(i);
                    Cell to = chain.get(i + 1);
                    Set<Cell> path = new HashSet<>();
                    for (int x = Math.min(from.x(), to.x()); x <= Math.max(from.x(), to.x()); x++) {
                        for (int z = Math.min(from.z(), to.z()); z <= Math.max(from.z(), to.z()); z++) {
                            for (int y = Math.min(from.y(), to.y()) + 1; y <= Math.max(from.y(), to.y()) + 4; y++) {
                                path.add(new Cell(x, y, z));
                            }
                        }
                    }
                    assertTrue(chain.subList(0, i).stream().noneMatch(path::contains), "seed " + seed + " jump " + i);
                }
            }
        }
    }

    @Test
    void chainsDifferFromMatchToMatchAndRepeatForASeed() {
        assertEquals(chains(4, 11), chains(4, 11));
        assertFalse(chains(4, 11).equals(chains(4, 12)));
    }

    /** A sprint jump out of a standing start on one block, with vanilla friction, reaches every shape used. */
    @Test
    void everyShapeIsReachableWithoutARunUp() {
        Set<Shape> used = new HashSet<>();
        for (long seed = 0; seed < 300; seed++) {
            used.addAll(JumpGenerator.shapes(JUMPS, new SplittableRandom(seed)));
        }
        assertTrue(used.size() >= 10, "tiers give variety: " + used);
        for (Shape shape : used) {
            assertTrue(reach(shape.rise()) > shape.gap() + 0.1, shape + " reaches " + reach(shape.rise()));
        }
    }

    /** Widest gap a player clears: from the middle of a block, off its far edge, landing on the next one's near edge. */
    private static double reach(int rise) {
        double half = 0.3;
        double x = 0.5;
        double v = 0.0;
        // sprint to the edge: the feet may hang over by half the body
        while (true) {
            double next = v + 0.1 * 1.3 * 0.98;
            if (x + next > 1.0 + half) {
                break;
            }
            x += next;
            v = next * 0.6 * 0.91;
        }
        // the jump tick: ground acceleration plus the sprint-jump boost
        v += 0.1 * 1.3 * 0.98 + 0.2;
        double y = 0.0;
        double vy = 0.42;
        boolean ground = true;
        while (true) {
            double ny = y + vy;
            if (vy < 0 && ny <= rise) {
                // the move that lands is cut vertically but not sideways
                return x + v + half - 1.0;
            }
            x += v;
            y = ny;
            vy = (vy - 0.08) * 0.98;
            v = v * (ground ? 0.6 * 0.91 : 0.91) + 0.026 * 0.98;
            ground = false;
        }
    }

    @Test
    void aMapWithoutACentreDoesNotFit() {
        assertTrue(BlockJumpLayout.parse(new ArenaMap(WORKSHOP.id(), WORKSHOP.setupWorld(), WORKSHOP.arena(),
                WORKSHOP.markers("spawn"))).isEmpty());
        assertEquals(24, LAYOUT.spawns().size());
    }
}
