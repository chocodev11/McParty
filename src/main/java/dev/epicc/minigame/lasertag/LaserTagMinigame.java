package dev.epicc.minigame.lasertag;

import dev.epicc.bot.BotRoamer;
import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
import dev.epicc.minigame.IntroSequence;
import dev.epicc.minigame.MatchHud;
import dev.epicc.minigame.MatchListener;
import dev.epicc.minigame.MatchRules;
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
import dev.epicc.sound.Sfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Laser Tag: hitscan blasters, everyone against everyone. A tag sends the victim to a spawn out of sight but a short
 * run from the next rival; the most tags when the clock runs out wins.
 */
public final class LaserTagMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "laser_tag";
    private static final NamespacedKey BLASTER_MODEL = new NamespacedKey("mcparty", "laser_gun");
    private static final NamespacedKey SMOKE_MODEL = new NamespacedKey("mcparty", "smoke_grenade");
    private static final MatchRules RULES = MatchRules.builder().inventoryLocked().noCollision().noNameTags().build();
    private static final int SMOKE_SLOT = 1;
    /** Billboard quads per cloud: enough to hide a player from every side, few enough for many clouds at once. */
    private static final int SMOKE_PUFFS = 12;
    private static final int SMOKE_GROW_TICKS = 8;
    private static final int SMOKE_FADE_TICKS = 20;
    private static final int SMOKE_HISS_TICKS = 30;
    /** Whoever stands in a cloud cannot see out of it either; refreshed while they stay. */
    private static final int SMOKE_BLIND_TICKS = 30;
    /** A {@code " "} text display draws a 5 x 10 px background, 1/40 block per px: scale (8, 4) makes it 1 block square. */
    private static final float PUFF_SCALE_X = 8.0f;
    private static final float PUFF_SCALE_Y = 4.0f;
    private static final float BEAM_WIDTH = 0.06f;
    private static final int BEAM_TICKS = 3;
    private static final BlockData BEAM_BLOCK = Material.LIGHT_BLUE_CONCRETE.createBlockData();
    private static final Title.Times HIT_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(400), Duration.ofMillis(200));
    private static final Title.Times FRENZY_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ofMillis(300));
    private static final Particle.DustOptions ZAP = new Particle.DustOptions(Color.RED, 1.2f);
    private static final int PAD_LOCK_TICKS = 10;
    private static final double RESPAWN_DISTANCE = 25.0;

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
    private final List<Smoke> smokes = new ArrayList<>();
    private final List<Beam> beams = new ArrayList<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private ScoreTracker scores;
    private World world;
    private SlotBoundary boundary;
    private NamespacedKey blasterKey;
    private long tick;
    private int ticksLeft;

    /** A cloud and the display quads that draw it; {@code fading} once the quads are on their way out. */
    private static final class Smoke {
        private final Vector center;
        private final long until;
        private final List<TextDisplay> puffs;
        private boolean fading;

        private Smoke(Vector center, long until, List<TextDisplay> puffs) {
            this.center = center;
            this.until = until;
            this.puffs = puffs;
        }
    }

    private record Beam(BlockDisplay display, long until) {
    }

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
        scope = MatchScope.open(context, this, RULES, done);
        scores = new ScoreTracker(scope.playerIds());
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        PartyPlayArea area = context.arena().get().playArea();
        world = area.world();
        boundary = area.boundary();
        blasterKey = new NamespacedKey(context.plugin(), "laser_blaster");

        scope.onClose(() -> {
            smokes.forEach(smoke -> smoke.puffs.forEach(TextDisplay::remove));
            beams.forEach(beam -> beam.display().remove());
        });
        world.setTime(18000L);
        placePlayers();
        hud = MatchHud.attach(scope, displayName());
        hud.rows(scores);
        IntroSequence.run(scope, displayName(), this::go, "minigame.laser-tag-rules",
                MessageService.ph("frenzy", settings.frenzySeconds()));
    }

    /** Spawns are listed spot by spot round the quadrants, so the first n keep a small party apart. */
    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            player.teleport(location(layout.spawns().get(i % layout.spawns().size())));
            if (settings.nightVision()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,
                        PotionEffect.INFINITE_DURATION, 0, false, false, false));
            }
            if (settings.speedAmplifier() >= 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                        PotionEffect.INFINITE_DURATION, settings.speedAmplifier(), false, false, false));
            }
            player.getInventory().setItem(0, blaster());
            if (settings.smokeGrenades() > 0) {
                player.getInventory().setItem(SMOKE_SLOT, smokeGrenades());
            }
            player.getInventory().setHeldItemSlot(0);
            player.setLevel(0);
            player.setExp(1.0f);
        }
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new LaserTagBot(scope, this::taggable, this::clearOfSmoke, settings.range(),
                BotRoamer.within(boundary)));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        if (ticksLeft == settings.frenzySeconds() * 20) {
            startFrenzy();
        }
        if (!beams.isEmpty()) {
            beams.removeIf(beam -> {
                if (beam.until() > tick) {
                    return false;
                }
                beam.display().remove();
                return true;
            });
        }
        if (!smokes.isEmpty()) {
            tickSmoke();
        }
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (tick % 2 == 0) {
                long left = readyAt.getOrDefault(id, 0L) - tick;
                int length = cooldownLength.getOrDefault(id, 1);
                player.setExp(left <= 0 ? 1.0f : Math.clamp(1.0f - (float) left / length, 0.0f, 1.0f));
            }
            if (tick % 4 == 0 && isProtected(id)) {
                world.spawnParticle(Particle.END_ROD, player.getLocation().add(0.0, 1.0, 0.0), 3, 0.35, 0.5, 0.35, 0.0,
                        null, true);
            }
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    /** The last seconds count double, so nobody is out of reach. */
    private void startFrenzy() {
        Title title = Title.title(messages.get("minigame.laser-tag-frenzy-title"),
                messages.get("minigame.laser-tag-frenzy-subtitle"), FRENZY_TIMES);
        for (Player player : scope.onlinePlayers()) {
            player.showTitle(title);
            scope.sounds().play(player, Sfx.GAME_LASER_TAG_FRENZY);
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
        Vector origin = eye.toVector();
        double reach = hit != null ? hit.getHitPosition().distance(origin) : settings.range();
        double clear = clearDistance(origin, direction, reach);
        if (clear < reach) {
            hit = null;
        }
        drawBeam(origin, origin.clone().add(direction.clone().multiply(clear)));
        scope.sounds().playAt(eye, Sfx.GAME_LASER_TAG_SHOT);

        // The arena box clips the ray: a player pinned on its edge cannot be tagged from outside
        if (hit != null && hit.getHitEntity() instanceof Player victim && boundary.isInside(victim.getLocation())) {
            cooldown(shooter, settings.cooldownHitTicks());
            tag(shooter, victim);
        } else {
            cooldown(shooter, settings.cooldownMissTicks());
        }
    }

    /** How far the beam gets before a smoke cloud swallows it, at most {@code reach}. */
    private double clearDistance(Vector origin, Vector direction, double reach) {
        double radius2 = settings.smokeRadius() * settings.smokeRadius();
        double clear = reach;
        for (Smoke smoke : smokes) {
            Vector toCenter = smoke.center.clone().subtract(origin);
            double along = toCenter.dot(direction);
            double miss2 = toCenter.lengthSquared() - along * along;
            if (miss2 > radius2) {
                continue;
            }
            double half = Math.sqrt(radius2 - miss2);
            // A cloud entirely behind the shooter does not count; standing inside one blocks every shot
            if (along + half > 0.0) {
                clear = Math.min(clear, Math.max(0.0, along - half));
            }
        }
        return clear;
    }

    /** Whether a beam from one player's eyes to the other's would get through every cloud. */
    private boolean clearOfSmoke(Player from, Player to) {
        Vector origin = from.getEyeLocation().toVector();
        Vector line = to.getEyeLocation().toVector().subtract(origin);
        double reach = line.length();
        return reach < 0.01 || clearDistance(origin, line.multiply(1.0 / reach), reach) >= reach;
    }

    private void tickSmoke() {
        smokes.removeIf(smoke -> {
            if (smoke.until > tick) {
                return false;
            }
            smoke.puffs.forEach(TextDisplay::remove);
            return true;
        });
        double radius2 = settings.smokeRadius() * settings.smokeRadius();
        for (Smoke smoke : smokes) {
            long left = smoke.until - tick;
            if (!smoke.fading && left <= SMOKE_FADE_TICKS) {
                smoke.fading = true;
                for (TextDisplay puff : smoke.puffs) {
                    puff.setInterpolationDelay(0);
                    puff.setInterpolationDuration(SMOKE_FADE_TICKS);
                    puff.setBackgroundColor(puff.getBackgroundColor().setAlpha(0));
                }
            }
            Location center = smoke.center.toLocation(world);
            if (left % SMOKE_HISS_TICKS == 0) {
                scope.sounds().playAt(center, Sfx.GAME_LASER_TAG_SMOKE_HISS);
            }
            if (tick % 10 == 0) {
                world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center, 2, 1.0, 0.6, 1.0, 0.01);
                for (Player player : scope.onlinePlayers()) {
                    if (scores.isActive(player.getUniqueId())
                            && player.getEyeLocation().toVector().distanceSquared(smoke.center) <= radius2) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, SMOKE_BLIND_TICKS, 0,
                                false, false, false));
                    }
                }
            }
        }
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball grenade)) {
            return;
        }
        Location at = grenade.getLocation();
        smokes.add(new Smoke(at.toVector(), tick + settings.smokeTicks(), spawnPuffs(at)));
        scope.sounds().playAt(at, Sfx.GAME_LASER_TAG_SMOKE);
    }

    /**
     * Grey billboard quads spread through the cloud, opaque enough to hide whoever stands behind or in it. Unlike
     * particles they show on every client setting and at any distance. They grow in, then fade out at the end.
     */
    private List<TextDisplay> spawnPuffs(Location center) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double radius = settings.smokeRadius();
        List<TextDisplay> puffs = new ArrayList<>(SMOKE_PUFFS);
        float[] sizes = new float[SMOKE_PUFFS];
        for (int i = 0; i < SMOKE_PUFFS; i++) {
            Vector offset = new Vector(random.nextDouble(-1.0, 1.0), random.nextDouble(-0.6, 0.8),
                    random.nextDouble(-1.0, 1.0)).multiply(radius * 0.55);
            float size = (float) (radius * random.nextDouble(0.8, 1.2));
            sizes[i] = size;
            int tone = random.nextInt(-12, 13);
            puffs.add(world.spawn(center.clone().add(offset), TextDisplay.class, puff -> {
                puff.text(Component.text(" "));
                puff.setBillboard(Display.Billboard.CENTER);
                puff.setDefaultBackground(false);
                puff.setBackgroundColor(Color.fromARGB(230, 128 + tone, 130 + tone, 138 + tone));
                puff.setShadowed(false);
                puff.setSeeThrough(false);
                puff.setBrightness(new Display.Brightness(15, 15));
                puff.setTransformation(puffShape(size * 0.2f));
                puff.setPersistent(false);
            }));
        }
        // Changed a tick after the spawn, so the client grows them instead of jumping to the full size
        scope.later(2L, () -> {
            for (int i = 0; i < puffs.size(); i++) {
                TextDisplay puff = puffs.get(i);
                if (puff.isValid()) {
                    puff.setInterpolationDelay(0);
                    puff.setInterpolationDuration(SMOKE_GROW_TICKS);
                    puff.setTransformation(puffShape(sizes[i]));
                }
            }
        });
        return puffs;
    }

    /** A {@code size} block square, centred on the display (the text background hangs above its pivot). */
    private static Transformation puffShape(float size) {
        return new Transformation(new Vector3f(0.0f, -size / 2.0f, 0.0f), new Quaternionf(),
                new Vector3f(PUFF_SCALE_X * size, PUFF_SCALE_Y * size, 1.0f), new Quaternionf());
    }

    /**
     * One thin glowing bar from just ahead of the muzzle to where the beam stopped, for a few ticks: a single entity
     * instead of a particle every half block, and seen on every client setting.
     */
    private void drawBeam(Vector from, Vector to) {
        Vector line = to.clone().subtract(from);
        double length = line.length() - 0.75;
        if (length < 0.01) {
            return;
        }
        Vector direction = line.multiply(1.0 / (length + 0.75));
        Location start = from.clone().add(direction.clone().multiply(0.75)).toLocation(world);
        Quaternionf rotation = new Quaternionf().rotationTo(0.0f, 0.0f, 1.0f,
                (float) direction.getX(), (float) direction.getY(), (float) direction.getZ());
        // The block model spans 0..1 on each axis: shift it so the bar runs along the beam's centre line
        Vector3f centre = rotation.transform(new Vector3f(-BEAM_WIDTH / 2.0f, -BEAM_WIDTH / 2.0f, 0.0f));
        BlockDisplay bar = world.spawn(start, BlockDisplay.class, display -> {
            display.setBlock(BEAM_BLOCK);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setTransformation(new Transformation(centre, rotation,
                    new Vector3f(BEAM_WIDTH, BEAM_WIDTH, (float) length), new Quaternionf()));
            display.setPersistent(false);
        });
        beams.add(new Beam(bar, tick + BEAM_TICKS));
        world.spawnParticle(Particle.ELECTRIC_SPARK, to.getX(), to.getY(), to.getZ(), 6, 0.1, 0.1, 0.1, 0.2, null, true);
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
        int points = ticksLeft <= settings.frenzySeconds() * 20 ? settings.hitScore() * 2 : settings.hitScore();
        scores.score(shooterId, points, tick);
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
        shooter.showTitle(Title.title(Component.empty(), messages.get("minigame.laser-tag-points",
                "points", Integer.toString(points), "player", victim.getName()), HIT_TIMES));
        // one note higher for every tag of the streak
        scope.sounds().play(shooter, Sfx.COMBAT_HIT_CONFIRM, Math.min(2.0f, 1.0f + streak * 0.1f));

        protectedUntil.put(victimId, tick + settings.respawnDelayTicks() + settings.spawnProtectionTicks());
        Location middle = victim.getLocation().add(0.0, 1.0, 0.0);
        world.spawnParticle(Particle.DUST, middle, 40, 0.4, 0.6, 0.4, 0.0, ZAP, true);
        world.spawnParticle(Particle.FIREWORK, middle, 25, 0.1, 0.3, 0.1, 0.2);
        scope.sounds().playAt(middle, Sfx.GAME_LASER_TAG_ZAP);
        victim.playHurtAnimation(0.0f);
        scope.sounds().play(victim, Sfx.GAME_LASER_TAG_TAGGED);
        victim.sendActionBar(messages.get("minigame.laser-tag-tagged", "player", shooter.getName()));
        scope.later(settings.respawnDelayTicks(), () -> respawn(victimId));
        hud.rows(scores);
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

    /** Out of every rival's sight within the check range if possible, then closest to the respawn distance. */
    private Location bestSpawn(Player victim) {
        List<Player> rivals = new ArrayList<>();
        for (Player player : scope.onlinePlayers()) {
            if (player != victim && scores.isActive(player.getUniqueId()) && player.getGameMode() != GameMode.SPECTATOR) {
                rivals.add(player);
            }
        }
        return ArenaSpawns.safest(layout.spawns().stream().map(this::location).toList(), rivals,
                settings.spawnLosCheckBlocks(), RESPAWN_DISTANCE);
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
        scope.sounds().playAt(player.getLocation(), Sfx.GAME_LASER_TAG_JUMP_PAD);
        world.spawnParticle(Particle.CLOUD, player.getLocation(), 8, 0.4, 0.1, 0.4, 0.02);
    }

    @Override
    public void onQuit(Player player) {
        scores.leave(player.getUniqueId());
        hud.rows(scores);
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
            meta.itemName(messages.get("minigame.laser-tag-item-blaster"));
            meta.setItemModel(BLASTER_MODEL);
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(blasterKey, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    private ItemStack smokeGrenades() {
        ItemStack item = new ItemStack(Material.SNOWBALL, settings.smokeGrenades());
        item.editMeta(meta -> {
            meta.itemName(messages.get("minigame.laser-tag-item-smoke"));
            meta.setItemModel(SMOKE_MODEL);
        });
        return item;
    }

    private boolean isBlaster(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(blasterKey, PersistentDataType.BYTE);
    }
}
