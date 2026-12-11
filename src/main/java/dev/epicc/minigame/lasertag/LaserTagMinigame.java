package dev.epicc.minigame.lasertag;

import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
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
import dev.epicc.minigame.ScoreTracker;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.party.PartyPlayArea;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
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
 * Laser Tag: hitscan blasters, everyone against everyone. A tag sends the victim to the spawn furthest from the
 * other players that none of them can see; the most tags when the clock runs out wins.
 */
public final class LaserTagMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "laser_tag";
    private static final NamespacedKey BLASTER_MODEL = new NamespacedKey("mcparty", "laser_gun");
    private static final Particle.DustOptions BEAM = new Particle.DustOptions(Color.AQUA, 0.7f);
    private static final Particle.DustOptions ZAP = new Particle.DustOptions(Color.RED, 1.2f);
    private static final int PAD_LOCK_TICKS = 10;
    private static final int ACTION_BAR_HOLD_TICKS = 30;

    private final LaserTagSettings settings;
    private final ArenaMap map;
    private final LaserTagLayout layout;
    private final List<Integer> coinRewards;

    private final Map<UUID, Integer> streaks = new HashMap<>();
    private final Map<UUID, Integer> bonus = new HashMap<>();
    private final Map<UUID, Long> readyAt = new HashMap<>();
    private final Map<UUID, Integer> cooldownLength = new HashMap<>();
    private final Map<UUID, Long> protectedUntil = new HashMap<>();
    private final Map<UUID, Long> padLockedUntil = new HashMap<>();
    private final Map<UUID, Long> actionBarHeldUntil = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private ScoreTracker scores;
    private World world;
    private SlotBoundary boundary;
    private NamespacedKey blasterKey;
    private long tick;
    private int ticksLeft;

    public LaserTagMinigame(LaserTagSettings settings, ArenaMap map, LaserTagLayout layout, List<Integer> coinRewards) {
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
        return "Laser Tag";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new LaserTagMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        scores = new ScoreTracker(scope.playerIds());
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        PartyPlayArea area = context.arena().get().playArea();
        world = area.world();
        boundary = area.boundary();
        blasterKey = new NamespacedKey(context.plugin(), "laser_blaster");

        scope.protectFromDamage();
        scope.lockInventory();
        world.setTime(18000L);
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), false);
        refreshHud();
        IntroSequence.run(scope, displayName(), this::go, "minigame.laser-tag-started");
    }

    /** Spawns are listed spot by spot round the quadrants, so the first n keep a small party apart. */
    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            player.teleport(location(layout.spawns().get(i % layout.spawns().size())));
            player.setGameMode(GameMode.ADVENTURE);
            if (settings.nightVision()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,
                        PotionEffect.INFINITE_DURATION, 0, false, false, false));
            }
            player.getInventory().setItem(0, blaster());
            player.getInventory().setHeldItemSlot(0);
            player.setLevel(0);
            player.setExp(1.0f);
        }
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.timer(ticksLeft, settings.durationSeconds() * 20);
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (tick % 2 == 0) {
                long left = readyAt.getOrDefault(id, 0L) - tick;
                int length = cooldownLength.getOrDefault(id, 1);
                player.setExp(left <= 0 ? 1.0f : Math.clamp(1.0f - (float) left / length, 0.0f, 1.0f));
            }
            if (tick % 4 == 0 && isProtected(id)) {
                world.spawnParticle(Particle.END_ROD, player.getLocation().add(0.0, 1.0, 0.0), 3, 0.35, 0.5, 0.35, 0.0);
            }
            if (tick % 10 == 0 && tick >= actionBarHeldUntil.getOrDefault(id, 0L)) {
                player.sendActionBar(messages.get("minigame.laser-tag-status",
                        "tags", Integer.toString(scores.hits(id)),
                        "streak", Integer.toString(streaks.getOrDefault(id, 0))));
            }
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isBlaster(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            fire(event.getPlayer());
        }
    }

    private void fire(Player shooter) {
        UUID id = shooter.getUniqueId();
        if (!scores.isActive(id) || isProtected(id) || tick < readyAt.getOrDefault(id, 0L)) {
            return;
        }
        Location eye = shooter.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult hit = world.rayTrace(eye, direction, settings.range(), FluidCollisionMode.NEVER, true,
                settings.raySize(), entity -> entity instanceof Player target && target != shooter && taggable(target));
        Vector end = hit != null ? hit.getHitPosition() : eye.toVector().add(direction.clone().multiply(settings.range()));
        drawBeam(eye.toVector(), end);
        world.playSound(eye, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.8f, 2.0f);

        // The arena box clips the ray: a player pinned on its edge cannot be tagged from outside
        if (hit != null && hit.getHitEntity() instanceof Player victim && boundary.isInside(victim.getLocation())) {
            cooldown(shooter, settings.cooldownHitTicks());
            tag(shooter, victim);
        } else {
            cooldown(shooter, settings.cooldownMissTicks());
        }
    }

    private void drawBeam(Vector from, Vector to) {
        Vector step = to.clone().subtract(from);
        double length = step.length();
        if (length < 0.01) {
            return;
        }
        step.multiply(0.5 / length);
        Vector at = from.clone().add(step.clone().multiply(1.5));
        for (double travelled = 0.75; travelled < length; travelled += 0.5) {
            world.spawnParticle(Particle.DUST, at.getX(), at.getY(), at.getZ(), 1, 0.0, 0.0, 0.0, 0.0, BEAM);
            at.add(step);
        }
    }

    private void cooldown(Player shooter, int ticks) {
        UUID id = shooter.getUniqueId();
        readyAt.put(id, tick + ticks);
        cooldownLength.put(id, Math.max(1, ticks));
        shooter.setCooldown(shooter.getInventory().getItemInMainHand(), ticks);
    }

    private void tag(Player shooter, Player victim) {
        UUID shooterId = shooter.getUniqueId();
        UUID victimId = victim.getUniqueId();
        scores.score(shooterId, settings.hitScore(), tick);
        scores.hitBy(victimId);
        streaks.put(victimId, 0);
        int streak = streaks.merge(shooterId, 1, Integer::sum);
        Integer coins = settings.streakCoins().get(streak);
        if (coins != null) {
            bonus.merge(shooterId, coins, Integer::sum);
            messages.send(shooter, "minigame.laser-tag-streak-bonus",
                    "coins", Integer.toString(coins), "streak", Integer.toString(streak));
        }
        if (streak >= 3 && streak % 2 == 1) {
            scope.broadcast("minigame.laser-tag-streak",
                    MessageService.ph("player", shooter.getName()), MessageService.ph("streak", Integer.toString(streak)));
        }
        shooter.sendActionBar(messages.get("minigame.laser-tag-hit", "player", victim.getName()));
        actionBarHeldUntil.put(shooterId, tick + ACTION_BAR_HOLD_TICKS);
        shooter.playSound(shooter.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.6f);

        protectedUntil.put(victimId, tick + settings.respawnDelayTicks() + settings.spawnProtectionTicks());
        world.spawnParticle(Particle.DUST, victim.getLocation().add(0.0, 1.0, 0.0), 24, 0.3, 0.5, 0.3, 0.0, ZAP);
        victim.playSound(victim.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 1.8f);
        victim.sendActionBar(messages.get("minigame.laser-tag-tagged", "player", shooter.getName()));
        actionBarHeldUntil.put(victimId, tick + ACTION_BAR_HOLD_TICKS);
        scope.later(settings.respawnDelayTicks(), () -> respawn(victimId));
        refreshHud();
    }

    private void respawn(UUID id) {
        Player player = scope.onlinePlayers().stream().filter(p -> p.getUniqueId().equals(id)).findFirst().orElse(null);
        if (player == null || !scores.isActive(id)) {
            return;
        }
        player.teleport(bestSpawn(player));
        player.setFallDistance(0.0f);
        player.setVelocity(new Vector());
    }

    /** Out of every rival's sight within the check range if possible, then as far from the nearest rival as possible. */
    private Location bestSpawn(Player victim) {
        List<Player> rivals = new ArrayList<>();
        for (Player player : scope.onlinePlayers()) {
            if (player != victim && scores.isActive(player.getUniqueId()) && player.getGameMode() != GameMode.SPECTATOR) {
                rivals.add(player);
            }
        }
        Location best = null;
        double bestDistance = -1.0;
        boolean bestHidden = false;
        for (Marker marker : layout.spawns()) {
            Location spawn = location(marker);
            double nearest = Double.MAX_VALUE;
            boolean hidden = true;
            for (Player rival : rivals) {
                nearest = Math.min(nearest, rival.getLocation().distanceSquared(spawn));
                hidden &= !sees(rival, spawn);
            }
            if (best == null || (hidden && !bestHidden) || (hidden == bestHidden && nearest > bestDistance)) {
                best = spawn;
                bestDistance = nearest;
                bestHidden = hidden;
            }
        }
        return best;
    }

    private boolean sees(Player rival, Location spawn) {
        Location eye = rival.getEyeLocation();
        Vector target = spawn.toVector().add(new Vector(0.0, 1.62, 0.0));
        Vector line = target.subtract(eye.toVector());
        double distance = line.length();
        if (distance > settings.spawnLosCheckBlocks()) {
            return false;
        }
        if (distance < 0.01) {
            return true;
        }
        return world.rayTraceBlocks(eye, line.multiply(1.0 / distance), distance, FluidCollisionMode.NEVER, true) == null;
    }

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        if (settings.meleeTag()
                && event.getEntity() instanceof Player victim
                && scores.isActive(attacker.getUniqueId())
                && !isProtected(attacker.getUniqueId())
                && taggable(victim)) {
            tag(attacker, victim);
        }
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (layout.jumpPads().isEmpty()) {
            return;
        }
        // Feet level with the pad top: standing or walking on it, not jumping over it
        Location to = event.getTo();
        for (Marker pad : layout.jumpPads()) {
            if (Math.abs(to.getX() - pad.x()) <= 1.0 && Math.abs(to.getZ() - pad.z()) <= 1.0
                    && Math.abs(to.getY() - pad.y()) < 0.1) {
                launch(player, pad);
                return;
            }
        }
    }

    private void launch(Player player, Marker pad) {
        UUID id = player.getUniqueId();
        if (tick < padLockedUntil.getOrDefault(id, 0L)) {
            return;
        }
        padLockedUntil.put(id, tick + PAD_LOCK_TICKS);
        double yaw = Math.toRadians(pad.yaw());
        player.setVelocity(new Vector(-Math.sin(yaw) * settings.jumpPadForward(), settings.jumpPadUp(),
                Math.cos(yaw) * settings.jumpPadForward()));
        world.playSound(player.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.8f, 1.4f);
        world.spawnParticle(Particle.CLOUD, player.getLocation(), 8, 0.4, 0.1, 0.4, 0.02);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        scores.leave(player.getUniqueId());
        refreshHud();
        if (scope.playerIds().size() < 2) {
            finish();
        }
    }

    private boolean taggable(Player target) {
        UUID id = target.getUniqueId();
        return scores.isActive(id) && !isProtected(id) && target.getGameMode() != GameMode.SPECTATOR;
    }

    private boolean isProtected(UUID id) {
        return tick < protectedUntil.getOrDefault(id, 0L);
    }

    private void refreshHud() {
        List<UUID> ranked = scores.ranked();
        List<MatchHud.Row> rows = new ArrayList<>(ranked.size());
        for (int i = 0; i < ranked.size(); i++) {
            UUID id = ranked.get(i);
            rows.add(new MatchHud.Row(id, Integer.toString(scores.score(id)), i + 1, !scores.isActive(id)));
        }
        hud.rows(rows);
    }

    private void finish() {
        scope.conclude(RankedResult.of(scores.ranked(), coinRewards, bonus, settings.streakBonusCap()));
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

    private ItemStack blaster() {
        ItemStack item = new ItemStack(Material.CARROT_ON_A_STICK);
        item.editMeta(meta -> {
            meta.displayName(messages.get("minigame.laser-tag-item-blaster"));
            meta.setItemModel(BLASTER_MODEL);
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(blasterKey, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    private boolean isBlaster(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(blasterKey, PersistentDataType.BYTE);
    }
}
