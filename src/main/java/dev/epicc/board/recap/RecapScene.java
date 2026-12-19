package dev.epicc.board.recap;

import dev.epicc.board.BoardSpaceLayout;
import dev.epicc.board.spotlight.ShotPath;
import dev.epicc.board.spotlight.SpotlightCamera;
import dev.epicc.config.MessageService;
import dev.epicc.hud.HudMarkup;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import net.kyori.adventure.text.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The round recap, played once everyone has hopped: the board as one pixel-art road ({@link RecapLayout}), every
 * token hopping space by space from where it began the round to where it ended it ({@link RecapBounce}), the road
 * lighting up behind it and a "+n" pill over it on landing. Each viewer looks straight down from their own camera
 * rig at their own copy of the stage, built from packet-only displays above the build limit over their head, so
 * the stage sits in a chunk their client has loaded and nothing stands between it and the camera. One art pixel is
 * one texel of every sprite and one text pixel, so the whole stage keeps one pixel grid. Every copy shares the
 * entities and their metadata; only the spawn position and the viewer's own gold token frame differ.
 */
public final class RecapScene {

    /** A token: whose it is, their face and the spaces they began and ended the round on. */
    public record Token(UUID owner, Component head, int from, int to) {
    }

    /** Height in blocks of the canvas, which the camera fits to the screen at FOV 70. */
    private static final double FRAME_HEIGHT = 12.0;
    private static final double CAMERA_DISTANCE = FRAME_HEIGHT / (2.0 * Math.tan(Math.toRadians(35.0)));
    private static final double STAGE_ABOVE_BUILD = 8.0;
    /** Backdrop and wipe size in blocks: past the edge of the widest screen at the widest FOV. */
    private static final double BACKDROP_WIDTH = 120.0;
    private static final double BACKDROP_HEIGHT = 70.0;

    private static final int WIPE = 4;
    private static final int HOLD = 6;
    private static final int STAGGER = 4;
    private static final int PILL_TICKS = 24;
    private static final int RESULT_HOLD = 30;
    private static final int STAR_BOB = 10;
    /** A token stands this many pixels above its space's centre, so its shadow falls on the lower edge of the tile. */
    private static final int TOKEN_RAISE = 2;
    /** Art pixels from a space's centre down to the centre of a token's 2 px shadow. */
    private static final int SHADOW_DROP = 6;
    /** Rows of the canvas between its top and the centre of the round pill. */
    private static final double HEADER_Y = 7.5;

    // Heights above the board plane in blocks: later layers draw over earlier ones from the camera's side
    private static final double LAYER_ROAD = 0.01;
    private static final double LAYER_LIT = 0.02;
    private static final double LAYER_TILE = 0.03;
    private static final double LAYER_STAR = 0.04;
    private static final double LAYER_SHADOW = 0.05;
    private static final double LAYER_TOKEN = 0.06;
    private static final double LAYER_HEADER = 0.2;
    private static final double LAYER_PILL = 0.21;
    private static final double LAYER_WIPE = 2.6;
    /** Pitch of each touch-down along a move: up the scale going forward, down it going back. */
    private static final float[] HOP_UP = {1.0f, 1.122f, 1.26f, 1.498f, 1.682f, 2.0f};
    private static final float[] HOP_DOWN = {1.0f, 0.841f, 0.749f, 0.63f, 0.561f, 0.5f};
    /** Each token and pill gets its own layers, so overlapping ones never fight. */
    private static final double LAYER_STEP = 0.004;

    private static final int BACK = 0xFF1A1423;
    private static final int DROP = 0xFF0D0A12;
    private static final int RIM = 0xFF09090C;
    private static final int FRAME = 0xFFFFFF;
    private static final int OWN_FRAME = 0xFCCA32;
    private static final int LIT = 0xEBECEF;
    private static final int LIT_BACK = 0xFA2E35;

