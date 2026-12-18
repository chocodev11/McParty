package dev.epicc.minigame.sumo;

import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
import dev.epicc.minigame.EliminationTracker;
import dev.epicc.minigame.IntroSequence;
import dev.epicc.minigame.KillCredit;
import dev.epicc.minigame.MatchHud;
import dev.epicc.minigame.MatchListener;
import dev.epicc.minigame.MatchScope;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.MinigameContext;
import dev.epicc.minigame.MinigameResult;
import dev.epicc.minigame.MinigameSession;
import dev.epicc.minigame.Shove;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.sumo.SumoFloor.Column;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Sumo: shove everyone else off a floor over the water. Sprinting into a hit shoves harder, and after a while the
 * floor shrinks from its rim, a red ring warning two seconds before each step. Whoever falls under the floor is out;
 * the last one standing wins, and at the end of the time the survivors rank by their distance to the middle.
 */
public final class SumoMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "sumo";
    /** The ring that goes next is painted red this long before it is removed. */
    private static final int WARNING_TICKS = 40;
    private static final int BAR_TICKS = 4;

    private final SumoSettings settings;
    private final ArenaMap map;
    private final SumoLayout layout;
    private final List<Integer> coinRewards;
    private final KillCredit credit;
    private final Map<UUID, Long> shovableAt = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private SumoFloor floor;
    private World world;
    /** Block rows of the floor: its surface and its underside. */
    private int topY;
    private int bottomY;
    private double radius;
    private long tick;
    private int ticksLeft;
    /** Tick of the next shrink and how long the wait for it is, for the boss bar. */
    private long nextShrink;
    private long stepTicks;
    private boolean warned;
    private boolean shrinkAnnounced;

    public SumoMinigame(SumoSettings settings, ArenaMap map, SumoLayout layout, List<Integer> coinRewards) {
        this.settings = settings;
        this.map = map;
        this.layout = layout;
        this.coinRewards = coinRewards;
        this.credit = new KillCredit(settings.killCreditSeconds() * 20L);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Sumo";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new SumoMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        elimination = new EliminationTracker(scope.playerIds(), coinRewards);
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        world = context.arena().get().playArea().world();
        topY = (int) Math.floor(layout.center().y()) - 1;
        bottomY = topY - settings.floorDepth() + 1;
        floor = scanFloor();
        radius = SumoFloor.startRadius(layout.edgeRadius(), scope.playerIds().size(), settings.minRadius());

        scope.protectFromDamage();
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), true);
        hud.rows(elimination);
        IntroSequence.run(scope, displayName(), this::go, "minigame.sumo-started",
                MessageService.ph("seconds", settings.shrinkAfterSeconds()));
        // The part of the floor this many players do not need goes while they are frozen, so it looks intended
        remove(floor.cut(radius));
    }

    /** The floor as the columns that hold something to stand on in its rows and join the middle or a spawn. */
    private SumoFloor scanFloor() {
        MinigameArenaSpec box = map.arena();
        List<Column> seeds = Stream.concat(Stream.of(layout.center()), layout.spawns().stream())
                .map(point -> new Column((int) Math.floor(point.x()), (int) Math.floor(point.z()))).toList();
        return new SumoFloor(layout.center().x(), layout.center().z(), SumoFloor.island(seeds, column ->
                box.minX() <= column.x() && column.x() <= box.maxX() && box.minZ() <= column.z()
                        && column.z() <= box.maxZ() && hasFloor(column)));
    }

    private boolean hasFloor(Column column) {
        for (int y = topY; y >= bottomY; y--) {
            if (!world.getBlockAt(column.x(), y, column.z()).isPassable()) {
                return true;
            }
        }
        return false;
    }

    /** The map's spawns where the floor reaches them and there are enough; otherwise a ring round the middle. */
    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        List<Marker> spawns = layout.spawnsWithin(radius - 1.0);
        if (spawns.size() >= players.size()) {
            int[] picked = ArenaSpawns.spread(spawns.size(), players.size());
            for (int i = 0; i < players.size(); i++) {
                players.get(i).teleport(location(spawns.get(picked[i])));
            }
        } else {
            ArenaSpawns.ring(players, location(layout.center()), Math.max(1.0, radius - 2.0));
        }
        // Nobody breaks the floor by hand
        players.forEach(player -> player.setGameMode(GameMode.ADVENTURE));
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        stepTicks = settings.shrinkAfterSeconds() * 20L;
        nextShrink = stepTicks;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new SumoBot(layout, scope::onlinePlayers, elimination::isAlive, () -> radius,
                settings.hitImmunityTicks()));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        shrink();
        hud.clock(ticksLeft);
        if (tick % BAR_TICKS == 0) {
            showBar();
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    /** Paints the ring that goes next, then removes it; stops at the minimum radius. */
    private void shrink() {
        if (radius <= settings.minRadius()) {
            return;
        }
        double next = SumoFloor.shrunk(radius, settings.minRadius());
        if (!warned && tick >= Math.max(1L, nextShrink - WARNING_TICKS)) {
            warned = true;
            warn(next);
        }
        if (tick < nextShrink) {
            return;
        }
        radius = next;
        remove(floor.cut(radius));
        warned = false;
        stepTicks = settings.shrinkEverySeconds() * 20L;
        nextShrink += stepTicks;
    }

    private void warn(double next) {
        for (Column column : floor.beyond(next)) {
            Block top = world.getBlockAt(column.x(), topY, column.z());
            if (!top.isPassable()) {
                top.setType(Material.RED_CONCRETE, false);
            }
        }
        boolean first = !shrinkAnnounced;
        shrinkAnnounced = true;
        for (Player player : scope.onlinePlayers()) {
            if (first) {
                player.showTitle(Title.title(messages.get("minigame.sumo-shrink-title"),
                        messages.get("minigame.sumo-shrink-subtitle")));
            }
            player.playSound(player, first ? Sound.ENTITY_ENDER_DRAGON_GROWL : Sound.BLOCK_NOTE_BLOCK_BASS,
                    first ? 0.5f : 1.0f, first ? 1.6f : 0.6f);
        }
    }

    /** Clears every layer of the columns, puffing the dust of the top one. */
    private void remove(List<Column> columns) {
        for (Column column : columns) {
            BlockData surface = world.getBlockAt(column.x(), topY, column.z()).getBlockData();
            if (!surface.getMaterial().isAir()) {
                world.spawnParticle(Particle.BLOCK, column.x() + 0.5, topY + 1.0, column.z() + 0.5, 4, 0.3, 0.2, 0.3,
                        0.0, surface);
            }
            for (int y = topY; y >= bottomY; y--) {
                world.getBlockAt(column.x(), y, column.z()).setType(Material.AIR, false);
            }
        }
        if (!columns.isEmpty()) {
            world.playSound(location(layout.center()), Sound.BLOCK_GRAVEL_BREAK, 2.0f, 0.6f);
        }
    }

    /** The boss bar counts down to the next shrink and turns red while the ring is painted. */
    private void showBar() {
        if (radius <= settings.minRadius()) {
            hud.bar(messages.get("minigame.sumo-bar-min"), 1.0f, BossBar.Color.RED);
            return;
        }
        long left = nextShrink - tick;
        String seconds = Long.toString((left + 19) / 20);
        Component label = messages.get(warned ? "minigame.sumo-bar-warn" : "minigame.sumo-bar-wait", "seconds", seconds);
        float progress = Math.clamp((float) left / (warned ? WARNING_TICKS : stepTicks), 0.0f, 1.0f);
        hud.bar(label, progress, warned ? BossBar.Color.RED : BossBar.Color.YELLOW);
    }

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        UUID id = victim.getUniqueId();
        if (!elimination.isAlive(id) || tick < shovableAt.getOrDefault(id, 0L)) {
            return;
        }
        shovableAt.put(id, tick + settings.hitImmunityTicks());
        credit.hit(id, attacker.getUniqueId(), tick);
        // Damage protection cancels the hit, and with it vanilla knockback
        Shove.push(victim, attacker.getLocation(), settings.push() * (attacker.isSprinting() ? settings.sprintMultiplier() : 1.0),
                settings.lift());
        world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.0f);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.getTo().getY() >= layout.fallY() || !elimination.isAlive(player.getUniqueId())) {
            return;
        }
        scope.eliminate(player.getUniqueId());
        out(player.getUniqueId(), player.getName());
    }

    @Override
    public void onQuit(Player player) {
        if (elimination.isAlive(player.getUniqueId())) {
            out(player.getUniqueId(), player.getName());
        }
    }

    /** Takes the player out of the ranking and names whoever shoved them last, if that was recent. */
    private void out(UUID id, String name) {
        elimination.eliminate(id);
        Optional<UUID> pusher = credit.killer(id, tick).filter(scope::contains);
        if (pusher.isPresent()) {
            scope.broadcast("minigame.sumo-push", MessageService.ph("player", name),
                    MessageService.ph("killer", scope.name(pusher.get())),
                    MessageService.ph("left", elimination.aliveCount()));
        } else {
            scope.broadcast("minigame.sumo-fall", MessageService.ph("player", name),
                    MessageService.ph("left", elimination.aliveCount()));
        }
        hud.rows(elimination);
        if (elimination.aliveCount() <= 1) {
            finish();
        }
    }

    private void finish() {
        Map<UUID, Double> distance = new HashMap<>();
        for (Player player : scope.onlinePlayers()) {
            distance.put(player.getUniqueId(), layout.distanceSquared(player.getX(), player.getZ()));
        }
        scope.conclude(elimination.result(
                Comparator.comparingDouble(id -> distance.getOrDefault(id, Double.MAX_VALUE))));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }

    private Location location(Marker marker) {
        return new Location(world, marker.x(), marker.y(), marker.z(), marker.yaw(), 0.0f);
    }
}
