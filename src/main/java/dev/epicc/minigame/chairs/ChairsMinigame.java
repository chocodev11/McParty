package dev.epicc.minigame.chairs;

import dev.epicc.bot.BotRoamer;
import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaSpawns;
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
import dev.epicc.minigame.Shove;
import dev.epicc.minigame.chairs.ChairsRules.Claim;
import dev.epicc.minigame.chairs.ChairsRules.Claimant;
import dev.epicc.minigame.chairs.ChairsRules.Spot;
import dev.epicc.minigame.chairs.ChairsRules.Unseated;
import dev.epicc.minigame.greybox.Blocks;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.party.PartyPlayArea;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.SoundStop;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Musical Chairs: the music plays and everyone walks, shoving a little; when it stops, chairs grow out of the floor,
 * fewer than the players, and whoever has no chair when the grab is over is out. The last one sitting wins.
 * <p>
 * A chair is a stair block display with an invisible marker armor stand on it, and sitting is riding that stand,
 * which vanilla undoes the moment the rider sneaks. That is a rule of the game: the chair is free again and
 * the one who left it cannot take another this round.
 */
public final class ChairsMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "musical_chairs";
    private static final String CHAIR_BLOCK = "minecraft:cherry_stairs";
    /** The hips of a rider sit where the stand is, so the stand is level with the lower half of the stair. */
    private static final double SEAT_HEIGHT = 0.5;
    /** The stand is pushed this far to the front of the cell, clear of the back of the stair. */
    private static final double SEAT_AHEAD = 0.2;
    private static final Color FREE_GLOW = Color.fromRGB(0xfc, 0xca, 0x32);
    private static final Color TAKEN_GLOW = Color.fromRGB(0xe0, 0x40, 0x40);
    private static final int GROW_TICKS = 6;
    /** Same spacing as the other shoving games, so a pile-on is not one long throw. */
    private static final int SHOVE_IMMUNITY_TICKS = 8;
    /** Radius of the ring the players start on when the map has no spawn markers. */
    private static final double SPAWN_RING = 6.0;
    private static final float MUSIC_VOLUME = 1.0f;
    private static final Title.Times CUE_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(250));

    private enum Phase { MUSIC, ARMING, CLAIM, RESULT }

    /** One chair of the round: the block you see and the stand you ride. */
    private static final class Seat {
        private final Marker marker;
        private final ArmorStand stand;
        private final BlockDisplay chair;
        private UUID occupant;

        private Seat(Marker marker, ArmorStand stand, BlockDisplay chair) {
            this.marker = marker;
            this.stand = stand;
            this.chair = chair;
        }
    }

    private final ChairsSettings settings;
    private final ArenaMap map;
    private final ChairsLayout layout;
    private final List<Integer> coinRewards;

    private final List<Seat> seats = new ArrayList<>();
    private final Map<UUID, Seat> seated = new HashMap<>();
    /** Players who left their chair this round: they cannot take another. */
    private final Set<UUID> leavers = new HashSet<>();
    private final Map<UUID, Long> shovableAt = new HashMap<>();

    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private World world;
    private SlotBoundary boundary;
    private Phase phase = Phase.MUSIC;
    private long tick;
    private int ticksLeft;
    private int phaseLeft;
    private int round;
    private int shownSeats = -1;
    private Component claimLabel = Component.empty();

    public ChairsMinigame(ChairsSettings settings, ArenaMap map, ChairsLayout layout, List<Integer> coinRewards) {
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
        return "Tranh Ghế";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new ChairsMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        elimination = new EliminationTracker(scope.playerIds(), coinRewards);
        if (elimination.aliveCount() < 2 || context.arena().isEmpty()) {
            scope.finish(elimination.result());
            return;
        }
        PartyPlayArea area = context.arena().get().playArea();
        world = area.world();
        boundary = area.boundary();

        scope.protectFromDamage();
        scope.lockInventory();
        // Riders have to be off their stands before the scope hands the players back
        scope.onClose(this::clearSeats);
        place(area.spawn());
        hud = MatchHud.attach(scope, displayName(), true);
        hud.rows(elimination);
        IntroSequence.run(scope, displayName(), this::go, "minigame.chairs-rules",
                MessageService.ph("seconds", settings.claimTicks() / 20));
    }

    /** On the spawn markers, as far apart as the player count allows; without them on a ring round the spawn. */
    private void place(Location center) {
        List<Player> players = scope.onlinePlayers();
        players.forEach(player -> player.setGameMode(GameMode.ADVENTURE));
        if (layout.spawns().isEmpty()) {
            ArenaSpawns.ring(players, center, SPAWN_RING);
            return;
        }
        int[] picked = ArenaSpawns.spread(layout.spawns().size(), players.size());
        for (int i = 0; i < players.size(); i++) {
            players.get(i).teleport(location(layout.spawns().get(picked[i])));
        }
    }

    private void go() {
        ticksLeft = settings.maxSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new ChairsBot(this, BotRoamer.within(boundary)));
        startMusic();
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        if (ticksLeft <= 0) {
            finishMatch();
            return;
        }
        switch (phase) {
            case MUSIC -> {
                if (--phaseLeft <= 0) {
                    stopMusic();
                }
            }
            case ARMING -> {
                if (--phaseLeft <= 0) {
                    growSeats();
                }
            }
            case CLAIM -> claim();
            case RESULT -> {
                if (--phaseLeft <= 0) {
                    nextRound();
                }
            }
        }
    }

    // ---- rounds ----

    private void startMusic() {
        round++;
        phase = Phase.MUSIC;
        phaseLeft = ThreadLocalRandom.current().nextInt(settings.musicMinSeconds(), settings.musicMaxSeconds() + 1) * 20;
        leavers.clear();
        hud.bar(messages.get("minigame.chairs-bar-music"), 1.0f, BossBar.Color.GREEN);
        List<Key> songs = settings.songs();
        net.kyori.adventure.sound.Sound song = songs.isEmpty() ? null : net.kyori.adventure.sound.Sound.sound(
                songs.get(ThreadLocalRandom.current().nextInt(songs.size())),
                net.kyori.adventure.sound.Sound.Source.RECORD, MUSIC_VOLUME, 1.0f);
        Title title = Title.title(messages.get("minigame.chairs-round-title", "round", Integer.toString(round)),
                messages.get("minigame.chairs-round-subtitle"), CUE_TIMES);
        for (Player player : scope.onlinePlayers()) {
            player.showTitle(title);
            if (song != null) {
                player.playSound(song, net.kyori.adventure.sound.Sound.Emitter.self());
            }
        }
    }

    /** The music stops without warning; the chairs follow after a short beat. */
    private void stopMusic() {
        phase = Phase.ARMING;
        phaseLeft = settings.armTicks();
        hud.bar(messages.get("minigame.chairs-bar-arming"), 1.0f, BossBar.Color.RED);
        Title title = Title.title(messages.get("minigame.chairs-stop-title"),
                messages.get("minigame.chairs-stop-subtitle"), CUE_TIMES);
        for (Player player : scope.onlinePlayers()) {
            player.stopSound(SoundStop.source(net.kyori.adventure.sound.Sound.Source.RECORD));
            player.showTitle(title);
            player.playSound(player, Sound.BLOCK_ANVIL_PLACE, 0.8f, 1.4f);
        }
    }

    private void growSeats() {
        List<Player> alive = alivePlayers();
        double crowdX = alive.stream().mapToDouble(Player::getX).average().orElse(map.arena().spawnX());
        double crowdZ = alive.stream().mapToDouble(Player::getZ).average().orElse(map.arena().spawnZ());
        int count = ChairsRules.seatCount(elimination.aliveCount(), settings.outPerRound(), layout.seats().size());
        for (int index : ChairsRules.pickSeats(layout.seats(), crowdX, crowdZ, count, ThreadLocalRandom.current())) {
            seats.add(spawnSeat(layout.seats().get(index)));
        }
        phase = Phase.CLAIM;
        phaseLeft = settings.claimTicks();
        showClaimBar();
        Title title = Title.title(messages.get("minigame.chairs-seats-title"),
                messages.get("minigame.chairs-seats-subtitle",
                        "seats", Integer.toString(seats.size()), "alive", Integer.toString(elimination.aliveCount())),
                CUE_TIMES);
        for (Player player : scope.onlinePlayers()) {
            player.showTitle(title);
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.8f);
        }
    }

    /** The grab: chairs fill up from whoever stands on one, until all are taken or the time is up. */
    private void claim() {
        releaseLeavers();
        seatClaimants();
        if (tick % 4 == 0 || shownSeats != freeSeatCount()) {
            showClaimBar();
        }
        if (seated.size() >= seats.size() || --phaseLeft <= 0) {
            settle();
        }
    }

    /** A rider who sneaked is off the stand: the chair is free again and they cannot take another this round. */
    private void releaseLeavers() {
        for (Seat seat : seats) {
            UUID id = seat.occupant;
            if (id == null) {
                continue;
            }
            Player player = Bukkit.getPlayer(id);
            if (player != null && seat.stand.equals(player.getVehicle())) {
                continue;
            }
            vacate(seat);
            leavers.add(id);
            if (player != null) {
                player.sendActionBar(messages.get("minigame.chairs-left-seat"));
                player.playSound(player, Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 0.8f, 1.0f);
            }
        }
    }

    private void seatClaimants() {
        List<Spot> free = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            Marker at = seats.get(i).marker;
            if (seats.get(i).occupant == null) {
                free.add(new Spot(i, at.x(), at.y(), at.z()));
            }
        }
        if (free.isEmpty()) {
            return;
        }
        List<Claimant> eligible = new ArrayList<>();
        for (Player player : alivePlayers()) {
            UUID id = player.getUniqueId();
            // A sneaking player would be thrown off the stand at once
            if (!seated.containsKey(id) && !leavers.contains(id) && !player.isSneaking()) {
                eligible.add(new Claimant(id, player.getX(), player.getY(), player.getZ()));
            }
        }
        for (Claim claim : ChairsRules.claims(free, eligible)) {
            Player player = Bukkit.getPlayer(claim.player());
            if (player != null) {
                sit(seats.get(claim.seat()), player);
            }
        }
    }

    private void sit(Seat seat, Player player) {
        if (!seat.stand.addPassenger(player)) {
            return;
        }
        seat.occupant = player.getUniqueId();
        seated.put(player.getUniqueId(), seat);
        seat.chair.setGlowColorOverride(TAKEN_GLOW);
        player.sendActionBar(messages.get("minigame.chairs-seated"));
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f);
        world.playSound(seat.stand.getLocation(), Sound.BLOCK_WOOD_PLACE, 0.8f, 1.2f);
    }

    private void vacate(Seat seat) {
        seated.remove(seat.occupant);
        seat.occupant = null;
        seat.chair.setGlowColorOverride(FREE_GLOW);
    }

    /** Everyone still standing is out, the one farthest from a chair first. */
    private void settle() {
        phase = Phase.RESULT;
        phaseLeft = settings.resultTicks();
        List<Unseated> unseated = new ArrayList<>();
        for (Player player : alivePlayers()) {
            if (!seated.containsKey(player.getUniqueId())) {
                unseated.add(new Unseated(player.getUniqueId(), distanceToNearestSeat(player)));
            }
        }
        List<UUID> out = ChairsRules.outOrder(unseated, seated.size());
        for (UUID id : out) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                world.spawnParticle(Particle.CLOUD, player.getLocation().add(0.0, 1.0, 0.0), 12, 0.3, 0.5, 0.3, 0.05);
            }
            elimination.eliminate(id);
            scope.eliminate(id);
            scope.broadcast(leavers.contains(id) ? "minigame.chairs-out-left" : "minigame.chairs-out",
                    MessageService.ph("player", scope.name(id)));
        }
        hud.rows(elimination);
        hud.bar(messages.get("minigame.chairs-bar-result", "round", Integer.toString(round),
                "out", Integer.toString(out.size())), 1.0f, BossBar.Color.WHITE);
        for (Player player : scope.onlinePlayers()) {
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
        }
    }

    private double distanceToNearestSeat(Player player) {
        Location at = player.getLocation();
        double nearest = Double.MAX_VALUE;
        for (Seat seat : seats) {
            nearest = Math.min(nearest, Math.sqrt(distanceSquared(at, seat.marker)));
        }
        return nearest;
    }

    private static double distanceSquared(Location at, Marker marker) {
        double dx = at.getX() - marker.x();
        double dy = at.getY() - marker.y();
        double dz = at.getZ() - marker.z();
        return dx * dx + dy * dy + dz * dz;
    }

    private void nextRound() {
        if (elimination.aliveCount() <= 1) {
            finishMatch();
            return;
        }
        clearSeats();
        startMusic();
    }

    /** The chairs go first: nobody may stay riding a stand while the end screen freezes them. */
    private void finishMatch() {
        clearSeats();
        hud.clearBar();
        scope.conclude(elimination.result());
    }

    /** The label is rebuilt only when the number of free chairs changes; the bar drains with the time. */
    private void showClaimBar() {
        if (shownSeats != freeSeatCount()) {
            shownSeats = freeSeatCount();
            claimLabel = messages.get("minigame.chairs-bar-claim", "seats", Integer.toString(shownSeats));
        }
        hud.bar(claimLabel, Math.clamp((float) phaseLeft / settings.claimTicks(), 0.0f, 1.0f), BossBar.Color.YELLOW);
    }

    private int freeSeatCount() {
        return seats.size() - seated.size();
    }

    private List<Player> alivePlayers() {
        return scope.onlinePlayers().stream().filter(player -> elimination.isAlive(player.getUniqueId())).toList();
    }

    // ---- chairs ----

    /** A stair that grows from nothing and an invisible stand on it; both die with the scope if left behind. */
    private Seat spawnSeat(Marker marker) {
        double yawRadians = Math.toRadians(marker.yaw());
        Location standAt = new Location(world, marker.x() - Math.sin(yawRadians) * SEAT_AHEAD,
                marker.y() + SEAT_HEIGHT, marker.z() + Math.cos(yawRadians) * SEAT_AHEAD, marker.yaw(), 0.0f);
        ArmorStand stand = scope.track(world.spawn(standAt, ArmorStand.class, spawned -> {
            spawned.setInvisible(true);
            spawned.setMarker(true);
            spawned.setGravity(false);
            spawned.setSilent(true);
            spawned.setInvulnerable(true);
            spawned.setPersistent(false);
        }));
        // The stair faces the way it climbs, which is behind the sitter
        String block = Blocks.stairs(CHAIR_BLOCK, ChairsRules.lookFacing(marker.yaw()).opposite(), false);
        Location corner = new Location(world, marker.x() - 0.5, marker.y(), marker.z() - 0.5);
        BlockDisplay chair = scope.track(world.spawn(corner, BlockDisplay.class, spawned -> {
            spawned.setBlock(Bukkit.createBlockData(block));
            spawned.setPersistent(false);
            spawned.setGlowing(true);
            spawned.setGlowColorOverride(FREE_GLOW);
            spawned.setTransformation(grown(0.01f));
        }));
        // One tick later the client has the small one and blends to the full size
        scope.later(1L, () -> {
            chair.setInterpolationDelay(0);
            chair.setInterpolationDuration(GROW_TICKS);
            chair.setTransformation(grown(1.0f));
        });
        world.spawnParticle(Particle.POOF, marker.x(), marker.y() + 0.3, marker.z(), 6, 0.3, 0.1, 0.3, 0.02);
        world.playSound(standAt, Sound.BLOCK_WOOD_PLACE, 0.6f, 0.9f);
        return new Seat(marker, stand, chair);
    }

    /** Scaled about the bottom middle of the cell. */
    private static Transformation grown(float scale) {
        return new Transformation(new Vector3f(0.5f * (1.0f - scale), 0.0f, 0.5f * (1.0f - scale)),
                new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f());
    }

    private void clearSeats() {
        for (Seat seat : seats) {
            if (seat.occupant != null) {
                Player rider = Bukkit.getPlayer(seat.occupant);
                if (rider != null) {
                    // Off the stand while it still stands, so vanilla puts them beside it and not on its spot
                    seat.stand.removePassenger(rider);
                }
            }
            seat.stand.remove();
            seat.chair.remove();
        }
        seats.clear();
        seated.clear();
    }

    // ---- for the bots ----

    boolean claimOpen() {
        return phase == Phase.CLAIM;
    }

    boolean isSeated(UUID id) {
        return seated.containsKey(id);
    }

    /** Where the chairs that nobody sits on are. */
    List<Marker> freeSeats() {
        return seats.stream().filter(seat -> seat.occupant == null).map(seat -> seat.marker).toList();
    }

    // ---- events ----

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        UUID id = victim.getUniqueId();
        // Whoever sits is safe, and cannot shove from the chair either
        if (phase == Phase.RESULT || !elimination.isAlive(id) || seated.containsKey(id)
                || seated.containsKey(attacker.getUniqueId()) || tick < shovableAt.getOrDefault(id, 0L)) {
            return;
        }
        shovableAt.put(id, tick + SHOVE_IMMUNITY_TICKS);
        // Damage protection cancels the hit, and with it vanilla knockback
        Shove.push(victim, attacker.getLocation(), settings.push(), settings.lift());
        world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.6f, 1.2f);
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.getTo().getY() >= layout.fallY()) {
            return;
        }
        List<Marker> spawns = layout.spawns();
        player.setVelocity(new Vector());
        player.teleport(spawns.isEmpty() ? arenaSpawn()
                : location(spawns.get(ThreadLocalRandom.current().nextInt(spawns.size()))));
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onBlockBreak(BlockBreakEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onPickupItem(Player player, EntityPickupItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onTrackedDamage(EntityDamageEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        Seat seat = seated.get(id);
        if (seat != null) {
            vacate(seat);
        }
        elimination.eliminate(id);
        hud.rows(elimination);
        if (elimination.aliveCount() <= 1) {
            finishMatch();
        }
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

    private Location arenaSpawn() {
        MinigameArenaSpec arena = map.arena();
        return new Location(world, arena.spawnX(), arena.spawnY(), arena.spawnZ(), arena.spawnYaw(), arena.spawnPitch());
    }
}
