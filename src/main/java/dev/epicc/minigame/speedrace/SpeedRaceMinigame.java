package dev.epicc.minigame.speedrace;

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
import dev.epicc.minigame.RecordKind;
import dev.epicc.minigame.TrackProgress;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.speedrace.SpeedRaceLayout.Fan;
import dev.epicc.minigame.speedrace.SpeedRaceLayout.Pad;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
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
 * Speed Race: a downhill obstacle track with trampolines, updrafts, boost pads and coins that speed racers up.
 * Checkpoints count in order only; falling or touching lava costs a stop at the last one.
 * <p>
 * With a {@link LightRule} the same race is Red Light: racers see each other, a traffic light decides when they may
 * run, and moving under a red light costs the same stop. It keeps no records.
 */
public final class SpeedRaceMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "speed_race";
    private static final int LAUNCH_LOCK_TICKS = 10;
    private static final NamespacedKey COIN_MODEL = new NamespacedKey("mcparty", "coin");
    /** No checkpoint for this long: point out the reset item. */
    private static final int STUCK_TICKS = 400;

    private final SpeedRaceSettings settings;
    private final ArenaMap map;
    private final SpeedRaceLayout layout;
    private final List<Integer> coinRewards;
    private final TrackProgress progress;
    /** Null for a plain Speed Race. */
    private final LightRule light;

    private final Map<UUID, Marker> grid = new HashMap<>();
    private final Map<UUID, Integer> bonus = new HashMap<>();
    private final Map<UUID, Long> launchLockedUntil = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private RaceKit kit;
    private RaceTracker race;
    private LightRun run;
    private World world;
    private long tick;
    private int ticksLeft;

    public SpeedRaceMinigame(SpeedRaceSettings settings, ArenaMap map, SpeedRaceLayout layout, List<Integer> coinRewards) {
        this(settings, map, layout, coinRewards, null);
    }

    public SpeedRaceMinigame(SpeedRaceSettings settings, ArenaMap map, SpeedRaceLayout layout, List<Integer> coinRewards,
                             LightRule light) {
        this.settings = settings;
        this.map = map;
        this.layout = layout;
        this.coinRewards = coinRewards;
        this.progress = new TrackProgress(layout.poses());
        this.light = light;
    }

    @Override
    public String id() {
        return light == null ? ID : LightRule.ID;
    }

    @Override
    public String displayName() {
        return light == null ? "Speed Race" : LightRule.NAME;
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new SpeedRaceMinigame(settings, map, layout, coinRewards, light);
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
        kit = new RaceKit(scope, context, settings.resetCooldownTicks());
        // Faded first: the visibility switch handed out with the kit starts from the faded look
        if (settings.invisibleRacers() && light == null) {
            scope.fadePlayers();
        }
        placePlayers();
        ItemStack coin = new ItemStack(Material.GOLD_NUGGET);
        coin.editMeta(meta -> meta.setItemModel(COIN_MODEL));
        CoinPickups.spawn(scope, context.plugin(), world, layout.coins(), coin, this::collectCoin);
        hud = MatchHud.attach(scope, displayName(), false);
        if (light != null) {
            run = new LightRun(light, scope, hud, messages, race, world, this::respawn);
        }
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go,
                light == null ? "minigame.speed-race-started" : "minigame.red-light-started");
    }

    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Marker spawn = layout.spawns().get(i % layout.spawns().size());
            grid.put(player.getUniqueId(), spawn);
            player.teleport(location(spawn));
            player.setGameMode(GameMode.ADVENTURE);
            player.addPotionEffect(effect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION,
                    settings.baseSpeedAmplifier()));
            kit.giveReset(player, 0);
            if (light == null) {
                kit.giveToggle(player);
            }
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private void go() {
        for (Marker block : layout.barrier()) {
            location(block).getBlock().setType(Material.AIR, false);
        }
        ticksLeft = (light == null ? settings.timeoutSeconds() : light.settings().durationSeconds()) * 20;
        if (run != null) {
            run.start();
        }
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> {
            BotCourse course = new BotCourse(
                    layout.poses().stream().map(pose -> new Vector(pose.x(), pose.y(), pose.z())).toList(),
                    race::step, true);
            return run == null ? course : new LightBot(course, run);
        });
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        if (run != null) {
            run.tick();
        }
        if (tick % 2 == 0) {
            for (Player player : scope.onlinePlayers()) {
                ride(player);
            }
        }
        if (tick % 4 == 0) {
            for (Fan fan : layout.fans()) {
                world.spawnParticle(Particle.CLOUD, fan.x(), fan.bottom() + 0.5, fan.z(), 0, 0.0, 1.0, 0.0, 0.5);
            }
        }
        if (tick % 10 == 0) {
            updateStandings();
            for (Player player : scope.onlinePlayers()) {
                UUID id = player.getUniqueId();
                if (race.isRacing(id) && tick - race.stepTick(id) > STUCK_TICKS) {
                    player.sendActionBar(messages.get("minigame.speed-race-stuck"));
                }
            }
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    /** Updraft: the upward speed is set, not added, so it stays the same all the way up. */
    private void ride(Player player) {
        if (!race.isRacing(player.getUniqueId())) {
            return;
        }
        Location at = player.getLocation();
        for (Fan fan : layout.fans()) {
            if (fan.contains(at.getX(), at.getY(), at.getZ())) {
                player.setVelocity(player.getVelocity().setY(settings.fanLift()));
                return;
            }
        }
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

    private String metric(UUID id) {
        return race.hasFinished(id) ? RaceTracker.time(race.finishTick(id))
                : Math.round(race.remaining(id)) + "m";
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
        if (to.getY() < layout.kill().get(race.step(id)) || to.getBlock().getType() == Material.LAVA) {
            respawn(player);
            return;
        }
        for (Pad pad : layout.trampolines()) {
            if (pad.contains(to.getX(), to.getY(), to.getZ(), 0.1)) {
                launch(player, pad);
                return;
            }
        }
        for (Pad pad : layout.boosts()) {
            // also caught in mid-jump, up to a player's jump height
            if (pad.contains(to.getX(), to.getY(), to.getZ(), 1.3)) {
                boost(player, settings.boostPadAmplifier(), settings.boostPadTicks());
                return;
            }
        }
    }

    private void pass(Player player) {
        UUID id = player.getUniqueId();
        int passed = race.step(id) + 1;
        if (passed == layout.gates().size()) {
            cross(player);
            return;
        }
        race.step(id, passed, tick);
        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.6f);
    }

    private void cross(Player player) {
        UUID id = player.getUniqueId();
        int place = race.finish(id, tick);
        kit.celebrate(player, place, tick);
        if (race.resets(id) == 0 && settings.cleanRunBonusCoins() > 0) {
            bonus.merge(id, settings.cleanRunBonusCoins(), Integer::sum);
            messages.send(player, "minigame.speed-race-clean", "coins", Integer.toString(settings.cleanRunBonusCoins()));
        }
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        } else if (place == 1) {
            ticksLeft = Math.min(ticksLeft, settings.finishGraceSeconds() * 20);
            scope.broadcast("minigame.race-grace",
                    MessageService.ph("seconds", Math.ceilDiv(ticksLeft, 20)));
        }
    }

    private void launch(Player player, Pad pad) {
        UUID id = player.getUniqueId();
        if (tick < launchLockedUntil.getOrDefault(id, 0L)) {
            return;
        }
        launchLockedUntil.put(id, tick + LAUNCH_LOCK_TICKS);
        player.setVelocity(new Vector(pad.dirX() * settings.trampolineForward(), settings.trampolineUp(),
                pad.dirZ() * settings.trampolineForward()));
        world.playSound(player.getLocation(), Sound.BLOCK_SLIME_BLOCK_FALL, 1.0f, 1.2f);
    }

    private void collectCoin(Player player) {
        UUID id = player.getUniqueId();
        if (race.isRacing(id)) {
            bonus.merge(id, settings.pickupBonusCoins(), Integer::sum);
            boost(player, settings.coinBoostAmplifier(), settings.coinBoostTicks());
        }
    }

    private static void boost(Player player, int amplifier, int ticks) {
        player.addPotionEffect(effect(PotionEffectType.SPEED, ticks, amplifier));
    }

    /** Back to the last checkpoint, standing still for the penalty. */
    private void respawn(Player player) {
        UUID id = player.getUniqueId();
        int passed = race.step(id);
        race.reset(id);
        player.setVelocity(new Vector());
        player.teleport(location(passed == 0 ? grid.get(id) : layout.poses().get(passed - 1)));
        scope.hold(player, settings.resetPenaltyTicks());
        player.setFireTicks(0);
        player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.8f);
        if (run != null) {
            run.rebase(id);
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        kit.onInteract(event, player -> {
            if (race.isRacing(player.getUniqueId())) {
                respawn(player);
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
        if (race.racingCount() == 0 || scope.playerIds().size() < 2) {
            finish();
        }
    }

    private void finish() {
        updateStandings();
        MinigameResult result = RankedResult.of(race.ranked(), coinRewards, bonus, settings.bonusCoinCap());
        if (run == null) {
            result.withRecords(RecordKind.TIME, race.finishTimes());
        } else {
            hud.clearBar();
        }
        scope.conclude(result);
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }

    private static PotionEffect effect(PotionEffectType type, int ticks, int amplifier) {
        return new PotionEffect(type, ticks, amplifier, false, false, false);
    }

    private Location location(Marker marker) {
        return new Location(world, marker.x(), marker.y(), marker.z(), marker.yaw(), 0.0f);
    }
}
