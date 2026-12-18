package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Speed Race variant "Đèo Tuyết": a snowy mountain pass that runs downhill all the way. The road is a dark ribbon of
 * stone laid over a glacier basin, edged by a row of log ends along the foot of every bank, between snow-white banks
 * and terraced rock with spruce forest lining it; peaks close the valley in on every side.
 * <ul>
 * <li>Start terrace high on the north flank, 14 racers behind a timber gate (barrier blocks), then a forest road
 * with two bends and three hairpin switchbacks down the spur: packed ice on the outside of every turn, terraced rock
 * with a few trees and boulders between the legs, a lantern pylon in the middle of each turn.</li>
 * <li>Off the spur nose a timber causeway runs east over a frozen lake with a weaving line of boost pads and a
 * lantern post every dozen blocks, then a shore and the crevasse: two trampolines throw racers over a five block
 * cleft between two snow-capped ice towers onto a deck two blocks lower.</li>
 * <li>Past the landing the road forks: the long road loops round a rock island, the ridge runs straight along the
 * crevasse in two blocks of snow and drops into it on a slip. Both rejoin, turn west and run into the mouth of a
 * timber lodge, where the finish stands.</li>
 * <li>Landmarks stay off the racing line: a blue ice gate arches over the trampoline cleft, a ruined stone watchtower
 * stands on the island between ridge and long road, and the north-east shelf rolls with drifts, grey crags and
 * spruce groves. Every checkpoint and the finish is flanked by two spruce masts with lanterns and red pennants.</li>
 * </ul>
 * The game reads the markers: {@code gate} is one per barrier block; {@code trampoline} sits on the middle of a
 * cap 3 wide and 5 long, {@code boost} on the middle of a 3x3 pad (yaw = push direction); {@code checkpoint} and
 * {@code finish} are respawn poses; {@code plane} holds two opposite corners of each of their planes, finish last;
 * {@code kill} is the fall height after 0 to 7 checkpoints; {@code coin} sits on the optional lines (hairpin ice,
 * causeway edge, ridge, outer edge of the island loop). This map has no fans.
 */
public final class SpeedRacePass {

    public static final String ID = "speed_race@pass";
    public static final String TEMPLATE = "speed_race_pass";

    /** Row of the barrier gate and the column of the start road. */
    static final int GATE_Z = -134;
    static final int GATE_X = -21;
    /** Standing level of the start terrace. */
    static final int START = 100;
    /** Surface of the frozen lake. */
    static final int LAKE = 79;
    /** Floor of the crevasse under the trampoline gap and beside the ridge. */
    static final int CREVASSE = 62;

    static final int X0 = -58;
    static final int X1 = 106;
    static final int Z0 = -160;
    static final int Z1 = 86;
    private static final int Y0 = 60;
    private static final int Y1 = 146;
    private static final int NX = X1 - X0 + 1;
    private static final int NZ = Z1 - Z0 + 1;

    /** Containment box of the players. */
    private static final int BOX_X0 = -32;
    private static final int BOX_X1 = 96;
    private static final int BOX_Z0 = -150;
    private static final int BOX_Z1 = 78;
    private static final int BOX_Y0 = 66;
    private static final int BOX_Y1 = 112;

    private static final int DECK = 0;
    private static final int ICE = 1;
    private static final int PLANK = 2;
    private static final int CAP = 3;
    private static final int BRIDGE = 4;
    private static final int HALL = 5;
    private static final int RIDGE_SNOW = 6;

    private static final int BASIN_KIND = 0;
    private static final int ROAD_KIND = 1;
    private static final int BANK_KIND = 2;
    private static final int RIM_KIND = 3;
    private static final int LAKE_KIND = 4;
    private static final int CLEFT_KIND = 5;
    private static final int TOWER_KIND = 6;
    private static final int HALL_KIND = 7;
    private static final int CRAG_KIND = 8;

    private static final String[] ROCK = {"stone", "stone", "andesite", "tuff"};

    /** Checkpoint planes in track order, the finish last. */
    record Plane(int x, int z, Facing forward, int from, int to) {
    }

    /** The long road, as cell centres from the gate to the finish. */
    static final double[][] ROUTE;
    /** The ridge, from where it leaves the long road to where it rejoins. */
    static final double[][] RIDGE;
    static final List<Plane> PLANES;
    private static final Plan PLAN;

    static {
        PLAN = Plan.make();
        ROUTE = PLAN.route.toArray(new double[0][]);
        RIDGE = PLAN.ridgeLine.toArray(new double[0][]);
        PLANES = List.copyOf(PLAN.planes);
    }

    private SpeedRacePass() {
    }

    /** Standing level of the road cell at {@code (x, z)}, or 0 where there is no road. */
    static int floorAt(int x, int z) {
        return x < X0 || x > X1 || z < Z0 || z > Z1 ? 0 : PLAN.floor[x - X0][z - Z0];
    }

    static int styleAt(int x, int z) {
        return PLAN.style[x - X0][z - Z0];
    }

    // ----------------------------------------------------------------------------------------------------
    // The road: parts laid end to end, each with the floor level it stands at
    // ----------------------------------------------------------------------------------------------------

    /** A run of road: a straight, or a quarter turn round {@code (cx, cz)}. */
    private static final class Part {
        final boolean arc;
        final Facing heading;
        final int cx;
        final int cz;
        final boolean openLeft;
        final boolean openRight;
        final int reach;

        Part(boolean arc, Facing heading, int cx, int cz, boolean openLeft, boolean openRight, int reach) {
            this.arc = arc;
            this.heading = heading;
            this.cx = cx;
            this.cz = cz;
            this.openLeft = openLeft;
            this.openRight = openRight;
            this.reach = reach;
        }

        /** Whether a cell next to road cell {@code (rx, rz)} of this part is on the open side, a drop. */
        boolean open(int rx, int rz, int tx, int tz) {
            if (arc) {
                return openRight && Math.hypot(tx - cx, tz - cz) > 7;
            }
            Facing right = heading.turn(1);
            int lateral = (tx - rx) * right.dx() + (tz - rz) * right.dz();
            return lateral > 0 ? openRight : lateral < 0 && openLeft;
        }
    }

    private static final class Plan {
        final int[][] floor = new int[NX][NZ];
        final byte[][] style = new byte[NX][NZ];
        /** One more than the ordinal of the direction a stair row climbs, or 0. */
        final byte[][] stair = new byte[NX][NZ];
        /** Index of the {@link Part} that owns the cell, plus one. */
        final short[][] owner = new short[NX][NZ];
        final List<Part> parts = new ArrayList<>();
        final List<double[]> route = new ArrayList<>();
        final List<double[]> ridgeLine = new ArrayList<>();
        final List<Plane> planes = new ArrayList<>();
        /** Chevrons as {x, z, facing ordinal} and pylons as {x, z}. */
        final List<int[]> signs = new ArrayList<>();
        final List<int[]> pylons = new ArrayList<>();
        /** Arcs as {centre x, centre z, ordinal of the side it bends to, ordinal of the heading it starts on, ice}. */
        final List<int[]> arcs = new ArrayList<>();
        /** Standing level at each checkpoint plane, in order. */
        final List<Integer> planeFloor = new ArrayList<>();
        /** Bounding box of the trampoline caps as {minX, maxX, minZ, maxZ}. */
        final int[] caps = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
        int[] gap;
        int[] ridgeBox;
        int[] causeway;
        int x;
        int z;
        int level;
        Facing heading;
        boolean lastStraight;

        Plan(int x, int z, Facing heading, int level) {
            this.x = x;
            this.z = z;
            this.heading = heading;
            this.level = level;
        }

        static Plan make() {
            Plan p = new Plan(GATE_X, GATE_Z - 13, Facing.SOUTH, START);
            p.straight(12, -7, 7, 7, false, false, PLANK);
            p.straight(1, -3, 3, 7, false, false, PLANK);
            p.route.clear();
            p.mark();
            p.straight(18, -3, 3, 9, false, false, DECK, 4, 9, 14);
            p.arc(-1, 9, false, false);
            p.arc(1, 9, false, false);
            p.straight(6, -3, 3, 9, false, false, DECK);
            p.plane(3, 4, 4);
            p.arc(-1, 8, false, false);
            p.straight(13, -3, 3, 8, false, false, DECK, 5, 10);
            hairpin(p, 1);
            p.straight(26, -3, 3, 8, false, false, DECK, 5, 9, 21);
            p.plane(13, 4, 4);
            hairpin(p, -1);
            p.straight(26, -3, 3, 8, false, false, DECK, 5, 9, 21);
            p.plane(13, 4, 4);
            hairpin(p, 1);
            p.straight(6, -3, 3, 8, false, false, DECK);
            p.arc(-1, 8, false, false);
            p.straight(8, -3, 3, 8, false, false, DECK);
            p.plane(4, 4, 4);
            p.arc(-1, 8, false, false);
            int[] from = {p.x, p.z};
            p.straight(44, -3, 3, 0, true, true, BRIDGE, 12, 24, 36);
            p.causeway = new int[]{from[0] + 1, from[1], p.x, p.z};
            p.straight(6, -3, 3, 8, false, false, DECK);
            p.plane(3, 4, 4);
            p.arc(1, 8, false, false);
            p.straight(5, -2, 3, 9, false, false, CAP);
            p.gap(5, 2);
            p.straight(26, -2, 3, 9, false, false, DECK, 23);
            p.plane(18, 4, 4);
            // fork: the ridge leaves the west edge of the landing, the long road swings round the island
            p.ridge(35, 2, 3, 17);
            p.arc(-1, 9, false, false);
            p.straight(5, -3, 3, 9, false, false, DECK);
            p.arc(1, 9, false, false);
            p.straight(8, -3, 3, 9, false, false, DECK, 2);
            p.plane(2, 23, 6);
            p.arc(1, 9, false, false);
            p.straight(5, -3, 3, 9, false, false, DECK);
            p.arc(-1, 9, false, false);
            p.arc(1, 8, false, false);
            p.straight(24, -3, 3, 8, false, false, DECK, 5);
            p.plane(11, 6, 6);
            return p;
        }

