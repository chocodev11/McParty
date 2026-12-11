package dev.epicc.minigame.greybox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Block grid in world coordinates. Pure data with no Bukkit, so a blueprint can be unit tested and rendered
 * headless; {@link VoxelPainter} copies it into a world. Writing outside the box throws, so a map can never
 * grow past the extents it declared. Block ids may omit {@code minecraft:}.
 */
public final class Voxels {

    public static final String AIR = "minecraft:air";

    /** Ids, or last words of ids, that never give a fence, pane or bar a full face to attach to. */
    private static final List<String> THIN = List.of(
            "stairs", "slab", "carpet", "lantern", "ladder", "fence", "fence_gate", "pane", "bars", "torch", "door",
            "trapdoor", "cobweb", "sculk_sensor", "sculk_shrieker", "water", "lava", "light", "rod", "barrier",
            "leaves", "chain", "farmland", "wheat", "chest", "enchanting_table", "cactus", "cauldron", "anvil");

    /** Whole blocks that end in a {@link #THIN} word. */
    private static final List<String> WHOLE = List.of("sea_lantern", "jack_o_lantern");

    @FunctionalInterface
    public interface Visitor {
        void block(int x, int y, int z, String state);
    }

    @FunctionalInterface
    public interface Painter {
        String at(int x, int y, int z);
    }

    private final int minX;
    private final int minY;
    private final int minZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final short[] cells;
    private final List<String> palette = new ArrayList<>();
    private final Map<String, Short> ids = new HashMap<>();
    private final Map<String, String> joined = new HashMap<>();
    private int count;

    public Voxels(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = maxX - minX + 1;
        this.sizeY = maxY - minY + 1;
        this.sizeZ = maxZ - minZ + 1;
        this.cells = new short[sizeX * sizeY * sizeZ];
        palette.add(AIR);
        ids.put(AIR, (short) 0);
    }

    public int minX() {
        return minX;
    }

    public int minY() {
        return minY;
    }

    public int minZ() {
        return minZ;
    }

    public int maxX() {
        return minX + sizeX - 1;
    }

    public int maxY() {
        return minY + sizeY - 1;
    }

    public int maxZ() {
        return minZ + sizeZ - 1;
    }

    /** Number of non-air cells. */
    public int count() {
        return count;
    }

    public boolean contains(int x, int y, int z) {
        return x >= minX && x < minX + sizeX && y >= minY && y < minY + sizeY && z >= minZ && z < minZ + sizeZ;
    }

    public void set(int x, int y, int z, String block) {
        if (!contains(x, y, z)) {
            throw new IllegalArgumentException("outside the box: " + x + " " + y + " " + z + " <- " + block);
        }
        int at = index(x, y, z);
        short next = idOf(block);
        short old = cells[at];
        if (old == next) {
            return;
        }
        if (old == 0) {
            count++;
        } else if (next == 0) {
            count--;
        }
        cells[at] = next;
    }

    /** The block as written, without fence or pane connections; air outside the box. */
    public String get(int x, int y, int z) {
        return contains(x, y, z) ? palette.get(cells[index(x, y, z)]) : AIR;
    }

    public boolean isAir(int x, int y, int z) {
        return !contains(x, y, z) || cells[index(x, y, z)] == 0;
    }

