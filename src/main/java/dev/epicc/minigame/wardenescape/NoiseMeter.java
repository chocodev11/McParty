package dev.epicc.minigame.wardenescape;

/** How loud one player has been lately, 0 to 100. The only thing that makes a Warden come or chase. */
public final class NoiseMeter {

    public static final double MAX = 100.0;

    public enum Pace { QUIET, DAMPENED, WALK, SPRINT }

    public enum Reaction { CALM, NONE, INVESTIGATE, CHASE, LOCK }

    /** Change per second for each pace, and the levels at which a Warden reacts. */
    public record Rates(double quiet, double dampened, double walk, double sprint,
                        double calmBelow, double investigateAt, double chaseAt) {
    }

    private final Rates rates;
    private double level;
    private double peak;

    public NoiseMeter(Rates rates) {
        this.rates = rates;
    }

    public void add(double amount) {
        level = Math.clamp(level + amount, 0.0, MAX);
        peak = Math.max(peak, level);
    }

    public void pass(Pace pace, double seconds) {
        add(seconds * switch (pace) {
            case QUIET -> rates.quiet();
            case DAMPENED -> rates.dampened();
            case WALK -> rates.walk();
            case SPRINT -> rates.sprint();
        });
    }

    public void set(double value) {
        level = value;
    }

    public double level() {
        return level;
    }

    /** Never loud enough to be chased. */
    public boolean silentRun() {
        return peak < rates.chaseAt();
    }

    public Reaction reaction() {
        if (level >= MAX) {
            return Reaction.LOCK;
        }
        if (level >= rates.chaseAt()) {
            return Reaction.CHASE;
        }
        if (level >= rates.investigateAt()) {
            return Reaction.INVESTIGATE;
        }
        return level < rates.calmBelow() ? Reaction.CALM : Reaction.NONE;
    }
}