    /** Blocks per text pixel of a text display at scale 1. */
    private static final float TEXT_PIXEL = 0.025f;
    /** Local centre of a one-space text display's background, which the renderer draws 5 x 10 text pixels from its corner. */
    private static final Vector3f RECT_CENTRE = new Vector3f(0.0125f, 0.125f, 0.0f);
    private static final float RECT_WIDTH = 0.125f;
    private static final float RECT_HEIGHT = 0.25f;
    /** Local centre of a player-head glyph alone in a text display, 8 x 8 text pixels. */
    private static final Vector3f HEAD_CENTRE = new Vector3f(0.025f, 0.15f, 0.0f);
    /** Local centre of a pill line: the 7 px pill sits 2 to 9 text pixels up, centred on x = 1. */
    private static final Vector3f LINE_CENTRE = new Vector3f(0.025f, 0.1375f, 0.0f);
    private static final Vector3f NO_OFFSET = new Vector3f();
    private static final float FLAT = 0.05f;
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);

    private final MessageService messages;
    private final SoundService sounds;
    private final Location origin;
    private final RecapLayout layout;
    /** Blocks per art pixel. */
    private final double pixel;
    private final Runnable done;
    private final List<Viewer> viewers = new ArrayList<>();
    private final List<Prop> props = new ArrayList<>();
    private final List<Prop> spawning = new ArrayList<>();
    private final List<Prop> moving = new ArrayList<>();
    private final List<Prop> removing = new ArrayList<>();
    private final Map<Integer, List<Runnable>> actions = new HashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    private final Set<Integer> lit = new HashSet<>();
    private int end;
    private int tick;
    private BukkitTask task;

    private record Viewer(Player player, SpotlightCamera camera, double x, double y, double z) {
    }

    /** A display; {@code only} sees it alone when set, {@code hidden} never sees it. */
    private record Prop(Display display, net.minecraft.world.entity.Entity handle, UUID only, UUID hidden) {

        boolean shownTo(UUID viewer) {
            return (only == null || only.equals(viewer)) && !viewer.equals(hidden);
        }
    }

    /** A token on the stage: its displays and where it was last put. */
    private static final class Piece {
        final Token token;
        final int from;
        final int to;
        final int start;
        final double layer;
        Prop shadow;
        Prop frame;
        Prop ownFrame;
        Prop head;
        int reached;
        boolean landed;
        double x = Double.NaN;
        double y = Double.NaN;
        double shadowWidth;

        Piece(Token token, int from, int to, int start, double layer) {
            this.token = token;
            this.from = from;
            this.to = to;
            this.start = start;
            this.layer = layer;
            this.reached = from;
        }
    }

    private RecapScene(MessageService messages, SoundService sounds, Location origin, RecapLayout layout,
                       Runnable done) {
        this.messages = messages;
        this.sounds = sounds;
        this.origin = origin;
        this.layout = layout;
        this.pixel = FRAME_HEIGHT / layout.height();
        this.done = done;
    }

    /**
     * Plays the recap for {@code viewers} (humans only) and runs {@code done} when it is over. {@code tokens} hop in
     * list order and fan out in that order where they share a space, so pass them from last place to the leader.
     * {@code star} is the Star's space, or -1.
     */
    public static RecapScene play(JavaPlugin plugin, MessageService messages, SoundService sounds,
                                  Collection<Player> viewers, BoardSpaceLayout spaces, int star, List<Token> tokens,
                                  Component header, Runnable done) {
        RecapScene scene = new RecapScene(messages, sounds, viewers.iterator().next().getLocation(),
                RecapLayout.of(spaces.size()), done);
        for (Player viewer : viewers) {
            Location at = viewer.getLocation();
            double y = viewer.getWorld().getMaxHeight() + STAGE_ABOVE_BUILD;
            scene.viewers.add(new Viewer(viewer, new SpotlightCamera(sounds), at.getBlockX() + 0.5, y, at.getBlockZ() + 0.5));
        }
        scene.build(spaces, star, tokens, header);
        scene.flush();
        for (Viewer viewer : scene.viewers) {
            viewer.camera().add(viewer.player(), new ShotPath.Pose(viewer.x(), viewer.y() + CAMERA_DISTANCE, viewer.z(),
                    180.0f, 90.0f));
        }
        scene.task = plugin.getServer().getScheduler().runTaskTimer(plugin, scene::step, 1L, 1L);
        return scene;
    }

    /** Stops the recap at once and gives everyone their own camera back; {@code done} does not run. */
    public void cancel() {
        if (task == null) {
            return;
        }
        task.cancel();
        task = null;
        tearDown();
    }

    /** Takes {@code player} out of the audience (left the party): their camera comes back, the stage goes. */
    public void release(Player player) {
        viewers.removeIf(viewer -> {
            if (!viewer.player().getUniqueId().equals(player.getUniqueId())) {
                return false;
            }
            viewer.camera().remove(player);
            if (player.isOnline()) {
                send(player, new ClientboundRemoveEntitiesPacket(ids(props)));
            }
            return true;
        });
    }

    private void build(BoardSpaceLayout spaces, int star, List<Token> tokens, Component header) {
        spawn(rect(BACK, centreX(), centreY(), 0.0, BACKDROP_WIDTH / pixel, BACKDROP_HEIGHT / pixel));
        spawn(text(header, LINE_CENTRE, centreX(), HEADER_Y, LAYER_HEADER));
        for (int i = 0; i + 1 < layout.size(); i++) {
            spawn(road(i, false, 0));
        }
        for (int i = 0; i < layout.size(); i++) {
            RecapLayout.Point at = layout.centre(i);
            String type = spaces.typeAt(i).name().toLowerCase(Locale.ROOT);
            spawn(sprite("recap_tile_" + type, at.x(), at.y(), LAYER_TILE, 16, 0.0f, -1, null, null));
        }
        int settled = stageTokens(tokens);
        end = Math.max(settled, WIPE + HOLD) + RESULT_HOLD + WIPE;
        if (star >= 0 && star < layout.size()) {
            bob(star);
        }

        double far = BACKDROP_WIDTH / pixel + layout.width();
        Prop wipe = rect(BACK, centreX(), centreY(), LAYER_WIPE, BACKDROP_WIDTH / pixel, BACKDROP_HEIGHT / pixel);
        spawn(wipe);
        at(1, () -> move(wipe, rectAt(centreX() + far, centreY(), LAYER_WIPE, BACKDROP_WIDTH / pixel,
                BACKDROP_HEIGHT / pixel), WIPE));
        at(end - WIPE - 1, () -> move(wipe, rectAt(centreX() - far, centreY(), LAYER_WIPE, BACKDROP_WIDTH / pixel,
                BACKDROP_HEIGHT / pixel), 0));
        at(end - WIPE, () -> move(wipe, rectAt(centreX(), centreY(), LAYER_WIPE, BACKDROP_WIDTH / pixel,
                BACKDROP_HEIGHT / pixel), WIPE));
    }

    /** The Star floats over its space and bobs a pixel for as long as the recap lasts. */
    private void bob(int star) {
        RecapLayout.Point at = layout.centre(star);
        Prop prop = sprite("space_star", at.x(), at.y() - 3, LAYER_STAR, 16, 0.0f, -1, null, null);
        spawn(prop);
        for (int t = STAR_BOB; t < end; t += STAR_BOB) {
            double y = at.y() - ((t / STAR_BOB) % 2 == 1 ? 4 : 3);
            at(t, () -> move(prop, flat(u(at.x()), v(y), LAYER_STAR, 0.0f, (float) (16 * pixel), (float) (16 * pixel),
                    FLAT, NO_OFFSET), STAR_BOB));
        }
    }

    /** Puts every token on its first space; returns the tick the last one lands. */
    private int stageTokens(List<Token> tokens) {
        Set<UUID> audience = new HashSet<>();
        viewers.forEach(viewer -> audience.add(viewer.player().getUniqueId()));
        int last = layout.size() - 1;
        int movers = 0;
        int settled = 0;
        for (Token token : tokens) {
            int from = Math.clamp(token.from(), 0, last);
            int to = Math.clamp(token.to(), 0, last);
            int start = from == to ? 0 : WIPE + HOLD + movers++ * STAGGER;
            Piece piece = new Piece(token, from, to, start, LAYER_TOKEN + pieces.size() * LAYER_STEP);
            boolean own = audience.contains(token.owner());
            piece.shadow = rect(DROP, 0.0, 0.0, LAYER_SHADOW, 10.0, 2.0);
            piece.frame = sprite("recap_token", 0.0, 0.0, piece.layer, 16, 0.0f, FRAME, null, own ? token.owner() : null);
            piece.ownFrame = own ? sprite("recap_token", 0.0, 0.0, piece.layer, 16, 0.0f, OWN_FRAME, token.owner(), null)
                    : null;
            piece.head = text(token.head(), HEAD_CENTRE, 0.0, 0.0, piece.layer + LAYER_STEP / 2.0);
            pieces.add(piece);
            settled = Math.max(settled, start + RecapBounce.length(to - from));
        }
        poseAll(false);
        for (Piece piece : pieces) {
            spawn(piece.shadow);
            spawn(piece.frame);
            if (piece.ownFrame != null) {
                spawn(piece.ownFrame);
            }
            spawn(piece.head);
        }
        return settled;
    }

    /** Puts every token where it is at this tick: hopping ones on their arc, standing ones fanned out per space. */
    private void poseAll(boolean animate) {
        Map<Integer, List<Piece>> standing = new HashMap<>();
        List<RecapBounce.Pose> poses = new ArrayList<>(pieces.size());
        for (Piece piece : pieces) {
            RecapBounce.Pose pose = RecapBounce.at(piece.from, piece.to, piece.start, tick);
            poses.add(pose);
            if (!pose.moving()) {
                standing.computeIfAbsent((int) pose.position(), k -> new ArrayList<>()).add(piece);
            }
        }
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            RecapBounce.Pose pose = poses.get(i);
            List<Piece> group = pose.moving() ? null : standing.get((int) pose.position());
            double fan = group == null ? 0.0 : RecapLayout.fan(group.indexOf(piece), group.size());
            RecapLayout.Point road = layout.along(pose.position());
            double x = road.x() + fan;
            double y = road.y() - TOKEN_RAISE - pose.lift() + pose.dip();
            double shadow = pose.dip() > 0 ? 12.0 : Math.max(6.0, 10.0 - pose.lift());
            if (x != piece.x || y != piece.y || shadow != piece.shadowWidth) {
                piece.x = x;
                piece.y = y;
                piece.shadowWidth = shadow;
                place(piece, road.y() + SHADOW_DROP, animate);
            }
            if (piece.from != piece.to) {
                lightBehind(piece, pose.position());
                if (!piece.landed && !pose.moving() && tick > piece.start) {
                    piece.landed = true;
                    showPill(piece);
                }
            }
        }
    }

    /** Lights each link of the road the token has crossed, white going forward, red going back; first one wins. */
    private void lightBehind(Piece piece, double position) {
        int sign = Integer.signum(piece.to - piece.from);
        int reached = (int) (sign > 0 ? Math.floor(position) : Math.ceil(position));
        while (piece.reached != reached) {
            int next = piece.reached + sign;
            int link = Math.min(piece.reached, next);
            if (lit.add(link)) {
                spawn(road(link, true, sign > 0 ? LIT : LIT_BACK));
            }
            piece.reached = next;
            float[] scale = sign > 0 ? HOP_UP : HOP_DOWN;
            sounds.play(audience(), Sfx.BOARD_RECAP_HOP,
                    scale[Math.min(Math.abs(next - piece.from), scale.length) - 1]);
        }
    }

    private List<Player> audience() {
        return viewers.stream().map(Viewer::player).toList();
    }

    private void showPill(Piece piece) {
        int spaces = piece.to - piece.from;
        sounds.play(audience(), spaces > 0 ? Sfx.BOARD_RECAP_GAIN : Sfx.BOARD_RECAP_LOSS);
        String key = spaces > 0 ? "board.recap-forward" : "board.recap-back";
        String label = messages.raw(key, spaces > 0 ? "+<spaces>" : "-<spaces>")
                .replace("<spaces>", Integer.toString(Math.abs(spaces)));
        Component pill = messages.pill(spaces > 0 ? HudMarkup.Tone.GAIN : HudMarkup.Tone.LOSS, label);
        // The pill's rim ends a pixel above the token's frame, which is 12 px tall round the token's centre
        double y = piece.y - 6 - 1 - 4.5;
        double layer = LAYER_PILL + pieces.indexOf(piece) * LAYER_STEP;
        Prop rim = rect(RIM, piece.x, y, layer, messages.width(pill) + 2.0, 9.0);
        Prop text = text(pill, LINE_CENTRE, piece.x, y, layer + LAYER_STEP / 2.0);
        spawn(rim);
        spawn(text);
        at(tick + PILL_TICKS, () -> {
            remove(rim);
            remove(text);
        });
    }

    /** Sets a token's displays to its {@code x}/{@code y} and shadow; {@code animate} glides there over one tick. */
    private void place(Piece piece, double shadowY, boolean animate) {
        float size = (float) (16 * pixel);
        Transformation frame = flat(u(piece.x), v(piece.y), piece.layer, 0.0f, size, size, FLAT, NO_OFFSET);
        set(piece.frame, frame, animate);
        if (piece.ownFrame != null) {
            set(piece.ownFrame, frame, animate);
        }
        set(piece.head, textAt(piece.x, piece.y, piece.layer + LAYER_STEP / 2.0, HEAD_CENTRE), animate);
        set(piece.shadow, rectAt(piece.x, shadowY, LAYER_SHADOW, piece.shadowWidth, 2.0), animate);
    }

    private void set(Prop prop, Transformation transformation, boolean animate) {
        if (animate) {
            move(prop, transformation, 1);
        } else {
            prop.display().setTransformation(transformation);
        }
    }

    private void move(Prop prop, Transformation transformation, int duration) {
        prop.display().setTransformation(transformation);
        prop.display().setInterpolationDuration(duration);
        prop.display().setInterpolationDelay(0);
        moving.add(prop);
    }

    /** The road from space {@code index} to the next, or its lit line tinted {@code tint}. */
    private Prop road(int index, boolean lit, int tint) {
        RecapLayout.Point a = layout.centre(index);
        RecapLayout.Point b = layout.centre(index + 1);
        double layer = lit ? LAYER_LIT : LAYER_ROAD;
        int colour = lit ? tint : -1;
        if (layout.turn(index)) {
            boolean right = layout.turnsRight(index);
            String model = lit ? "recap_turn_lit" : "recap_turn";
            return sprite(model, a.x() + (right ? 8 : -8), Math.min(a.y(), b.y()) + RecapLayout.ROW_PITCH / 2.0,
                    layer, 32, right ? 0.0f : 180.0f, colour, null, null);
        }
        RecapLayout.Point left = a.x() < b.x() ? a : b;
        int step = layout.step(index);
        String suffix = step < 0 ? "_up" : step > 0 ? "_down" : "";
        return sprite((lit ? "recap_road_lit" : "recap_road") + suffix, left.x() + RecapLayout.PITCH / 2.0, left.y(),
                layer, RecapLayout.PITCH, 0.0f, colour, null, null);
    }

    private void step() {
        tick++;
        List<Runnable> due = actions.remove(tick);
        if (due != null) {
            due.forEach(Runnable::run);
        }
        poseAll(true);
        flush();
        if (tick >= end) {
            task.cancel();
            task = null;
            tearDown();
            done.run();
        }
    }

    private void at(int at, Runnable action) {
        actions.computeIfAbsent(at, k -> new ArrayList<>()).add(action);
    }

    private void spawn(Prop prop) {
        props.add(prop);
        spawning.add(prop);
    }

    private void remove(Prop prop) {
        props.remove(prop);
        removing.add(prop);
    }

    /** Sends this tick's spawns, changes and removals to every viewer as one bundle, so a frame never arrives half drawn. */
    private void flush() {
        if (spawning.isEmpty() && moving.isEmpty() && removing.isEmpty()) {
            return;
        }
        List<List<SynchedEntityData.DataValue<?>>> spawnData = new ArrayList<>(spawning.size());
        for (Prop prop : spawning) {
            spawnData.add(prop.handle().getEntityData().getNonDefaultValues());
            prop.handle().getEntityData().packDirty();
        }
        List<Prop> changed = new ArrayList<>();
        List<ClientboundSetEntityDataPacket> changes = new ArrayList<>();
        for (Prop prop : moving) {
            List<SynchedEntityData.DataValue<?>> dirty = prop.handle().getEntityData().packDirty();
            if (dirty != null) {
                changed.add(prop);
                changes.add(new ClientboundSetEntityDataPacket(prop.handle().getId(), dirty));
            }
        }
        for (Viewer viewer : viewers) {
            if (!viewer.player().isOnline()) {
                continue;
            }
            UUID id = viewer.player().getUniqueId();
            List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
            for (int i = 0; i < spawning.size(); i++) {
                Prop prop = spawning.get(i);
                if (!prop.shownTo(id)) {
                    continue;
                }
                net.minecraft.world.entity.Entity handle = prop.handle();
                packets.add(new ClientboundAddEntityPacket(handle.getId(), handle.getUUID(), viewer.x(), viewer.y(),
                        viewer.z(), 0.0f, 0.0f, handle.getType(), 0, Vec3.ZERO, 0.0));
                List<SynchedEntityData.DataValue<?>> data = spawnData.get(i);
                if (data != null) {
                    packets.add(new ClientboundSetEntityDataPacket(handle.getId(), data));
                }
            }
            for (int i = 0; i < changed.size(); i++) {
                if (changed.get(i).shownTo(id)) {
                    packets.add(changes.get(i));
                }
            }
            if (!removing.isEmpty()) {
                packets.add(new ClientboundRemoveEntitiesPacket(ids(removing)));
            }
            if (!packets.isEmpty()) {
                send(viewer.player(), new ClientboundBundlePacket(packets));
            }
        }
        spawning.clear();
        moving.clear();
        removing.clear();
    }

    private void tearDown() {
        int[] ids = ids(props);
        for (Viewer viewer : viewers) {
            viewer.camera().remove(viewer.player());
            if (viewer.player().isOnline()) {
                send(viewer.player(), new ClientboundRemoveEntitiesPacket(ids));
            }
        }
        viewers.clear();
        props.clear();
        actions.clear();
    }

    private static int[] ids(List<Prop> props) {
        return props.stream().mapToInt(prop -> prop.handle().getId()).toArray();
    }

    private static void send(Player player, Packet<?> packet) {
        ((CraftPlayer) player).getHandle().connection.send(packet);
    }

    private double centreX() {
        return layout.width() / 2.0;
    }

    private double centreY() {
        return layout.height() / 2.0;
    }

    /** Stage u (blocks, right) of canvas column {@code x}. */
    private double u(double x) {
        return (x - centreX()) * pixel;
    }

    /** Stage v (blocks, up) of canvas row {@code y}. */
    private double v(double y) {
        return (centreY() - y) * pixel;
    }

    /** A flat {@code width} x {@code height} art-pixel rectangle of {@code argb} centred on (x, y). */
    private Prop rect(int argb, double x, double y, double layer, double width, double height) {
        TextDisplay display = newDisplay(TextDisplay.class);
        display.text(Component.text(" "));
        display.setBackgroundColor(Color.fromARGB(argb));
        display.setTransformation(rectAt(x, y, layer, width, height));
        return prop(display, null, null);
    }

    private Transformation rectAt(double x, double y, double layer, double width, double height) {
        return flat(u(x), v(y), layer, 0.0f, (float) (width * pixel / RECT_WIDTH), (float) (height * pixel / RECT_HEIGHT),
                1.0f, RECT_CENTRE);
    }

    /** Text at one text pixel per art pixel, its local {@code centre} on (x, y). */
    private Prop text(Component text, Vector3f centre, double x, double y, double layer) {
        TextDisplay display = newDisplay(TextDisplay.class);
        display.text(text);
        display.setBackgroundColor(Color.fromARGB(0));
        display.setTransformation(textAt(x, y, layer, centre));
        return prop(display, null, null);
    }

    private Transformation textAt(double x, double y, double layer, Vector3f centre) {
        float scale = (float) (pixel / TEXT_PIXEL);
        return flat(u(x), v(y), layer, 0.0f, scale, scale, 1.0f, centre);
    }

    /**
     * Item sprite {@code mcparty:model}, a {@code px}-texel texture at one texel per art pixel, centred on (x, y) and
     * turned {@code roll} degrees; {@code tint} (RGB) colours a tinted model, -1 leaves it.
     */
    private Prop sprite(String model, double x, double y, double layer, int px, float roll, int tint, UUID only,
                        UUID hidden) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("mcparty", model));
            if (tint >= 0) {
                CustomModelDataComponent data = meta.getCustomModelDataComponent();
                data.setColors(List.of(Color.fromRGB(tint)));
                meta.setCustomModelDataComponent(data);
            }
        });
        ItemDisplay display = newDisplay(ItemDisplay.class);
        display.setItemStack(stack);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        float size = (float) (px * pixel);
        display.setTransformation(flat(u(x), v(y), layer, roll, size, size, FLAT, NO_OFFSET));
        return prop(display, only, hidden);
    }

    private <T extends Display> T newDisplay(Class<T> type) {
        T display = origin.getWorld().createEntity(origin, type);
        display.setBrightness(FULL_BRIGHT);
        display.setBillboard(Display.Billboard.FIXED);
        if (display instanceof TextDisplay text) {
            text.setDefaultBackground(false);
            text.setShadowed(false);
            text.setSeeThrough(false);
            text.setLineWidth(4096);
        }
        return display;
    }

    private static Prop prop(Display display, UUID only, UUID hidden) {
        return new Prop(display, ((CraftEntity) display).getHandle(), only, hidden);
    }

    /**
     * The transformation that lays a display flat on the stage, facing the camera above it with its top toward
     * +v, and puts its local {@code centre} at (u, v), {@code height} above the board plane, turned {@code roll}
     * degrees counter-clockwise and scaled. The stage maps u to +X and v to -Z.
     */
    static Transformation flat(double u, double v, double height, float roll, float scaleU, float scaleV, float depth,
                               Vector3f centre) {
        Quaternionf rotation = new Quaternionf().rotationX((float) (-Math.PI / 2.0)).rotateZ((float) Math.toRadians(roll));
        Vector3f scale = new Vector3f(scaleU, scaleV, depth);
        Vector3f offset = new Vector3f(centre).mul(scale).rotate(rotation);
        Vector3f translation = new Vector3f((float) u, (float) height, (float) -v).sub(offset);
        return new Transformation(translation, rotation, scale, new Quaternionf());
    }
}
