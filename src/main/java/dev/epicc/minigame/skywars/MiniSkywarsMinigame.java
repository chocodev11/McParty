package dev.epicc.minigame.skywars;

import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.ArenaMap;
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
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.skywars.LootTable.Loot;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * Mini Skywars: loot an island, bridge to the middle for better gear and outlive everyone while the border closes.
 * Nobody dies for real: the hit that would kill is cancelled, the loot drops and the player watches the rest.
 */
public final class MiniSkywarsMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "mini_skywars";
    private static final int HIGH_BLOCK_TICKS = 20;
    private static final int ENDING_WARNING_SECONDS = 30;

    private record Hit(UUID attacker, long tick) {
    }

    private final SkywarsSettings settings;
    private final ArenaMap map;
    private final SkywarsLayout layout;
    private final List<Integer> coinRewards;

    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Map<UUID, Hit> lastHits = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private SlotBoundary boundary;
    private World world;
    private long tick;
    private int ticksLeft;

    public MiniSkywarsMinigame(SkywarsSettings settings, ArenaMap map, SkywarsLayout layout,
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
        return "Mini Skywars";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new MiniSkywarsMinigame(settings, map, layout, coinRewards);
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
        boundary = context.arena().get().playArea().boundary();
        world = boundary.world();

        scope.allowFallDamage();
        fillChests();
        WorldBorder border = world.getWorldBorder();
        border.setCenter(layout.centerX(), layout.centerZ());
        border.setSize(settings.borderStartSize());
        border.setDamageAmount(settings.borderDamage());
        border.setDamageBuffer(settings.borderDamageBuffer());
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), true);
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.skywars-started",
                MessageService.ph("grace", settings.graceSeconds()),
                MessageService.ph("border", settings.borderShrinkStartSeconds()),
                MessageService.ph("levels", settings.levelsPerKill()));
    }

    private void fillChests() {
        Random random = new Random();
        layout.islandChests().forEach(chest -> fill(chest, settings.islandLoot(), random));
        layout.middleChests().forEach(chest -> fill(chest, settings.middleLoot(), random));
        layout.supplyChests().forEach(chest -> fill(chest, settings.supplyLoot(), random));
    }

    private void fill(Marker marker, LootTable table, Random random) {
        Block block = location(marker).getBlock();
        if (!(block.getState(false) instanceof Container)) {
            block.setType(Material.CHEST, false);
        }
        Inventory inventory = ((Container) block.getState(false)).getInventory();
        inventory.clear();
        List<Integer> slots = new ArrayList<>(IntStream.range(0, inventory.getSize()).boxed().toList());
        Collections.shuffle(slots, random);
        List<Loot> loot = table.roll(random);
        for (int i = 0; i < loot.size() && i < slots.size(); i++) {
            inventory.setItem(slots.get(i), loot.get(i).stack());
        }
    }

    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            player.teleport(location(layout.spawns().get(i % layout.spawns().size())));
            player.setLevel(0);
            player.setExp(0.0f);
            player.getInventory().addItem(
                    new ItemStack(Material.WOODEN_SWORD),
                    new ItemStack(settings.kitBlock(), settings.kitBlocks()),
                    new ItemStack(Material.GOLDEN_APPLE));
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        layout.spawns().forEach(this::openCage);
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new SkywarsBot(scope::onlinePlayers, elimination::isAlive,
                () -> tick >= settings.graceSeconds() * 20L));
    }

    /** The cage is the glass beside and above the player, on unused islands too. */
    private void openCage(Marker spawn) {
        Block feet = location(spawn).getBlock();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block block = feet.getRelative(dx, dy, dz);
                    if (block.getType().name().endsWith("GLASS")) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
        world.playSound(feet.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0f, 1.0f);
    }

    private void tick() {
        tick++;
        ticksLeft--;
        if (tick == settings.graceSeconds() * 20L) {
            for (Player player : scope.onlinePlayers()) {
                player.showTitle(Title.title(messages.get("minigame.skywars-pvp-title"),
                        messages.get("minigame.skywars-pvp-subtitle")));
                player.playSound(player, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.4f);
            }
        }
        if (tick == settings.borderShrinkStartSeconds() * 20L) {
            world.getWorldBorder().changeSize(settings.borderEndSize(), ticksLeft);
            scope.broadcast("minigame.skywars-border");
        }
        if (ticksLeft == ENDING_WARNING_SECONDS * 20) {
            scope.broadcast("minigame.skywars-ending", MessageService.ph("seconds", ENDING_WARNING_SECONDS));
        }
        showTime();
        if (ticksLeft <= 0) {
            finish();
        }
    }

    /** The boss bar counts down to the next change; the sidebar clock to the end. */
    private void showTime() {
        hud.clock(ticksLeft);
        if (tick % 4 != 0) {
            return;
        }
        int grace = settings.graceSeconds() * 20;
        int shrink = settings.borderShrinkStartSeconds() * 20;
        if (tick < grace) {
            bar("minigame.skywars-bar-grace", grace - tick, grace, BossBar.Color.GREEN);
        } else if (tick < shrink) {
            bar("minigame.skywars-bar-pvp", shrink - tick, shrink - grace, BossBar.Color.YELLOW);
        } else {
            bar("minigame.skywars-bar-border", ticksLeft, settings.durationSeconds() * 20 - shrink, BossBar.Color.RED);
        }
    }

    private void bar(String messageKey, long ticks, int total, BossBar.Color color) {
        Component label = messages.get(messageKey, "seconds", Long.toString((ticks + 19) / 20));
        hud.bar(label, Math.clamp((float) ticks / total, 0.0f, 1.0f), color);
    }

    /** Alive players by kills, then everyone out in the order they fell. */
    private void updateStandings() {
        List<UUID> standing = elimination.standing();
        standing.sort(Comparator.comparingInt(id -> elimination.isAlive(id) ? -killsOf(id) : 1));
        hud.rows(standing, id -> "⚔" + killsOf(id), id -> !elimination.isAlive(id));
    }

    private int killsOf(UUID id) {
        return kills.getOrDefault(id, 0);
    }

    @Override
    public void onDamaged(Player victim, EntityDamageEvent event) {
        UUID id = victim.getUniqueId();
        if (event.isCancelled() || !elimination.isAlive(id)) {
            return;
        }
        if (event.getDamageSource().getCausingEntity() instanceof Player attacker && attacker != victim) {
            if (tick < settings.graceSeconds() * 20L) {
                event.setCancelled(true);
                return;
            }
            lastHits.put(id, new Hit(attacker.getUniqueId(), tick));
        }
        if (event.getFinalDamage() < victim.getHealth()) {
            return;
        }
        event.setCancelled(true);
        Location at = victim.getLocation();
        victim.closeInventory();
        for (ItemStack item : victim.getInventory().getContents()) {
            if (item != null) {
                world.dropItemNaturally(at, item);
            }
        }
        world.spawnParticle(Particle.CLOUD, at.add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.02);
        eliminate(victim);
    }

    /** Vanilla snowballs do not push players. */
    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball ball) || !(event.getHitEntity() instanceof Player victim)
                || victim == shooter || !elimination.isAlive(victim.getUniqueId())
                || tick < settings.graceSeconds() * 20L) {
            return;
        }
        Vector push = ball.getVelocity().setY(0.0);
        if (push.lengthSquared() > 1.0E-4) {
            lastHits.put(victim.getUniqueId(), new Hit(shooter.getUniqueId(), tick));
            victim.setVelocity(push.normalize().multiply(settings.snowballPush()).setY(0.3));
        }
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.getTo().getY() >= layout.fallY() || !elimination.isAlive(player.getUniqueId())) {
            return;
        }
        eliminate(player);
        player.teleport(new Location(world, layout.centerX(), layout.groundY() + 12, layout.centerZ(),
                player.getLocation().getYaw(), 45.0f));
    }

    private void eliminate(Player victim) {
        victim.setFireTicks(0);
        victim.closeInventory();
        scope.spectate(victim.getUniqueId());
        victim.playSound(victim, Sound.ENTITY_PLAYER_DEATH, 0.8f, 0.9f);
        remove(victim);
    }

    /** Takes the player out of the ranking and credits whoever hit them last, if that was recent. */
    private void remove(Player victim) {
        UUID id = victim.getUniqueId();
        elimination.eliminate(id);
        Hit hit = lastHits.get(id);
        if (hit == null || tick - hit.tick() > settings.killCreditSeconds() * 20L || !scope.contains(hit.attacker())) {
            scope.broadcast("minigame.skywars-death", MessageService.ph("player", victim.getName()),
                    MessageService.ph("left", elimination.aliveCount()));
        } else {
            kills.merge(hit.attacker(), 1, Integer::sum);
            scope.broadcast("minigame.skywars-kill", MessageService.ph("player", victim.getName()),
                    MessageService.ph("killer", scope.name(hit.attacker())),
                    MessageService.ph("left", elimination.aliveCount()));
            rewardKill(hit.attacker());
        }
        updateStandings();
        if (elimination.aliveCount() <= 1) {
            finish();
        }
    }

    private void rewardKill(UUID id) {
        for (Player killer : scope.onlinePlayers()) {
            if (killer.getUniqueId().equals(id)) {
                if (elimination.isAlive(id)) {
                    killer.giveExpLevels(settings.levelsPerKill());
                }
                killer.sendActionBar(messages.get("minigame.skywars-kill-reward",
                        "levels", Integer.toString(settings.levelsPerKill())));
                killer.playSound(killer, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
            }
        }
    }

    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (!boundary.isInside(block.getLocation())) {
            event.setCancelled(true);
            return;
        }
        if (block.getY() <= layout.groundY() + settings.heightCap()) {
            return;
        }
        Material placed = block.getType();
        player.sendActionBar(messages.get("minigame.skywars-too-high"));
        scope.later(HIGH_BLOCK_TICKS, () -> {
            if (block.getType() != placed) {
                return;
            }
            world.playEffect(block.getLocation(), Effect.STEP_SOUND, placed);
            block.setType(Material.AIR);
            if (elimination.isAlive(player.getUniqueId())) {
                player.damage(settings.heightCapDamage());
            }
        });
    }

    @Override
    public void onQuit(Player player) {
        if (elimination.isAlive(player.getUniqueId())) {
            remove(player);
        }
    }

    private void finish() {
        Map<UUID, Double> health = new HashMap<>();
        Map<UUID, Double> distance = new HashMap<>();
        for (Player player : scope.onlinePlayers()) {
            double dx = player.getLocation().getX() - layout.centerX();
            double dz = player.getLocation().getZ() - layout.centerZ();
            health.put(player.getUniqueId(), player.getHealth() + player.getAbsorptionAmount());
            distance.put(player.getUniqueId(), dx * dx + dz * dz);
        }
        List<UUID> ranked = elimination.ranked(Comparator.<UUID>comparingInt(id -> -killsOf(id))
                .thenComparingDouble(id -> -health.getOrDefault(id, 0.0))
                .thenComparingDouble(id -> distance.getOrDefault(id, Double.MAX_VALUE)));
        Map<UUID, Integer> bonus = new HashMap<>();
        kills.forEach((id, count) -> bonus.put(id, count * settings.killBonusCoins()));
        scope.conclude(RankedResult.of(ranked, coinRewards, bonus, settings.killBonusCap()));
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