        static void hairpin(Plan p, int turn) {
            p.arc(turn, 8, true, true);
            p.arc(turn, 8, true, true);
        }

        /** Adds the current cross-section centre to the route line. */
        void mark() {
            route.add(new double[]{x + 0.5, z + 0.5});
        }

        /**
         * A plane across the road {@code back} rows behind the end of the last straight, reaching {@code lower} cells
         * toward lower and {@code upper} toward higher coordinates on the other axis.
         */
        void plane(int back, int lower, int upper) {
            int px = x - heading.dx() * back;
            int pz = z - heading.dz() * back;
            planeFloor.add(floor[px - X0][pz - Z0]);
            if (heading.dx() == 0) {
                planes.add(new Plane(px, pz, heading, px - lower, px + upper));
            } else {
                planes.add(new Plane(px, pz, heading, pz - lower, pz + upper));
            }
        }

        void gap(int len, int drop) {
            gap = new int[]{x + heading.dx(), z + heading.dz(), x + heading.dx() * len, z + heading.dz() * len};
            x += heading.dx() * len;
            z += heading.dz() * len;
            level -= drop;
            mark();
            lastStraight = true;
        }

        void straight(int len, int lo, int hi, int reach, boolean openLeft, boolean openRight, int style,
                      int... dropRows) {
            Part part = new Part(false, heading, 0, 0, openLeft, openRight, reach);
            parts.add(part);
            Facing right = heading.turn(1);
            for (int row = 1; row <= len; row++) {
                boolean step = false;
                for (int drop : dropRows) {
                    step |= drop == row;
                }
                if (step) {
                    level--;
                }
                int px = x + heading.dx() * row;
                int pz = z + heading.dz() * row;
                for (int u = lo; u <= hi; u++) {
                    cell(px + right.dx() * u, pz + right.dz() * u, style, step ? heading.opposite() : null);
                }
            }
            x += heading.dx() * len;
            z += heading.dz() * len;
            mark();
            lastStraight = true;
        }

        /** A branch that leaves the road here and does not move the end of it. */
        void ridge(int len, int lo, int hi, int dropRow) {
            Part part = new Part(false, heading, 0, 0, false, true, 9);
            parts.add(part);
            Facing right = heading.turn(1);
            int at = level;
            ridgeLine.add(new double[]{x + 0.5, z + 0.5});
            int minX = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            for (int row = 1; row <= len; row++) {
                boolean step = row == dropRow;
                if (step) {
                    at--;
                }
                int px = x + heading.dx() * row;
                int pz = z + heading.dz() * row;
                for (int u = lo; u <= hi; u++) {
                    int cx = px + right.dx() * u;
                    int cz = pz + right.dz() * u;
                    floor[cx - X0][cz - Z0] = at;
                    style[cx - X0][cz - Z0] = RIDGE_SNOW;
                    stair[cx - X0][cz - Z0] = (byte) (step ? 1 + heading.opposite().ordinal() : 0);
                    owner[cx - X0][cz - Z0] = (short) parts.size();
                    minX = Math.min(minX, cx);
                    maxX = Math.max(maxX, cx);
                }
            }
            ridgeBox = new int[]{minX, maxX, z + heading.dz(), z + heading.dz() * len};
            double mid = (lo + hi) / 2.0;
            ridgeLine.add(new double[]{x + right.dx() * mid + 0.5, z + heading.dz() * 3 + right.dz() * mid + 0.5});
            ridgeLine.add(new double[]{x + right.dx() * mid + 0.5, z + heading.dz() * (len - 2) + right.dz() * mid + 0.5});
            ridgeLine.add(new double[]{x + 0.5, z + heading.dz() * (len + 1) + 0.5});
        }

        /** A quarter turn of radius seven: +1 right, -1 left. The road is seven wide and stays level. */
        void arc(int turn, int reach, boolean outerOpen, boolean ice) {
            Facing side = heading.turn(turn);
            int cx = x + side.dx() * 7;
            int cz = z + side.dz() * 7;
            if (lastStraight) {
                for (int back : new int[]{2, 7}) {
                    signs.add(new int[]{x - heading.dx() * back, z - heading.dz() * back, heading.ordinal()});
                }
            }
            if (pylons.isEmpty() || pylons.getLast()[0] != cx || pylons.getLast()[1] != cz) {
                pylons.add(new int[]{cx, cz});
            }
            arcs.add(new int[]{cx, cz, side.ordinal(), heading.ordinal(), ice ? 1 : 0});
            lastStraight = false;
            Part part = new Part(true, heading, cx, cz, false, outerOpen, reach);
            parts.add(part);
            for (int dz = -11; dz <= 11; dz++) {
                for (int dx = -11; dx <= 11; dx++) {
                    double d = Math.hypot(dx, dz);
                    boolean quadrant = -(dx * side.dx() + dz * side.dz()) >= 0
                            && dx * heading.dx() + dz * heading.dz() >= 0;
                    if (d < 3.5 || d > 10.5 || !quadrant) {
                        continue;
                    }
                    cell(cx + dx, cz + dz, ice && d >= 8.4 ? ICE : DECK, null);
                }
            }
            for (int degrees = 30; degrees <= 90; degrees += 30) {
                double c = Math.cos(Math.toRadians(degrees));
                double s = Math.sin(Math.toRadians(degrees));
                route.add(new double[]{cx + 0.5 + 7 * (-side.dx() * c + heading.dx() * s),
                        cz + 0.5 + 7 * (-side.dz() * c + heading.dz() * s)});
            }
            x = cx + heading.dx() * 7;
            z = cz + heading.dz() * 7;
            heading = side;
        }

        void cell(int cx, int cz, int kind, Facing climbs) {
            int i = cx - X0;
            int k = cz - Z0;
            if (kind == CAP) {
                caps[0] = Math.min(caps[0], cx);
                caps[1] = Math.max(caps[1], cx);
                caps[2] = Math.min(caps[2], cz);
                caps[3] = Math.max(caps[3], cz);
            }
            floor[i][k] = level;
            style[i][k] = (byte) kind;
            stair[i][k] = (byte) (climbs == null ? 0 : 1 + climbs.ordinal());
            owner[i][k] = (short) parts.size();
        }
    }

    // ----------------------------------------------------------------------------------------------------
    // Terrain: a height and a kind for every column
    // ----------------------------------------------------------------------------------------------------

    private static final class Terrain {
        final int[][] top = new int[NX][NZ];
        final byte[][] kind = new byte[NX][NZ];
        /** Distance to the nearest road cell, and to the nearest road or lake cell. */
        final float[][] far = new float[NX][NZ];
        final float[][] valley = new float[NX][NZ];
        /** Column next to the crevasse, whose wall is ice. */
        final boolean[][] iceWall = new boolean[NX][NZ];
        final int[] caps;

        Terrain(Plan plan) {
            caps = plan.caps;
            int[][] source = new int[NX][NZ];
            double lakeX = (plan.causeway[0] + plan.causeway[2]) / 2.0;
            double lakeZ = plan.causeway[1];
            for (int i = 0; i < NX; i++) {
                for (int k = 0; k < NZ; k++) {
                    boolean road = plan.floor[i][k] > 0;
                    far[i][k] = road ? 0 : 1e6f;
                    source[i][k] = road ? i * NZ + k : -1;
                    double dx = (i + X0 - lakeX) / 35.0;
                    double dz = (k + Z0 - lakeZ) / 17.0;
                    valley[i][k] = road || dx * dx + dz * dz < 1 ? 0 : 1e6f;
                }
            }
            chamfer(far, source);
            chamfer(valley, null);
            int[][] guard = guard(plan);
            for (int i = 0; i < NX; i++) {
                for (int k = 0; k < NZ; k++) {
                    ground(plan, source, guard, i, k);
                }
            }
            lift(plan);
            despeckle();
            lake(plan);
            crevasse(plan);
            hall(plan);
        }

        /** The fall height a racer standing at { level} can have, taking the lowest the stretch allows. */
        private static int fallHeight(Plan plan, int level) {
            for (int floor : plan.planeFloor) {
                if (floor < level) {
                    return floor - 3;
                }
            }
            return plan.planeFloor.getLast() - 3;
        }

        /**
         * Far from the road a column that sits one block off its neighbours is rounding noise, and from above it shows
         * as a checker on every gentle slope: settle each on the median of its 3x3.
         */
        private void despeckle() {
            int[][] before = new int[NX][];
            for (int i = 0; i < NX; i++) {
                before[i] = top[i].clone();
            }
            int[] window = new int[9];
            for (int i = 1; i < NX - 1; i++) {
                for (int k = 1; k < NZ - 1; k++) {
                    int type = kind[i][k];
                    if (far[i][k] < 9 || type != BANK_KIND && type != RIM_KIND && type != BASIN_KIND
                            && type != CRAG_KIND) {
                        continue;
                    }
                    int n = 0;
                    for (int di = -1; di <= 1; di++) {
                        for (int dk = -1; dk <= 1; dk++) {
                            window[n++] = before[i + di][k + dk];
                        }
                    }
                    Arrays.sort(window);
                    top[i][k] = window[4];
                }
            }
        }

