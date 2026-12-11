package dev.epicc.minigame.antwar;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.greybox.Marker;

import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Antwar points read from an {@link ArenaMap}: {@code spawn} and {@code core}, paired by index and evenly spaced
 * around the {@code center}, and the {@code diamond} nodes that grow back in place. The mine is the arena box without
 * its one block shell.
 */
public record AntwarLayout(List<Marker> spawns, List<Marker> cores, List<Marker> diamonds, Marker center,
                           MinigameArenaSpec arena) {

    /** Outer radius of the ore rings, in blocks from the middle block; the corners beyond the last one hold no ore. */
    private static final int[] RINGS = {10, 20, 32};
    /** A burrow is the 5x5x3 chamber around its spawn with its lining. */
    private static final int BURROW_HALF = 3;

    /** A block position. */
    public record Cell(int x, int y, int z) {
    }

    public static Optional<AntwarLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> cores = map.markers("core");
        List<Marker> centers = map.markers("center");
        if (spawns.size() < 2 || cores.size() != spawns.size() || centers.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(new AntwarLayout(spawns, cores, map.markers("diamond"), centers.getFirst(), map.arena()));
    }

    /** Everything but the shell may be dug. */
    public boolean inMine(int x, int y, int z) {
        return x > arena.minX() && x < arena.maxX() && y > arena.minY() && y < arena.maxY()
                && z > arena.minZ() && z < arena.maxZ();
    }

    /** Index of the burrow this block belongs to, or -1. */
    public int burrowAt(int x, int y, int z) {
        for (int i = 0; i < spawns.size(); i++) {
            Marker spawn = spawns.get(i);
            int dy = y - cell(spawn.y());
            if (Math.abs(x - cell(spawn.x())) <= BURROW_HALF && Math.abs(z - cell(spawn.z())) <= BURROW_HALF
                    && dy >= -1 && dy <= BURROW_HALF) {
                return i;
            }
        }
        return -1;
    }

    /** Ore ring of a column, 0 in the middle, or -1 in the corners. */
    public int ringAt(int x, int z) {
        int dx = x - cell(center.x());
        int dz = z - cell(center.z());
        for (int ring = 0; ring < RINGS.length; ring++) {
            if (dx * dx + dz * dz < RINGS[ring] * RINGS[ring]) {
                return ring;
            }
        }
        return -1;
    }

    /** A random block of that ring outside every burrow. */
    public Cell randomCell(int ring, Random random) {
        while (true) {
            int x = random.nextInt(arena.minX() + 1, arena.maxX());
            int y = random.nextInt(arena.minY() + 1, arena.maxY());
            int z = random.nextInt(arena.minZ() + 1, arena.maxZ());
            if (ringAt(x, z) == ring && burrowAt(x, y, z) < 0) {
                return new Cell(x, y, z);
            }
        }
    }

    private static int cell(double value) {
        return (int) Math.floor(value);
    }
}
