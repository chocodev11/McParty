package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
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
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * A painted floor: a colour is called, every other colour drops away, and the calls get shorter.
 * The floor lives in a disposable arena clone, so nothing is restored afterwards.
 */
public final class ColorChaosMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "color_chaos";

    private enum Phase {
        PAINT, CALL, DROP
    }

    /** In colour-wheel order: a floor uses a few of these, spread evenly around the wheel. */
    private enum Paint {
        RED(Material.RED_CONCRETE, BossBar.Color.RED),
        ORANGE(Material.ORANGE_CONCRETE, BossBar.Color.YELLOW),
        YELLOW(Material.YELLOW_CONCRETE, BossBar.Color.YELLOW),
        LIME(Material.LIME_CONCRETE, BossBar.Color.GREEN),
        LIGHT_BLUE(Material.LIGHT_BLUE_CONCRETE, BossBar.Color.BLUE),
        BLUE(Material.BLUE_CONCRETE, BossBar.Color.BLUE),
        PURPLE(Material.PURPLE_CONCRETE, BossBar.Color.PURPLE),
        PINK(Material.PINK_CONCRETE, BossBar.Color.PINK);

        private final Material material;
        private final BossBar.Color bar;

        Paint(Material material, BossBar.Color bar) {
            this.material = material;
            this.bar = bar;
        }

        String messageKey() {
            return "minigame.color-chaos-color." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Paint[] PALETTE = Paint.values();
    private static final NamespacedKey GLIDER_MODEL = new NamespacedKey("mcparty", "glider");
    private static final NamespacedKey BOMB_MODEL = new NamespacedKey("mcparty", "paint_bomb");
    private static final byte AIR = -1;
    private static final Title.Times CALL_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(200));
    /** Feet this far under the floor block mean the player fell through. */
    private static final double FALL_DEPTH = 1.5;
    /** A colour is only called when everybody could stand on it. */
    private static final int MIN_CALLED_CELLS = 8;
    private static final int CELLS_PER_PLAYER = 4;
    private static final float POWERUP_SCALE = 0.8f;
    /** Chance in 100 that a mystery box holds the glider; the rest are paint bombs. */
    private static final int GLIDER_WEIGHT = 55;
    private static final int GLIDER_TICKS = 4 * 20;
    private static final double GLIDER_HOP = 0.42;
    private static final int BOMB_RADIUS = 3;
    private static final int SHOVE_COOLDOWN_TICKS = 10;
    private static final double SHOVE_PUSH = 0.4;
    private static final double SHOVE_LIFT = 0.25;

    private final ColorChaosSettings settings;
    private final List<Integer> coinRewards;

    private final BlockData[] blocks = new BlockData[PALETTE.length];
    private final List<PowerUpBox> boxes = new ArrayList<>();
    private final Map<UUID, Integer> survived = new HashMap<>();
    /** Steps to the called colour when each drop began, summed: lower means better positioning. */
    private final Map<UUID, Integer> dropDistance = new HashMap<>();
    private final Map<UUID, Integer> lastShove = new HashMap<>();
    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private World world;
    private int originX;
    private int originZ;
    private int size;
    /** Colour currently in the world per cell; avoids rewriting blocks that already match. */
    private byte[] painted;
    /** Colour each cell should have this round; a paint bomb edits it. */
    private byte[] target;
    /** Steps from each cell to the called colour, as the floor was painted. */
    private int[] calledDistance;
    private Paint called;
    private Component calledLabel;
    private Phase phase = Phase.PAINT;
    private long seed;
    private int round = 1;
    private int phaseTicks;
    private int callTicks;
    private int timeoutTicks;
    private int tickCount;
    /** Alive players at which the match is decided: 1, or 0 when someone plays alone. */
    private int decidedAt;

    public ColorChaosMinigame(ColorChaosSettings settings, List<Integer> coinRewards) {
        this.settings = settings;
        this.coinRewards = coinRewards == null || coinRewards.isEmpty()
                ? List.of(10, 7, 5, 3)
                : List.copyOf(coinRewards);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Color Chaos";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(settings.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new ColorChaosMinigame(settings, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        elimination = new EliminationTracker(scope.playerIds(), coinRewards);

        MinigameArena arena = context.arena().orElse(null);
        if (arena == null || elimination.aliveCount() == 0) {
            scope.finish(elimination.result());
            return;
        }
        world = arena.playArea().boundary().world();
        decidedAt = elimination.aliveCount() > 1 ? 1 : 0;
        size = settings.sizeFor(elimination.aliveCount());
        originX = settings.centerX() - size / 2;
        originZ = settings.centerZ() - size / 2;
        painted = new byte[size * size];
        Arrays.fill(painted, AIR);
        for (Paint paint : PALETTE) {
            blocks[paint.ordinal()] = paint.material.createBlockData();
        }
        // One seed per match: round N always uses seed + N, so a bad round can be replayed
        seed = ThreadLocalRandom.current().nextLong();

        scope.protectFromDamage();
        paintNextPattern();
        Location center = arena.playArea().spawn().clone();
        center.setY(settings.floorY() + 1.0);
        List<Player> players = scope.onlinePlayers();
        ArenaSpawns.ring(players, center, size / 4.0);
        for (Player player : players) {
            // Adventure mode: the colour sample in the hotbar cannot be placed
            player.setGameMode(GameMode.ADVENTURE);
        }
        hud = MatchHud.attach(scope, displayName(), true);
        refreshHud();
        IntroSequence.run(scope, displayName(), this::go, "minigame.color-chaos-started");
    }

    private void go() {
        timeoutTicks = settings.timeoutSeconds() * 20;
        beginCall();
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new ColorChaosBot(this::distanceAt, () -> phase != Phase.PAINT));
    }

    private int distanceAt(int blockX, int blockZ) {
        int x = blockX - originX;
        int z = blockZ - originZ;
        return x < 0 || z < 0 || x >= size || z >= size ? Integer.MAX_VALUE : calledDistance[z * size + x];
    }

    private void tick() {
        tickCount++;
        timeoutTicks--;
        hud.clock(timeoutTicks);

        double fallY = settings.floorY() - FALL_DEPTH;
        for (UUID id : elimination.alive()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && (player.getWorld() != world || player.getY() < fallY)) {
                eliminate(player);
            }
        }
        if (elimination.aliveCount() <= decidedAt || timeoutTicks <= 0) {
            conclude();
            return;
        }

        boxes.removeIf(box -> !box.active());
        if (--phaseTicks > 0) {
            if (phase == Phase.CALL) {
                showCall();
            }
            return;
        }
        switch (phase) {
            case PAINT -> beginCall();
            case CALL -> drop();
            case DROP -> nextRound();
        }
    }

    private void paintNextPattern() {
        ColorChaosPattern pattern = ColorChaosPattern.generate(
                seed + round, size, PALETTE.length, settings.floorColors(round), settings.shapeSize(round)
        );
        target = pattern.cells();
        // The floor comes first and treats every colour alike; the call is drawn from it afterwards
        int minCells = Math.max(MIN_CALLED_CELLS, elimination.aliveCount() * CELLS_PER_PLAYER);
        called = PALETTE[pattern.call(ThreadLocalRandom.current(), minCells, settings.reachableSteps(round))];
        calledDistance = pattern.distances(called.ordinal());
        for (int i = 0; i < target.length; i++) {
            setCell(i, target[i]);
        }
        playSound(Sound.BLOCK_WOOL_PLACE, 1.0f);
    }

    /** Writes without physics, and only when the block actually changes. */
    private void setCell(int index, byte color) {
        if (painted[index] == color) {
            return;
        }
        painted[index] = color;
        Block block = world.getBlockAt(originX + index % size, settings.floorY(), originZ + index / size);
        if (color == AIR) {
            block.setType(Material.AIR, false);
        } else {
            block.setBlockData(blocks[color], false);
        }
    }

    private void beginCall() {
        phase = Phase.CALL;
        callTicks = settings.callTicks(round);
        phaseTicks = callTicks;
        calledLabel = messages.get(called.messageKey());

        ItemStack sample = new ItemStack(called.material);
        sample.editMeta(meta -> meta.displayName(calledLabel.decoration(TextDecoration.ITALIC, false)));
        for (UUID id : elimination.alive()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.getInventory().setItem(0, sample.clone());
                player.showTitle(Title.title(Component.empty(),
                        messages.get("minigame.color-chaos-call", MessageService.ph("called", calledLabel)), CALL_TIMES));
            }
        }
        showCall();
        playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 1.2f);
        spawnPowerUp();
    }

    private void showCall() {
        if (phaseTicks % 2 == 0) {
            hud.bar(calledLabel, (float) phaseTicks / callTicks, called.bar);
        }
    }

    private void drop() {
        phase = Phase.DROP;
        phaseTicks = settings.dropHoldTicks();
        for (UUID id : elimination.alive()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                dropDistance.merge(id, distanceUnder(player), Integer::sum);
            }
        }
        byte keep = (byte) called.ordinal();
        for (int i = 0; i < target.length; i++) {
            if (target[i] != keep) {
                setCell(i, AIR);
            }
        }
        hud.bar(calledLabel, 0f, called.bar);
        playSound(Sound.BLOCK_GLASS_BREAK, 0.8f);
    }

    private int distanceUnder(Player player) {
        Location at = player.getLocation();
        int x = Math.clamp(at.getBlockX() - originX, 0, size - 1);
        int z = Math.clamp(at.getBlockZ() - originZ, 0, size - 1);
        return calledDistance[z * size + x];
    }

    private void nextRound() {
        // Anyone already sinking through the floor would be sealed inside the fresh blocks
        double floorTop = settings.floorY() + 0.5;
        for (UUID id : elimination.alive()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.getY() < floorTop) {
                eliminate(player);
            }
        }
        round++;
        paintNextPattern();
        phase = Phase.PAINT;
        phaseTicks = settings.paintTicks();
        hud.bar(messages.get("minigame.color-chaos-next"), 1f, BossBar.Color.WHITE);
        refreshHud();
    }

    private void spawnPowerUp() {
        int first = settings.powerupFirstRound();
        if (round < first
                || (round - first) % settings.powerupEveryRounds() != 0
                || boxes.size() >= settings.powerupMaxOnFloor()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        // One block above the floor; the box keeps floating when the cell under it drops
        Location center = new Location(
                world,
                originX + random.nextInt(size) + 0.5,
                settings.floorY() + 2.0,
                originZ + random.nextInt(size) + 0.5
        );
        boxes.add(PowerUpBox.spawn(scope, center, POWERUP_SCALE, 0L, this::collect));
    }

    private void collect(Player player) {
        if (!elimination.isAlive(player.getUniqueId())) {
            return;
        }
        boolean glider = ThreadLocalRandom.current().nextInt(100) < GLIDER_WEIGHT;
        player.getInventory().addItem(glider ? gliderItem() : bombItem());
        world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.8f);
        scope.broadcast(
                glider ? "minigame.color-chaos-powerup-glider" : "minigame.color-chaos-powerup-bomb",
                MessageService.ph("player", player.getName())
        );
    }

    private ItemStack gliderItem() {
        ItemStack item = new ItemStack(Material.FEATHER);
        item.editMeta(meta -> {
            meta.displayName(itemName("minigame.color-chaos-item-glider"));
            meta.setItemModel(GLIDER_MODEL);
        });
        return item;
    }

    private ItemStack bombItem() {
        ItemStack item = new ItemStack(Material.SNOWBALL);
        item.editMeta(meta -> {
            meta.displayName(itemName("minigame.color-chaos-item-bomb"));
            meta.setItemModel(BOMB_MODEL);
        });
        return item;
    }

    private Component itemName(String key) {
        return messages.get(key).decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
            return;
        }
        ItemStack hand = event.getItem();
        if (hand == null) {
            return;
        }
        Player player = event.getPlayer();
        switch (hand.getType()) {
            case FEATHER -> {
                event.setCancelled(true);
                glide(player);
            }
            case SNOWBALL -> {
                // Thrown by vanilla; outside a call there is no colour to paint
                if (phase != Phase.CALL) {
                    event.setCancelled(true);
                    messages.send(player, "minigame.color-chaos-bomb-wait");
                }
            }
            default -> {
            }
        }
    }

    /** Slow fall plus a hop: enough to drift onto a patch that was out of reach. */
    private void glide(Player player) {
        if (!elimination.isAlive(player.getUniqueId())) {
            return;
        }
        player.getInventory().getItemInMainHand().subtract();
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, GLIDER_TICKS, 0));
        player.setVelocity(player.getVelocity().setY(GLIDER_HOP));
        world.playSound(player.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 1.0f, 1.0f);
    }

    @Override
    public void onProjectileHit(Player shooter, ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) {
            return;
        }
        Block hitBlock = event.getHitBlock();
        Location landed = hitBlock != null ? hitBlock.getLocation() : snowball.getLocation();
        int x = landed.getBlockX() - originX;
        int z = landed.getBlockZ() - originZ;
        boolean onFloor = x >= 0 && z >= 0 && x < size && z < size
                && (hitBlock == null || hitBlock.getY() == settings.floorY());
        if (phase != Phase.CALL || !onFloor) {
            // Nothing to paint here: hand the bomb back
            if (elimination.isAlive(shooter.getUniqueId())) {
                shooter.getInventory().addItem(bombItem());
            }
            return;
        }

        byte color = (byte) called.ordinal();
        for (int dz = -BOMB_RADIUS; dz <= BOMB_RADIUS; dz++) {
            for (int dx = -BOMB_RADIUS; dx <= BOMB_RADIUS; dx++) {
                int cx = x + dx;
                int cz = z + dz;
                if (dx * dx + dz * dz > BOMB_RADIUS * BOMB_RADIUS || cx < 0 || cz < 0 || cx >= size || cz >= size) {
                    continue;
                }
                int index = cz * size + cx;
                target[index] = color;
                setCell(index, color);
            }
        }
        Location splash = new Location(world, originX + x + 0.5, settings.floorY() + 1.2, originZ + z + 0.5);
        world.spawnParticle(Particle.BLOCK, splash, 40, 1.5, 0.2, 1.5, 0.0, blocks[color]);
        world.playSound(splash, Sound.ENTITY_SLIME_SQUISH, 1.0f, 1.0f);
    }

    @Override
    public void onDamageByEntity(Player attacker, EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)
                || !elimination.isAlive(attacker.getUniqueId())
                || !elimination.isAlive(victim.getUniqueId())) {
            return;
        }
        Integer last = lastShove.get(attacker.getUniqueId());
        if (last != null && tickCount - last < SHOVE_COOLDOWN_TICKS) {
            return;
        }
        lastShove.put(attacker.getUniqueId(), tickCount);
        // Damage protection cancels the hit, and with it vanilla knockback
        Vector push = victim.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0.0);
        if (push.lengthSquared() > 1.0E-4) {
            push.normalize().multiply(SHOVE_PUSH);
        }
        victim.setVelocity(victim.getVelocity().add(push.setY(SHOVE_LIFT)));
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        if (elimination.eliminate(id)) {
            survived.put(id, round - 1);
        }
        refreshHud();
        if (elimination.aliveCount() <= decidedAt) {
            conclude();
        }
    }

    private void eliminate(Player player) {
        UUID id = player.getUniqueId();
        if (!elimination.eliminate(id)) {
            return;
        }
        survived.put(id, round - 1);
        refreshHud();
        scope.eliminate(id);
        scope.broadcast(
                "minigame.color-chaos-eliminated",
                MessageService.ph("player", player.getName()),
                MessageService.ph("round", round)
        );
    }

    /** Sidebar metric: rounds survived. */
    private void refreshHud() {
        List<UUID> standing = elimination.standing();
        int alive = elimination.aliveCount();
        List<MatchHud.Row> rows = new ArrayList<>(standing.size());
        for (int i = 0; i < standing.size(); i++) {
            UUID id = standing.get(i);
            boolean out = i >= alive;
            int rounds = out ? survived.getOrDefault(id, 0) : round - 1;
            rows.add(new MatchHud.Row(id, Component.text(rounds), out ? i + 1 : 0, out));
        }
        hud.rows(rows);
    }

    /** Survivors at the timeout rank by who stood closest to the called colour as the drops began. */
    private void conclude() {
        scope.conclude(elimination.result(Comparator.comparingInt(id -> dropDistance.getOrDefault(id, 0))));
    }

    private void playSound(Sound sound, float pitch) {
        for (Player player : scope.onlinePlayers()) {
            player.playSound(player.getLocation(), sound, 1.0f, pitch);
        }
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }
}
