package dev.epicc.minigame.wardenescape;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import dev.epicc.bot.BotCourse;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.CoinPickups;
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
import dev.epicc.minigame.TrackProgress;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.wardenescape.NoiseMeter.Pace;
import io.papermc.paper.event.entity.WardenAngerChangeEvent;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Warden;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Warden Escape: sneak through the ancient city to its gate. Everything loud fills a player's noise meter, and the
 * meter is what the Wardens come for; a hit is the end of the run. Snowballs lure them away.
 */
public final class WardenEscapeMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "warden_escape";
    /** A bot sneaks while its noise meter is at or above this. */
    private static final double BOT_QUIET_LEVEL = 25.0;
    private static final NamespacedKey LURE_MODEL = new NamespacedKey("mcparty", "noise_maker");
    private static final int SHRIEKER_COOLDOWN_TICKS = 90;
    private static final int SHRIEKER_DARKNESS_TICKS = 80;
    private static final int FALL_HOLD_TICKS = 20;
    private static final double HEARTBEAT_ABOVE = 60.0;
    private static final int METER_CELLS = 10;

    private final WardenSettings settings;
    private final ArenaMap map;
    private final WardenLayout layout;
    private final List<Integer> coinRewards;
    private final TrackProgress progress;

    private final Map<UUID, Marker> starts = new HashMap<>();
    private final Map<UUID, NoiseMeter> noise = new HashMap<>();
    private final Map<UUID, Location> sampled = new HashMap<>();
    private final Map<UUID, Integer> shards = new HashMap<>();
    private final Map<UUID, Integer> silent = new HashMap<>();
    private final Map<Marker, Long> shriekerReadyAt = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private RaceTracker race;
    private RaceKit kit;
    private WardenDirector director;
    private World world;
    private long tick;
    private int ticksLeft;

    public WardenEscapeMinigame(WardenSettings settings, ArenaMap map, WardenLayout layout,
                                List<Integer> coinRewards) {
        this.settings = settings;
        this.map = map;
        this.layout = layout;
        this.coinRewards = coinRewards;
        this.progress = new TrackProgress(layout.poses());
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
        race = new RaceTracker(scope.playerIds());
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        world = context.arena().get().playArea().world();

        scope.protectFromDamage();
        scope.lockInventory();
        world.setTime(18000L);
        kit = new RaceKit(scope, context, 0);
        director = new WardenDirector(scope, world, settings, layout);
        placePlayers();
        CoinPickups.spawn(scope, context.plugin(), world, layout.coins(), Material.ECHO_SHARD, this::collectShard);
        hud = MatchHud.attach(scope, displayName(), false);
        hud.hideNameTags();
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.warden-started",
                MessageService.ph("opening", settings.openingSeconds()),
                MessageService.ph("items", settings.distractionItems()));
    }

    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            UUID id = player.getUniqueId();
            Marker spawn = layout.spawns().get(i % layout.spawns().size());
            starts.put(id, spawn);
            noise.put(id, new NoiseMeter(settings.rates()));
            player.teleport(location(spawn));
            player.setGameMode(GameMode.ADVENTURE);
            ItemStack lure = new ItemStack(Material.SNOWBALL, settings.distractionItems());
            lure.editMeta(meta -> {
                meta.itemName(messages.get("minigame.warden-item-lure"));
                meta.setItemModel(LURE_MODEL);
            });
            player.getInventory().setItem(0, lure);
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private void go() {
        ticksLeft = settings.timeoutSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        // Sneaks to let the noise meter drain when it runs high or a Warden is near
        scope.drive(() -> new BotCourse(
                layout.poses().stream().map(pose -> new Vector(pose.x(), pose.y(), pose.z())).toList(),
                race::step, false, me -> noise.get(me.getUniqueId()).level() >= BOT_QUIET_LEVEL
                        || me.getNearbyEntities(20, 10, 20).stream().anyMatch(Warden.class::isInstance)));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.timer(ticksLeft, settings.timeoutSeconds() * 20);
        if (tick == settings.openingSeconds() * 20L) {
            wakeWardens();
        }
        if (tick % WardenDirector.PERIOD_TICKS == 0) {
            for (Player player : scope.onlinePlayers()) {
                if (race.isRacing(player.getUniqueId())) {
                    listen(player);
                }
            }
            director.update(tick);
        }
        if (tick % 20 == 0) {
            updateStandings();
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    private void wakeWardens() {
        int extra = scope.playerIds().size() >= settings.extraWardenAtPlayers() ? 1 : 0;
        director.wake(settings.wardenCount() + extra, tick);
        for (Player player : scope.onlinePlayers()) {
            player.showTitle(Title.title(messages.get("minigame.warden-awake-title"),
                    messages.get("minigame.warden-awake-subtitle")));
            player.playSound(player, Sound.ENTITY_WARDEN_ROAR, 0.7f, 0.8f);
        }
        darken(SHRIEKER_DARKNESS_TICKS);
    }

    private void darken(int ticks) {
        for (Player player : scope.onlinePlayers()) {
            if (race.isRacing(player.getUniqueId())) {
                player.addPotionEffect(effect(PotionEffectType.DARKNESS, ticks));
            }
        }
    }

    private void listen(Player player) {
        NoiseMeter meter = noise.get(player.getUniqueId());
        meter.pass(pace(player), WardenDirector.PERIOD_TICKS / 20.0);
        director.hear(player, meter, tick);
        showNoise(player, meter);
        if (meter.level() > HEARTBEAT_ABOVE && tick % (meter.level() >= settings.rates().chaseAt() ? 10 : 20) == 0) {
            player.playSound(player, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 1.0f);
        }
    }

    private Pace pace(Player player) {
        Location at = player.getLocation();
        Location before = sampled.put(player.getUniqueId(), at);
        if (before == null || player.isSneaking()) {
            return Pace.QUIET;
        }
        double dx = at.getX() - before.getX();
        double dz = at.getZ() - before.getZ();
        if (dx * dx + dz * dz < 0.01) {
            return Pace.QUIET;
        }
        if (player.isSprinting()) {
            return Pace.SPRINT;
        }
        Block feet = at.getBlock();
        return Tag.DAMPENS_VIBRATIONS.isTagged(feet.getType())
                || Tag.DAMPENS_VIBRATIONS.isTagged(feet.getRelative(BlockFace.DOWN).getType())
                ? Pace.DAMPENED : Pace.WALK;
    }

    private void showNoise(Player player, NoiseMeter meter) {
        int level = (int) Math.round(meter.level());
        int filled = Math.ceilDiv(level * METER_CELLS, (int) NoiseMeter.MAX);
        String key = meter.level() >= settings.rates().chaseAt() ? "minigame.warden-noise-loud"
                : meter.level() >= settings.rates().investigateAt() ? "minigame.warden-noise-heard"
                : "minigame.warden-noise-quiet";
        player.sendActionBar(messages.get(key,
                "filled", "▮".repeat(filled),
                "empty", "▯".repeat(METER_CELLS - filled),
                "level", Integer.toString(level)));
    }

    private void updateStandings() {
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (race.isRacing(id)) {
                Location at = player.getLocation();
                race.remaining(id, progress.remaining(race.step(id), at.getX(), at.getY(), at.getZ()));
            }
        }
        hud.rows(race.ranked(), this::metric, race::hasLeft);
    }

    /** Checkpoints only: how close someone is to the next one stays a secret. */
    private String metric(UUID id) {
        return race.hasFinished(id) ? "★ " + RaceTracker.time(race.finishTick(id))
                : "▲" + race.step(id) + "/" + (layout.gates().size() - 1);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!race.isRacing(id)) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        while (race.isRacing(id) && layout.gates().get(race.step(id))
                .crossed(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ())) {
            pass(player);
        }
        if (!race.isRacing(id)) {
            return;
        }
        if (to.getY() < layout.fallY()) {
            noise.get(id).add(settings.fallNoise());
            toCheckpoint(player);
            messages.send(player, "minigame.warden-fell");
            return;
        }
        for (Marker shrieker : layout.shriekers()) {
            if (to.getBlockX() == Math.floor(shrieker.x()) && to.getBlockZ() == Math.floor(shrieker.z())
                    && to.getBlockY() == (int) shrieker.y() && tick >= shriekerReadyAt.getOrDefault(shrieker, 0L)) {
                shriekerReadyAt.put(shrieker, tick + SHRIEKER_COOLDOWN_TICKS);
                shriek(player, shrieker);
            }
        }
    }

    private void pass(Player player) {
        UUID id = player.getUniqueId();
        int passed = race.step(id) + 1;
        if (passed < layout.gates().size()) {
            race.step(id, passed, tick);
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.6f);
            return;
        }
        director.forget(player);
        kit.celebrate(player, race.finish(id, tick), tick);
        if (noise.get(id).silentRun() && settings.silentBonusCoins() > 0) {
            silent.put(id, settings.silentBonusCoins());
            messages.send(player, "minigame.warden-silent", "coins", Integer.toString(settings.silentBonusCoins()));
        }
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        }
    }

    private void shriek(Player player, Marker shrieker) {
        Location at = location(shrieker);
        noise.get(player.getUniqueId()).add(settings.shriekerNoise());
        world.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 2.0f, 1.0f);
        darken(SHRIEKER_DARKNESS_TICKS);
        director.alert(at, tick);
        scope.broadcast("minigame.warden-shriek", MessageService.ph("player", player.getName()));
    }

    private void collectShard(Player player) {
        if (race.isRacing(player.getUniqueId())) {
            shards.merge(player.getUniqueId(), 1, Integer::sum);
        }
    }

    private void toCheckpoint(Player player) {
        UUID id = player.getUniqueId();
        int passed = race.step(id);
        scope.hold(id, FALL_HOLD_TICKS);
        player.setVelocity(new Vector());
        player.teleport(location(passed == 0 ? starts.get(id) : layout.poses().get(passed - 1)));
        player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.8f);
    }

    @Override
    public void onJump(PlayerJumpEvent event) {
        makeNoise(event.getPlayer(), settings.jumpNoise());
    }

    @Override
    public void onGameEvent(Player player, BlockReceiveGameEvent event) {
        if (event.getBlock().getType() == Material.SCULK_SENSOR) {
            makeNoise(player, settings.sensorNoise());
        }
    }

    private void makeNoise(Player player, double amount) {
        if (race.isRacing(player.getUniqueId())) {
            noise.get(player.getUniqueId()).add(amount);
        }
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (event.getEntity() instanceof Snowball ball) {
            world.playSound(ball.getLocation(), Sound.BLOCK_BELL_USE, 1.5f, 0.7f);
            director.lure(ball.getLocation(), tick);
        }
    }

    @Override
    public void onDamaged(Player victim, EntityDamageEvent event) {
        if (!(event.getDamageSource().getCausingEntity() instanceof Warden) || !race.isRacing(victim.getUniqueId())) {
            return;
        }
        director.forget(victim);
        if (!settings.eliminateOnHit()) {
            noise.get(victim.getUniqueId()).set(50.0);
            victim.addPotionEffect(effect(PotionEffectType.BLINDNESS, 60));
            toCheckpoint(victim);
            return;
        }
        updateStandings();
        race.leave(victim.getUniqueId());
        scope.spectate(victim.getUniqueId());
        victim.showTitle(Title.title(messages.get("minigame.warden-caught-title"),
                messages.get("minigame.warden-caught-subtitle")));
        scope.broadcast("minigame.warden-caught", MessageService.ph("player", victim.getName()),
                MessageService.ph("left", race.racingCount()));
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        }
    }

    @Override
    public void onTrackedDamage(EntityDamageEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onTrackedTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && !race.isRacing(event.getTarget().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onWardenAnger(WardenAngerChangeEvent event) {
        if (!director.changingAnger()) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        event.setUseInteractedBlock(Event.Result.DENY);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        director.forget(player);
        race.leave(player.getUniqueId());
        updateStandings();
        if (race.racingCount() == 0 || scope.playerIds().size() < 2) {
            finish();
        }
    }

    private void finish() {
        updateStandings();
        Map<UUID, Integer> bonus = new HashMap<>(silent);
        shards.forEach((id, count) ->
                bonus.merge(id, Math.min(count * settings.shardCoins(), settings.shardCap()), Integer::sum));
        scope.conclude(RankedResult.of(race.ranked(), coinRewards, bonus, settings.bonusCoinCap()));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }

    private static PotionEffect effect(PotionEffectType type, int ticks) {
        return new PotionEffect(type, ticks, 0, false, false, false);
    }

    private Location location(Marker marker) {
        return new Location(world, marker.x(), marker.y(), marker.z(), marker.yaw(), 0.0f);
    }
}
