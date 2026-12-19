package dev.epicc.minigame;

import dev.epicc.bot.BotRoamer;
import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.sound.Sfx;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Hot Potato: everyone runs, and whoever holds a potato when the fuse ends is out. A potato is passed with a throw or
 * a punch. Bigger groups get several potatoes on the same fuse, and every round burns faster.
 */
public final class HotPotatoMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "hot_potato";
    /** A fresh holder has to run a moment before passing it on, so a punch cannot bounce straight back. */
    private static final MatchRules RULES = MatchRules.builder().inventoryLocked().build();
    private static final int PASS_DELAY_TICKS = 10;
    /** The fuse's last seconds, when the holder burns brighter. */
    private static final int LAST_SECONDS_TICKS = 60;
    private static final int TEA_SLOT = 1;
    private static final NamespacedKey TEA_MODEL = new NamespacedKey("mcparty", "milk_tea");
    private static final double BLAST_RADIUS = 7.0;
    private static final Title.Times CAUGHT_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(200));

    /** Held by {@code holder}; while it flies, that is the thrower, who gets it back after a miss. */
    private static final class Potato {
        private UUID holder;
        private Snowball flying;
        private int readyAt;
    }

    private final HotPotatoSettings settings;
    /** The arena of {@code settings}, or of a stored map. */
    private final MinigameArenaSpec arena;
    /** Spawn markers of a stored map; empty puts everyone on a ring round the arena spawn. */
    private final List<Marker> spawns;
    private final List<Integer> coinRewards;

    private final List<Potato> potatoes = new ArrayList<>();
    private final Map<UUID, Integer> teas = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private SlotBoundary boundary;
    private int round;
    private int tick;
    private int fuseLeft;
    private int fuseTicks;
    private int breakLeft;
    /** Holders show visual fire to the others (needs PacketEvents, see {@link MatchScope#hideOwnFire()}). */
    private boolean burning;

    public HotPotatoMinigame(HotPotatoSettings settings, MinigameArenaSpec arena, List<Marker> spawns,
                             List<Integer> coinRewards) {
        this.settings = settings;
        this.arena = arena;
        this.spawns = List.copyOf(spawns);
        this.coinRewards = coinRewards;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Hot Potato";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(arena);
    }

    @Override
    public MinigameSession createSession() {
        return new HotPotatoMinigame(settings, arena, spawns, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, RULES, done);
        elimination = new EliminationTracker(scope.playerIds(), coinRewards);
        if (elimination.aliveCount() < 2 || context.arena().isEmpty()) {
            scope.finish(elimination.result());
            return;
        }

        burning = scope.hideOwnFire();
        boundary = context.arena().get().playArea().boundary();
        place(context.arena().get().playArea().spawn());
        scope.onlinePlayers().forEach(player -> {
            speed(player, settings.runnerSpeedAmplifier());
            teas.put(player.getUniqueId(), settings.milkTeas());
            serveTea(player);
        });
        scope.onDetach(player -> player.setWorldBorder(null));
        scope.onClose(() -> scope.onlinePlayers().forEach(player -> player.setWorldBorder(null)));
        hud = MatchHud.attach(scope, displayName());
        hud.rows(elimination);
        IntroSequence.run(scope, displayName(), this::go, "minigame.hot-potato-started");
    }

    /** On the spawn markers, as far apart as the player count allows; without them on a ring round the spawn. */
    private void place(Location center) {
        List<Player> players = scope.onlinePlayers();
        if (spawns.isEmpty()) {
            ArenaSpawns.ring(players, center, settings.spawnRadius());
            return;
        }
        int[] picked = ArenaSpawns.spread(spawns.size(), players.size());
        for (int i = 0; i < players.size(); i++) {
            Marker spawn = spawns.get(picked[i]);
            players.get(i).teleport(new Location(center.getWorld(), spawn.x(), spawn.y(), spawn.z(), spawn.yaw(), 0.0f));
        }
    }

    private void go() {
        startRound();
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new HotPotatoBot(scope, elimination::isAlive, this::isHolder, BotRoamer.within(boundary)));
    }

    private void startRound() {
        round++;
        fuseTicks = settings.fuseTicks(round);
        fuseLeft = fuseTicks;
        List<UUID> alive = new ArrayList<>(elimination.alive());
        Collections.shuffle(alive);
        for (UUID id : alive.subList(0, settings.potatoes(alive.size()))) {
            Potato potato = new Potato();
            potatoes.add(potato);
            give(potato, id);
        }
    }

    private void tick() {
        tick++;
        if (breakLeft > 0) {
            if (--breakLeft == 0) {
                startRound();
            }
            return;
        }
        fuseLeft--;
        if (fuseLeft % 4 == 0) {
            hud.bar(messages.get("minigame.hot-potato-fuse", "seconds", Integer.toString(Math.ceilDiv(fuseLeft, 20))),
                    (float) fuseLeft / fuseTicks, fuseLeft > 100 ? BossBar.Color.YELLOW : BossBar.Color.RED);
        }
        boolean beep = fuseLeft % (fuseLeft > 100 ? 20 : fuseLeft > 40 ? 10 : 4) == 0;
        for (Potato potato : potatoes) {
            // A projectile can die without a hit event, such as outside the world
            if (potato.flying != null && !potato.flying.isValid()) {
                give(potato, potato.holder);
            }
            Location at = potato.flying != null ? potato.flying.getLocation() : locationOf(potato.holder);
            if (at == null) {
                continue;
            }
            // Forced: it marks who to run from, so a client on minimal particles must see it too
            boolean last = fuseLeft <= LAST_SECONDS_TICKS;
            at.getWorld().spawnParticle(Particle.FLAME, at, last ? 6 : 3, 0.2, 0.3, 0.2, 0.02, null, true);
            at.getWorld().spawnParticle(Particle.SMOKE, at, 2, 0.2, 0.3, 0.2, 0.01, null, true);
            if (last && fuseLeft % 4 == 0) {
                at.getWorld().spawnParticle(Particle.LAVA, at, 1, 0.2, 0.2, 0.2, 0.0, null, true);
            }
            if (beep) {
                scope.sounds().playAt(at, Sfx.GAME_HOT_POTATO_FUSE, 2.0f - 1.2f * fuseLeft / fuseTicks);
            }
        }
        if (fuseLeft <= 0) {
            explode();
        }
    }

    private static Location locationOf(UUID id) {
        Player player = Bukkit.getPlayer(id);
        return player == null ? null : player.getLocation().add(0.0, 1.2, 0.0);
    }

    private void explode() {
        List<UUID> burnt = potatoes.stream().map(potato -> potato.holder).toList();
        potatoes.forEach(HotPotatoMinigame::land);
        potatoes.clear();
        hud.clearBar();
        for (UUID id : burnt) {
            elimination.eliminate(id);
            Player holder = Bukkit.getPlayer(id);
            if (holder != null) {
                release(holder);
                blast(holder.getLocation().add(0.0, 1.0, 0.0));
            }
            scope.eliminate(id);
            scope.broadcast("minigame.hot-potato-exploded", MessageService.ph("player", scope.name(id)));
        }
        hud.rows(elimination);
        if (elimination.aliveCount() <= 1) {
            scope.conclude(elimination.result());
            return;
        }
        breakLeft = settings.breakTicks();
    }

    /** Whoever still stands near the holder is thrown back, unhurt. */
    private void blast(Location at) {
        World world = at.getWorld();
        world.spawnParticle(Particle.EXPLOSION_EMITTER, at, 5, 1.0, 1.0, 1.0, 0.1);
        world.spawnParticle(Particle.EXPLOSION, at, 25, 1.5, 1.5, 1.5, 0.2);
        world.spawnParticle(Particle.FLASH, at, 3, 0.5, 0.5, 0.5, 0.0, Color.WHITE);
        world.spawnParticle(Particle.LAVA, at, 30, 0.8, 0.8, 0.8, 0.1);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at, 20, 0.8, 0.8, 0.8, 0.05);
        scope.sounds().playAt(at, Sfx.GAME_HOT_POTATO_EXPLODE);
        for (UUID id : elimination.alive()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.getLocation().distanceSquared(at) < BLAST_RADIUS * BLAST_RADIUS) {
                Shove.push(scope, player, at, 1.1, 0.55);
            }
        }
    }

    private void give(Potato potato, UUID id) {
        potato.holder = id;
        potato.readyAt = tick + PASS_DELAY_TICKS;
        land(potato);
        Player player = Bukkit.getPlayer(id);
        if (player == null) {
            return;
        }
        player.getInventory().setItem(0, potatoItem("hot_potato"));
        player.getInventory().setHeldItemSlot(0);
        player.setGlowing(true);
        if (burning) {
            player.setVisualFire(TriState.TRUE);
        }
        player.setWorldBorder(redScreen(player));
        hud.mark(player, true);
        speed(player, settings.holderSpeedAmplifier());
        player.showTitle(Title.title(Component.empty(), messages.get("minigame.hot-potato-caught"), CAUGHT_TIMES));
        scope.sounds().play(player, Sfx.GAME_HOT_POTATO_CAUGHT);
    }

    /** Ends the flight, if any. */
    private static void land(Potato potato) {
        if (potato.flying != null) {
            potato.flying.remove();
            potato.flying = null;
        }
    }

    /** The former holder is an ordinary runner again. */
    private void release(Player player) {
        player.getInventory().setItem(0, null);
        player.setGlowing(false);
        player.setVisualFire(TriState.NOT_SET);
        player.setWorldBorder(null);
        hud.mark(player, false);
        speed(player, settings.runnerSpeedAmplifier());
    }

    private static void speed(Player player, int amplifier) {
        player.removePotionEffect(PotionEffectType.SPEED);
        if (amplifier >= 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, amplifier,
                    false, false, false));
        }
    }

    /** A far border with an even wider warning range tints the edges of the screen red. */
    private static WorldBorder redScreen(Player player) {
        WorldBorder border = Bukkit.createWorldBorder();
        border.setCenter(player.getLocation());
        border.setSize(2000.0);
        border.setWarningDistance(2500);
        return border;
    }

    /** {@code modelId} selects the flat in-hand model or the 3D thrown variant. */
    private ItemStack potatoItem(String modelId) {
        ItemStack item = new ItemStack(Material.BAKED_POTATO);
        item.editMeta(meta -> {
            meta.displayName(messages.get("minigame.hot-potato-item").decoration(TextDecoration.ITALIC, false));
            meta.setItemModel(new NamespacedKey("mcparty", modelId));
        });
        return item;
    }

    private boolean isHolder(UUID id) {
        return potatoes.stream().anyMatch(potato -> potato.holder.equals(id));
    }

    /** The potato this player can pass on right now, or null. */
    private Potato inHand(Player player) {
        for (Potato potato : potatoes) {
            if (potato.flying == null && potato.holder.equals(player.getUniqueId())) {
                return tick < potato.readyAt ? null : potato;
            }
        }
        return null;
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        // also keeps the barrels of the stalls shut
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
            return;
        }
        if (event.getMaterial() == Material.BAKED_POTATO) {
            throwPotato(event.getPlayer());
        } else if (event.getMaterial() == Material.HONEY_BOTTLE) {
            drinkTea(event.getPlayer());
        }
    }

    private void drinkTea(Player player) {
        UUID id = player.getUniqueId();
        int left = teas.getOrDefault(id, 0);
        if (left <= 0 || !elimination.isAlive(id)) {
            return;
        }
        teas.put(id, left - 1);
        serveTea(player);
        // Stronger and shorter than the running speed, so vanilla hands that back once the tea wears off
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, settings.milkTeaTicks(),
                settings.milkTeaAmplifier(), false, false, true));
        scope.sounds().playAt(player.getLocation(), Sfx.GAME_HOT_POTATO_TEA);
    }

    private void serveTea(Player player) {
        int left = teas.getOrDefault(player.getUniqueId(), 0);
        if (left <= 0) {
            player.getInventory().setItem(TEA_SLOT, null);
            return;
        }
        ItemStack tea = new ItemStack(Material.HONEY_BOTTLE, left);
        tea.editMeta(meta -> {
            meta.itemName(messages.get("minigame.hot-potato-item-tea"));
            meta.setItemModel(TEA_MODEL);
        });
        player.getInventory().setItem(TEA_SLOT, tea);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        throwPotato(event.getPlayer());
    }

    private void throwPotato(Player player) {
        Potato potato = inHand(player);
        if (potato == null) {
            return;
        }
        player.getInventory().setItem(0, null);
        Location eye = player.getEyeLocation();
        potato.flying = scope.track(eye.getWorld().spawn(eye, Snowball.class, snowball -> {
            snowball.setShooter(player);
            snowball.setItem(potatoItem("hot_potato_3d"));
            snowball.setVelocity(eye.getDirection().multiply(settings.throwVelocity()));
            snowball.setPersistent(false);
        }));
        scope.sounds().playAt(eye, Sfx.GAME_HOT_POTATO_THROW);
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        for (Potato potato : potatoes) {
            if (event.getEntity().equals(potato.flying)) {
                if (event.getHitEntity() instanceof Player target && canCatch(target)) {
                    pass(potato, shooter, target);
                } else {
                    give(potato, potato.holder);
                }
                return;
            }
        }
    }

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        Potato potato = inHand(attacker);
        if (potato != null && event.getEntity() instanceof Player target && canCatch(target)) {
            pass(potato, attacker, target);
        }
    }

    private boolean canCatch(Player target) {
        return elimination.isAlive(target.getUniqueId()) && !isHolder(target.getUniqueId());
    }

    private void pass(Potato potato, Player from, Player to) {
        release(from);
        give(potato, to.getUniqueId());
        Shove.push(scope, to, from.getLocation(), 0.5, 0.35);
        Location at = to.getLocation().add(0.0, 1.0, 0.0);
        at.getWorld().spawnParticle(Particle.CRIT, at, 20, 0.3, 0.5, 0.3, 0.3);
        scope.sounds().playAt(at, Sfx.COMBAT_SHOVE);
        scope.sounds().play(from, Sfx.GAME_HOT_POTATO_PASSED);
    }

    @Override
    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        elimination.eliminate(id);
        hud.rows(elimination);
        if (elimination.aliveCount() <= 1) {
            scope.conclude(elimination.result());
            return;
        }
        for (Potato potato : potatoes) {
            if (potato.holder.equals(id)) {
                List<UUID> free = elimination.alive().stream().filter(other -> !isHolder(other)).toList();
                if (free.isEmpty()) {
                    land(potato);
                    potatoes.remove(potato);
                } else {
                    give(potato, free.get((int) (Math.random() * free.size())));
                }
                return;
            }
        }
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }
}
