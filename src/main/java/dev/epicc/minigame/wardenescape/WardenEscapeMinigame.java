package dev.epicc.minigame.wardenescape;

import dev.epicc.bot.BotCourse;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CoinPickups;
import dev.epicc.minigame.EliminationTracker;
import dev.epicc.minigame.IntroSequence;
import dev.epicc.minigame.MatchHud;
import dev.epicc.minigame.MatchListener;
import dev.epicc.minigame.MatchScope;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.MinigameContext;
import dev.epicc.minigame.MinigameResult;
import dev.epicc.minigame.MinigameSession;
import dev.epicc.minigame.RaceKit;
import dev.epicc.minigame.RaceTracker;
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.RecordKind;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.party.PartyPlayArea;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Warden Escape: an endless run down a straight ruined road with a giant Warden on everyone's heels. It speeds up
 * until it outruns a sprint and rips the road out behind the runners; whoever it reaches, or who falls, is out. The
 * last one running wins, the others rank by how long they lasted.
 */
public final class WardenEscapeMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "warden_escape";
    private static final NamespacedKey BOOST_MODEL = new NamespacedKey("mcparty", "speed_boost");
    private static final int BOOST_SLOT = 0;
    private static final int FIRECRACKER_SLOT = 1;
    private static final NamespacedKey FIRECRACKER_MODEL = new NamespacedKey("mcparty", "firecracker");
    /** The Warden climbs for about seven seconds, most of them during the intro, and roars before it sets off. */
    private static final int ROAR_TICKS = 50;
    /** Closer than this along the course is caught. */
    private static final double REACH = 2.5;
    /** The threat bar is empty from this far away on. */
    private static final double SAFE_LEAD = 40.0;
    private static final double CLOSE_LEAD = 12.0;
    private static final int SHRIEKER_COOLDOWN_TICKS = 90;
    private static final int SHRIEKER_DARKNESS_TICKS = 50;

    private final WardenSettings settings;
    private final ArenaMap map;
    private final WardenLayout layout;
    private final List<Integer> coinRewards;

    private final Map<UUID, Double> progress = new HashMap<>();
    private final Map<UUID, Long> lasted = new HashMap<>();
    private final Map<UUID, Integer> shards = new HashMap<>();
    private final Map<Marker, Long> shriekerReadyAt = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker runners;
    private RaceKit kit;
    private WardenChase chase;
    private World world;
    private long tick;
    private long surgeUntil;
    private long stunnedUntil;

    public WardenEscapeMinigame(WardenSettings settings, ArenaMap map, WardenLayout layout,
                                List<Integer> coinRewards) {
        this.settings = settings;
        this.map = map;
        this.layout = layout;
        this.coinRewards = coinRewards;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Warden Escape";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new WardenEscapeMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        runners = new EliminationTracker(scope.playerIds(), coinRewards);
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        PartyPlayArea area = context.arena().get().playArea();
        world = area.world();

        scope.protectFromDamage();
        scope.lockInventory();
        world.setTime(18000L);
        kit = new RaceKit(scope, context, 0);
        placePlayers();
        scope.fadePlayers();
        CoinPickups.spawn(scope, context.plugin(), world, layout.coins(), new ItemStack(Material.ECHO_SHARD), this::collectShard);
        chase = new WardenChase(scope, world, layout.line(), area.boundary().minY());
        hud = MatchHud.attach(scope, displayName(), false);
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.warden-run-rules");
    }

    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        ItemStack boost = new ItemStack(Material.FEATHER);
        boost.editMeta(meta -> {
            meta.itemName(messages.get("minigame.warden-item-boost"));
            meta.setItemModel(BOOST_MODEL);
        });
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Marker spawn = layout.spawns().get(i % layout.spawns().size());
            player.teleport(new Location(world, spawn.x(), spawn.y(), spawn.z(), spawn.yaw(), 0.0f));
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().setItem(BOOST_SLOT, boost);
            if (settings.firecrackers() > 0) {
                player.getInventory().setItem(FIRECRACKER_SLOT, firecrackers());
            }
            kit.giveToggle(player);
            player.getInventory().setHeldItemSlot(BOOST_SLOT);
        }
    }

    private void go() {
        chase.roar();
        scope.repeating(1L, 1L, this::tick);
        List<Vector> course = layout.line().points().stream()
                .map(point -> new Vector(point.x(), point.y(), point.z())).toList();
        scope.drive(() -> new BotCourse(course, id -> layout.line().next(progress.getOrDefault(id, 0.0) + 1.0), true));
    }

    private void tick() {
        tick++;
        hud.clock((int) (settings.timeoutSeconds() * 20L - tick));
        if (tick == ROAR_TICKS) {
            chase.setOff();
        }
        if (tick > settings.headStartTicks() && tick >= stunnedUntil) {
            chase.advance(settings.step(tick - settings.headStartTicks(), lead(), tick < surgeUntil));
        }
        for (Player player : scope.onlinePlayers()) {
            if (runners.isAlive(player.getUniqueId())) {
                follow(player);
            }
        }
        if (tick % 10 == 0) {
            updateStandings();
        }
        if (decided() || tick >= settings.timeoutSeconds() * 20L) {
            finish();
        }
    }

    /** How far the last runner is ahead of the Warden. */
    private double lead() {
        double lead = Double.MAX_VALUE;
        for (Map.Entry<UUID, Double> runner : progress.entrySet()) {
            if (runners.isAlive(runner.getKey())) {
                lead = Math.min(lead, runner.getValue() - chase.distance());
            }
        }
        return lead;
    }

    private void follow(Player player) {
        UUID id = player.getUniqueId();
        Location at = player.getLocation();
        double reached = layout.line().progress(at.getX(), at.getY(), at.getZ());
        progress.put(id, reached);
        double ahead = reached - chase.distance();
        if (tick > settings.headStartTicks() && ahead < REACH) {
            chase.strike(at);
            out(player, "minigame.warden-out-caught");
            return;
        }
        if (tick % 4 == 0) {
            hud.bar(player, messages.get("minigame.warden-bar", "distance", Long.toString(Math.round(ahead))),
                    (float) Math.clamp(1.0 - ahead / SAFE_LEAD, 0.0, 1.0),
                    ahead < CLOSE_LEAD ? BossBar.Color.RED : BossBar.Color.BLUE);
        }
        // The heartbeat doubles its pace when the Warden is right behind
        if (ahead < SAFE_LEAD && tick % (ahead < CLOSE_LEAD ? 8 : 16) == 0) {
            player.playSound(player, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, ahead < CLOSE_LEAD ? 1.3f : 1.0f);
        }
    }

    /** Runners ahead first, then everyone who is out, the longest lasting first. */
    private List<UUID> ranked() {
        return runners.ranked(Comparator.comparingDouble((UUID id) -> progress.getOrDefault(id, 0.0)).reversed());
    }

    private void updateStandings() {
        hud.rows(ranked(), id -> lasted.containsKey(id) ? RaceTracker.time(lasted.get(id))
                : Math.round(progress.getOrDefault(id, 0.0)) + "m", id -> !runners.isAlive(id));
    }

    /** With rivals, the last one running has won; alone, the run goes on until it ends. */
    private boolean decided() {
        return runners.aliveCount() == 0 || runners.aliveCount() == 1 && scope.playerIds().size() > 1;
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!runners.isAlive(player.getUniqueId())) {
            return;
        }
        Location to = event.getTo();
        if (to.getY() < layout.fallY()) {
            out(player, "minigame.warden-out-fell");
            return;
        }
        for (Marker shrieker : layout.shriekers()) {
            if (Math.abs(to.getX() - shrieker.x()) < 0.8 && Math.abs(to.getZ() - shrieker.z()) < 0.8
                    && Math.abs(to.getY() - shrieker.y()) < 1.0) {
                shriek(player, shrieker);
            }
        }
    }

    /** Stepping on a shrieker calls the Warden: it surges, and the runner sees little for a moment. */
    private void shriek(Player player, Marker shrieker) {
        if (tick < shriekerReadyAt.getOrDefault(shrieker, 0L)) {
            return;
        }
        shriekerReadyAt.put(shrieker, tick + SHRIEKER_COOLDOWN_TICKS);
        surgeUntil = tick + settings.surgeTicks();
        Location at = new Location(world, shrieker.x(), shrieker.y() + 0.5, shrieker.z());
        world.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 2.0f, 1.0f);
        world.spawnParticle(Particle.SCULK_SOUL, at, 10, 0.3, 0.5, 0.3, 0.05);
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, SHRIEKER_DARKNESS_TICKS, 0,
                false, false, false));
        for (Player other : scope.onlinePlayers()) {
            other.sendActionBar(messages.get("minigame.warden-surge", "player", player.getName()));
        }
    }

    private ItemStack firecrackers() {
        ItemStack item = new ItemStack(Material.SNOWBALL, settings.firecrackers());
        item.editMeta(meta -> {
            meta.itemName(messages.get("minigame.warden-item-firecracker"));
            meta.setItemModel(FIRECRACKER_MODEL);
        });
        return item;
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball firecracker)) {
            return;
        }
        Location at = firecracker.getLocation();
        world.spawnParticle(Particle.FIREWORK, at, 20, 0.3, 0.3, 0.3, 0.15);
        world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.5f, 1.4f);
        if (tick <= settings.headStartTicks() || !chase.near(at, settings.stunRadius())) {
            return;
        }
        stunnedUntil = tick + settings.stunTicks();
        chase.flinch();
        for (Player player : scope.onlinePlayers()) {
            player.sendActionBar(messages.get("minigame.warden-stunned", "player", shooter.getName()));
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getMaterial() != Material.FEATHER) {
            kit.onInteract(event, runner -> {
            });
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()
                || !runners.isAlive(player.getUniqueId())) {
            return;
        }
        if (player.hasCooldown(Material.FEATHER)) {
            player.sendActionBar(messages.get("minigame.warden-boost-wait"));
            return;
        }
        player.setCooldown(Material.FEATHER, settings.boostCooldownTicks());
        Vector push = player.getLocation().getDirection().setY(0.0);
        if (push.lengthSquared() > 1.0E-4) {
            player.setVelocity(push.normalize().multiply(settings.boostPush()).setY(0.3));
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, settings.boostTicks(), 1, false, false, false));
        world.spawnParticle(Particle.CLOUD, player.getLocation(), 12, 0.2, 0.1, 0.2, 0.05);
        world.playSound(player.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.8f, 1.3f);
    }

    private void collectShard(Player player) {
        UUID id = player.getUniqueId();
        if (runners.isAlive(id) && shards.merge(id, 1, Integer::sum) <= settings.shardCap()) {
            player.sendActionBar(messages.get("minigame.warden-shard", "coins", Integer.toString(settings.shardCoins())));
        }
    }

    private void out(Player player, String messageKey) {
        UUID id = player.getUniqueId();
        runners.eliminate(id);
        lasted.put(id, tick);
        hud.clearBar(player);
        scope.eliminate(id);
        scope.broadcast(messageKey, MessageService.ph("player", player.getName()));
        updateStandings();
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        if (runners.eliminate(id)) {
            lasted.put(id, tick);
        }
        updateStandings();
        if (decided()) {
            finish();
        }
    }

    private void finish() {
        Map<UUID, Integer> bonus = new HashMap<>();
        shards.forEach((id, count) -> bonus.put(id, Math.min(count, settings.shardCap()) * settings.shardCoins()));
        Map<UUID, Long> records = new HashMap<>();
        progress.forEach((id, metres) -> {
            if (metres >= 1.0) {
                records.put(id, Math.round(metres));
            }
        });
        scope.conclude(RankedResult.of(ranked(), coinRewards, bonus, settings.shardCap() * settings.shardCoins())
                .withRecords(RecordKind.DISTANCE, records));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }
}
