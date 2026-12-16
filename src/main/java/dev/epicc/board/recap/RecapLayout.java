package dev.epicc.board.recap;

/**
 * Where the round recap draws a board, in art pixels (x right, y down) on a 16:9 canvas: every space on one road
 * that snakes up from the bottom left, row by row, each row bending the same gentle wave, a half circle joining the
 * ends of two rows. The board's real shape is dropped on purpose: a long path only fits big enough to read as a
 * snake. Bukkit-free. A space's centre is a whole pixel boundary, the centre of its 12 px tile.
 */
public final class RecapLayout {

    public record Point(double x, double y) {
    }

    /** The canvas at scale 1; {@link #scale()} grows it for long boards and shrinks it (bigger pixels) for short ones. */
    public static final int CANVAS_WIDTH = 192;
    public static final int CANVAS_HEIGHT = 108;
    /** Art pixels between two spaces of a row, and between two rows (twice the turn's radius). */
    public static final int PITCH = 16;
    public static final int ROW_PITCH = 18;
    /** Rows of the canvas above the road, kept for the round pill. */
    public static final int HEADER = 16;
    /** Room left and right of the road for the turns. */
    static final int SIDE = 8;
    /** Room below the last row's tiles for their shadows and the wave. */
    static final int FOOT = 4;
    /** Short boards get bigger pixels, up to this. */
    static final double MIN_SCALE = 0.6;
    static final int MAX_COLUMNS = 24;

    private final int size;
    private final int columns;
    private final int rows;
    private final double scale;
    private final int left;
    private final int top;
    private final int[] wave;

    private RecapLayout(int size, int columns, double scale) {
        this.size = size;
        this.columns = columns;
        this.rows = (size + columns - 1) / columns;
        this.scale = scale;
        this.left = (int) Math.floor((width() - columns * PITCH) / 2.0);
        this.top = HEADER + (int) Math.floor((height() - neededHeight(rows)) / 2.0);
        this.wave = wave(columns);
    }

    /** The layout of a board of {@code spaces} spaces, in the column count that gives the biggest pixels. */
    public static RecapLayout of(int spaces) {
        int size = Math.max(1, spaces);
        int best = 1;
        double bestScale = Double.MAX_VALUE;
        for (int columns = 1; columns <= Math.min(size, MAX_COLUMNS); columns++) {
            double scale = fit(columns, (size + columns - 1) / columns);
            if (scale < bestScale) {
                bestScale = scale;
                best = columns;
            }
        }
        return new RecapLayout(size, best, Math.max(MIN_SCALE, bestScale));
    }

    private static double fit(int columns, int rows) {
        return Math.max((columns * PITCH + 2.0 * SIDE) / CANVAS_WIDTH, (double) neededHeight(rows) / CANVAS_HEIGHT);
    }

    private static int neededHeight(int rows) {
        return HEADER + (rows - 1) * ROW_PITCH + PITCH + FOOT;
    }

    /** One wave per row, two pixels deep on wide rows; neighbouring spaces never differ by more than a pixel. */
    private static int[] wave(int columns) {
        int[] wave = new int[columns];
        int depth = columns >= 9 ? 2 : columns >= 5 ? 1 : 0;
        for (int col = 1; col < columns; col++) {
            int ideal = (int) Math.round(depth * Math.sin(2.0 * Math.PI * col / (columns - 1)));
            wave[col] = Math.clamp(ideal, wave[col - 1] - 1, wave[col - 1] + 1);
        }
        return wave;
    }

    public int size() {
        return size;
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    /** Canvas size in art pixels over the canvas at scale 1. */
    public double scale() {
        return scale;
    }

    public double width() {
        return CANVAS_WIDTH * scale;
    }

    public double height() {
        return CANVAS_HEIGHT * scale;
    }

    /** Centre of space {@code index} (clamped to the board). */
    public Point centre(int index) {
        int i = Math.clamp(index, 0, size - 1);
        int row = i / columns;
        int col = column(i);
        return new Point(left + col * PITCH + PITCH / 2, top + (rows - 1 - row) * ROW_PITCH + wave[col] + PITCH / 2);
    }

    private int column(int index) {
        int k = index % columns;
        return (index / columns) % 2 == 0 ? k : columns - 1 - k;
    }

    /** Whether the road from {@code index} to the next space turns up into the next row. */
    public boolean turn(int index) {
        return index + 1 < size && index / columns != (index + 1) / columns;
    }

    /** Whether the turn after {@code index} bends round the right end of the rows. */
    public boolean turnsRight(int index) {
        return column(index) == columns - 1;
    }

    /** Pixels the right one of the spaces {@code index} and {@code index + 1} sits below the left one. */
    public int step(int index) {
        Point a = centre(index);
        Point b = centre(index + 1);
        return (int) (a.x() < b.x() ? b.y() - a.y() : a.y() - b.y());
    }

    /** A point {@code position} spaces along the road: straight within a row, round the half circle between rows. */
    public Point along(double position) {
        double clamped = Math.clamp(position, 0.0, size - 1.0);
        int i = (int) Math.floor(clamped);
        double f = clamped - i;
        Point a = centre(i);
        if (f == 0.0) {
            return a;
        }
        Point b = centre(i + 1);
        if (!turn(i)) {
            return new Point(a.x() + (b.x() - a.x()) * f, a.y() + (b.y() - a.y()) * f);
        }
        double mid = (a.y() + b.y()) / 2.0;
        double radius = Math.abs(a.y() - b.y()) / 2.0;
        double angle = Math.PI * f;
        double side = turnsRight(i) ? 1.0 : -1.0;
        return new Point(a.x() + side * radius * Math.sin(angle), mid + (a.y() - mid) * Math.cos(angle));
    }

    /** Sideways offset of token {@code slot} of {@code count} standing on one space: fanned out, closer when crowded. */
    public static double fan(int slot, int count) {
        if (count <= 1) {
            return 0.0;
        }
        int step = count == 2 ? 8 : count == 3 ? 6 : count == 4 ? 5 : 3;
        return (slot - (count - 1) / 2.0) * step;
    }
}