        /**
         * No ground within a sprint jump of the road may be a place to stand that the fall height does not undo: it
         * is either two or more blocks over the road, or under the fall height. A tongue between two legs at
         * different levels is lifted over the higher one.
         */
        private void lift(Plan plan) {
            for (int pass = 0; pass < 5; pass++) {
                boolean changed = false;
                for (int i = 0; i < NX; i++) {
                    for (int k = 0; k < NZ; k++) {
                        if (plan.floor[i][k] == 0) {
                            continue;
                        }
                        int level = plan.floor[i][k] + (plan.stair[i][k] != 0 ? 1 : 0);
                        int fall = fallHeight(plan, level);
                        for (int dx = -8; dx <= 8; dx++) {
                            for (int dz = -8; dz <= 8; dz++) {
                                int ti = i + dx;
                                int tk = k + dz;
                                if (dx * dx + dz * dz > 64 || ti < 0 || ti >= NX || tk < 0 || tk >= NZ
                                        || plan.floor[ti][tk] > 0) {
                                    continue;
                                }
                                int feet = top[ti][tk] + 1;
                                if (feet >= fall && feet <= level + 1) {
                                    top[ti][tk] = level + 1;
                                    kind[ti][tk] = (byte) BANK_KIND;
                                    changed = true;
                                }
                            }
                        }
                    }
                }
                if (!changed) {
                    break;
                }
            }
        }

        /**
         * Lowest top of a column that is on the closed side of some road cell within walking and jumping reach: three
         * blocks over that cell's floor, so no road can be left by stepping onto a bank, however the roads above and
         * below it lie.
         */
        private static int[][] guard(Plan plan) {
            int[][] guard = new int[NX][NZ];
            for (int i = 0; i < NX; i++) {
                for (int k = 0; k < NZ; k++) {
                    if (plan.floor[i][k] == 0) {
                        continue;
                    }
                    Part part = plan.parts.get(plan.owner[i][k] - 1);
                    for (int dx = -5; dx <= 5; dx++) {
                        for (int dz = -5; dz <= 5; dz++) {
                            int ti = i + dx;
                            int tk = k + dz;
                            if (dx * dx + dz * dz > 25 || ti < 0 || ti >= NX || tk < 0 || tk >= NZ
                                    || plan.floor[ti][tk] > 0 || part.open(i + X0, k + Z0, ti + X0, tk + Z0)) {
                                continue;
                            }
                            guard[ti][tk] = Math.max(guard[ti][tk], plan.floor[i][k] + 2);
                        }
                    }
                }
            }
            return guard;
        }

        /** Two sweeps over the grid: close to the true distance, and the source cell that gave it. */
        private static void chamfer(float[][] dist, int[][] source) {
            int[][] behind = {{-1, 0}, {0, -1}, {-1, -1}, {-1, 1}};
            for (int i = 0; i < NX; i++) {
                for (int k = 0; k < NZ; k++) {
                    relax(dist, source, i, k, behind);
                }
            }
            int[][] ahead = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
            for (int i = NX - 1; i >= 0; i--) {
                for (int k = NZ - 1; k >= 0; k--) {
                    relax(dist, source, i, k, ahead);
                }
            }
        }

        private static void relax(float[][] dist, int[][] source, int i, int k, int[][] around) {
            for (int[] n : around) {
                int ni = i + n[0];
                int nk = k + n[1];
                if (ni < 0 || ni >= NX || nk < 0 || nk >= NZ) {
                    continue;
                }
                float next = dist[ni][nk] + (n[0] != 0 && n[1] != 0 ? 1.4142f : 1f);
                if (next < dist[i][k]) {
                    dist[i][k] = next;
                    if (source != null) {
                        source[i][k] = source[ni][nk];
                    }
                }
            }
        }

        /**
         * A column that is not road. On a closed side of the road it climbs: a bank at least three blocks over the
         * road, then a valley wall. On an open side the rock falls away from the road edge and slopes to the glacier
         * floor. Far from the road and the lake, mountains rise out of the floor.
         */
        private void ground(Plan plan, int[][] source, int[][] guard, int i, int k) {
            int x = i + X0;
            int z = k + Z0;
            int base = basin(x, z);
            if (plan.floor[i][k] > 0) {
                boolean deck = plan.style[i][k] != BRIDGE;
                top[i][k] = deck ? plan.floor[i][k] - 1 : base;
                kind[i][k] = (byte) (deck ? ROAD_KIND : BASIN_KIND);
                return;
            }
            int ri = source[i][k] / NZ;
            int rk = source[i][k] % NZ;
            Part part = plan.parts.get(plan.owner[ri][rk] - 1);
            double d = far[i][k];
            int roadTop = plan.floor[ri][rk] - 1;
            double profile;
            if (part.open(ri + X0, rk + Z0, x, z)) {
                profile = roadTop - 9 - 0.45 * Math.max(0, d - 2);
            } else {
                double limit = part.reach - 1.5 + 3.0 * Texture.noise(x, 3, z, 7);
                int bank = 3 + (int) Math.floor(Math.min(d - 1, 4) * 0.8 + 2.2 * Texture.noise(x, 0, z, 6));
                profile = roadTop + bank + (d > limit ? 0.5 * (d - limit) : 0);
                profile = Math.min(profile, roadTop + 12 + 5 * Texture.noise(x, 2, z, 17));
                // far from the road the bank runs down to the glacier floor, so it never ends in a cliff where the
                // nearest road cell changes from a closed side to an open one
                profile += (base - profile) * ease((d - 10) / 12);
            }
            double out = Math.max(0, valley[i][k] - (14 + 8 * Texture.noise(x, 8, z, 31)));
            double rim = base;
            double crag = 0;
            if (out > 0) {
                double crest = 1 - Math.abs(2 * Texture.noise(x, 0, z, 19) - 1);
                double massif = 1 - Math.abs(2 * Texture.noise(x, 2, z, 31) - 1);
                double fine = 1 - Math.abs(2 * Texture.noise(x, 1, z, 9) - 1);
                double shape = Math.pow(massif, 1.4) * (0.5 + 0.5 * crest);
                double crown = Math.max(98, base + 8) + 38 * shape + 10 * crest + 6 * fine;
                if (crown > 120) {
                    crown = 120 + 14 * Math.tanh((crown - 120) / 14);
                }
                rim = Math.max(base, base + (crown - base) * ease(out / 22));
                double weight = shelf(x, z) * ease((rim - 108) / 14);
                if (weight > 0) {
                    rim += weight * relief(x, z);
                    crag = weight * outcrop(x, z);
                    rim += crag;
                }
            }
            profile = Math.max(profile, guard[i][k]);
            if (d >= 3 && !part.open(ri + X0, rk + Z0, x, z)) {
                // overhang-free ledges: whole plateaus one block apart, rising away from the road
                profile += Math.floor(4 * Math.min(1, (d - 2) / 3) * Texture.noise(x, 13, z, 9));
            }
            double best = Math.max(base, Math.max(profile, rim));
            top[i][k] = (int) Math.min(Math.round(best), Y1 - 1);
            kind[i][k] = (byte) (best <= base + 0.5 ? BASIN_KIND : profile >= rim ? BANK_KIND
                    : crag > 1.2 ? CRAG_KIND : RIM_KIND);
        }

        private static double ease(double t) {
            double c = Math.clamp(t, 0, 1);
            return c * c * (3 - 2 * c);
        }

        /** Weight of the north-east shelf: 1 over its summit, easing to 0 toward the road. */
        private static double shelf(int x, int z) {
            return ease((x - 52) / 18.0) * ease((-64 - z) / 22.0);
        }

        /**
         * The saturated crown of the north-east massif would be a table: pull it down, roll it in broad swells and cut
         * it with long wind drifts that run north to south.
         */
        private static double relief(int x, int z) {
            double swell = Texture.noise(x, 32, z, 26) - 0.5;
            double drift = 1 - Math.abs(2 * Texture.noise(x * 3, 34, z, 30) - 1);
            return -12 + 10 * swell + 6 * drift * drift;
        }

        /** Height of the rock crags that break through the snow of the shelf, 0 between them. */
        private static double outcrop(int x, int z) {
            double spire = Math.max(0, Texture.noise(x, 35, z, 15) - 0.56) / 0.44;
            return spire == 0 ? 0 : 4 + 9 * spire + 3 * Texture.noise(x, 36, z, 4);
        }

        /** A frozen lake round the causeway, level and one block of ice thick. */
        private void lake(Plan plan) {
            double cx = (plan.causeway[0] + plan.causeway[2]) / 2.0;
            double cz = plan.causeway[1];
            for (int i = 0; i < NX; i++) {
                for (int k = 0; k < NZ; k++) {
                    double dx = (i + X0 - cx) / 35.0;
                    double dz = (k + Z0 - cz) / 17.0;
                    if (kind[i][k] == BASIN_KIND && dx * dx + dz * dz < 1) {
                        top[i][k] = LAKE;
                        kind[i][k] = LAKE_KIND;
                    }
                }
            }
        }

        /** The gap between the caps and the landing, the cleft beside the ridge, the ice towers either side. */
        private void crevasse(Plan plan) {
            int[] gap = plan.gap;
            for (int z = gap[1]; z <= gap[3]; z++) {
                for (int x = caps[0]; x <= caps[1]; x++) {
                    set(x, z, CREVASSE + (int) Math.round(2 * Texture.noise(x, 4, z, 3)), CLEFT_KIND);
                }
            }
            int[] ridge = plan.ridgeBox;
            for (int z = ridge[2] + 3; z <= ridge[3] - 3; z++) {
                int west = ridge[0] - 9 - (int) Math.round(2 * Texture.noise(0, 5, z, 5));
                for (int x = west; x < ridge[0]; x++) {
                    set(x, z, CREVASSE + (int) Math.round(3 * Texture.noise(x, 6, z, 4)), CLEFT_KIND);
                }
            }
            seracs(plan);
            for (int i = 1; i < NX - 1; i++) {
                for (int k = 1; k < NZ - 1; k++) {
                    if (kind[i][k] == CLEFT_KIND) {
                        continue;
                    }
                    for (Facing side : Facing.values()) {
                        iceWall[i][k] |= kind[i + side.dx()][k + side.dz()] == CLEFT_KIND;
                    }
                }
            }
        }

