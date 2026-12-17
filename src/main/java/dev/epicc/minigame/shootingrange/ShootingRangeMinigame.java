package dev.epicc.minigame.shootingrange;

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
import dev.epicc.minigame.PowerUpBox;
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.RecordKind;
import dev.epicc.minigame.ScoreTracker;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Band;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout.Rail;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Axolotl;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.TropicalFish;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Shooting Range: one shared gallery of animals in pens and monsters, swimmers and flyers on rails. The first arrow
 * to reach a target takes it; villagers cost points and a golden zombie on a short fast run pays coins.
 */
public final class ShootingRangeMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "shooting_range";
    private static final int PEN_CAPACITY = 2;
    /** Pen animals spawn this far either way of their spot; a cow is 0.9 wide and must clear the fence. */
    static final double PEN_SPREAD = 1.0;
    private static final double PEN_LEASH_SQUARED = 36.0;
    private static final int RAIL_STEP_TICKS = 2;
    private static final int POPUP_TICKS = 20;
    private static final int STUCK_ARROW_TICKS = 20;
    private static final float POWERUP_SCALE = 0.8f;
    private static final NamespacedKey BOW_MODEL = new NamespacedKey("mcparty", "range_bow");

    private final ShootingRangeSettings settings;
    private final ArenaMap map;
    private final ShootingRangeLayout layout;
    private final List<Integer> coinRewards;

    /** Live targets by entity id; removing one is what makes the first arrow the only one that scores. */
    private final Map<UUID, Target> targets = new HashMap<>();
    private final Map<UUID, Marker> homes = new HashMap<>();
    private final Map<UUID, Integer> shots = new HashMap<>();
    private final Map<UUID, Integer> bonus = new HashMap<>();
    private final Map<UUID, Long> doubleUntil = new HashMap<>();
    private final Map<UUID, Long> rapidUntil = new HashMap<>();
    private final Map<Marker, PowerUpBox> pads = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private ScoreTracker scores;
    private World world;
    private long tick;
    private int ticksLeft;

    private static final class Target {
        private final Mob mob;
        private final TargetKind kind;
        /** Pen spot, or null on a rail. */
        private final Marker pen;
        private final Rail rail;
        private final double step;
        private final float yaw;
        private final long expiresAt;
        private double progress;
        private int direction;

        private Target(Mob mob, TargetKind kind, Marker pen, Rail rail, double speed, long expiresAt) {
            this.mob = mob;
            this.kind = kind;
            this.pen = pen;
            this.rail = rail;
            this.expiresAt = expiresAt;
            if (rail == null) {
                this.step = 0.0;
                this.yaw = 0.0f;
                return;
            }
            double dx = rail.end().x() - rail.start().x();
            double dz = rail.end().z() - rail.start().z();
            double dy = rail.end().y() - rail.start().y();
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            this.step = length < 0.1 ? 0.0 : speed * RAIL_STEP_TICKS / length;
            this.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        }
    }

    public ShootingRangeMinigame(ShootingRangeSettings settings, ArenaMap map, ShootingRangeLayout layout,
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
        return "Shooting Range";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new ShootingRangeMinigame(settings, map, layout, coinRewards);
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
        world = context.arena().get().playArea().world();

        scope.protectFromDamage();
        scope.lockInventory();
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), false);
        hud.rows(scores);
        // The field fills before the countdown and stands still until GO
        refill();
        IntroSequence.run(scope, displayName(), this::go, "minigame.shooting-range-started");
    }

    /** Marks are listed from the axis outwards, so a small party stands in the middle. */
    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        ItemStack bow = bow();
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Marker home = layout.spawns().get(i % layout.spawns().size());
            homes.put(player.getUniqueId(), home);
            player.teleport(location(home));
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().setItem(0, bow.clone());
            player.getInventory().setItem(9, new ItemStack(Material.ARROW));
            player.getInventory().setHeldItemSlot(0);
        }
    }

    private void go() {
        for (Target target : targets.values()) {
            if (target.pen != null) {
                target.mob.setAware(true);
            }
        }
        ticksLeft = settings.durationSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new ShootingRangeBot(() -> targets.values().stream()
                .filter(target -> target.kind != TargetKind.VILLAGER && target.mob.isValid())
                .map(target -> target.mob).toList()));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        if (tick % RAIL_STEP_TICKS == 0) {
            moveRails();
        }
        if (tick % settings.refreshTicks() == 0) {
            leashPens();
            refill();
        }
        if (tick % (settings.goldenIntervalSeconds() * 20L) == 0) {
            spawnGolden();
        }
        if (tick % (settings.powerUpIntervalSeconds() * 20L) == 0) {
            spawnPowerUp();
        }
        if (tick % 10 == 0) {
            for (Player player : scope.onlinePlayers()) {
                showEffects(player);
            }
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    private void moveRails() {
        Iterator<Target> it = targets.values().iterator();
        while (it.hasNext()) {
            Target target = it.next();
            if (target.rail == null) {
                continue;
            }
            // Golden runs time out; any rider pushed off the world by something else is dropped
            if (tick >= target.expiresAt || !target.mob.isValid()) {
                it.remove();
                poof(target);
                continue;
            }
            target.progress += target.direction * target.step;
            if (target.progress >= 1.0 || target.progress <= 0.0) {
                target.progress = Math.clamp(target.progress, 0.0, 1.0);
                target.direction = -target.direction;
            }
            target.mob.teleport(railPoint(target));
        }
    }

    private Location railPoint(Target target) {
        Marker a = target.rail.start();
        Marker b = target.rail.end();
        double p = target.progress;
        return new Location(world, a.x() + (b.x() - a.x()) * p, a.y() + (b.y() - a.y()) * p,
                a.z() + (b.z() - a.z()) * p, target.direction > 0 ? target.yaw : target.yaw + 180.0f, 0.0f);
    }

    /** Animals that got out of a pen with no fence go back to their spot. */
    private void leashPens() {
        for (Target target : targets.values()) {
            if (target.pen != null && target.mob.getLocation().distanceSquared(location(target.pen)) > PEN_LEASH_SQUARED) {
                target.mob.teleport(location(target.pen));
            }
        }
    }

    /** Tops the field up to base + per player alive targets, golden runs not counted. */
    private void refill() {
        int wanted = Math.min(settings.targetsCap(),
                settings.targetsBase() + settings.targetsPerPlayer() * scope.playerIds().size());
        Map<Marker, Integer> penCounts = new HashMap<>();
        Set<Rail> usedRails = new HashSet<>();
        int alive = 0;
        for (Target target : targets.values()) {
            if (target.kind == TargetKind.GOLDEN_ZOMBIE) {
                continue;
            }
            alive++;
            if (target.pen != null) {
                penCounts.merge(target.pen, 1, Integer::sum);
            } else {
                usedRails.add(target.rail);
            }
        }
        // Each free pen place and each free rail is one equal chance
        List<Marker> freePens = new ArrayList<>();
        for (Marker pen : layout.pens()) {
            for (int i = penCounts.getOrDefault(pen, 0); i < PEN_CAPACITY; i++) {
                freePens.add(pen);
            }
        }
        List<Rail> freeRails = new ArrayList<>(layout.rails());
        freeRails.removeAll(usedRails);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        while (alive < wanted && !(freePens.isEmpty() && freeRails.isEmpty())) {
            int pick = random.nextInt(freePens.size() + freeRails.size());
            if (pick < freePens.size()) {
                Marker pen = freePens.remove(pick);
                TargetKind kind = TargetKind.roll(Band.PEN, settings.penaltyPercent(), random);
                Location at = location(pen).add(random.nextDouble(-PEN_SPREAD, PEN_SPREAD), 0.0,
                        random.nextDouble(-PEN_SPREAD, PEN_SPREAD));
                at.setYaw(random.nextFloat() * 360.0f);
                add(new Target(spawnMob(kind, at, false), kind, pen, null, 0.0, Long.MAX_VALUE));
            } else {
                Rail rail = freeRails.remove(pick - freePens.size());
                TargetKind kind = TargetKind.roll(rail.band(), settings.penaltyPercent(), random);
                Target target = new Target(spawnMob(kind, location(rail.start()), true), kind, null, rail,
                        settings.railSpeed(), Long.MAX_VALUE);
                target.progress = random.nextDouble();
                target.direction = random.nextBoolean() ? 1 : -1;
                target.mob.teleport(railPoint(target));
                add(target);
            }
            alive++;
        }
    }

    private void spawnGolden() {
        if (layout.goldens().isEmpty()) {
            return;
        }
        Marker center = layout.goldens().get(ThreadLocalRandom.current().nextInt(layout.goldens().size()));
        double yaw = Math.toRadians(center.yaw());
        double dx = -Math.sin(yaw) * settings.goldenRunHalfLength();
        double dz = Math.cos(yaw) * settings.goldenRunHalfLength();
        Rail run = new Rail(
                new Marker("rail_start", center.x() - dx, center.y(), center.z() - dz, center.yaw()),
                new Marker("rail_end", center.x() + dx, center.y(), center.z() + dz, center.yaw()),
                Band.WALK);
        Target target = new Target(spawnMob(TargetKind.GOLDEN_ZOMBIE, location(run.start()), true),
                TargetKind.GOLDEN_ZOMBIE, null, run, settings.goldenSpeed(),
                tick + settings.goldenLifetimeSeconds() * 20L);
        add(target);
        world.spawnParticle(Particle.WAX_ON, target.mob.getLocation().add(0.0, 1.0, 0.0), 20, 0.4, 0.8, 0.4, 0.0);
        for (Player player : scope.onlinePlayers()) {
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.5f);
        }
    }

    private void add(Target target) {
        scope.track(target.mob);
        targets.put(target.mob.getUniqueId(), target);
    }

    /** Pen animals walk once the match is live; rail riders never think and are moved by {@link #moveRails()}. */
    private Mob spawnMob(TargetKind kind, Location at, boolean onRail) {
        Class<? extends Mob> type = switch (kind) {
            case CHICKEN -> Chicken.class;
            case SHEEP, COLORED_SHEEP -> Sheep.class;
            case PIG -> Pig.class;
            case COW -> Cow.class;
            case ZOMBIE, GOLDEN_ZOMBIE -> Zombie.class;
            case SKELETON -> Skeleton.class;
            case AXOLOTL -> Axolotl.class;
            case TROPICAL_FISH -> TropicalFish.class;
            case BAT -> Bat.class;
            case PARROT -> Parrot.class;
            case VILLAGER -> Villager.class;
        };
        return world.spawn(at, type, false, mob -> {
            mob.setPersistent(false);
            mob.setRemoveWhenFarAway(false);
            mob.setCanPickupItems(false);
            mob.setAware(!onRail && tick > 0);
            mob.setGravity(!onRail);
            dress(kind, mob);
        });
    }

    private static void dress(TargetKind kind, Mob mob) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        switch (mob) {
            case Sheep sheep -> {
                DyeColor[] colors = DyeColor.values();
                sheep.setColor(kind == TargetKind.COLORED_SHEEP
                        ? colors[1 + random.nextInt(colors.length - 1)] : DyeColor.WHITE);
            }
            case Axolotl axolotl -> axolotl.setVariant(Axolotl.Variant.values()[random.nextInt(Axolotl.Variant.values().length)]);
            case Parrot parrot -> parrot.setVariant(Parrot.Variant.values()[random.nextInt(Parrot.Variant.values().length)]);
            case Bat bat -> bat.setAwake(true);
            case Skeleton skeleton -> skeleton.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
            case Zombie zombie when kind == TargetKind.GOLDEN_ZOMBIE -> {
                EntityEquipment equipment = zombie.getEquipment();
                equipment.setHelmet(new ItemStack(Material.GOLDEN_HELMET));
                equipment.setChestplate(new ItemStack(Material.GOLDEN_CHESTPLATE));
                equipment.setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS));
                equipment.setBoots(new ItemStack(Material.GOLDEN_BOOTS));
                zombie.setGlowing(true);
            }
            default -> {
            }
        }
    }

    @Override
    public void onShootBow(Player shooter, EntityShootBowEvent event) {
        UUID id = shooter.getUniqueId();
        shots.merge(id, 1, Integer::sum);
        Entity projectile = scope.track(event.getProjectile());
        float force = event.getForce();
        if (tick < rapidUntil.getOrDefault(id, 0L) && force > 0.0f && force < 1.0f) {
            float boosted = rapidForce(force);
            projectile.setVelocity(projectile.getVelocity().multiply(boosted / force));
            if (boosted >= 1.0f && projectile instanceof AbstractArrow arrow) {
                arrow.setCritical(true);
            }
        }
    }

    /**
     * Bow force as if the string had been drawn twice as long. Vanilla force is {@code (t^2 + 2t) / 3} for the
     * drawn fraction {@code t} of a full draw.
     */
    static float rapidForce(float force) {
        double drawn = Math.sqrt(1.0 + 3.0 * force) - 1.0;
        double doubled = Math.min(1.0, drawn * 2.0);
        return (float) ((doubled * doubled + 2.0 * doubled) / 3.0);
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        Entity arrow = event.getEntity();
        Entity hit = event.getHitEntity();
        if (hit == null) {
            scope.later(STUCK_ARROW_TICKS, arrow::remove);
            return;
        }
        // No arrow damages anything here: a target is taken, anyone else is passed through
        event.setCancelled(true);
        arrow.remove();
        Target target = targets.remove(hit.getUniqueId());
        if (target != null) {
            take(shooter, target);
        }
    }

    private void take(Player shooter, Target target) {
        UUID id = shooter.getUniqueId();
        int points = settings.points(target.kind);
        if (points > 0 && tick < doubleUntil.getOrDefault(id, 0L)) {
            points *= 2;
        }
        scores.score(id, points, tick);
        Location at = target.mob.getLocation().add(0.0, target.mob.getHeight() + 0.3, 0.0);
        popup(at, points);
        poof(target);
        if (target.kind == TargetKind.GOLDEN_ZOMBIE) {
            bonus.merge(id, settings.goldenCoins(), Integer::sum);
            messages.send(shooter, "minigame.shooting-range-golden-hit", "coins", Integer.toString(settings.goldenCoins()));
            shooter.playSound(shooter, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.6f);
        } else if (points < 0) {
            shooter.playSound(shooter, Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        } else {
            shooter.playSound(shooter, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        }
        hud.rows(scores);
    }

    /** "+3" floating up from where the target stood. */
    private void popup(Location at, int points) {
        Component text = points < 0
                ? messages.get("minigame.shooting-range-popup-loss", "points", Integer.toString(points))
                : messages.get("minigame.shooting-range-popup-gain", "points", Integer.toString(points));
        TextDisplay display = scope.track(world.spawn(at, TextDisplay.class, spawned -> {
            spawned.text(text);
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setPersistent(false);
            spawned.setTeleportDuration(POPUP_TICKS);
        }));
        scope.later(1L, () -> display.teleport(at.clone().add(0.0, 1.2, 0.0)));
        scope.later(POPUP_TICKS + 1L, display::remove);
    }

    private void poof(Target target) {
        world.spawnParticle(Particle.POOF, target.mob.getLocation().add(0.0, target.mob.getHeight() / 2.0, 0.0),
                10, 0.2, 0.2, 0.2, 0.02);
        target.mob.remove();
    }

    private void spawnPowerUp() {
        pads.values().removeIf(box -> !box.active());
        List<Marker> free = new ArrayList<>(layout.pickups());
        free.removeAll(pads.keySet());
        if (free.isEmpty() || pads.size() >= settings.powerUpMax()) {
            return;
        }
        Marker pad = free.get(ThreadLocalRandom.current().nextInt(free.size()));
        Location center = location(pad).add(0.0, 0.8, 0.0);
        pads.put(pad, PowerUpBox.spawn(scope, center, POWERUP_SCALE, 0L, this::collect));
        world.playSound(center, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.6f);
    }

    /** Power-ups work the moment they are touched. */
    private void collect(Player player) {
        UUID id = player.getUniqueId();
        if (ThreadLocalRandom.current().nextBoolean()) {
            doubleUntil.put(id, tick + settings.doublePointsSeconds() * 20L);
            messages.send(player, "minigame.shooting-range-double-points",
                    "seconds", Integer.toString(settings.doublePointsSeconds()));
        } else {
            rapidUntil.put(id, tick + settings.rapidFireSeconds() * 20L);
            messages.send(player, "minigame.shooting-range-rapid-fire",
                    "seconds", Integer.toString(settings.rapidFireSeconds()));
        }
        world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.8f);
    }

    /** Only running power-ups; the score is in the sidebar. */
    private void showEffects(Player player) {
        UUID id = player.getUniqueId();
        List<Component> effects = new ArrayList<>(2);
        long doubleLeft = doubleUntil.getOrDefault(id, 0L) - tick;
        if (doubleLeft > 0) {
            effects.add(messages.get("minigame.shooting-range-effect-double",
                    "seconds", Long.toString((doubleLeft + 19) / 20)));
        }
        long rapidLeft = rapidUntil.getOrDefault(id, 0L) - tick;
        if (rapidLeft > 0) {
            effects.add(messages.get("minigame.shooting-range-effect-rapid",
                    "seconds", Long.toString((rapidLeft + 19) / 20)));
        }
        if (!effects.isEmpty()) {
            player.sendActionBar(Component.join(JoinConfiguration.separator(Component.text("   ")), effects));
        }
    }

    private int accuracy(UUID id) {
        int fired = shots.getOrDefault(id, 0);
        return fired == 0 ? 0 : Math.round(100.0f * scores.hits(id) / fired);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        if (layout.deck().contains(to.getX(), to.getY(), to.getZ())) {
            return;
        }
        Marker home = homes.get(event.getPlayer().getUniqueId());
        if (home != null) {
            event.getPlayer().teleport(location(home));
        }
    }

    @Override
    public void onTrackedDamage(EntityDamageEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onTrackedTarget(EntityTargetEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onTrackedCombust(EntityCombustEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        scores.leave(player.getUniqueId());
        hud.rows(scores);
        if (scope.playerIds().size() < 2) {
            finish();
        }
    }

    private void finish() {
        for (Target target : targets.values()) {
            poof(target);
        }
        targets.clear();
        Map<UUID, Long> records = new HashMap<>();
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (scores.score(id) > 0) {
                records.put(id, (long) scores.score(id));
            }
            int fired = shots.getOrDefault(id, 0);
            if (fired >= settings.accuracyMinShots() && scores.hits(id) >= settings.accuracyMinRatio() * fired) {
                bonus.merge(id, settings.accuracyCoins(), Integer::sum);
                messages.send(player, "minigame.shooting-range-accuracy-bonus",
                        "coins", Integer.toString(settings.accuracyCoins()), "accuracy", Integer.toString(accuracy(id)));
            }
        }
        scope.conclude(RankedResult.of(scores.ranked(), coinRewards, bonus, settings.bonusCoinCap())
                .withRecords(RecordKind.SCORE, records));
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

    private ItemStack bow() {
        ItemStack item = new ItemStack(Material.BOW);
        item.editMeta(meta -> {
            meta.itemName(messages.get("minigame.shooting-range-item-bow"));
            meta.setItemModel(BOW_MODEL);
            meta.setUnbreakable(true);
            // Infinity keeps the one arrow; the enchantment stays out of sight
            meta.addEnchant(Enchantment.INFINITY, 1, true);
            meta.setEnchantmentGlintOverride(false);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        return item;
    }
}
