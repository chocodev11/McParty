package dev.epicc.minigame.sumo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The floor of a Sumo arena as the block columns it still has, and the one rule that shrinks it: a column goes when
 * its middle lies further than the radius from the centre (d² &gt; r²). Whatever shape the builder gave the floor,
 * a ring that is not round included, every column beyond the radius goes and none inside it, so the red warning
 * and the removal always name the same columns.
 */
public final class SumoFloor {

    /** The block column at {@code x, z}; every layer of the floor under it goes together. */
    public record Column(int x, int z) {
    }

    /** The floor shrinks from the edge by this much at every step. */
    private static final double STEP = 1.0;
    /** Fewer players than this leave a floor wider than the match needs. */
    private static final int ROOM = 4;

    private final double centerX;
    private final double centerZ;
    private final Set<Column> columns;

    public SumoFloor(double centerX, double centerZ, Collection<Column> columns) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.columns = new LinkedHashSet<>(columns);
    }

    /**
     * The columns with floor that join a seed through columns with floor, edge to edge: the floor itself, without
     * the pillars, stands and scenery that share its height elsewhere in the arena.
     */
    public static List<Column> island(Collection<Column> seeds, Predicate<Column> hasFloor) {
        Set<Column> island = new LinkedHashSet<>();
        Deque<Column> open = new ArrayDeque<>();
        for (Column seed : seeds) {
            if (hasFloor.test(seed) && island.add(seed)) {
                open.add(seed);
            }
        }
        while (!open.isEmpty()) {
            Column at = open.poll();
            for (Column next : List.of(new Column(at.x() + 1, at.z()), new Column(at.x() - 1, at.z()),
                    new Column(at.x(), at.z() + 1), new Column(at.x(), at.z() - 1))) {
                if (!island.contains(next) && hasFloor.test(next) && island.add(next)) {
                    open.add(next);
                }
            }
        }
        return List.copyOf(island);
    }

    /** The radius a match starts at: room for the players, never more than the floor has, never under the minimum. */
    public static double startRadius(double edgeRadius, int players, double minRadius) {
        return Math.min(edgeRadius, Math.max(minRadius, ROOM + players));
    }

    /** The radius after one shrink step. */
    public static double shrunk(double radius, double minRadius) {
        return Math.max(minRadius, radius - STEP);
    }

    public int size() {
        return columns.size();
    }

    /** The columns that are left and lie beyond {@code radius}: what goes, or what the warning paints. */
    public List<Column> beyond(double radius) {
        List<Column> beyond = new ArrayList<>();
        for (Column column : columns) {
            if (isBeyond(column, radius)) {
                beyond.add(column);
            }
        }
        return beyond;
    }

    /** {@link #beyond(double)}, taken off the floor. */
    public List<Column> cut(double radius) {
        List<Column> cut = beyond(radius);
        cut.forEach(columns::remove);
        return cut;
    }

    private boolean isBeyond(Column column, double radius) {
        double dx = column.x() + 0.5 - centerX;
        double dz = column.z() + 0.5 - centerZ;
        return dx * dx + dz * dz > radius * radius;
    }
}