        /**
         * Ice towers either side of the caps, the gap and the first of the landing. The two columns beside the road
         * keep their height (never under what the bank already gives); outwards the outline wanders, the tops step
         * down and each tower leans its own way, so they read as seracs and not as a box.
         */
        private void seracs(Plan plan) {
            int level = plan.floor[caps[0] - X0][caps[2] - Z0];
            int z0 = caps[2] - 1;
            int z1 = plan.gap[3] + 14;
            for (int side = -1; side <= 1; side += 2) {
                int edge = side < 0 ? caps[0] : caps[1];
                for (int z = z0; z <= z1; z++) {
                    int width = 3 + (int) Math.round(4 * Texture.noise(side * 11, 2, z, 5));
                    int end = Math.min(z - z0, z1 - z);
                    for (int o = 1; o <= width; o++) {
                        int x = edge + side * o;
                        if (plan.floor[x - X0][z - Z0] > 0) {
                            continue;
                        }
                        int wall = level + 8 + (int) Math.round(4 * Texture.noise(x, 7, z, 4));
                        wall -= 2 * Math.max(0, 3 - end);
                        if (o > 2) {
                            wall -= (o - 2) * 2;
                            wall += (int) Math.round(6 * (Texture.noise(x, 8, z, 5) - 0.5));
                        }
                        if (wall > top[x - X0][z - Z0]) {
                            set(x, z, wall, TOWER_KIND);
                        }
                    }
                }
            }
        }

        private void set(int x, int z, int top, int kind) {
            this.top[x - X0][z - Z0] = top;
            this.kind[x - X0][z - Z0] = (byte) kind;
        }

        /** The hall of the lodge is wider than the road: carve its floor out of the bank. */
        private void hall(Plan plan) {
            for (int x = HALL_X0; x <= HALL_X1; x++) {
                for (int z = HALL_Z - 6; z <= HALL_Z + 6; z++) {
                    int i = x - X0;
                    int k = z - Z0;
                    top[i][k] = plan.floor[x - X0][HALL_Z - Z0] - 1;
                    kind[i][k] = HALL_KIND;
                }
            }
        }
    }

    /** The lodge: hall floor x range and the centre row of its road. */
    static final int HALL_X0 = 33;
    static final int HALL_X1 = 46;
    static final int HALL_Z = 61;

    /**
     * Height of the glacier floor: it climbs toward the start so the first switchbacks hang over a slope, not a pit,
     * and falls again past the crevasse.
     */
    static int basin(int x, int z) {
        double g;
        if (z <= -54) {
            g = 72 + 0.22 * (-54 - z);
        } else if (z < -42) {
            g = 72 + 8 * (z + 54) / 12.0;
        } else if (z <= -10) {
            g = LAKE;
        } else if (z < 2) {
            g = LAKE - 4 * (z + 10) / 12.0;
        } else if (z <= 34) {
            g = 76;
        } else if (z < 46) {
            g = 76 - 6 * (z - 34) / 12.0;
        } else {
            g = 70;
        }
        return (int) Math.round(g + 2.4 * (Texture.noise(x, 9, z, 9) - 0.5));
    }

    // ----------------------------------------------------------------------------------------------------
    // Build
    // ----------------------------------------------------------------------------------------------------

