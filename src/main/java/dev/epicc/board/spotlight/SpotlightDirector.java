package dev.epicc.board.spotlight;

import dev.epicc.board.PathHopMover;
import dev.epicc.bot.BotService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;

/**
 * Films one party's spotlight: a hop seen from beside the arc, then a slow push-in on the player while
 * their landing resolves. One shot runs at a time; a new one cuts from the last, and the audience keeps
 * looking through the rig until {@link #wrap()}. Without the camera, beats still keep their timing.
 */
public final class SpotlightDirector {

    /** Tick of a beat at which the landing resolves, once the camera has settled on the player. */
    private static final int BEAT_CUE_TICKS = 12;
    /** A hop the mover never ends (its player left) stops being filmed after this. */
    private static final int HOP_SHOT_MAX_TICKS = 160;
    /** Share of the gap to the tracked player the look-at point closes each tick. */
    private static final double FOCUS_FOLLOW = 0.4;

    private final JavaPlugin plugin;
    private final BotService bots;
    private final PathHopMover hops;
    private final boolean cameraEnabled;
    private final SpotlightCamera camera = new SpotlightCamera();

    private BukkitTask task;
    private Shot shot;
    private int tick;
    private double focusX;
    private double focusY;
    private double focusZ;

    public SpotlightDirector(JavaPlugin plugin, BotService bots, PathHopMover hops, boolean cameraEnabled) {
        this.plugin = plugin;
        this.bots = bots;
        this.hops = hops;
        this.cameraEnabled = cameraEnabled;
    }

    /**
     * Films {@code jumper}'s hop for everyone else in {@code audience}. The jumper keeps their own camera:
     * a client looking through another entity stops sending its position, and the hop is the client's move.
     */
    public void followHop(Collection<Player> audience, Player jumper, Location from, Location to) {
        camera.remove(jumper);
        double side = yawBetween(from, to) + 90.0;
        snapFocus(jumper.getLocation());
        start(new Shot(HOP_SHOT_MAX_TICKS, -1, null, null) {
            @Override
            ShotPath.Pose pose(int t) {
                follow(jumper);
                if (hops.isFalling(jumper.getUniqueId())) {
                    return ShotPath.fall(to.getX(), to.getY(), to.getZ(), side, focusX, focusY, focusZ,
                            fallProgress++ / 30.0);
                }
                return ShotPath.rise(from.getX(), from.getY(), from.getZ(), side, focusX, focusY, focusZ);
            }

            private int fallProgress;
        });
        watch(audience, jumper);
    }

    /**
     * Holds the audience on {@code actor} for {@code ticks}: {@code cue} runs once the camera has settled,
     * {@code done} at the end. A beat that follows a filmed hop continues from it without a cut.
     */
    public void beat(Collection<Player> audience, Player actor, int ticks, Runnable cue, Runnable done) {
        Location at = actor.getLocation();
        double angle = at.getYaw() + 25.0;
        if (shot == null || !shot.continues()) {
            snapFocus(at);
        }
        int length = Math.max(1, ticks);
        start(new Shot(length, Math.min(BEAT_CUE_TICKS, length), cue, done) {
            @Override
            ShotPath.Pose pose(int t) {
                follow(actor);
                return ShotPath.beat(focusX, focusY, focusZ, angle, t / (double) length);
            }
        });
        watch(audience, null);
    }

    /** Gives {@code player} their own camera back, for a player who leaves mid-spotlight. */
    public void release(Player player) {
        camera.remove(player);
    }

    /** Ends the spotlight sequence: everyone gets their own camera back. Pending callbacks do not run. */
    public void wrap() {
        cancelTask();
        shot = null;
        camera.removeAll();
    }

    private void start(Shot next) {
        shot = next;
        tick = 0;
        if (task == null) {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::step, 1L, 1L);
        }
    }

    /** Puts every human in {@code audience} but {@code except} behind the rig. */
    private void watch(Collection<Player> audience, Player except) {
        if (!cameraEnabled) {
            return;
        }
        ShotPath.Pose pose = shot.pose(0);
        for (Player viewer : audience) {
            if (viewer.isOnline() && viewer != except && !bots.isBot(viewer)) {
                camera.add(viewer, pose);
            }
        }
        camera.move(pose);
    }

    private void step() {
        Shot current = shot;
        if (current == null) {
            cancelTask();
            return;
        }
        tick++;
        if (camera.hasViewers()) {
            camera.move(current.pose(tick));
        }
        if (tick == current.cueTick && current.cue != null) {
            current.cue.run();
        }
        if (shot == current && tick >= current.length) {
            Runnable done = current.done;
            shot = null;
            if (done != null) {
                done.run();
            }
        }
    }

    private void follow(Player player) {
        if (!player.isOnline()) {
            return;
        }
        Location at = player.getLocation();
        focusX += (at.getX() - focusX) * FOCUS_FOLLOW;
        focusY += (at.getY() - focusY) * FOCUS_FOLLOW;
        focusZ += (at.getZ() - focusZ) * FOCUS_FOLLOW;
    }

    private void snapFocus(Location at) {
        focusX = at.getX();
        focusY = at.getY();
        focusZ = at.getZ();
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private static double yawBetween(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        if (dx * dx + dz * dz < 1.0e-6) {
            return from.getYaw();
        }
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    private abstract static class Shot {
        final int length;
        final int cueTick;
        final Runnable cue;
        final Runnable done;

        Shot(int length, int cueTick, Runnable cue, Runnable done) {
            this.length = length;
            this.cueTick = cueTick;
            this.cue = cue;
            this.done = done;
        }

        abstract ShotPath.Pose pose(int t);

        /** A hop shot hands its focus to the beat on the same player. */
        boolean continues() {
            return done == null;
        }
    }
}
