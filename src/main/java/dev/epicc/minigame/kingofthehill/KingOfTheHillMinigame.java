package dev.epicc.minigame.kingofthehill;

import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.IntroSequence;
import dev.epicc.minigame.MatchHud;
import dev.epicc.minigame.MatchListener;
import dev.epicc.minigame.MatchScope;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.MinigameContext;
import dev.epicc.minigame.MinigameResult;
import dev.epicc.minigame.MinigameSession;
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.kingofthehill.HillLayout.Checkpoint;
import dev.epicc.minigame.kingofthehill.HillTracker.State;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * King of the Hill: climb from checkpoint to checkpoint, bridging the gaps with a small stack of wool that every
 * checkpoint refills, punch rivals off, and stay alone on the summit hill long enough to take it.
 */
public final class KingOfTheHillMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "king_of_the_hill";
    private static final int CHECK_TICKS = 4;
    /** Same pause between hits as vanilla, which a cancelled hit does not get. */
    private static final int PUNCH_IMMUNITY_TICKS = 10;
    private static final int WARNING_HOLD_TICKS = 30;
    /** Falling this far below the last checkpoint ends the fall, however high up the climb is. */
    private static final double MAX_DROP = 12.0;
    private static final int FLIP_FLOP_SLOT = 1;
    private static final NamespacedKey FLIP_FLOP_MODEL = new NamespacedKey("mcparty", "flip_flop");

    private final HillSettings settings;
    private final ArenaMap map;
    private final HillLayout layout;
    private final List<Integer> coinRewards;

    /** Number of the spawn each player launched from, which is also their own build corridor. */
    private final Map<UUID, Integer> launches = new HashMap<>();
    private final Map<UUID, Marker> respawns = new HashMap<>();
    /** Every launch stands on its own wool; that colour is the player's. */
    private final Map<UUID, Material> wools = new HashMap<>();
    private final Map<UUID, Long> punchableAt = new HashMap<>();
    private final Map<UUID, Long> actionBarHeldUntil = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private HillTracker tracker;
    private World world;
    private boolean summitReached;
    private long tick;
    private int ticksLeft;

    public KingOfTheHillMinigame(HillSettings settings, ArenaMap map, HillLayout layout, List<Integer> coinRewards) {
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
        return "King of the Hill";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new KingOfTheHillMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        tracker = new HillTracker(scope.playerIds(), settings.holdSeconds() * 20);
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        world = context.arena().get().playArea().world();

        scope.protectFromDamage();
        scope.lockInventory();
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), true);
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.koth-rules",
                MessageService.ph("seconds", settings.holdSeconds()),
                MessageService.ph("blocks", settings.bridgeBlocks()));
    }

    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            int launch = i % layout.spawns().size();
            Marker spawn = layout.spawns().get(launch);
            launches.put(player.getUniqueId(), launch);
            respawns.put(player.getUniqueId(), spawn);
            Location at = location(spawn);
            Material floor = at.getBlock().getRelative(BlockFace.DOWN).getType();
            wools.put(player.getUniqueId(), floor.name().endsWith("_WOOL") ? floor : Material.WHITE_WOOL);
            player.teleport(at);
            refill(player);
            if (settings.flipFlops() > 0) {
                player.getInventory().setItem(FLIP_FLOP_SLOT, flipFlops());
            }
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private ItemStack flipFlops() {
        ItemStack item = new ItemStack(Material.SNOWBALL, settings.flipFlops());
        item.editMeta(meta -> {
            meta.itemName(messages.get("minigame.koth-item-flip-flop"));
            meta.setItemModel(FLIP_FLOP_MODEL);
        });
        return item;
    }

    private void refill(Player player) {
        player.getInventory().setItemInOffHand(
                new ItemStack(wools.get(player.getUniqueId()), settings.bridgeBlocks()));
    }

    private void go() {
        ticksLeft = settings.timeoutSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new HillBot(layout, tracker::stage));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        if (tick % CHECK_TICKS == 0 && checkHill()) {
            finish();
            return;
        }
        showTime();
        if (tick % 10 == 0) {
            updateStandings();
            drawHill();
            for (Player player : scope.onlinePlayers()) {
                showStatus(player);
            }
        }
        // Overtime: a capture still running may be completed
        if (ticksLeft <= 0 && (tracker.state() != State.CAPTURING || ticksLeft <= -settings.overtimeSeconds() * 20)) {
            finish();
        }
    }

    /** Climb progress and who stands on the hill. True once it is taken. */
    private boolean checkHill() {
        Set<UUID> occupants = new HashSet<>();
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            Location at = player.getLocation();
            double x = at.getX();
            double y = at.getY();
            double z = at.getZ();
            for (Checkpoint checkpoint : layout.checkpoints()) {
                if (checkpoint.reached(x, y, z) && tracker.stage(id, checkpoint.stage())) {
                    respawns.put(id, checkpoint.pose());
                    refill(player);
                    player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.6f);
                }
            }
            if (layout.onSummit(x, y, z) && tracker.summit(id, tick) && !summitReached) {
                summitReached = true;
                scope.broadcast("minigame.koth-summit", MessageService.ph("player", player.getName()));
            }
            if (layout.onHill(x, y, z)) {
                occupants.add(id);
            }
        }
        boolean taken = tracker.hold(occupants, CHECK_TICKS);
        if (tracker.state() == State.CAPTURING && tick % 20 == 0) {
            float done = (float) tracker.progress(tracker.captor()) / (settings.holdSeconds() * 20);
            world.playSound(location(layout.hill()), Sound.BLOCK_NOTE_BLOCK_BIT, 1.0f, 0.8f + done);
        }
        return taken;
    }

    /** The boss bar follows the hill while somebody is on it. */
    private void showTime() {
        hud.clock(ticksLeft);
        switch (tracker.state()) {
            case EMPTY -> hud.clearBar();
            case CONTESTED -> hud.bar(messages.get("minigame.koth-bar-contested"), 1.0f, BossBar.Color.RED);
            case CAPTURING -> {
                int progress = tracker.progress(tracker.captor());
                hud.bar(messages.get("minigame.koth-bar-capturing",
                                "player", scope.name(tracker.captor()),
                                "seconds", Integer.toString(progress / 20),
                                "total", Integer.toString(settings.holdSeconds())),
                        Math.clamp((float) progress / (settings.holdSeconds() * 20), 0.0f, 1.0f), BossBar.Color.YELLOW);
            }
        }
    }

    private void drawHill() {
        Color color = switch (tracker.state()) {
            case EMPTY -> Color.WHITE;
            case CAPTURING -> Color.LIME;
            case CONTESTED -> Color.RED;
        };
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.0f);
        Marker hill = layout.hill();
        double y = hill.y() + 0.2;
        for (double offset = -2.5; offset < 2.5; offset += 0.5) {
            world.spawnParticle(Particle.DUST, hill.x() + offset, y, hill.z() - 2.5, 1, 0, 0, 0, 0, dust);
            world.spawnParticle(Particle.DUST, hill.x() + 2.5, y, hill.z() + offset, 1, 0, 0, 0, 0, dust);
            world.spawnParticle(Particle.DUST, hill.x() - offset, y, hill.z() + 2.5, 1, 0, 0, 0, 0, dust);
            world.spawnParticle(Particle.DUST, hill.x() - 2.5, y, hill.z() - offset, 1, 0, 0, 0, 0, dust);
        }
    }

    private void updateStandings() {
        for (Player player : scope.onlinePlayers()) {
            Location at = player.getLocation();
            double dx = at.getX() - layout.hill().x();
            double dy = at.getY() - layout.hill().y();
            double dz = at.getZ() - layout.hill().z();
            tracker.distance(player.getUniqueId(), dx * dx + dy * dy + dz * dz);
        }
        hud.rows(tracker.ranked(), this::metric, id -> !tracker.isActive(id));
    }

    private String metric(UUID id) {
        return tracker.total(id) > 0 ? tracker.total(id) / 20 + "s"
                : tracker.stage(id) + "/" + layout.stages();
    }

    private void showStatus(Player player) {
        UUID id = player.getUniqueId();
        if (tick < actionBarHeldUntil.getOrDefault(id, 0L)) {
            return;
        }
        if (player.getInventory().getItemInOffHand().isEmpty()) {
            player.sendActionBar(messages.get("minigame.koth-out-of-blocks"));
        }
    }

    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        String refusal = null;
        if (scope.held(player.getUniqueId())
                || !layout.buildable(launches.get(player.getUniqueId()), block.getX(), block.getY(), block.getZ())) {
            refusal = "minigame.koth-no-build";
        } else if (trapsSomeone(player, block)) {
            refusal = "minigame.koth-no-trap";
        }
        if (refusal != null) {
            event.setCancelled(true);
            player.sendActionBar(messages.get(refusal));
            actionBarHeldUntil.put(player.getUniqueId(), tick + WARNING_HOLD_TICKS);
        }
    }

    /** Blocks may not go right beside another player, so nobody can be walled in. */
    private boolean trapsSomeone(Player builder, Block block) {
        BoundingBox placed = BoundingBox.of(block);
        for (Player other : scope.onlinePlayers()) {
            if (other != builder && other.getBoundingBox().expand(settings.antiTrapMargin()).overlaps(placed)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onBlockBreak(BlockBreakEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        // Placing against a campfire or a trapdoor must not use it; denying a plain block would cancel the placing too
        Block clicked = event.getClickedBlock();
        if (clicked != null && clicked.getType().isInteractable()) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        UUID id = victim.getUniqueId();
        if (!tracker.isActive(id) || scope.held(id) || scope.held(attacker.getUniqueId())
                || tick < punchableAt.getOrDefault(id, 0L)) {
            return;
        }
        punchableAt.put(id, tick + PUNCH_IMMUNITY_TICKS);
        // Damage protection cancels the hit, and with it vanilla knockback
        Vector push = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0.0);
        if (push.lengthSquared() < 1.0E-4) {
            push = new Vector(1.0, 0.0, 0.0);
        }
        victim.setVelocity(push.normalize().multiply(settings.punchPush()).setY(settings.punchLift()));
        world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.0f);
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball flipFlop) || !(event.getHitEntity() instanceof Player victim)) {
            return;
        }
        UUID id = victim.getUniqueId();
        Vector push = flipFlop.getVelocity().setY(0.0);
        if (!tracker.isActive(id) || scope.held(id) || push.lengthSquared() < 1.0E-4) {
            return;
        }
        victim.setVelocity(push.normalize().multiply(settings.flipFlopPush()).setY(settings.flipFlopLift()));
        world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.4f);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Marker respawn = respawns.get(player.getUniqueId());
        if (event.getTo().getY() >= Math.max(layout.fallY(), respawn.y() - MAX_DROP)) {
            return;
        }
        player.setVelocity(new Vector());
        player.teleport(location(respawn));
        refill(player);
        scope.hold(player, settings.respawnDelayTicks());
        player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.8f);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        tracker.leave(player.getUniqueId());
        updateStandings();
        if (tracker.activeCount() < 2) {
            finish();
        }
    }

    private void finish() {
        List<UUID> ranked = tracker.ranked();
        Map<UUID, Integer> bonus = new HashMap<>();
        for (UUID id : ranked) {
            bonus.put(id, tracker.total(id) / 20 / settings.secondsPerCoin());
        }
        scope.conclude(RankedResult.of(ranked, coinRewards, bonus, settings.coinCap()));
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
