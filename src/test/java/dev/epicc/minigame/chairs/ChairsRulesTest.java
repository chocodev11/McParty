package dev.epicc.minigame.chairs;

import dev.epicc.minigame.chairs.ChairsRules.Claim;
import dev.epicc.minigame.chairs.ChairsRules.Claimant;
import dev.epicc.minigame.chairs.ChairsRules.Spot;
import dev.epicc.minigame.chairs.ChairsRules.Unseated;
import dev.epicc.minigame.greybox.Facing;
import dev.epicc.minigame.greybox.Marker;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChairsRulesTest {

    private static final double OUT = 0.34;

    /** Chairs left for each round until the last two players play for one chair. */
    private static List<Integer> rounds(int players, int markers) {
        List<Integer> alive = new ArrayList<>(List.of(players));
        while (alive.getLast() > 1) {
            alive.add(ChairsRules.seatCount(alive.getLast(), OUT, markers));
        }
        return alive;
    }

    @Test
    void twelvePlayersShrinkLikeThePlan() {
        assertEquals(List.of(12, 8, 6, 4, 3, 2, 1), rounds(12, 16));
    }

    @Test
    void eightPlayersShrinkLikeThePlan() {
        assertEquals(List.of(8, 6, 4, 3, 2, 1), rounds(8, 16));
    }

    @Test
    void atLeastOnePlayerGoesOutAndOneChairIsLeft() {
        assertEquals(1, ChairsRules.seatCount(2, OUT, 16));
        assertEquals(2, ChairsRules.seatCount(3, OUT, 16));
        // a share of nearly everybody still leaves a chair, and a share of nobody still sends one out
        assertEquals(1, ChairsRules.seatCount(6, 0.99, 16));
        assertEquals(5, ChairsRules.seatCount(6, 0.0, 16));
    }

    @Test
    void neverMoreChairsThanSeatsOnTheMap() {
        assertEquals(4, ChairsRules.seatCount(12, OUT, 4));
        assertEquals(1, ChairsRules.seatCount(12, OUT, 1));
    }

    @Test
    void fewerSeatsThanPlayersStillPlaysDownToTheLast() {
        // 12 players on a map of 6 seats: 6 chairs at first, then the usual steps
        assertEquals(List.of(12, 6, 4, 3, 2, 1), rounds(12, 6));
    }

    private static List<Marker> grid() {
        List<Marker> seats = new ArrayList<>();
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 4; z++) {
                seats.add(new Marker("seat", x * 10, 64, z * 10, 0));
            }
        }
        return seats;
    }

    @Test
    void chairsAreDistinctAndAsManyAsAsked() {
        List<Marker> seats = grid();
        for (long seed = 0; seed < 50; seed++) {
            List<Integer> picked = ChairsRules.pickSeats(seats, 15, 15, 6, new Random(seed));
            assertEquals(6, picked.size());
            assertEquals(6, new HashSet<>(picked).size());
            assertEquals(picked.stream().sorted().toList(), picked, "in list order");
        }
        assertEquals(16, ChairsRules.pickSeats(seats, 15, 15, 40, new Random(1)).size(), "capped by the seats");
    }

    @Test
    void chairsComeFromTheSeatsFarthestFromTheCrowd() {
        List<Marker> seats = grid();
        // the crowd stands in the middle of the grid: the 4 inner seats are nearest, then 8 on the rim, then 4 corners
        Set<Integer> farthestEight = new HashSet<>();
        List<Integer> byDistance = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            byDistance.add(i);
        }
        byDistance.sort((a, b) -> Double.compare(squared(seats.get(b), 15, 15), squared(seats.get(a), 15, 15)));
        farthestEight.addAll(byDistance.subList(0, 8));
        Set<Integer> everPicked = new HashSet<>();
        for (long seed = 0; seed < 300; seed++) {
            everPicked.addAll(ChairsRules.pickSeats(seats, 15, 15, 4, new Random(seed)));
        }
        assertTrue(farthestEight.containsAll(everPicked), "a seat among the nearest eight got a chair: " + everPicked);
        assertEquals(farthestEight, everPicked, "every one of the eight is possible, so none is certain");
    }

    @Test
    void aCrowdInOneCornerGetsChairsAcrossTheHall() {
        List<Marker> seats = grid();
        double total = 0;
        double all = 0;
        for (Marker seat : seats) {
            all += distance(seat, 0, 0);
        }
        int draws = 200;
        for (long seed = 0; seed < draws; seed++) {
            for (int index : ChairsRules.pickSeats(seats, 0, 0, 4, new Random(seed))) {
                total += distance(seats.get(index), 0, 0);
            }
        }
        assertTrue(total / (draws * 4) > 1.3 * all / seats.size(), "chairs next to the crowd");
    }

    @Test
    void theSameSeedDrawsTheSameChairs() {
        List<Marker> seats = grid();
        assertEquals(ChairsRules.pickSeats(seats, 3, 8, 5, new Random(7)), ChairsRules.pickSeats(seats, 3, 8, 5, new Random(7)));
    }

    private static double squared(Marker seat, double x, double z) {
        double dx = seat.x() - x;
        double dz = seat.z() - z;
        return dx * dx + dz * dz;
    }

    private static double distance(Marker seat, double x, double z) {
        return Math.hypot(seat.x() - x, seat.z() - z);
    }

    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    @Test
    void theNearestPlayerInReachTakesTheChair() {
        List<Claim> claims = ChairsRules.claims(List.of(new Spot(0, 0, 64, 0)),
                List.of(new Claimant(A, 0.6, 64, 0), new Claimant(B, 0.2, 64, 0.1), new Claimant(C, 3, 64, 0)));
        assertEquals(List.of(new Claim(0, B)), claims);
    }

    @Test
    void nobodyOutOfReachSitsEvenAlone() {
        assertTrue(ChairsRules.claims(List.of(new Spot(0, 0, 64, 0)), List.of(new Claimant(A, 0.95, 64, 0))).isEmpty());
        // a floor above or a pit below is no chair either
        assertTrue(ChairsRules.claims(List.of(new Spot(0, 0, 64, 0)), List.of(new Claimant(A, 0, 65.6, 0))).isEmpty());
        assertTrue(ChairsRules.claims(List.of(new Spot(0, 0, 64, 0)), List.of(new Claimant(A, 0, 62.4, 0))).isEmpty());
        assertEquals(1, ChairsRules.claims(List.of(new Spot(0, 0, 64, 0)), List.of(new Claimant(A, 0, 65.2, 0))).size());
    }

    @Test
    void aPlayerBetweenTwoChairsTakesOnlyTheCloserOne() {
        List<Spot> chairs = List.of(new Spot(0, 0, 64, 0), new Spot(1, 1.2, 64, 0));
        List<Claim> claims = ChairsRules.claims(chairs, List.of(new Claimant(A, 0.5, 64, 0)));
        assertEquals(List.of(new Claim(0, A)), claims);
    }

    @Test
    void theClosestPairsAreSettledFirst() {
        // A is nearer to chair 0 than B is; B stands between both chairs and gets the other one
        List<Spot> chairs = List.of(new Spot(0, 0, 64, 0), new Spot(1, 1.2, 64, 0));
        List<Claim> claims = ChairsRules.claims(chairs,
                List.of(new Claimant(B, 0.6, 64, 0), new Claimant(A, 0.1, 64, 0)));
        assertEquals(Set.of(new Claim(0, A), new Claim(1, B)), Set.copyOf(claims));
    }

    @Test
    void oneChairPerPlayerAndOnePlayerPerChair() {
        List<Spot> chairs = List.of(new Spot(0, 0, 64, 0), new Spot(1, 0.3, 64, 0), new Spot(2, 0.6, 64, 0));
        List<Claim> claims = ChairsRules.claims(chairs, List.of(new Claimant(A, 0.2, 64, 0), new Claimant(B, 0.4, 64, 0)));
        assertEquals(2, claims.size());
        assertEquals(2, claims.stream().map(Claim::seat).distinct().count());
        assertEquals(2, claims.stream().map(Claim::player).distinct().count());
    }

    @Test
    void theFarthestFromAChairGoesOutFirst() {
        List<UUID> order = ChairsRules.outOrder(
                List.of(new Unseated(A, 2.0), new Unseated(B, 9.5), new Unseated(C, 4.0)), 3);
        assertEquals(List.of(B, C, A), order);
    }

    @Test
    void equalDistancesKeepTheGivenOrder() {
        assertEquals(List.of(A, B), ChairsRules.outOrder(List.of(new Unseated(A, 3.0), new Unseated(B, 3.0)), 2));
    }

    @Test
    void whenNobodySitsTheNearestPlayerStays() {
        List<UUID> order = ChairsRules.outOrder(
                List.of(new Unseated(A, 2.0), new Unseated(B, 9.5), new Unseated(C, 4.0)), 0);
        assertEquals(List.of(B, C), order);
        assertFalse(order.contains(A));
        assertTrue(ChairsRules.outOrder(List.of(), 0).isEmpty());
    }

    @Test
    void aSitterLooksTheWayTheSeatFaces() {
        assertEquals(Facing.SOUTH, ChairsRules.lookFacing(0.0f));
        assertEquals(Facing.WEST, ChairsRules.lookFacing(90.0f));
        assertEquals(Facing.NORTH, ChairsRules.lookFacing(180.0f));
        assertEquals(Facing.EAST, ChairsRules.lookFacing(270.0f));
        assertEquals(Facing.EAST, ChairsRules.lookFacing(-90.0f));
        assertEquals(Facing.SOUTH, ChairsRules.lookFacing(44.0f));
        assertEquals(Facing.WEST, ChairsRules.lookFacing(46.0f));
        assertEquals(Facing.NORTH, ChairsRules.lookFacing(-180.0f));
    }
}
