package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.greybox.Marker;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Elytra ring race: every ring in order, the last one is the finish. A ring pushes whoever flies through it, harder
 * through its middle; missing one or crashing means flying on from the ring before. Every match draws the rings anew
 * ({@link ElytraGate}).
 */
public final class ElytraMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "elytra_race";
    private static final double RING_HITBOX_PADDING = 0.4;
    private static final double MOVEMENT_ORDER_EPSILON = 1.0e-6;
    private static final float RING_MODEL_OPENING_RADIUS = 18.0f / 16.0f;
    private static final NamespacedKey RING_ITEM_MODEL = new NamespacedKey("mcparty", "elytra_ring");
    private static final int RESET_COOLDOWN_TICKS = 40;
    private static final int STUCK_TICKS = 20;
    /** How long after a launch a player may still count as standing on the ground: their client reports the take-off. */
    private static final int TAKE_OFF_TICKS = 20;
    /** Further than a full-speed dive covers in one tick. */
    private static final double EDGE_MARGIN = 5.0;
    private static final double MAX_SPEED = 2.4;
    /** A relaunch starts this far before the ring, at this speed, so the next ring is in view and in reach. */
    private static final double RELAUNCH_DISTANCE = 3.0;
    private static final double RELAUNCH_SPEED = 1.2;
    /** A gliding player's feet are this far below their eyes, which is what has to pass the rings. */
    private static final double GLIDE_EYE_HEIGHT = 0.4;
    /** A swaying ring is drawn in moves of this many ticks; racers see it that much later. */
    private static final int SWAY_STEP_TICKS = 2;

    private final ElytraCourse course;
    private final ElytraSettings settings;
    private final List<Integer> coinRewards;

    private final Map<UUID, Location> launchSpots = new HashMap<>();
    private final Map<UUID, Long> launchedAt = new HashMap<>();
    private final Map<UUID, Integer> bonusCoins = new HashMap<>();
    private final Map<UUID, Location> lastPosition = new HashMap<>();
    private final Map<UUID, Integer> stuckTicks = new HashMap<>();
    private final Map<Integer, ItemDisplay> ringDisplays = new HashMap<>();

    private MessageService messages;
    private Plugin plugin;
    private MatchScope scope;
    private MatchHud hud;
    private RaceKit kit;
    private RaceTracker race;
    private SlotBoundary boundary;
    private List<ElytraGate> gates;
    private TrackProgress track;
    private long tick;
    private int ticksLeft;

    public ElytraMinigame(ElytraCourse course, ElytraSettings settings, List<Integer> coinRewards) {
        this.course = course;
        this.settings = settings;
        this.coinRewards = coinRewards;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Elytra Race";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(course.arenaSpec());
    }

    @Override
    public MinigameSession createSession() {
        return new ElytraMinigame(course, settings, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        plugin = context.plugin();
        scope = MatchScope.open(context, this, done);
        race = new RaceTracker(scope.playerIds());
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        boundary = context.arena().get().playArea().boundary();
        gates = ElytraGate.draw(course.rings(), new Random());
        track = new TrackProgress(gates.stream()
                .map(gate -> Marker.at("ring", gate.home().x(), gate.home().y(), gate.home().z())).toList());

        scope.protectFromDamage();
        scope.lockInventory();
        kit = new RaceKit(scope, context, RESET_COOLDOWN_TICKS);
        placePlayers();
        scope.fadePlayers();
        spawnRingDisplays(boundary.world());
        hud = MatchHud.attach(scope, displayName(), false);
        updateStandings();
        // Without an intro this is still the tick of the arena teleport, too early for a launch
        IntroSequence.run(scope, displayName(), () -> scope.later(2L, this::go), "minigame.elytra-rules",
                MessageService.ph("rings", Integer.toString(gates.size())));
    }

    /** In a line across the spawn. It can be a launch point in mid-air, so everyone hovers through the intro. */
    private void placePlayers() {
        MinigameArenaSpec arena = course.arenaSpec();
        Location spawn = new Location(boundary.world(), arena.spawnX(), arena.spawnY(), arena.spawnZ(),
                arena.spawnYaw(), arena.spawnPitch());
        double yaw = Math.toRadians(arena.spawnYaw());
        Vector side = new Vector(-Math.cos(yaw), 0.0, -Math.sin(yaw));
        ItemStack elytra = new ItemStack(Material.ELYTRA);
        elytra.editMeta(meta -> meta.setUnbreakable(true));
        List<Player> players = scope.onlinePlayers();
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Location spot = spawn.clone().add(side.clone().multiply((i - (players.size() - 1) / 2.0) * 1.5));
            launchSpots.put(player.getUniqueId(), spot);
            player.teleport(spot);
            player.setAllowFlight(true);
            player.setFlying(true);
            player.getInventory().setChestplate(elytra);
            kit.giveReset(player, 0);
            kit.giveToggle(player);
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private void go() {
        ticksLeft = settings.timeoutSeconds() * 20;
        for (Player player : scope.onlinePlayers()) {
            player.setFlying(false);
            player.setAllowFlight(false);
            launch(player);
        }
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new ElytraBot(gates, race::step, () -> tick));
    }

    /** Off the launch line, or from just before the last ring passed, towards the next one. */
    private void launch(Player player) {
        UUID id = player.getUniqueId();
        int passed = race.step(id);
        Vector velocity;
        if (passed == 0) {
            Location spot = launchSpots.get(id);
            player.teleport(spot);
            velocity = spot.getDirection().setY(0.0).normalize().multiply(0.65).setY(0.75);
        } else {
            ElytraRing last = gates.get(passed - 1).at(tick);
            ElytraRing next = gates.get(passed).at(tick);
            Vector ahead = new Vector(next.x() - last.x(), next.y() - last.y(), next.z() - last.z()).normalize();
            Location at = new Location(boundary.world(), last.x(), last.y() - GLIDE_EYE_HEIGHT, last.z())
                    .subtract(ahead.clone().multiply(RELAUNCH_DISTANCE)).setDirection(ahead);
            player.teleport(at);
            velocity = ahead.multiply(RELAUNCH_SPEED);
        }
        player.setGliding(true);
        player.setVelocity(velocity);
        player.playSound(player, Sound.ENTITY_BREEZE_WIND_BURST, 0.7f, 1.2f);
        launchedAt.put(id, tick);
        lastPosition.remove(id);
        stuckTicks.remove(id);
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        for (Player player : scope.onlinePlayers()) {
            if (race.isRacing(player.getUniqueId())) {
                watch(player);
            }
        }
        if (tick % SWAY_STEP_TICKS == 0) {
            ringDisplays.forEach((index, display) -> {
                if (gates.get(index).swaying()) {
                    ElytraRing ring = gates.get(index).at(tick);
                    display.teleport(new Location(boundary.world(), ring.x(), ring.y(), ring.z()));
                }
            });
        }
        if (tick % 10 == 0) {
            updateStandings();
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    private void watch(Player player) {
        UUID id = player.getUniqueId();
        if (!player.isGliding() && tick - launchedAt.get(id) <= TAKE_OFF_TICKS) {
            // The server ends every glide on the ground, so keep it up until the launch carries them off
            player.setGliding(true);
            return;
        }
        Location at = player.getLocation();
        if (!player.isGliding() || !boundary.isInside(at) || at.getY() <= boundary.minY() || stuckOnEdge(id, at)) {
            retry(player, "minigame.elytra-crash");
        }
    }

    /**
     * BoundaryListener pins anyone who tries to leave the arena box, so a glider never crosses it:
     * they hang on its edge, still gliding. Not moving next to the edge means exactly that; the
     * margin keeps a lag spike in open air from counting.
     */
    private boolean stuckOnEdge(UUID id, Location now) {
        Location last = lastPosition.put(id, now);
        if (last == null || last.distanceSquared(now) > 1.0e-4 || !nearEdge(now)) {
            stuckTicks.remove(id);
            return false;
        }
        return stuckTicks.merge(id, 1, Integer::sum) >= STUCK_TICKS;
    }

    private boolean nearEdge(Location at) {
        return at.getX() - boundary.minX() < EDGE_MARGIN || boundary.maxX() + 1 - at.getX() < EDGE_MARGIN
                || at.getY() - boundary.minY() < EDGE_MARGIN || boundary.maxY() + 1 - at.getY() < EDGE_MARGIN
                || at.getZ() - boundary.minZ() < EDGE_MARGIN || boundary.maxZ() + 1 - at.getZ() < EDGE_MARGIN;
    }

    private void retry(Player player, String messageKey) {
        race.reset(player.getUniqueId());
        launch(player);
        player.sendActionBar(messages.get(messageKey));
        player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.8f);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!race.isRacing(id) || !player.isGliding()) {
            return;
        }
        Location from = event.getFrom().clone().add(0.0, player.getEyeHeight(), 0.0);
        Location to = event.getTo().clone().add(0.0, player.getEyeHeight(), 0.0);
        double previousCrossing = -1.0;
        while (race.isRacing(id)) {
            ElytraRing ring = gates.get(race.step(id)).at(tick - SWAY_STEP_TICKS);
            Optional<ElytraRing.Collision> crossing = ring.collision(from, to, RING_HITBOX_PADDING);
            if (crossing.isEmpty()) {
                // through the plane of the ring, but not through its opening
                if (ring.collision(from, to, Double.MAX_VALUE).isPresent()) {
                    retry(player, "minigame.elytra-missed");
                }
                return;
            }
            if (crossing.get().segmentProgress() + MOVEMENT_ORDER_EPSILON < previousCrossing) {
                return;
            }
            previousCrossing = crossing.get().segmentProgress();
            pass(player, ring.centerHit(crossing.get().point()), to.toVector().subtract(from.toVector()));
        }
    }

    /** {@code speed} is the flight in this move: the server does not know the velocity of a client. */
    private void pass(Player player, boolean center, Vector speed) {
        UUID id = player.getUniqueId();
        int passed = race.step(id) + 1;
        ItemDisplay display = ringDisplays.get(passed - 1);
        if (display != null) {
            // the nearest ring in sight is always the next one
            player.hideEntity(plugin, display);
        }
        if (center) {
            bonusCoins.merge(id, settings.centerBonusCoins(), Integer::sum);
            player.sendActionBar(messages.get("minigame.elytra-perfect", "coins",
                    Integer.toString(settings.centerBonusCoins())));
        }
        if (passed == gates.size()) {
            cross(player);
            return;
        }
        race.step(id, passed, tick);
        Vector velocity = speed.add(player.getLocation().getDirection()
                .multiply(center ? settings.centerPush() : settings.ringPush()));
        if (velocity.length() > MAX_SPEED) {
            velocity.normalize().multiply(MAX_SPEED);
        }
        player.setVelocity(velocity);
        player.spawnParticle(Particle.FIREWORK, player.getLocation(), center ? 25 : 10, 0.4, 0.4, 0.4, 0.1);
        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, center ? 2.0f : 1.4f);
        player.playSound(player, Sound.ENTITY_BREEZE_WIND_BURST, 0.5f, center ? 1.5f : 1.2f);
    }

    private void cross(Player player) {
        int place = race.finish(player.getUniqueId(), tick);
        kit.celebrate(player, place, tick);
        ringDisplays.values().forEach(display -> player.showEntity(plugin, display));
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        } else if (place == 1) {
            ticksLeft = Math.min(ticksLeft, settings.finishGraceSeconds() * 20);
            scope.broadcast("minigame.race-grace", MessageService.ph("seconds", Math.ceilDiv(ticksLeft, 20)));
        }
    }

    private void updateStandings() {
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (race.isRacing(id)) {
                Location at = player.getLocation();
                race.remaining(id, track.remaining(race.step(id), at.getX(), at.getY(), at.getZ()));
            }
        }
        hud.rows(race.ranked(), id -> race.hasFinished(id) ? RaceTracker.time(race.finishTick(id))
                : Math.round(race.remaining(id)) + "m", race::hasLeft);
    }

    private void spawnRingDisplays(World world) {
        for (int i = 0; i < gates.size(); i++) {
            int index = i;
            ElytraRing ring = gates.get(i).at(0);
            scope.keepLoaded(new Location(world, ring.x(), ring.y(), ring.z()),
                    () -> ringDisplays.put(index, spawnRingDisplay(world, ring)));
        }
    }

    private ItemDisplay spawnRingDisplay(World world, ElytraRing ring) {
        Vector normal = ring.normalVector();
        // Yaw, then pitch, keeps the ring upright; the shortest turn rolls it over on a course heading -Z.
        Quaternionf rotation = new Quaternionf()
                .rotationY((float) Math.atan2(normal.getX(), normal.getZ()))
                .rotateX((float) -Math.atan2(normal.getY(), Math.hypot(normal.getX(), normal.getZ())));
        // The visible opening covers the padded hitbox, so a pass never looks like a miss.
        double visibleRadius = ring.radius() + RING_HITBOX_PADDING;
        float scale = (float) (visibleRadius / RING_MODEL_OPENING_RADIUS);
        float displaySize = (float) Math.max(1.0, visibleRadius * 3.0);
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> meta.setItemModel(RING_ITEM_MODEL));
        return scope.track(world.spawn(new Location(world, ring.x(), ring.y(), ring.z()), ItemDisplay.class, entity -> {
            entity.setItemStack(item);
            entity.setBillboard(Display.Billboard.FIXED);
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            entity.setDisplayWidth(displaySize);
            entity.setDisplayHeight(displaySize);
            entity.setTransformation(new Transformation(
                    new Vector3f(), rotation, new Vector3f(scale, scale, scale), new Quaternionf()));
            entity.setBrightness(new Display.Brightness(15, 15)); // readable in the tunnel
            entity.setTeleportDuration(SWAY_STEP_TICKS);
            entity.setPersistent(false);
            entity.setViewRange(128f);
        }));
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        kit.onInteract(event, player -> {
            if (race.isRacing(player.getUniqueId())) {
                retry(player, "minigame.elytra-retry");
            }
        });
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        race.leave(player.getUniqueId());
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        }
    }

    private void finish() {
        // Anyone still gliding would be pulled back on every move once the end screen freezes them
        for (UUID id : scope.playerIds()) {
            if (race.isRacing(id)) {
                scope.spectate(id);
            }
        }
        scope.conclude(RankedResult.of(race.ranked(), coinRewards, bonusCoins, settings.bonusCoinCap())
                .withRecords(RecordKind.TIME, race.finishTimes()));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }
}