    /** Inclusive on both corners, in any order. */
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                    set(x, y, z, block);
                }
            }
        }
    }

    public void clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y0, z0, x1, y1, z1, AIR);
    }

    /** Repaints every cell that holds exactly {@code block}, so a finished build can be textured in one place. */
    public void retexture(String block, Painter painter) {
        short from = idOf(block);
        for (int y = minY; y < minY + sizeY; y++) {
            for (int z = minZ; z < minZ + sizeZ; z++) {
                for (int x = minX; x < minX + sizeX; x++) {
                    if (cells[index(x, y, z)] == from) {
                        set(x, y, z, painter.at(x, y, z));
                    }
                }
            }
        }
    }

    /** Only the six faces of the box, so the inside stays as it was. */
    public void shell(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        int ax = Math.min(x0, x1);
        int bx = Math.max(x0, x1);
        int ay = Math.min(y0, y1);
        int by = Math.max(y0, y1);
        int az = Math.min(z0, z1);
        int bz = Math.max(z0, z1);
        fill(ax, ay, az, bx, ay, bz, block);
        fill(ax, by, az, bx, by, bz, block);
        fill(ax, ay, az, ax, by, bz, block);
        fill(bx, ay, az, bx, by, bz, block);
        fill(ax, ay, az, bx, by, az, block);
        fill(ax, ay, bz, bx, by, bz, block);
    }

    /** Round floor; the extra {@code r} rounds off the single-block nubs at the compass points. */
    public void disc(int cx, int y, int cz, int r, String block) {
        cylinder(cx, y, y, cz, r, block);
    }

    public void cylinder(int cx, int y0, int y1, int cz, int r, String block) {
        int limit = r * r + r;
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (dx * dx + dz * dz <= limit) {
                        set(cx + dx, y, cz + dz, block);
                    }
                }
            }
        }
    }

    /** Round outline: the cells of a disc of radius {@code r} that a disc of {@code r - 1} does not cover. */
    public void ring(int cx, int y, int cz, int r, String block) {
        int outer = r * r + r;
        int inner = (r - 1) * (r - 1) + (r - 1);
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                int d = dx * dx + dz * dz;
                if (d <= outer && d > inner) {
                    set(cx + dx, y, cz + dz, block);
                }
            }
        }
    }

    /** Round rock underside: layer 0 sits at {@code topY} with radius {@code r}, each layer below is 1 smaller. */
    public void cone(int cx, int topY, int cz, int r, int layers, String block) {
        for (int i = 0; i < layers && r - i >= 0; i++) {
            disc(cx, topY - i, cz, r - i, block);
        }
    }

    /** Square rock underside: layer 0 is {@code 2 * half + 1} wide, each layer below is 2 narrower. */
    public void pyramid(int cx, int topY, int cz, int half, int layers, String block) {
        for (int i = 0; i < layers && half - i >= 0; i++) {
            fill(cx - half + i, topY - i, cz - half + i, cx + half - i, topY - i, cz + half - i, block);
        }
    }

    /** Straight run of single blocks, end points included. */
    public void line(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        int steps = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0 : (double) i / steps;
            set((int) Math.round(x0 + (x1 - x0) * t), (int) Math.round(y0 + (y1 - y0) * t),
                    (int) Math.round(z0 + (z1 - z0) * t), block);
        }
    }

    /**
     * Runs {@code drawer} once per quarter turn about the cell-grid point {@code (cx2 / 2, cz2 / 2)}, so one
     * quadrant is drawn four times. The two doubled coordinates must have the same parity: both even centres
     * the turn on a block, both odd centres it on a corner.
     */
    public void quarters(int cx2, int cz2, Consumer<Turn> drawer) {
        for (int quarter = 0; quarter < 4; quarter++) {
            drawer.accept(new Turn(this, quarter, cx2, cz2));
        }
    }

    /** Every non-air cell, with fence, pane and bar connections resolved from their neighbours. */
    public void forEach(Visitor visitor) {
        for (int y = minY; y < minY + sizeY; y++) {
            for (int z = minZ; z < minZ + sizeZ; z++) {
                for (int x = minX; x < minX + sizeX; x++) {
                    short id = cells[index(x, y, z)];
                    if (id != 0) {
                        visitor.block(x, y, z, resolve(x, y, z, palette.get(id)));
                    }
                }
            }
        }
    }

    private String resolve(int x, int y, int z, String state) {
        if (!(state.endsWith("_fence") || state.endsWith("iron_bars") || state.endsWith("_pane"))) {
            return state;
        }
        int mask = (links(state, get(x, y, z - 1)) ? 1 : 0)
                | (links(state, get(x + 1, y, z)) ? 2 : 0)
                | (links(state, get(x, y, z + 1)) ? 4 : 0)
                | (links(state, get(x - 1, y, z)) ? 8 : 0);
        if (mask == 0) {
            return state;
        }
        return joined.computeIfAbsent(state + mask, key -> {
            List<String> flags = new ArrayList<>(4);
            if ((mask & 1) != 0) {
                flags.add("north=true");
            }
            if ((mask & 2) != 0) {
                flags.add("east=true");
            }
            if ((mask & 4) != 0) {
                flags.add("south=true");
            }
            if ((mask & 8) != 0) {
                flags.add("west=true");
            }
            return state + "[" + String.join(",", flags) + "]";
        });
    }

    private static boolean links(String self, String other) {
        if (other.equals(AIR)) {
            return false;
        }
        if (self.endsWith("_fence")) {
            if (other.endsWith("_fence")) {
                return self.contains("nether_brick") == other.contains("nether_brick");
            }
        } else if (other.endsWith("iron_bars") || other.endsWith("_pane")) {
            return true;
        }
        int props = other.indexOf('[');
        String name = other.substring(other.indexOf(':') + 1, props < 0 ? other.length() : props);
        if (WHOLE.contains(name)) {
            return true;
        }
        for (String thin : THIN) {
            if (name.equals(thin) || name.endsWith("_" + thin)) {
                return false;
            }
        }
        return true;
    }

    private short idOf(String block) {
        String state = block.indexOf(':') < 0 ? "minecraft:" + block : block;
        Short known = ids.get(state);
        if (known != null) {
            return known;
        }
        short next = (short) palette.size();
        palette.add(state);
        ids.put(state, next);
        return next;
    }

    private int index(int x, int y, int z) {
        return ((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX);
    }
}
