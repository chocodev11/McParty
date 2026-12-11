package dev.epicc.minigame.shootingrange;

import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Shooting Range points read from an {@link ArenaMap}: {@code spawn} firing marks, {@code target} pen spots,
 * {@code rail_start}/{@code rail_end} paths paired by order, {@code golden} run centres (the run lies along the
 * marker's yaw) and {@code pickup} power-up pads. A rail's height against the pens says what moves on it.
 */
public record ShootingRangeLayout(
        List<Marker> spawns,
        List<Marker> pens,
        List<Rail> rails,
        List<Marker> goldens,
        List<Marker> pickups,
        Deck deck
) {

    /** Rails at least this far above the pens carry flyers; rails below them carry swimmers. */
    static final double FLY_HEIGHT = 8.0;
    /** Room around the marks and pads before a shooter counts as off the deck. */
    static final double DECK_MARGIN = 2.0;

    public enum Band { PEN, SWIM, WALK, FLY }

    public record Rail(Marker start, Marker end, Band band) {
    }

    /** Where the shooters may stand: x/z around the marks and pads, and not far below the marks. */
    public record Deck(double minX, double minZ, double maxX, double maxZ, double minY) {

        public boolean contains(double x, double y, double z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ && y >= minY;
        }
    }

    public static Optional<ShootingRangeLayout> parse(ArenaMap map) {
        List<Marker> spawns = map.markers("spawn");
        List<Marker> pens = map.markers("target");
        List<Marker> starts = map.markers("rail_start");
        List<Marker> ends = map.markers("rail_end");
        if (spawns.isEmpty() || pens.isEmpty() || starts.size() != ends.size()) {
            return Optional.empty();
        }
        double ground = pens.stream().mapToDouble(Marker::y).min().orElseThrow();
        List<Rail> rails = new ArrayList<>(starts.size());
        for (int i = 0; i < starts.size(); i++) {
            rails.add(new Rail(starts.get(i), ends.get(i), band(starts.get(i), ends.get(i), ground)));
        }
        List<Marker> pickups = map.markers("pickup");
        return Optional.of(new ShootingRangeLayout(spawns, pens, List.copyOf(rails), map.markers("golden"), pickups,
                deck(spawns, pickups)));
    }

    static Band band(Marker start, Marker end, double ground) {
        double y = Math.min(start.y(), end.y());
        if (y < ground) {
            return Band.SWIM;
        }
        return y >= ground + FLY_HEIGHT ? Band.FLY : Band.WALK;
    }

    private static Deck deck(List<Marker> spawns, List<Marker> pickups) {
        double minX = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        List<Marker> all = new ArrayList<>(spawns);
        all.addAll(pickups);
        for (Marker marker : all) {
            minX = Math.min(minX, marker.x());
            minZ = Math.min(minZ, marker.z());
            maxX = Math.max(maxX, marker.x());
            maxZ = Math.max(maxZ, marker.z());
            minY = Math.min(minY, marker.y());
        }
        return new Deck(minX - DECK_MARGIN, minZ - DECK_MARGIN, maxX + DECK_MARGIN, maxZ + DECK_MARGIN,
                minY - DECK_MARGIN);
    }
}
