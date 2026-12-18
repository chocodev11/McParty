package dev.epicc.minigame.brawl;

import dev.epicc.bot.BotRoamer;
import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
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
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.ScoreTracker;
import dev.epicc.minigame.brawl.BrawlScoring.Kill;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.party.PartyPlayArea;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.Vector;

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
 * Brawl: free for all with real damage. A blow that would kill sends the victim back to a spawn out of the rivals'
 * sight instead, whole and holding still for a moment; the kills, with a bonus in the pit and for ending a streak,
 * decide the match. A match plays either with swords and armour (the bow a side arm) or with a bow whose arrows kill.
 */
public final class BrawlMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "brawl";
    static final int SWORD_SLOT = 0;
    static final int BOW_SLOT = 1;
    /** Respawns aim for a spot about this far from the nearest rival. */
    private static final double RESPAWN_DISTANCE = 18.0;
    /** An arrow that did not land on a player stays in sight this long. */
    private static final int STUCK_ARROW_TICKS = 40;
    private static final int MAX_ARROWS = 64;
    private static final Color TUNIC = Color.fromRGB(0xFC, 0xCA, 0x32);
    private static final Title.Times POINT_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(500), Duration.ofMillis(200));

    private final BrawlSettings settings;
    private final ArenaMap map;
    private final BrawlLayout layout;
    private final List<Integer> coinRewards;
    private final KillCredit credit;
    private final BrawlScoring scoring;
    private final Map<UUID, Long> protectedUntil = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private ScoreTracker scores;
    private World world;
    private SlotBoundary boundary;
    private BrawlMode mode;
    private List<Location> spawnPoints;
    private long tick;
    private int ticksLeft;

    public BrawlMinigame(BrawlSettings settings, ArenaMap map, BrawlLayout layout, List<Integer> coinRewards) {
        this.settings = settings;
        this.map = map;
        this.layout = layout;
        this.coinRewards = coinRewards;
        this.credit = new KillCredit(settings.killCreditSeconds() * 20L);
        this.scoring = new BrawlScoring(settings.pitBonus(), settings.streakBounty());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Hỗn Chiến";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new BrawlMinigame(settings, map, layout, coinRewards);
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
        mode = settings.mode().resolve(ThreadLocalRandom.current());
        spawnPoints = layout.spawns().stream().map(this::location).toList();

        scope.lockInventory();
        placePlayers();
        hud = MatchHud.attach(scope, displayName(), true);
        hud.rows(scores);
        IntroSequence.run(scope, displayName(), this::go,
                mode == BrawlMode.BOW ? "minigame.brawl-rules-bow" : "minigame.brawl-rules-sword",
                MessageService.ph("arrows", settings.swordArrows()),
                MessageService.ph("kill_arrows", settings.killArrows()),
                MessageService.ph("pit", settings.pitBonus()),
                MessageService.ph("streak", settings.streakBounty()),
                MessageService.ph("seconds", Math.ceilDiv(settings.respawnHoldTicks(), 20)),
                MessageService.ph("heal", (int) settings.killHeal()));
    }

    /** Spawns are listed round the arena, so a small party is spread over it. */
    private void placePlayers() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        int[] picked = ArenaSpawns.spread(spawnPoints.size(), players.size());
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            player.teleport(spawnPoints.get(picked[i]));
            player.setGameMode(GameMode.ADVENTURE);
            giveKit(player, mode.arrowsOnRespawn(0, settings.swordArrows()));
        }
    }

    /** The arrows ride in the off hand, where the bow finds them first and the player always sees the count. */
    private void giveKit(Player player, int arrows) {
        PlayerInventory inventory = player.getInventory();
        boolean sword = mode == BrawlMode.SWORD;
        inventory.setItem(SWORD_SLOT, unbreakable(sword ? Material.IRON_SWORD : Material.WOODEN_SWORD));
        inventory.setItem(BOW_SLOT, unbreakable(Material.BOW));
        inventory.setItemInOffHand(new ItemStack(Material.ARROW, arrows));
        if (sword) {
            ItemStack tunic = new ItemStack(Material.LEATHER_CHESTPLATE);
            tunic.editMeta(LeatherArmorMeta.class, meta -> {
                meta.setColor(TUNIC);
                meta.setUnbreakable(true);
            });
            inventory.setChestplate(tunic);
        }
        inventory.setHeldItemSlot(SWORD_SLOT);
    }

    private static ItemStack unbreakable(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setUnbreakable(true));
        return item;
    }

    static int arrows(Player player) {
        ItemStack held = player.getInventory().getItemInOffHand();
        return held.getType() == Material.ARROW ? held.getAmount() : 0;
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new BrawlBot(scope, this::fightable, BotRoamer.within(boundary)));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            if (player.getY() < layout.fallY() && scores.isActive(id)) {
                die(player, credit.killer(id, tick).orElse(null));
            } else if (tick % 4 == 0 && isProtected(id)) {
                world.spawnParticle(Particle.END_ROD, player.getLocation().add(0.0, 1.0, 0.0), 3, 0.35, 0.5, 0.35, 0.0);
            }
        }
        if (ticksLeft <= 0) {
            finish();
        }
    }

    @Override
    public void onDamaged(Player victim, EntityDamageEvent event) {
        UUID id = victim.getUniqueId();
        if (event.isCancelled() || !scores.isActive(id)) {
            return;
        }
        DamageSource source = event.getDamageSource();
        Entity cause = source.getCausingEntity();
        boolean arrow = source.getDirectEntity() instanceof AbstractArrow;
        if (cause == victim && arrow) {
            event.setCancelled(true);
            return;
        }
        Player attacker = cause instanceof Player player && player != victim ? player : null;
        if (attacker != null) {
            // Whoever strikes gives up their protection
            protectedUntil.remove(attacker.getUniqueId());
        }
        if (isProtected(id)) {
            event.setCancelled(true);
            return;
        }
        if (attacker != null) {
            credit.hit(id, attacker.getUniqueId(), tick);
        }
        if (!(mode == BrawlMode.BOW && arrow) && event.getFinalDamage() < victim.getHealth()) {
            return;
        }
        event.setCancelled(true);
        die(victim, attacker != null ? attacker.getUniqueId() : credit.killer(id, tick).orElse(null));
    }

    private void die(Player victim, UUID killerId) {
        UUID id = victim.getUniqueId();
        Player killer = killerId != null && scores.isActive(killerId) ? Bukkit.getPlayer(killerId) : null;
        Location at = victim.getLocation();
        scores.hitBy(id);
        bounty(victim, false);
        if (killer == null) {
            scoring.died(id);
            scope.broadcast("minigame.brawl-death", MessageService.ph("player", victim.getName()));
        } else {
            reward(killer, victim, scoring.kill(killerId, id, layout.inPit(at.getX(), at.getZ(), settings.pitRadius())));
        }
        world.spawnParticle(Particle.CLOUD, at.clone().add(0.0, 1.0, 0.0), 20, 0.3, 0.5, 0.3, 0.02);
        world.playSound(at, Sound.ENTITY_PLAYER_DEATH, 0.8f, 1.2f);
        hud.rows(scores);
        respawn(victim, killer);
    }

    private void reward(Player killer, Player victim, Kill kill) {
        UUID killerId = killer.getUniqueId();
        scores.score(killerId, kill.points(), tick);
        String feed = kill.bounty() ? "minigame.brawl-bounty" : kill.pit() ? "minigame.brawl-kill-pit" : "minigame.brawl-kill";
        scope.broadcast(feed, MessageService.ph("killer", killer.getName()), MessageService.ph("player", victim.getName()),
                MessageService.ph("points", kill.points()), MessageService.ph("streak", kill.broken()));
        if (kill.streak() >= settings.streakBounty()) {
            bounty(killer, true);
            if ((kill.streak() - settings.streakBounty()) % 2 == 0) {
                scope.broadcast("minigame.brawl-streak", MessageService.ph("player", killer.getName()),
                        MessageService.ph("streak", kill.streak()));
            }
        }
        killer.setHealth(Math.min(killer.getHealth() + settings.killHeal(),
                killer.getAttribute(Attribute.MAX_HEALTH).getValue()));
        int arrows = mode.arrowsForKill(settings.killArrows());
        if (arrows > 0) {
            killer.getInventory().setItemInOffHand(new ItemStack(Material.ARROW, Math.min(MAX_ARROWS, arrows(killer) + arrows)));
        }
        killer.showTitle(Title.title(Component.empty(), messages.get("minigame.brawl-points",
                "points", Integer.toString(kill.points()), "player", victim.getName()), POINT_TIMES));
        killer.playSound(killer, Sound.ENTITY_ARROW_HIT_PLAYER, 0.8f, Math.min(2.0f, 1.0f + kill.streak() * 0.1f));
    }

    /** A streak worth a bounty glows red, so everyone can find whoever is worth hunting. */
    private void bounty(Player player, boolean on) {
        player.setGlowing(on);
        hud.mark(player, on);
    }

    /** Back on their feet at a spawn out of the rivals' sight; nobody can touch them until they strike or it wears off. */
    private void respawn(Player victim, Player killer) {
        List<Player> rivals = new ArrayList<>();
        for (Player player : scope.onlinePlayers()) {
            if (player != victim && scores.isActive(player.getUniqueId()) && player.getGameMode() != GameMode.SPECTATOR) {
                rivals.add(player);
            }
        }
        victim.setHealth(victim.getAttribute(Attribute.MAX_HEALTH).getValue());
        victim.setFireTicks(0);
        victim.setFallDistance(0.0f);
        victim.setVelocity(new Vector());
        victim.teleport(ArenaSpawns.safest(spawnPoints, rivals, settings.spawnLosCheckBlocks(), RESPAWN_DISTANCE));
        giveKit(victim, mode.arrowsOnRespawn(arrows(victim), settings.swordArrows()));
        protectedUntil.put(victim.getUniqueId(), tick + settings.respawnHoldTicks() + settings.spawnProtectionTicks());
        if (killer != null) {
            victim.sendActionBar(messages.get("minigame.brawl-down-by", "player", killer.getName()));
        }
        scope.hold(victim, settings.respawnHoldTicks(), messages.get("minigame.brawl-down"));
    }

    @Override
    public void onShootBow(Player shooter, EntityShootBowEvent event) {
        protectedUntil.remove(shooter.getUniqueId());
        if (event.getProjectile() instanceof AbstractArrow arrow) {
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        }
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (event.getEntity() instanceof AbstractArrow arrow) {
            scope.later(STUCK_ARROW_TICKS, arrow::remove);
        }
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onPickupItem(Player player, EntityPickupItemEvent event) {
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

    boolean fightable(Player target) {
        UUID id = target.getUniqueId();
        return scores.isActive(id) && !isProtected(id) && target.getGameMode() != GameMode.SPECTATOR;
    }

    private boolean isProtected(UUID id) {
        return tick < protectedUntil.getOrDefault(id, 0L);
    }

    private void finish() {
        scope.conclude(RankedResult.of(scores.ranked(), coinRewards, Map.of(), 0));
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
