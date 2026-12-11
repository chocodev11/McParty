package dev.epicc.minigame.blockjump;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Builds one chain of single blocks per player. Everyone gets the same sequence of jump shapes, so the same
 * difficulty; only the headings differ, chosen so each chain stays inside its own wedge of the arena. Headings are
 * the four block directions, which keeps every gap a whole number of blocks.
 */
public final class JumpGenerator {

    /**
     * One jump: {@code gap} air blocks between the edges, {@code rise} from top to top and {@code side} blocks off
     * the straight line. All of them can be made from a single block without a run-up.
     */
    public record Shape(int gap, int rise, int side) {
    }

    public record Cell(int x, int y, int z) {
    }

    /** The slice of the arena one chain may use, angles in radians round the centre. */
    public record Wedge(double centerX, double centerZ, double angle, double halfAngle, double minRadius,
                        double maxRadius) {

        /** Whether a block at this cell keeps {@code margin} blocks to the sides of the slice. */
        boolean contains(int x, int z, double margin) {
            double dx = x + 0.5 - centerX;
            double dz = z + 0.5 - centerZ;
            double radius = Math.hypot(dx, dz);
            double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - angle, Math.PI * 2.0));
            return radius >= minRadius + margin && radius <= maxRadius - margin
                    && off < halfAngle && radius * Math.sin(halfAngle - off) >= margin;
        }
    }

    private static final List<Shape> EASY = List.of(new Shape(1, 0, 0), new Shape(2, 0, 0), new Shape(1, 1, 0));
    private static final List<Shape> MEDIUM = List.of(new Shape(2, 0, 1), new Shape(3, 0, 0), new Shape(3, -1, 0),
            new Shape(2, -1, 1), new Shape(2, 1, 0));
    private static final List<Shape> HARD = List.of(new Shape(3, 0, 0), new Shape(2, 1, 0), new Shape(2, 0, 1),
            new Shape(3, -2, 0));
    private static final List<Shape> EXPERT = List.of(new Shape(3, 0, 1), new Shape(2, 1, 1), new Shape(3, -1, 1));
    private static final Shape LAST = new Shape(2, 0, 0);

    /** A chain may sink this far below its start, which keeps a fall clear of the arena floor. */
    static final int MAX_DROP = 4;
    /** Half width of the start pad and the finish platform. */
    static final int PAD = 1;
    private static final double SIDE_MARGIN = 1.5;
    /** Free blocks over both ends of a jump: a jumping player needs just over three. */
    private static final int HEADROOM = 4;
    private static final int ATTEMPTS = 50;
    private static final int SEARCH_BUDGET = 20_000;
    /** East, south, west, north; the opposite is two further. */
    private static final int[][] HEADINGS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private final Wedge wedge;
    private final List<Shape> shapes;
    private final SplittableRandom random;
    private final List<Cell> chain = new ArrayList<>();
    private int budget = SEARCH_BUDGET;

    private JumpGenerator(Wedge wedge, List<Shape> shapes, SplittableRandom random) {
        this.wedge = wedge;
        this.shapes = shapes;
        this.random = random;
    }

    /**
     * One chain per start: the centre of its 3x3 start pad, a block per jump, and last the centre of the 3x3
     * finish. Empty when the wedges have no room for any sequence tried.
     */
    public static List<List<Cell>> chains(long seed, int jumps, List<Cell> starts, List<Wedge> wedges) {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            SplittableRandom random = new SplittableRandom(seed * ATTEMPTS + attempt);
            List<Shape> shapes = shapes(jumps, random);
            List<List<Cell>> chains = new ArrayList<>();
            for (int i = 0; i < starts.size(); i++) {
                JumpGenerator generator = new JumpGenerator(wedges.get(i), shapes, random);
                generator.chain.add(starts.get(i));
                if (!generator.extend(-1)) {
                    break;
                }
                chains.add(List.copyOf(generator.chain));
            }
            if (chains.size() == starts.size()) {
                return chains;
            }
        }
        return List.of();
    }

    /** Jump shapes getting harder along the way; the tiers are laid out for 24 jumps and stretch with the count. */
    static List<Shape> shapes(int jumps, SplittableRandom random) {
        List<Shape> shapes = new ArrayList<>(jumps);
        int height = 0;
        while (shapes.size() < jumps - 1) {
            int tier = (shapes.size() * 24 / jumps) + 1;
            List<Shape> pool = tier <= 6 ? EASY : tier <= 14 ? MEDIUM : tier <= 20 ? HARD : EXPERT;
            Shape shape = pool.get(random.nextInt(pool.size()));
            if (height + shape.rise() >= -MAX_DROP) {
                height += shape.rise();
                shapes.add(shape);
            }
        }
        shapes.add(LAST);
        return shapes;
    }

    /** Depth-first search over the headings of the remaining jumps. */
    private boolean extend(int lastHeading) {
        int jump = chain.size() - 1;
        if (jump == shapes.size()) {
            return true;
        }
        if (--budget < 0) {
            return false;
        }
        Shape shape = shapes.get(jump);
        boolean last = jump == shapes.size() - 1;
        int forward = shape.gap() + 1 + (jump == 0 ? PAD : 0) + (last ? PAD : 0);
        Cell from = chain.getLast();
        List<Integer> options = new ArrayList<>();
        for (int option = 0; option < (shape.side() == 0 ? 4 : 8); option++) {
            // never straight back over the blocks just used
            if (lastHeading < 0 || option % 4 != (lastHeading + 2) % 4) {
                options.add(option);
            }
        }
        for (int i = options.size(); i > 1; i--) {
            Collections.swap(options, i - 1, random.nextInt(i));
        }
        for (int option : options) {
            int[] ahead = HEADINGS[option % 4];
            int side = option < 4 ? shape.side() : -shape.side();
            Cell to = new Cell(from.x() + ahead[0] * forward - ahead[1] * side, from.y() + shape.rise(),
                    from.z() + ahead[1] * forward + ahead[0] * side);
            if (wedge.contains(to.x(), to.z(), SIDE_MARGIN + (last ? PAD : 0)) && clear(from, to, last ? PAD : 0)) {
                chain.add(to);
                if (extend(option % 4)) {
                    return true;
                }
                chain.removeLast();
            }
        }
        return false;
    }

    /** No earlier block in the way of the jump, over its ends or beside the landing. */
    private boolean clear(Cell from, Cell to, int landingHalf) {
        for (int i = 0; i < chain.size() - 1; i++) {
            Cell block = chain.get(i);
            int half = 1 + landingHalf + (i == 0 ? PAD : 0);
            if (block.x() >= Math.min(from.x(), to.x()) - half && block.x() <= Math.max(from.x(), to.x()) + half
                    && block.z() >= Math.min(from.z(), to.z()) - half && block.z() <= Math.max(from.z(), to.z()) + half
                    && block.y() >= Math.min(from.y(), to.y()) && block.y() <= Math.max(from.y(), to.y()) + HEADROOM) {
                return false;
            }
        }
        return true;
    }
}
