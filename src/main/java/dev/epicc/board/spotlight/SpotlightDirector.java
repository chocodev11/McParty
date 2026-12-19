package dev.epicc.board.spotlight;

import com.destroystokyo.paper.ClientOption;
import dev.epicc.board.PathHopMover;
import dev.epicc.bot.BotService;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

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
    /** Turns tried, nearest first, when the preferred camera angle of a beat is behind scenery. */
    private static final double[] ANGLE_TRIES = {0.0, 45.0, -45.0, 90.0, -90.0, 135.0, -135.0, 180.0};
    /** Height above a player's feet the line of sight to the camera starts from. */
    private static final double SIGHT_HEIGHT = 1.1;

    private final JavaPlugin plugin;
    private final SoundService sounds;
    private final BotService bots;
    private final PathHopMover hops;
    private final boolean cameraEnabled;
    private final SpotlightCamera camera;

    private BukkitTask task;
    private Shot shot;
    private int tick;
    private double focusX;
    private double focusY;
    private double focusZ;
    /**
     * A client draws its own body only through its own camera, so a player filmed on the rig sees this
     * look-alike, shown to them alone, in their place.
     */
    private Mannequin standIn;
    private Player standInFor;

    public SpotlightDirector(JavaPlugin plugin, SoundService sounds, BotService bots, PathHopMover hops,
                             boolean cameraEnabled) {
        this.plugin = plugin;
        this.sounds = sounds;
        this.camera = new SpotlightCamera(sounds);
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
        dismissStandIn();
        double side = yawBetween(from, to) + 90.0;
        // The other side of the arc when scenery hides the take-off or the landing from this one
        if (!sees(from, ShotPath.rise(from.getX(), from.getY(), from.getZ(), side, from.getX(), from.getY(),
                from.getZ())) || !sees(to, ShotPath.fall(to.getX(), to.getY(), to.getZ(), side, to.getX(),
                to.getY(), to.getZ(), 0.0))) {
            side += 180.0;
        }
        double sideAngle = side;
        snapFocus(jumper.getLocation());
        start(new Shot(HOP_SHOT_MAX_TICKS, -1, null, null) {
            @Override
            ShotPath.Pose pose(int t) {
                if (hops.isFalling(jumper.getUniqueId())) {
                    // The apex teleport is a cut: the look-at point must not sweep across the board after it
                    if (fallProgress == 0 && jumper.isOnline()) {
                        snapFocus(jumper.getLocation());
                    } else {
                        follow(jumper);
                    }
                    return ShotPath.fall(to.getX(), to.getY(), to.getZ(), sideAngle, focusX, focusY, focusZ,
                            fallProgress++ / 30.0);
                }
                follow(jumper);
                return ShotPath.rise(from.getX(), from.getY(), from.getZ(), sideAngle, focusX, focusY, focusZ);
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
        double angle = clearAngle(at, at.getYaw() + 25.0);
        boolean cut = shot == null || !shot.continues();
        if (cut) {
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
        if (cut && cameraEnabled) {
            sounds.play(audience, Sfx.BOARD_SPOTLIGHT);
        }
        standIn(actor);
    }

    /** Gives {@code player} their own camera back, for a player who leaves mid-spotlight. */
    public void release(Player player) {
        camera.remove(player);
        if (player.equals(standInFor)) {
            dismissStandIn();
        }
    }

    /** Ends the spotlight sequence: everyone gets their own camera back. Pending callbacks do not run. */
    public void wrap() {
        cancelTask();
        shot = null;
        camera.removeAll();
        dismissStandIn();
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
        if (standIn != null && standInFor.isOnline()) {
            Location at = standInFor.getLocation();
            if (at.getWorld() == standIn.getWorld() && at.distanceSquared(standIn.getLocation()) > 1.0e-4) {
                standIn.teleport(at);
            }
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

    /** Puts a look-alike of {@code actor} where they stand, for their own eyes only, while they watch the rig. */
    private void standIn(Player actor) {
        if (actor.equals(standInFor) && standIn != null && standIn.isValid()) {
            return;
        }
        dismissStandIn();
        if (!camera.isViewing(actor.getUniqueId())) {
            return;
        }
        standIn = actor.getWorld().spawn(actor.getLocation(), Mannequin.class, mannequin -> {
            mannequin.setVisibleByDefault(false);
            mannequin.setPersistent(false);
            mannequin.setProfile(ResolvableProfile.resolvableProfile(actor.getPlayerProfile()));
            mannequin.setSkinParts(actor.getClientOption(ClientOption.SKIN_PARTS));
            mannequin.setMainHand(actor.getMainHand());
            mannequin.setDescription(null);
            mannequin.setImmovable(true);
            mannequin.setGravity(false);
            mannequin.setInvulnerable(true);
            mannequin.setCollidable(false);
            mannequin.setSilent(true);
            // A worn hat (the punishment cauldron) is part of how the player looks
            mannequin.getEquipment().setHelmet(actor.getInventory().getHelmet());
        });
        standInFor = actor;
        actor.showEntity(plugin, standIn);
    }

    private void dismissStandIn() {
        if (standIn != null && standIn.isValid()) {
            standIn.remove();
        }
        standIn = null;
        standInFor = null;
    }

    /** {@code preferred} or the nearest turn of it from which the whole push-in sees the player at {@code at}. */
    private static double clearAngle(Location at, double preferred) {
        for (double turn : ANGLE_TRIES) {
            double angle = preferred + turn;
            if (sees(at, ShotPath.beat(at.getX(), at.getY(), at.getZ(), angle, 0.0))
                    && sees(at, ShotPath.beat(at.getX(), at.getY(), at.getZ(), angle, 1.0))) {
                return angle;
            }
        }
        return preferred;
    }

    /** No solid block between the camera at {@code pose} and the player standing at {@code at}. */
    private static boolean sees(Location at, ShotPath.Pose pose) {
        World world = at.getWorld();
        if (world == null) {
            return true;
        }
        Vector eye = new Vector(at.getX(), at.getY() + SIGHT_HEIGHT, at.getZ());
        Vector toCamera = new Vector(pose.x(), pose.y(), pose.z()).subtract(eye);
        double distance = toCamera.length();
        if (distance < 1.0e-3) {
            return true;
        }
        return world.rayTraceBlocks(eye.toLocation(world), toCamera.multiply(1.0 / distance), distance,
                FluidCollisionMode.NEVER, true) == null;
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
