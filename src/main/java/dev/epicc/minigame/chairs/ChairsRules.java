package dev.epicc.minigame.chairs;

import dev.epicc.minigame.greybox.Facing;
import dev.epicc.minigame.greybox.Marker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** The rules of Musical Chairs that need no server: how many chairs, where, who gets one and who goes out. */
public final class ChairsRules {

    /** A player this close to a chair on the floor (sideways, then up or down) takes it. */
    public static final double REACH = 0.9;
    public static final double REACH_Y = 1.5;

    private ChairsRules() {
    }

    /** A chair on the floor: its number in the round's list and its spot. */
    public record Spot(int seat, double x, double y, double z) {
    }

    public record Claimant(UUID id, double x, double y, double z) {
    }

    public record Claim(int seat, UUID player) {
    }

    /** A player without a chair, and how far they are from the nearest one. */
    public record Unseated(UUID id, double distance) {
    }

    /**
     * Chairs for a round with {@code alive} players: one chair fewer than players at least, otherwise
     * {@code outPerRound} of them fewer, and never more chairs than the map has seats. Needs two players or more.
     */
    public static int seatCount(int alive, double outPerRound, int markers) {
        int out = Math.max(1, (int) (alive * outPerRound + 1.0E-9));
        return Math.min(Math.max(1, alive - out), markers);
    }

    /**
     * Which of the seats get a chair: the {@code 2 * count} farthest from the crowd are the candidates and
     * {@code count} of them are drawn, so nobody can wait on the chair that will appear and still no chair is
     * certain. Returns indices into {@code seats}, in list order.
     */
    public static List<Integer> pickSeats(List<Marker> seats, double crowdX, double crowdZ, int count,
                                          RandomGenerator random) {
        List<Integer> candidates = new ArrayList<>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            candidates.add(i);
        }
        candidates.sort(Comparator.comparingDouble((Integer i) -> distanceSquared(seats.get(i), crowdX, crowdZ))
                .reversed());
        int wanted = Math.min(count, seats.size());
        List<Integer> pool = new ArrayList<>(candidates.subList(0, Math.min(2 * wanted, seats.size())));
        // Partial Fisher-Yates: the first `wanted` entries are the draw
        for (int i = 0; i < wanted; i++) {
            int swap = i + random.nextInt(pool.size() - i);
            Integer picked = pool.get(swap);
            pool.set(swap, pool.get(i));
            pool.set(i, picked);
        }
        List<Integer> drawn = new ArrayList<>(pool.subList(0, wanted));
        drawn.sort(Comparator.naturalOrder());
        return drawn;
    }

    private static double distanceSquared(Marker seat, double x, double z) {
        double dx = seat.x() - x;
        double dz = seat.z() - z;
        return dx * dx + dz * dz;
    }

    /**
     * Who sits where this tick. Every free chair goes to the nearest player in reach, and a player takes one chair
     * only: the closest pairs are settled first.
     */
    public static List<Claim> claims(List<Spot> free, List<Claimant> eligible) {
        record Pair(int seat, UUID player, double distance) {
        }
        List<Pair> pairs = new ArrayList<>();
        for (Spot spot : free) {
            for (Claimant who : eligible) {
                double distance = Math.hypot(who.x() - spot.x(), who.z() - spot.z());
                if (distance < REACH && Math.abs(who.y() - spot.y()) < REACH_Y) {
                    pairs.add(new Pair(spot.seat(), who.id(), distance));
                }
            }
        }
        // The sort is stable, so equal distances keep the order of the lists
        pairs.sort(Comparator.comparingDouble(Pair::distance));
        List<Claim> claims = new ArrayList<>();
        for (Pair pair : pairs) {
            boolean taken = claims.stream()
                    .anyMatch(claim -> claim.seat() == pair.seat() || claim.player().equals(pair.player()));
            if (!taken) {
                claims.add(new Claim(pair.seat(), pair.player()));
            }
        }
        return claims;
    }

    /**
     * The players without a chair in the order they go out: the one farthest from a chair first, so a near miss
     * places higher. When nobody sits at all the nearest one stays in, so the match never ends with nobody left.
     */
    public static List<UUID> outOrder(List<Unseated> unseated, int seated) {
        List<Unseated> order = new ArrayList<>(unseated);
        order.sort(Comparator.comparingDouble(Unseated::distance).reversed());
        if (seated == 0 && !order.isEmpty()) {
            order.removeLast();
        }
        return order.stream().map(Unseated::id).toList();
    }

    /** The way a sitter looks when the seat has this yaw, rounded to the nearest side. */
    public static Facing lookFacing(float yaw) {
        return switch (Math.floorMod(Math.round(yaw / 90.0f), 4)) {
            case 0 -> Facing.SOUTH;
            case 1 -> Facing.WEST;
            case 2 -> Facing.NORTH;
            default -> Facing.EAST;
        };
    }
}
