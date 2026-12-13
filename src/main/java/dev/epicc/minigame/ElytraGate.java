package dev.epicc.minigame;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A ring as one match places it, so no two races fly the same line. A swaying ring swings along {@code sway} to
 * both sides of its home, once every {@code period} ticks.
 */
record ElytraGate(ElytraRing home, Vector sway, int period) {

    /** Every ring up to here stands still: players need them to find their line. */
    private static final int FIRST_SWAYING = 3;
    private static final double SWAYING_SHARE = 0.4;
    private static final double MIN_SWAY = 2.0;
    /** Keeps the fastest part of a swing near 0.2 blocks per tick, however wide it is. */
    private static final double PERIOD_PER_BLOCK = 32.0;

    /** Moves every ring somewhere within its {@link ElytraRing#shift()}, mostly to the other side than the one before. */
    static List<ElytraGate> draw(List<ElytraRing> rings, Random random) {
        double[] sides = new double[rings.size()];
        boolean[] swaying = new boolean[rings.size()];
        List<ElytraRing> moved = new ArrayList<>(rings.size());
        double side = random.nextDouble() * 2.0 * Math.PI;
        for (int i = 0; i < rings.size(); i++) {
            ElytraRing ring = rings.get(i);
            side += Math.PI + (random.nextDouble() - 0.5) * 2.0;
            sides[i] = side;
            swaying[i] = i >= FIRST_SWAYING && i < rings.size() - 1 && !swaying[i - 1] && ring.shift() >= MIN_SWAY
                    && random.nextDouble() < SWAYING_SHARE;
            double share = swaying[i] ? 0.0 : 0.6 + 0.4 * random.nextDouble();
            Vector off = inPlane(ring, side).multiply(share);
            if (i > 0 && ring.y() + off.getY() > moved.get(i - 1).y()) {
                // never uphill: a glider without speed could not follow
                off.setY(-Math.abs(off.getY()));
            }
            moved.add(ring.movedBy(off));
        }
        List<ElytraGate> gates = new ArrayList<>(rings.size());
        for (int i = 0; i < moved.size(); i++) {
            ElytraRing ring = moved.get(i);
            if (ring.shift() > 0.0) {
                ring = ring.facing(moved.get(Math.max(i - 1, 0)), moved.get(Math.min(i + 1, moved.size() - 1)));
            }
            gates.add(swaying[i]
                    ? new ElytraGate(ring, inPlane(ring, sides[i]), (int) (ring.shift() * PERIOD_PER_BLOCK))
                    : new ElytraGate(ring, new Vector(), 0));
        }
        return gates;
    }

    /**
     * As far as the ring may shift, at an angle in its own plane. A swaying ring that left its plane could slip past
     * a racer between two ticks without either of them crossing the other.
     */
    private static Vector inPlane(ElytraRing ring, double angle) {
        Vector normal = ring.normalVector();
        Vector across = new Vector(normal.getZ(), 0.0, -normal.getX()).normalize();
        return across.clone().multiply(Math.cos(angle)).add(normal.getCrossProduct(across).multiply(Math.sin(angle)))
                .multiply(ring.shift());
    }

    boolean swaying() {
        return period > 0;
    }

    ElytraRing at(long tick) {
        if (!swaying()) {
            return home;
        }
        double swing = Math.sin(2.0 * Math.PI * tick / period);
        return home.movedBy(sway.clone().multiply(swing));
    }
}