    public static GreyboxMap build() {
        Voxels v = new Voxels(X0, Y0, Z0, X1, Y1, Z1);
        List<Marker> markers = new ArrayList<>();
        Terrain terrain = new Terrain(PLAN);
        fill(v, terrain);
        steps(v);
        startTerrace(v, markers);
        waymarks(v, terrain);
        kerbs(v);
        causeway(v, markers);
        trampolines(v, markers);
        lodge(v);
        iceGate(v);
        watchtower(v, terrain);
        forest(v, terrain);
        shelfTrees(v, terrain);
        boulders(v, terrain);
        dusting(v, terrain);
        lamps(v);
        checkpoints(markers);
        coins(markers);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, GATE_X + 0.5, START, GATE_Z - 11 + 0.5, 0.0f, 0.0f,
                BOX_X0, BOX_Y0, BOX_Z0, BOX_X1, BOX_Y1, BOX_Z1);
        return new GreyboxMap(ID, "Đèo Tuyết", arena, v, markers);
    }

    private static void fill(Voxels v, Terrain t) {
        for (int i = 0; i < NX; i++) {
            for (int k = 0; k < NZ; k++) {
                int x = i + X0;
                int z = k + Z0;
                int top = t.top[i][k];
                int low = top - 1;
                int slope = 0;
                for (int di = -1; di <= 1; di++) {
                    for (int dk = -1; dk <= 1; dk++) {
                        if (i + di >= 0 && i + di < NX && k + dk >= 0 && k + dk < NZ) {
                            int next = t.top[i + di][k + dk];
                            low = Math.min(low, next);
                            slope = Math.max(slope, Math.abs(top - next));
                        }
                    }
                }
                for (int y = Math.max(low, Y0); y <= Math.min(top, Y1); y++) {
                    v.set(x, y, z, y == top ? surface(t, i, k, x, y, z, slope) : under(t, i, k, x, y, z));
                }
            }
        }
    }

    private static String surface(Terrain t, int i, int k, int x, int y, int z, int slope) {
        switch (t.kind[i][k]) {
            case ROAD_KIND:
                return road(PLAN.style[i][k], x, y, z);
            case HALL_KIND:
                return road(HALL, x, y, z);
            case LAKE_KIND:
                return Texture.mix(x, y, z, 5, "ice", "ice", "packed_ice");
            case CLEFT_KIND:
                return Texture.mix(x, y, z, 3, "packed_ice", "packed_ice", "blue_ice");
            case TOWER_KIND:
                return slope <= 2 ? snow(x, 0, z, 5) : under(t, i, k, x, y, z);
            case BASIN_KIND:
                if (slope < 3) {
                    return snow(x, 0, z, 6);
                }
                return under(t, i, k, x, y, z);
            case CRAG_KIND:
                return slope <= 1 && Texture.noise(x, 39, z, 7) > 0.55 ? snow(x, 0, z, 5) : under(t, i, k, x, y, z);
            default:
                boolean snowy = slope <= 4 || slope <= 6 && y >= 100;
                if (!snowy || slope >= 2 && Texture.noise(x, 5, z, 9) > 0.76 && y < 112) {
                    return under(t, i, k, x, y, z);
                }
                return snow(x, 0, z, 5);
        }
    }

    /** Snowfield: snow blocks with soft patches of calcite, never a speckle. */
    private static String snow(int x, int y, int z, int patch) {
        return Texture.mix(x, y, z, patch, "snow_block", "snow_block", "snow_block", "snow_block", "calcite");
    }

    private static String under(Terrain t, int i, int k, int x, int y, int z) {
        if (t.kind[i][k] == TOWER_KIND || t.iceWall[i][k]) {
            return Texture.mix(x, Math.floorDiv(y, 3), z, 2, "packed_ice", "packed_ice", "packed_ice", "calcite",
                    "snow_block", "blue_ice");
        }
        // the height is a coarse layer of the mix, so the columns of a slope share a patch instead of each picking
        // its own block
        int layer = Math.floorDiv(y, 3);
        if (t.kind[i][k] == CRAG_KIND) {
            return Texture.mix(Math.floorDiv(x, 3), layer, Math.floorDiv(z, 3), 2, ROCK);
        }
        boolean gully = Texture.noise(x, 17, z, 6) > 0.7 && Texture.noise(x, y / 3, z, 9) > 0.3;
        boolean strata = Math.floorMod(y + (int) Math.round(6 * Texture.noise(x, 18, z, 14)), 11) < 2;
        if (y >= 104 && Texture.noise(x, y / 2, z, 7) > 0.6 || gully) {
            return Texture.mix(Math.floorDiv(x, 3), layer, Math.floorDiv(z, 3), 2, "calcite", "snow_block");
        }
        if (strata) {
            return Texture.mix(Math.floorDiv(x, 3), layer, Math.floorDiv(z, 3), 2, "calcite", "tuff", "calcite");
        }
        return Texture.mix(Math.floorDiv(x, 3), layer, Math.floorDiv(z, 3), 2, ROCK);
    }

    private static String road(int style, int x, int y, int z) {
        switch (style) {
            case ICE:
                return Texture.mix(x, y, z, 3, "packed_ice", "packed_ice", "packed_ice", "blue_ice");
            case PLANK:
            case HALL:
                return Texture.mix(x, y, z, 3, TIMBER);
            case CAP:
                return "red_wool";
            case RIDGE_SNOW:
                return Texture.mix(x, y, z, 4, "snow_block", "snow_block", "snow_block", "snow_block", "calcite",
                        "packed_ice");
            default:
                return Texture.mix(x, y, z, 4, "andesite", "andesite", "stone", "stone", "polished_andesite", "tuff");
        }
    }

    private static final String[] TIMBER = {"spruce_planks", "spruce_planks", "dark_oak_planks"};

    private static String timber(int x, int y, int z) {
        return Texture.mix(x, y, z, 2, TIMBER);
    }

    private static Marker marker(String kind, int x, int y, int z, float yaw) {
        return new Marker(kind, x + 0.5, y, z + 0.5, yaw);
    }

    private static float yaw(Facing facing) {
        return (facing.ordinal() * 90 + 180) % 360;
    }

    // ----------------------------------------------------------------------------------------------------
    // Structures
    // ----------------------------------------------------------------------------------------------------

    /** One block down in direction of travel: a stair on the first row of the lower floor, climbing back. */
    private static void steps(Voxels v) {
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                int ascent = PLAN.stair[x - X0][z - Z0];
                int floor = PLAN.floor[x - X0][z - Z0];
                if (ascent == 0 || floor == 0) {
                    continue;
                }
                String block = switch (PLAN.style[x - X0][z - Z0]) {
                    case BRIDGE, PLANK -> "spruce_stairs";
                    case RIDGE_SNOW -> "smooth_quartz_stairs";
                    // the kerb runs on through a step as a timber stair
                    default -> atBank(x, z) ? "spruce_stairs" : "andesite_stairs";
                };
                v.set(x, floor, z, Blocks.stairs(block, Facing.values()[ascent - 1], false));
            }
        }
    }

    /**
     * A gable roof: stairs climb to the ridge from both eaves, planks fill under them. {@code alongX} puts the
     * ridge on the x axis at row {@code centre}; the stairs stretch {@code a0..a1}, the body one block short.
     */
    private static void gable(Voxels v, boolean alongX, int a0, int a1, int centre, int eave, int half,
                              String stairs, String body) {
        for (int d = 0; d <= half; d++) {
            int y = eave + half - Math.max(d, 1);
            for (int side = -1; side <= 1; side += 2) {
                if (d == 0 && side > 0) {
                    continue;
                }
                int row = centre + side * d;
                Facing up = alongX ? side < 0 ? Facing.SOUTH : Facing.NORTH : side < 0 ? Facing.EAST : Facing.WEST;
                for (int a = a0; a <= a1; a++) {
                    int x = alongX ? a : row;
                    int z = alongX ? row : a;
                    v.set(x, y, z, d == 0 ? body : Blocks.stairs(stairs, up, false));
                    if (a == a0 || a == a1) {
                        continue;
                    }
                    for (int under = eave; under < y; under++) {
                        v.set(x, under, z, body);
                    }
                }
            }
        }
    }

    private static void wallPiece(Voxels v, int x, int f, int z, boolean post) {
        for (int y = f; y <= f + 2; y++) {
            v.set(x, y, z, post ? "stripped_spruce_log" : timber(x, y, z));
        }
        if (post) {
            v.set(x, f + 3, z, "stripped_spruce_log");
            v.set(x, f + 4, z, "lantern");
        }
    }

    /** The start terrace: timber wall round it, the grid spawns and the gate with its barrier blocks. */
    private static void startTerrace(Voxels v, List<Marker> markers) {
        int f = START;
        int xl = GATE_X - 8;
        int xr = GATE_X + 8;
        int back = GATE_Z - 13;
        for (int z = back; z <= GATE_Z; z++) {
            boolean post = Math.floorMod(z, 4) == 1;
            wallPiece(v, xl, f, z, post);
            wallPiece(v, xr, f, z, post);
        }
        for (int x = xl; x <= xr; x++) {
            wallPiece(v, x, f, back, Math.floorMod(x, 4) == 3);
            if (x < GATE_X - 3 || x > GATE_X + 3) {
                wallPiece(v, x, f, GATE_Z, false);
            }
        }
        for (int x : new int[]{GATE_X - 5, GATE_X + 4}) {
            for (int y = f; y <= f + 4; y++) {
                for (int z = GATE_Z - 1; z <= GATE_Z + 1; z++) {
                    v.set(x, y, z, "stripped_spruce_log");
                    v.set(x + 1, y, z, "stripped_spruce_log");
                }
            }
        }
        for (int x = GATE_X - 6; x <= GATE_X + 6; x++) {
            for (int z = GATE_Z - 1; z <= GATE_Z + 1; z++) {
                v.set(x, f + 5, z, z == GATE_Z ? Blocks.axis("stripped_spruce_log", 'x') : timber(x, f + 5, z));
                v.set(x, f + 6, z, timber(x, f + 6, z));
            }
        }
        gable(v, true, GATE_X - 7, GATE_X + 7, GATE_Z, f + 7, 2, "dark_oak_stairs", "dark_oak_planks");
        for (int x = GATE_X - 3; x <= GATE_X + 3; x++) {
            for (int y = f; y <= f + 2; y++) {
                v.set(x, y, GATE_Z, "barrier");
                markers.add(marker("gate", x, y, GATE_Z, 0.0f));
            }
        }
        for (int x : new int[]{GATE_X - 3, GATE_X, GATE_X + 3}) {
            v.set(x, f + 4, GATE_Z, Blocks.hanging("lantern"));
        }
        for (int z : new int[]{back + 2, back + 4}) {
            for (int x = GATE_X - 6; x <= GATE_X + 6; x += 2) {
                markers.add(marker("spawn", x, f, z, 0.0f));
            }
        }
    }

    /**
     * Red pennant masts at every checkpoint and the finish, timber arches between the masts of the first five,
     * braking stripes before bends, a lantern pylon in every bend.
     */
    private static void waymarks(Voxels v, Terrain t) {
        for (int i = 0; i < PLANES.size() - 1; i++) {
            Plane p = PLANES.get(i);
            mast(v, p.x(), p.z(), p.forward().turn(1), floorAt(p.x(), p.z()), i < 5);
        }
        // the ridge leaves the fork plane by its own way, and has only its island side to stand a mast on
        Plane fork = PLANES.get(PLANES.size() - 2);
        mast(v, PLAN.ridgeBox[1], fork.z(), fork.forward().turn(1), floorAt(PLAN.ridgeBox[1], fork.z()), false);
        mast(v, HALL_X1 + 4, HALL_Z, Facing.NORTH, floorAt(HALL_X1 + 4, HALL_Z), false);
        for (int[] sign : PLAN.signs) {
            Facing across = Facing.values()[sign[2]].turn(1);
            for (int u = -3; u <= 3; u++) {
                int x = sign[0] + across.dx() * u;
                int z = sign[1] + across.dz() * u;
                int floor = floorAt(x, z);
                if (floor > 0 && PLAN.stair[x - X0][z - Z0] == 0 && styleAt(x, z) == DECK) {
                    v.set(x, floor - 1, z, "polished_diorite");
                }
            }
        }
        for (int[] pylon : PLAN.pylons) {
            int ground = t.top[pylon[0] - X0][pylon[1] - Z0];
            if (ground + 7 > Y1) {
                continue;
            }
            v.fill(pylon[0], ground + 1, pylon[1], pylon[0], ground + 6, pylon[1], "spruce_log");
            v.set(pylon[0], ground + 7, pylon[1], "lantern");
        }
    }

    /**
     * A pair of masts on the first bank cell either side of the road cell {@code (cx, cz)}, each carrying a red
     * pennant that flies outward and a lantern: the one accent colour of every checkpoint, readable from far along
     * the road. A side with no bank to stand on (a drop) gets none. With {@code arch} a timber lintel joins the
     * masts, with a lantern hung either side of the middle.
     */
    private static void mast(Voxels v, int cx, int cz, Facing across, int f, boolean arch) {
        int[] end = new int[2];
        boolean[] stands = new boolean[2];
        for (int side = -1; side <= 1; side += 2) {
            int k = 1;
            while (floorAt(cx + side * k * across.dx(), cz + side * k * across.dz()) > 0) {
                k++;
            }
            int mx = cx + side * k * across.dx();
            int mz = cz + side * k * across.dz();
            int base = highest(v, mx, mz);
            end[(side + 1) / 2] = k;
            if (base < f - 1) {
                continue;
            }
            stands[(side + 1) / 2] = true;
            int top = Math.max(f + 8, base + 7);
            v.fill(mx, f, mz, mx, top, mz, "spruce_log");
            v.set(mx, top + 1, mz, "lantern");
            for (int j = 1; j <= 5; j++) {
                for (int drop = 0; drop <= 3 && j <= 5 - drop; drop++) {
                    int px = mx + side * j * across.dx();
                    int pz = mz + side * j * across.dz();
                    if (v.isAir(px, top - drop, pz)) {
                        v.set(px, top - drop, pz, "red_wool");
                    }
                }
            }
        }
        if (!arch || !stands[0] || !stands[1]) {
            return;
        }
        char axis = across.dx() != 0 ? 'x' : 'z';
        for (int u = -end[0] + 1; u < end[1]; u++) {
            v.set(cx + across.dx() * u, f + 6, cz + across.dz() * u, Blocks.axis("stripped_spruce_log", axis));
        }
        for (int u : new int[]{-2, 2}) {
            v.set(cx + across.dx() * u, f + 5, cz + across.dz() * u, Blocks.hanging("lantern"));
        }
    }

    /** A row of log ends along the foot of every bank, so the dark road reads against the white snow. */
    private static void kerbs(Voxels v) {
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                int floor = PLAN.floor[x - X0][z - Z0];
                if (floor == 0 || PLAN.stair[x - X0][z - Z0] != 0 || PLAN.style[x - X0][z - Z0] != DECK) {
                    continue;
                }
                if (atBank(x, z)) {
                    v.set(x, floor - 1, z, "stripped_spruce_log");
                }
            }
        }
    }

    /** Whether a road cell has a bank beside it, rather than a drop or more road. */
    private static boolean atBank(int x, int z) {
        Part part = PLAN.parts.get(PLAN.owner[x - X0][z - Z0] - 1);
        for (Facing side : Facing.values()) {
            int nx = x + side.dx();
            int nz = z + side.dz();
            if (floorAt(nx, nz) == 0 && !part.open(x, z, nx, nz)) {
                return true;
            }
        }
        return false;
    }

    /** Rows of the causeway, from 1, where the four boost pads sit, and how far each is off the centre line. */
    private static final int[] PAD_ROWS = {6, 17, 29, 40};
    private static final int[] PAD_SIDE = {-2, 2, 0, -2};
    /** Offsets from the west end of the causeway of the fence posts with a lantern on each edge, between the gantries. */
    private static final int[] LAMP_ROWS = {10, 22, 34};

    /** Planks on log piers over the lake, a log edge, and a timber gantry over every boost pad. */
    private static void causeway(Voxels v, List<Marker> markers) {
        int[] c = PLAN.causeway;
        int z0 = c[1];
        for (int x = c[0]; x <= c[2]; x++) {
            int f = floorAt(x, z0);
            for (int u = -3; u <= 3; u++) {
                int z = z0 + u;
                v.set(x, f - 1, z, Math.abs(u) == 3 ? Blocks.axis("stripped_spruce_log", 'x') : timber(x, f, z));
            }
            if (Math.floorMod(x - c[0], 6) == 3) {
                for (int u : new int[]{-3, 3}) {
                    v.fill(x, LAKE + 1, z0 + u, x, f - 3, z0 + u, "spruce_log");
                }
                v.fill(x, f - 2, z0 - 3, x, f - 2, z0 + 3, Blocks.axis("spruce_log", 'z'));
            }
        }
        for (int at : LAMP_ROWS) {
            int x = c[0] + at;
            int f = floorAt(x, z0);
            for (int u : new int[]{-4, 4}) {
                v.set(x, f - 1, z0 + u, "stripped_spruce_log");
                v.fill(x, f, z0 + u, x, f + 1, z0 + u, "spruce_fence");
                v.set(x, f + 2, z0 + u, "lantern");
            }
        }
        for (int n = 0; n < PAD_ROWS.length; n++) {
            int px = c[0] - 1 + PAD_ROWS[n];
            int pz = z0 + PAD_SIDE[n];
            int f = floorAt(px, pz);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    v.set(px + dx, f - 1, pz + dz, dx == 0 && dz == 0 ? "sea_lantern" : "blue_ice");
                }
            }
            markers.add(marker("boost", px, f, pz, 270.0f));
            for (int u : new int[]{-4, 4}) {
                v.fill(px, LAKE + 1, z0 + u, px, f + 5, z0 + u, "spruce_log");
            }
            for (int u = -4; u <= 4; u++) {
                v.set(px, f + 6, z0 + u, Blocks.axis("stripped_spruce_log", 'z'));
            }
            v.set(px, f + 5, pz, Blocks.hanging("lantern"));
        }
    }

    /** Two caps 3 wide and 5 long, white at both ends, with their markers on the middle cells. */
    private static void trampolines(Voxels v, List<Marker> markers) {
        int[] caps = PLAN.caps;
        int f = floorAt(caps[0], caps[2]);
        for (int x = caps[0]; x <= caps[1]; x++) {
            for (int z = caps[2]; z <= caps[3]; z++) {
                v.set(x, f - 1, z, z == caps[2] || z == caps[3] ? "white_wool" : "red_wool");
            }
        }
        for (int x : new int[]{caps[0] + 1, caps[1] - 1}) {
            markers.add(marker("trampoline", x, f, (caps[2] + caps[3]) / 2, 0.0f));
        }
    }

    /** The finish: a timber-framed lodge open to the east, the road running in to a checkered line. */
    private static void lodge(Voxels v) {
        int f = floorAt(HALL_X1, HALL_Z);
        int x0 = HALL_X0 - 1;
        int x1 = HALL_X1 + 1;
        int z0 = HALL_Z - 7;
        int z1 = HALL_Z + 7;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean mouth = x == x1 && Math.abs(z - HALL_Z) <= 3;
                if (!edge) {
                    continue;
                }
                boolean post = (x - x0) % 5 == 0 && (z == z0 || z == z1) || (z - z0) % 7 == 0 && (x == x0 || x == x1);
                for (int y = f; y <= f + 5; y++) {
                    if (mouth && y < f + 5) {
                        continue;
                    }
                    String frame = Blocks.axis("spruce_log", z == z0 || z == z1 ? 'x' : 'z');
                    String block;
                    if (y == f + 5) {
                        block = frame;
                    } else if (post) {
                        block = "spruce_log";
                    } else if (y == f) {
                        block = "stone_bricks";
                    } else {
                        block = Texture.mix(x, y, z, 3, "calcite", "calcite", "polished_diorite");
                    }
                    v.set(x, y, z, block);
                }
            }
        }
        gable(v, true, x0 - 1, x1 + 1, HALL_Z, f + 6, 8, "dark_oak_stairs", "dark_oak_planks");
        for (int x : new int[]{HALL_X0 + 1, HALL_X0 + 5, HALL_X0 + 9, HALL_X0 + 13}) {
            for (int z = z0 + 1; z < z1; z++) {
                v.set(x, f + 6, z, Blocks.axis("spruce_log", 'z'));
            }
        }
        for (int x : new int[]{HALL_X0 + 3, HALL_X0 + 7, HALL_X0 + 11}) {
            for (int z : new int[]{HALL_Z - 4, HALL_Z, HALL_Z + 4}) {
                v.set(x, f + 5, z, Blocks.hanging("lantern"));
            }
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int y = f; y <= f + 1; y++) {
                v.set(x0, y, HALL_Z + dz, "shroomlight");
            }
        }
        for (int dz : new int[]{-2, 2}) {
            v.fill(x0, f, HALL_Z + dz, x0, f + 3, HALL_Z + dz, "stone_bricks");
        }
        v.fill(x0, f + 2, HALL_Z - 1, x0, f + 3, HALL_Z + 1, "stone_bricks");
        v.fill(x0 + 3, f + 6, z1 - 3, x0 + 4, f + 15, z1 - 2, "stone_bricks");
        for (int x = HALL_X1 - 2; x <= HALL_X1 - 1; x++) {
            for (int z = z0 + 1; z < z1; z++) {
                v.set(x, f - 1, z, Math.floorMod(x + z, 2) == 0 ? "white_concrete" : "black_concrete");
            }
        }
    }

    /** Inner and outer radius of the ice gate's arch, and how far over the trampoline caps it springs. */
    private static final double GATE_INNER = 6.4;
    private static final double GATE_OUTER = 9.6;
    private static final int GATE_SPRING = 15;
    /** Clear height over the caps that the curtain and icicles of the gate never hang below. */
    private static final int GATE_CLEAR = 14;

    private static String ice(int x, int y, int z) {
        return Texture.mix(x, Math.floorDiv(y, 2), z, 2, "packed_ice", "blue_ice", "blue_ice", "packed_ice", "ice",
                "calcite");
    }

    /**
     * The ice gate: a frozen waterfall that has set into a great arch over the trampoline gap, springing from the
     * two ice towers. Racers fly far under its crown, so it shows from the whole lake; a curtain of ribbed ice hangs
     * down its front and icicles from its soffit, never lower than {@link #GATE_CLEAR} over the caps.
     */
    private static void iceGate(Voxels v) {
        int[] caps = PLAN.caps;
        int f = floorAt(caps[0], caps[2]);
        int spring = f + GATE_SPRING;
        double centre = (caps[0] + caps[1] + 1) / 2.0;
        int front = PLAN.gap[1] - 1;
        int back = front + 4;
        int reach = (int) Math.ceil(GATE_OUTER) + 2;
        for (int z = front; z <= back; z++) {
            for (int x = caps[0] - reach; x <= caps[1] + reach; x++) {
                double dx = Math.abs(x + 0.5 - centre);
                int ground = highest(v, x, z);
                if (dx > GATE_INNER - 1 && ground < f - 2) {
                    continue;
                }
                for (int y = Math.min(ground + 1, spring); y <= spring + 11; y++) {
                    double r = Math.hypot(dx, Math.max(0, y + 0.5 - spring));
                    double inner = GATE_INNER + 1.2 * (Texture.noise(x, y + 9, z, 3) - 0.5);
                    double outer = GATE_OUTER + 1.8 * (Texture.noise(x, y, z, 4) - 0.5);
                    boolean ragged = (z == front || z == back) && Texture.noise(x, y, z, 3) > 0.55;
                    if (r < inner || r > outer || ragged || !v.isAir(x, y, z)) {
                        continue;
                    }
                    boolean crown = v.isAir(x, y + 1, z) && y > spring + 6;
                    v.set(x, y, z, crown ? Texture.mix(x, 0, z, 3, "snow_block", "calcite") : ice(x, y, z));
                }
            }
        }
        for (int x = caps[0] - reach; x <= caps[1] + reach; x++) {
            double dx = Math.abs(x + 0.5 - centre);
            int crest = spring + 11;
            while (crest > spring && v.isAir(x, crest, front)) {
                crest--;
            }
            if (crest > spring) {
                // the curtain: ribs of different length down the front of the arch, clear of the road's airspace
                int rib = 3 + (int) (12 * Math.pow(Texture.noise(x * 2, 43, 5, 5), 1.3));
                int lowest = dx < GATE_INNER ? f + GATE_CLEAR : highest(v, x, front - 1) + 1;
                String block = Texture.mix(x, 0, 7, 2, "blue_ice", "packed_ice", "packed_ice");
                for (int y = crest; y > crest - rib && y >= lowest; y--) {
                    if (v.isAir(x, y, front - 1)) {
                        v.set(x, y, front - 1, block);
                    }
                }
            }
            if (dx >= GATE_INNER) {
                continue;
            }
            for (int z = front; z <= back; z++) {
                int soffit = spring;
                while (soffit < spring + 11 && v.isAir(x, soffit, z)) {
                    soffit++;
                }
                if (soffit >= spring + 11 || Texture.noise(x, 45, z, 3) < 0.5) {
                    continue;
                }
                int length = Math.min(1 + (int) (3 * Texture.noise(x, 46, z, 2)), soffit - (f + GATE_CLEAR));
                for (int y = soffit - 1; y >= soffit - length; y--) {
                    v.set(x, y, z, Texture.mix(x, y, z, 2, "blue_ice", "packed_ice"));
                }
            }
        }
        for (int x : new int[]{caps[0] + 1, caps[1] - 1}) {
            int soffit = spring;
            while (v.isAir(x, soffit, PLAN.gap[1] + 1)) {
                soffit++;
            }
            v.set(x, soffit - 1, PLAN.gap[1] + 1, "light[level=13]");
        }
    }

    /** Centre column of the ruined watchtower, on the island that the long road loops round. */
    static final int TOWER_X = 70;
    static final int TOWER_Z = 36;
    private static final int TOWER_WALL = 20;

    private static String masonry(int x, int y, int z) {
        return Texture.mix(x, Math.floorDiv(y, 2), z, 2, "stone_bricks", "stone_bricks", "stone_bricks",
                "cracked_stone_bricks", "andesite", "stone");
    }

    /**
     * The ruined watchtower: a stone shaft on a battered plinth, whole and crenellated on the south and west, broken
     * away in a diagonal toward the north-east, with a stub of timber floor left inside and rubble below the break.
     * It stands on the island, out of reach of the road.
     */
    private static void watchtower(Voxels v, Terrain t) {
        int floor = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                floor = Math.max(floor, t.top[TOWER_X + dx - X0][TOWER_Z + dz - Z0] + 1);
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = TOWER_X + dx;
                int z = TOWER_Z + dz;
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                int ground = t.top[x - X0][z - Z0];
                if (ring == 4) {
                    for (int y = ground + 1; y <= floor + 1; y++) {
                        v.set(x, y, z, masonry(x, y, z));
                    }
                    continue;
                }
                if (ring < 3) {
                    for (int y = ground + 1; y < floor; y++) {
                        v.set(x, y, z, masonry(x, y, z));
                    }
                    continue;
                }
                double gone = Math.max(0, (dx - dz - 1) * 1.7 + 2.5 * (Texture.noise(x, 51, z, 3) - 0.5));
                int wall = (int) Math.round(Math.max(5, TOWER_WALL - gone));
                boolean merlon = wall == TOWER_WALL && Math.floorMod(dx + dz, 2) == 0;
                for (int y = ground + 1; y <= floor + wall + (merlon ? 1 : 0); y++) {
                    v.set(x, y, z, masonry(x, y, z));
                }
                int cap = floor + wall + (merlon ? 1 : 0) + 1;
                v.set(x, cap, z, "snow[layers=2]");
            }
        }
        // the gate on the south face, an arrow slit in each face at two heights
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = floor; y <= floor + 2; y++) {
                v.set(TOWER_X + dx, y, TOWER_Z + 3, Voxels.AIR);
            }
            v.set(TOWER_X + dx, floor + 3, TOWER_Z + 3, Blocks.axis("spruce_log", 'x'));
        }
        for (int y : new int[]{floor + 4, floor + 5, floor + 10, floor + 11, floor + 16, floor + 17}) {
            v.set(TOWER_X, y, TOWER_Z - 3, Voxels.AIR);
            v.set(TOWER_X, y, TOWER_Z + 3, y < floor + 6 ? v.get(TOWER_X, y, TOWER_Z + 3) : Voxels.AIR);
            v.set(TOWER_X - 3, y, TOWER_Z, Voxels.AIR);
            v.set(TOWER_X + 3, y, TOWER_Z, Voxels.AIR);
        }
        // floors that outlived the roof: the west half of the first, a balcony strip of the second
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 0; dx++) {
                v.set(TOWER_X + dx, floor + 6, TOWER_Z + dz, dx == 0 && dz == 0 ? Voxels.AIR : timber(TOWER_X + dx, floor + 6, TOWER_Z + dz));
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            v.set(TOWER_X + dx, floor + 11, TOWER_Z + 2, timber(TOWER_X + dx, floor + 11, TOWER_Z + 2));
        }
        v.set(TOWER_X - 1, floor + 5, TOWER_Z, Blocks.hanging("lantern"));
        v.set(TOWER_X + 1, floor, TOWER_Z - 1, "light[level=12]");
        // beams of the lost roof sticking out of the broken corner
        for (int[] beam : new int[][]{{2, -3, 1}, {3, -2, 1}, {3, -1, 0}}) {
            int x = TOWER_X + beam[0];
            int z = TOWER_Z + beam[1];
            int y = floor + TOWER_WALL - 7 - beam[2];
            for (int out = 1; out <= 2; out++) {
                int bx = x + (beam[0] == 3 ? out : 0);
                int bz = z + (beam[1] == -3 ? -out : 0);
                if (v.isAir(bx, y, bz)) {
                    v.set(bx, y, bz, Blocks.axis("spruce_log", beam[0] == 3 ? 'x' : 'z'));
                }
            }
        }
        // rubble below the break, never within reach of the road
        for (int dx = 3; dx <= 9; dx++) {
            for (int dz = -9; dz <= -1; dz++) {
                int x = TOWER_X + dx;
                int z = TOWER_Z + dz;
                int i = x - X0;
                int k = z - Z0;
                double heap = 3.2 - 0.55 * Math.hypot(dx - 3, dz + 3) + 1.6 * (Texture.noise(x, 52, z, 3) - 0.5);
                if (heap < 0.6 || t.far[i][k] < 5.0f || t.kind[i][k] == ROAD_KIND || !v.isAir(x, t.top[i][k] + 1, z)) {
                    continue;
                }
                int height = (int) Math.round(heap);
                for (int y = t.top[i][k] + 1; y <= t.top[i][k] + height; y++) {
                    v.set(x, y, z, masonry(x, y, z));
                }
                v.set(x, t.top[i][k] + height + 1, z, "snow[layers=2]");
            }
        }
    }

    /** Lanterns along the ridge on the island side, and hidden light blocks in the crevasse and under the eaves. */
    private static void lamps(Voxels v) {
        int[] ridge = PLAN.ridgeBox;
        int x = ridge[1] + 1;
        for (int z = ridge[2] + 4; z <= ridge[3] - 3; z += 9) {
            int ground = highest(v, x, z);
            v.fill(x, ground + 1, z, x, ground + 2, z, "spruce_fence");
            v.set(x, ground + 3, z, "lantern");
        }
        for (int z = ridge[2] + 6; z <= ridge[3] - 4; z += 10) {
            int cleft = highest(v, ridge[0] - 4, z);
            v.set(ridge[0] - 4, cleft + 1, z, "light[level=12]");
        }
        int[] caps = PLAN.caps;
        for (int cx : new int[]{caps[0] + 1, caps[1] - 1}) {
            int z = PLAN.gap[1] + 2;
            v.set(cx, highest(v, cx, z) + 1, z, "light[level=13]");
        }
        int f = floorAt(HALL_X1, HALL_Z);
        for (int dz : new int[]{-2, 2}) {
            v.set(HALL_X1 + 1, f + 4, HALL_Z + dz, "light[level=13]");
        }
        for (int lx : new int[]{HALL_X0 + 3, HALL_X0 + 8, HALL_X0 + 12}) {
            for (int dz : new int[]{-8, 8}) {
                v.set(lx, f + 5, HALL_Z + dz, "light[level=12]");
            }
        }
    }

    /** Highest cell of a column that is not air or a canopy. */
    private static int highest(Voxels v, int x, int z) {
        int y = v.maxY();
        while (y > v.minY() && (v.isAir(x, y, z) || v.get(x, y, z).contains("leaves"))) {
            y--;
        }
        return y;
    }

    /** Highest standing level of any road cell within twelve blocks of a column. */
    private static int nearLevel(int i, int k) {
        int near = 0;
        for (int di = -12; di <= 12; di++) {
            for (int dk = -12; dk <= 12; dk++) {
                int ni = i + di;
                int nk = k + dk;
                if (di * di + dk * dk <= 144 && ni >= 0 && ni < NX && nk >= 0 && nk < NZ && PLAN.floor[ni][nk] > 0) {
                    near = Math.max(near, PLAN.floor[ni][nk] + (PLAN.stair[ni][nk] != 0 ? 1 : 0));
                }
            }
        }
        return near;
    }

    /** The start terrace, the ice towers at the crevasse and the lodge with its approach stay clear of scenery. */
    private static boolean landmark(int x, int z) {
        int[] caps = PLAN.caps;
        boolean terrace = x >= GATE_X - 15 && x <= GATE_X + 15 && z >= GATE_Z - 22 && z <= GATE_Z + 4;
        boolean towers = x >= caps[0] - 12 && x <= caps[1] + 14 && z >= caps[2] - 8 && z <= PLAN.gap[3] + 16;
        boolean lodge = x >= HALL_X0 - 7 && x <= HALL_X1 + 16 && z >= HALL_Z - 15 && z <= HALL_Z + 17;
        boolean tower = x >= TOWER_X - 9 && x <= TOWER_X + 10 && z >= TOWER_Z - 10 && z <= TOWER_Z + 9;
        return terrace || towers || lodge || tower;
    }

    /** A block the column's surface may carry scenery on: snow, flat, and out of reach of the road. */
    private static boolean sceneryGround(Voxels v, Terrain t, int i, int k, int ground, boolean mustBeSnow) {
        byte kind = t.kind[i][k];
        if (kind != BANK_KIND && kind != RIM_KIND && kind != BASIN_KIND || t.iceWall[i][k]) {
            return false;
        }
        // a canopy or rock within a jump of the road would be somewhere to stand off it, unless it is out of reach above
        if (ground + 1 < nearLevel(i, k) + 2 && t.far[i][k] < 14.0f) {
            return false;
        }
        for (Facing side : Facing.values()) {
            if (Math.abs(t.top[i + side.dx()][k + side.dz()] - ground) > 1) {
                return false;
            }
        }
        String block = v.get(i + X0, ground, k + Z0);
        return !mustBeSnow || block.contains("snow_block") || block.contains("calcite");
    }

    /**
     * Spruce on the banks and slopes: thick in patches, gone above the tree line, and lined along the road wherever
     * the bank is far enough above it for trunk and canopy to be out of reach.
     */
    private static void forest(Voxels v, Terrain t) {
        boolean[][] taken = new boolean[NX][NZ];
        for (int[] pylon : PLAN.pylons) {
            for (int di = -2; di <= 2; di++) {
                for (int dk = -2; dk <= 2; dk++) {
                    taken[pylon[0] - X0 + di][pylon[1] - Z0 + dk] = true;
                }
            }
        }
        for (int i = 4; i < NX - 4; i++) {
            for (int k = 4; k < NZ - 4; k++) {
                int x = i + X0;
                int z = k + Z0;
                int ground = t.top[i][k];
                float far = t.far[i][k];
                if (far < 3.0f || ground > 110 || ground < 74 || landmark(x, z)) {
                    continue;
                }
                boolean lining = far < 9.0f;
                double density = Texture.noise(x, 11, z, 21) - 0.5 - 0.012 * Math.max(0, ground - 96) + (lining ? 0.2 : 0);
                String chance = Texture.mix(x, 77, z, 1, "T", "-", "-", "-", "-", lining ? "T" : "-");
                if (density < 0 || !chance.equals("T")) {
                    continue;
                }
                int gap = lining ? 3 : 2;
                boolean crowded = false;
                for (int di = -gap; di <= gap; di++) {
                    for (int dk = -gap; dk <= gap; dk++) {
                        crowded |= taken[i + di][k + dk];
                    }
                }
                if (crowded || !sceneryGround(v, t, i, k, ground, true)) {
                    continue;
                }
                taken[i][k] = true;
                spruce(v, x, ground, z, 6 + (int) (5 * Texture.noise(x, 12, z, 4)));
            }
        }
    }

    /** A spruce of trunk height {@code height} standing on {@code ground}: a cone of leaf layers round the trunk. */
    private static void spruce(Voxels v, int x, int ground, int z, int height) {
        int[][] radii = {{0, 1, 1, 2, 1}, {0, 1, 1, 2, 2, 1}, {0, 1, 1, 2, 2, 2, 1}};
        int[] shape = radii[height >= 10 ? 2 : height >= 8 ? 1 : 0];
        v.fill(x, ground + 1, z, x, ground + height, z, "spruce_log");
        for (int layer = 0; layer < shape.length; layer++) {
            int y = ground + height + 1 - layer;
            int r = shape[layer];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= r * r + 1 && v.isAir(x + dx, y, z + dz) && y <= Y1) {
                        v.set(x + dx, y, z + dz, "spruce_leaves[persistent=true]");
                    }
                }
            }
        }
    }

    /** A few stands of spruce in the hollows of the north-east shelf, which the forest line leaves bare. */
    private static void shelfTrees(Voxels v, Terrain t) {
        boolean[][] taken = new boolean[NX][NZ];
        for (int i = 4; i < NX - 4; i++) {
            for (int k = 4; k < NZ - 4; k++) {
                int x = i + X0;
                int z = k + Z0;
                int ground = t.top[i][k];
                if (Terrain.shelf(x, z) < 0.6 || ground < 108 || ground > 134 || Texture.noise(x, 44, z, 14) < 0.64
                        || !Texture.mix(x, 78, z, 1, "T", "-", "-").equals("T")) {
                    continue;
                }
                boolean crowded = false;
                for (int di = -3; di <= 3; di++) {
                    for (int dk = -3; dk <= 3; dk++) {
                        crowded |= taken[i + di][k + dk];
                    }
                }
                if (crowded || !sceneryGround(v, t, i, k, ground, true)) {
                    continue;
                }
                taken[i][k] = true;
                spruce(v, x, ground, z, 6 + (int) (4 * Texture.noise(x, 12, z, 4)));
            }
        }
    }

    /** Rounded rock with a cap of snow, scattered over the banks and the tongues between the hairpin legs. */
    private static void boulders(Voxels v, Terrain t) {
        for (int i = 4; i < NX - 4; i++) {
            for (int k = 4; k < NZ - 4; k++) {
                int x = i + X0;
                int z = k + Z0;
                int ground = t.top[i][k];
                int r = 1 + Math.floorMod(x * 7 + z * 3, 2);
                int ceiling = Terrain.shelf(x, z) > 0.4 ? 138 : 112;
                if (t.far[i][k] < 2.0f + 2 * (r - 1) || ground > ceiling || ground < 74 || landmark(x, z) || Texture.noise(x, 15, z, 11) < 0.4
                        || !Texture.mix(x, 91, z, 1, "B", "-", "-", "-", "-", "-", "-", "-", "-", "-").equals("B")
                        || !sceneryGround(v, t, i, k, ground, false) || !v.isAir(x, ground + 1, z)) {
                    continue;
                }
                if (touchesTree(v, x, ground, z, r)) {
                    continue;
                }
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        int d2 = dx * dx + dz * dz;
                        if (d2 > r * r + 1) {
                            continue;
                        }
                        int ni = i + dx;
                        int nk = k + dz;
                        int cap = ground + (d2 == 0 ? r + 1 : d2 <= r * r / 2 + 1 ? r : 1);
                        for (int y = Math.min(t.top[ni][nk], ground) + 1; y <= cap; y++) {
                            v.set(x + dx, y, z + dz, Texture.mix(x + dx, y, z + dz, 2, ROCK));
                        }
                        if (cap + 1 <= Y1 && v.isAir(x + dx, cap + 1, z + dz)) {
                            v.set(x + dx, cap + 1, z + dz, "snow[layers=2]");
                        }
                    }
                }
            }
        }
    }

    private static boolean touchesTree(Voxels v, int x, int ground, int z, int r) {
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                for (int y = ground + 1; y <= ground + r + 3; y++) {
                    String block = v.get(x + dx, y, z + dz);
                    if (block.contains("log") || block.contains("leaves")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A dusting of one or two snow layers on the bare rock of gentle slopes away from the road. */
    private static void dusting(Voxels v, Terrain t) {
        for (int i = 1; i < NX - 1; i++) {
            for (int k = 1; k < NZ - 1; k++) {
                int x = i + X0;
                int z = k + Z0;
                int ground = t.top[i][k];
                byte kind = t.kind[i][k];
                if (kind != BANK_KIND && kind != RIM_KIND && kind != BASIN_KIND
                        || t.far[i][k] < 5.0f || ground + 1 > Y1 || !v.isAir(x, ground + 1, z)) {
                    continue;
                }
                String block = v.get(x, ground, z);
                if (!block.contains("stone") && !block.contains("andesite") && !block.contains("tuff")) {
                    continue;
                }
                if (Texture.noise(x, 3, z, 6) > 0.5) {
                    // the depth follows the same patch cells as the snowfields, so it changes by patch and not by column
                    v.set(x, ground + 1, z, "snow[layers=" + Texture.mix(x, 0, z, 5, "1", "1", "2", "2", "3") + "]");
                }
            }
        }
    }

    // ----------------------------------------------------------------------------------------------------
    // Markers
    // ----------------------------------------------------------------------------------------------------

    /** Fall height after {@code passed} checkpoints: three blocks under the lowest floor before the next one. */
    static int kill(int passed) {
        Plane p = PLANES.get(passed);
        return floorAt(p.x(), p.z()) - 3;
    }

    private static void checkpoints(List<Marker> markers) {
        for (int i = 0; i < PLANES.size(); i++) {
            Plane p = PLANES.get(i);
            markers.add(marker(i < PLANES.size() - 1 ? "checkpoint" : "finish", p.x(), floorAt(p.x(), p.z()), p.z(),
                    yaw(p.forward())));
        }
        for (int i = 0; i < PLANES.size(); i++) {
            Plane p = PLANES.get(i);
            float yaw = yaw(p.forward());
            if (p.forward().dx() == 0) {
                markers.add(new Marker("plane", p.from(), kill(i), p.z() + 0.5, yaw));
                markers.add(new Marker("plane", p.to() + 1, BOX_Y1, p.z() + 0.5, yaw));
            } else {
                markers.add(new Marker("plane", p.x() + 0.5, kill(i), p.from(), yaw));
                markers.add(new Marker("plane", p.x() + 0.5, BOX_Y1, p.to() + 1, yaw));
            }
        }
        markers.add(marker("kill", GATE_X, kill(0), GATE_Z - 11, 0.0f));
        for (int i = 1; i < PLANES.size(); i++) {
            Plane p = PLANES.get(i - 1);
            markers.add(marker("kill", p.x(), kill(i), p.z(), 0.0f));
        }
    }

    /** Clusters of coins off the racing line: the ice rim of every hairpin, the causeway edge, the ridge, the outer edge of the loop round the island. */
    private static void coins(List<Marker> markers) {
        for (int n = 0; n + 1 < PLAN.arcs.size(); n++) {
            int[] first = PLAN.arcs.get(n);
            int[] second = PLAN.arcs.get(n + 1);
            if (first[4] == 0 || second[4] == 0 || first[0] != second[0] || first[1] != second[1]) {
                continue;
            }
            for (int degrees = 25; degrees < 160; degrees += 30) {
                int[] arc = degrees < 90 ? first : second;
                double angle = Math.toRadians(degrees < 90 ? degrees : degrees - 90);
                Facing side = Facing.values()[arc[2]];
                Facing heading = Facing.values()[arc[3]];
                int x = (int) Math.floor(arc[0] + 0.5 + 9.5 * (-side.dx() * Math.cos(angle) + heading.dx() * Math.sin(angle)));
                int z = (int) Math.floor(arc[1] + 0.5 + 9.5 * (-side.dz() * Math.cos(angle) + heading.dz() * Math.sin(angle)));
                markers.add(marker("coin", x, floorAt(x, z), z, 0.0f));
            }
            n++;
        }
        int[] c = PLAN.causeway;
        for (int row = 14; row <= 20; row += 2) {
            int x = c[0] - 1 + row;
            markers.add(marker("coin", x, floorAt(x, c[1] - 3), c[1] - 3, 0.0f));
        }
        int[][] cells = {{63, -4}, {64, -1}, {63, 2}, {64, 5},
                {61, 24}, {61, 27}, {61, 30}, {61, 33}, {61, 42}, {61, 45}, {61, 48}, {61, 51},
                {86, 32}, {86, 35}, {86, 38}, {86, 41}};
        for (int[] cell : cells) {
            markers.add(marker("coin", cell[0], floorAt(cell[0], cell[1]), cell[1], 0.0f));
        }
    }
}
