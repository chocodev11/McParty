package dev.epicc.minigame.blockjump;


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
import dev.epicc.minigame.RaceKit;
import dev.epicc.minigame.RaceTracker;
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.RecordKind;
import dev.epicc.minigame.blockjump.JumpGenerator.Cell;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
 * Block Jump: everyone climbs their own chain of floating blocks, and only the next block ever exists. A flag makes
 * the block under the player a checkpoint but slows down the block after the next one.
 */
public final class BlockJumpMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "hopper";
    private static final NamespacedKey FLAG_MODEL = new NamespacedKey("mcparty", "checkpoint_flag");
    private static final NamespacedKey ARROW_MODEL = new NamespacedKey("mcparty", "jump_marker");
    private static final NamespacedKey HAT_MODEL = new NamespacedKey("mcparty", "conical_hat");
    private static final int FLAG_SLOT = 0;
    private static final int RESET_SLOT = 8;
    private static final int HAT_SLOT = 1;
    private static final double HAT_HOP = 0.35;
    private static final int RESET_COOLDOWN_TICKS = 20;
    /** Falling this far below the lower end of the current jump is a miss. */
    private static final double FALL_DEPTH = 4.0;
    /** Blocks this far behind the player turn to glass. */
    private static final int FADE_BEHIND = 4;
    /** White is left out: it is the colour of a block that is still forming. */
    private static final List<DyeColor> COLORS = List.of(DyeColor.RED, DyeColor.LIGHT_BLUE, DyeColor.YELLOW,
            DyeColor.LIME, DyeColor.MAGENTA, DyeColor.ORANGE, DyeColor.BLUE, DyeColor.PINK, DyeColor.CYAN,
            DyeColor.PURPLE, DyeColor.GREEN, DyeColor.BROWN);

    private final BlockJumpSettings settings;
    private final ArenaMap map;
    private final BlockJumpLayout layout;
    private final List<Integer> coinRewards;

    private final Map<UUID, Run> runs = new HashMap<>();
    private final Map<UUID, Integer> bonus = new HashMap<>();

    private Plugin plugin;
    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private RaceKit kit;
    private RaceTracker race;
    private World world;
    private long tick;
    private int ticksLeft;

    /** One player's chain. {@code chain.get(0)} is the start pad, the last cell the finish platform. */
    private static final class Run {
        private final List<Cell> chain;
        private final Material solid;
        private final Material faded;
        private TextDisplay label;
        private ItemDisplay arrow;
        private ItemDisplay flag;
        private BlockDisplay forming;
        private int checkpoint;
        private int checkpointsUsed;
        /** Extra ticks owed by the next block that starts forming. */
        private int owedDelay;
        /** Counts started blocks, so a reset voids the one still forming. */
        private int generation;
        /** The target block is solid and can be landed on. */
        private boolean targetReady;

        private Run(List<Cell> chain, DyeColor color) {
            this.chain = chain;
            this.solid = Material.valueOf(color.name() + "_CONCRETE");
            this.faded = Material.valueOf(color.name() + "_STAINED_GLASS");
        }

        private int half(int index) {
            return index == 0 || index == chain.size() - 1 ? JumpGenerator.PAD : 0;
        }
    }

    public BlockJumpMinigame(BlockJumpSettings settings, ArenaMap map, BlockJumpLayout layout, List<Integer> coinRewards) {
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
        return "Block Jump";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new BlockJumpMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        plugin = context.plugin();
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        race = new RaceTracker(scope.playerIds());
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        world = context.arena().get().playArea().world();

        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        BlockJumpLayout.Field field = layout.field(players.size(), settings.startHeight());
        List<List<Cell>> chains = JumpGenerator.chains(ThreadLocalRandom.current().nextInt(), settings.jumpCount(),
                field.starts(), field.wedges());
        if (chains.isEmpty()) {
            plugin.getLogger().warning("Block Jump: the arena '" + map.arena().template() + "' has no room for the chains");
            scope.finish(new MinigameResult());
            return;
        }

        scope.protectFromDamage();
        scope.lockInventory();
        kit = new RaceKit(scope, context, RESET_COOLDOWN_TICKS);
        for (int i = 0; i < players.size(); i++) {
            prepare(players.get(i), new Run(chains.get(i), COLORS.get(i % COLORS.size())));
        }
        scope.fadePlayers();
        scope.hidePlayers();
        hud = MatchHud.attach(scope, displayName(), false);
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.block-jump-started",
                MessageService.ph("jumps", settings.jumpCount()));
    }

    private void prepare(Player player, Run run) {
        runs.put(player.getUniqueId(), run);
        fill(run, 0, run.solid);
        player.teleport(standing(run, 0));
        player.setGameMode(GameMode.ADVENTURE);
        player.getInventory().setItem(FLAG_SLOT, flags(settings.maxCheckpoints()));
        kit.giveReset(player, RESET_SLOT);
        if (settings.hats() > 0) {
            ItemStack hats = model(Material.FEATHER, HAT_MODEL);
            hats.setAmount(settings.hats());
            hats.editMeta(meta -> meta.itemName(messages.get("minigame.block-jump-item-hat")));
            player.getInventory().setItem(HAT_SLOT, hats);
        }
        player.getInventory().setHeldItemSlot(FLAG_SLOT);

        Location marker = over(run, 1);
        run.label = privateTo(player, world.spawn(marker.clone().add(0.0, 1.3, 0.0), TextDisplay.class, spawned -> {
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(false);
        }));
        run.arrow = privateTo(player, world.spawn(marker.clone().add(0.0, 0.7, 0.0), ItemDisplay.class, spawned -> {
            spawned.setItemStack(model(Material.PAPER, ARROW_MODEL));
            spawned.setBillboard(Display.Billboard.VERTICAL);
            spawned.setBrightness(new Display.Brightness(15, 15));
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(false);
        }));
        // the first block is there from the start
        pointAt(run, 1);
        solidify(run, 1);
    }

    private <T extends Entity> T privateTo(Player owner, T entity) {
        scope.track(entity);
        owner.showEntity(plugin, entity);
        return entity;
    }

    private void go() {
        ticksLeft = settings.timeoutSeconds() * 20;
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new BlockJumpBot(this::nextJump));
    }

    /** A racer's next jump once the block after theirs can be landed on. */
    private BlockJumpBot.Leg nextJump(UUID id) {
        Run run = runs.get(id);
        if (run == null || !race.isRacing(id) || !run.targetReady) {
            return null;
        }
        int index = race.step(id);
        Cell from = run.chain.get(index);
        Cell to = run.chain.get(index + 1);
        return new BlockJumpBot.Leg(new Vector(from.x() + 0.5, from.y() + 1.0, from.z() + 0.5),
                new Vector(to.x() + 0.5, to.y() + 1.0, to.z() + 0.5), run.half(index));
    }

    private void tick() {
        tick++;
        ticksLeft--;
        hud.clock(ticksLeft);
        if (ticksLeft <= 0) {
            finish();
        }
    }

    @Override
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!race.isRacing(id)) {
            return;
        }
        Run run = runs.get(id);
        int index = race.step(id);
        Location to = event.getTo();
        // a rising player only passes the height of the block top
        if (run.targetReady && to.getY() <= event.getFrom().getY() && standsOn(run, index + 1, to)) {
            land(player, run, index + 1);
            return;
        }
        double lowest = Math.min(run.chain.get(index).y(), run.chain.get(index + 1).y()) + 1.0;
        if (to.getY() < lowest - FALL_DEPTH) {
            respawn(player);
        }
    }

    private static boolean standsOn(Run run, int index, Location feet) {
        Cell block = run.chain.get(index);
        double reach = run.half(index) + 0.5 + 0.3;
        return Math.abs(feet.getY() - (block.y() + 1.0)) < 0.05
                && Math.abs(feet.getX() - (block.x() + 0.5)) <= reach
                && Math.abs(feet.getZ() - (block.z() + 0.5)) <= reach;
    }

    private void land(Player player, Run run, int index) {
        UUID id = player.getUniqueId();
        race.step(id, index, tick);
        if (index == run.chain.size() - 1) {
            cross(player, run);
            return;
        }
        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 0.8f + 0.8f * index / settings.jumpCount());
        if (index >= FADE_BEHIND) {
            fill(run, index - FADE_BEHIND, run.faded);
        }
        form(run, index + 1, settings.generateDelayTicks() + run.owedDelay);
        run.owedDelay = 0;
        updateStandings();
    }

    private void cross(Player player, Run run) {
        UUID id = player.getUniqueId();
        int place = race.finish(id, tick);
        removeMarkers(run);
        kit.celebrate(player, place, tick);
        if (race.resets(id) == 0 && run.checkpointsUsed == 0 && settings.cleanFinishBonusCoins() > 0) {
            bonus.put(id, settings.cleanFinishBonusCoins());
            messages.send(player, "minigame.block-jump-clean",
                    "coins", Integer.toString(settings.cleanFinishBonusCoins()));
        }
        updateStandings();
        if (race.racingCount() == 0) {
            finish();
        } else if (place == 1) {
            ticksLeft = Math.min(ticksLeft, settings.finishGraceSeconds() * 20);
            scope.broadcast("minigame.race-grace", MessageService.ph("seconds", Math.ceilDiv(ticksLeft, 20)));
        }
    }

    /** Shows the block as a growing white outline, then makes it real. */
    private void form(Run run, int index, int delay) {
        run.targetReady = false;
        pointAt(run, index);
        int started = ++run.generation;
        int half = run.half(index);
        Cell cell = run.chain.get(index);
        Location center = new Location(world, cell.x() + 0.5, cell.y() + 0.5, cell.z() + 0.5);
        float size = 2 * half + 1;
        BlockDisplay outline = scope.track(world.spawn(center, BlockDisplay.class, spawned -> {
            spawned.setBlock(Material.WHITE_STAINED_GLASS.createBlockData());
            spawned.setTransformation(centered(0.2f * size, 0.2f));
            spawned.setPersistent(false);
        }));
        run.forming = outline;
        // the client needs to know the small size before it can grow from it
        scope.later(2L, () -> {
            outline.setInterpolationDelay(0);
            outline.setInterpolationDuration(Math.max(1, delay - 2));
            outline.setTransformation(centered(0.98f * size, 0.98f));
        });
        scope.later(Math.max(1, delay), () -> {
            outline.remove();
            if (run.generation == started) {
                solidify(run, index);
            }
        });
    }

    private void solidify(Run run, int index) {
        boolean last = index == run.chain.size() - 1;
        fill(run, index, last ? Material.GOLD_BLOCK : run.solid);
        run.targetReady = true;
        world.playSound(over(run, index), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 0.5f, 1.4f);
    }

    private void pointAt(Run run, int index) {
        Location marker = over(run, index);
        run.label.teleport(marker.clone().add(0.0, 1.3, 0.0));
        run.label.text(messages.get("minigame.block-jump-label",
                "jump", Integer.toString(index), "total", Integer.toString(settings.jumpCount())));
        run.arrow.teleport(marker.clone().add(0.0, 0.7, 0.0));
    }

    private static Transformation centered(float width, float height) {
        return new Transformation(new Vector3f(-width / 2, -height / 2, -width / 2), new Quaternionf(),
                new Vector3f(width, height, width), new Quaternionf());
    }

    private void fill(Run run, int index, Material material) {
        Cell cell = run.chain.get(index);
        int half = run.half(index);
        for (int x = cell.x() - half; x <= cell.x() + half; x++) {
            for (int z = cell.z() - half; z <= cell.z() + half; z++) {
                world.getBlockAt(x, cell.y(), z).setType(material, false);
            }
        }
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!race.isRacing(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getHand() == EquipmentSlot.HAND && event.getItem() != null
                && event.getItem().getType() == Material.RED_BANNER) {
            event.setCancelled(true);
            if (event.getAction().isRightClick()) {
                setCheckpoint(player);
            }
            return;
        }
        if (event.getHand() == EquipmentSlot.HAND && event.getItem() != null
                && event.getItem().getType() == Material.FEATHER) {
            event.setCancelled(true);
            if (event.getAction().isRightClick()) {
                glide(player);
            }
            return;
        }
        kit.onInteract(event, this::respawn);
    }

    /** Slow Falling with a small hop: enough to drift onto a block that was out of reach. */
    private void glide(Player player) {
        player.getInventory().getItemInMainHand().subtract();
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, settings.hatGlideTicks(), 0,
                false, false, true));
        player.setVelocity(player.getVelocity().setY(HAT_HOP));
        player.playSound(player, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 1.6f);
    }

    private void setCheckpoint(Player player) {
        UUID id = player.getUniqueId();
        Run run = runs.get(id);
        int index = race.step(id);
        if (index <= run.checkpoint || run.checkpointsUsed >= settings.maxCheckpoints()
                || !standsOn(run, index, player.getLocation())) {
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.6f);
            return;
        }
        run.checkpoint = index;
        run.checkpointsUsed++;
        player.getInventory().setItem(FLAG_SLOT, flags(settings.maxCheckpoints() - run.checkpointsUsed));
        run.owedDelay += settings.checkpointDelayTicks();
        Location at = over(run, index).add(0.0, 0.5, 0.0);
        if (run.flag == null) {
            run.flag = scope.track(world.spawn(at, ItemDisplay.class, spawned -> {
                spawned.setItemStack(model(Material.PAPER, FLAG_MODEL));
                spawned.setBillboard(Display.Billboard.VERTICAL);
                spawned.setPersistent(false);
            }));
        } else {
            run.flag.teleport(at);
        }
        player.playSound(player, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 1.2f);
        messages.send(player, "minigame.block-jump-checkpoint",
                "left", Integer.toString(settings.maxCheckpoints() - run.checkpointsUsed));
    }

    /**
     * Back to the checkpoint, free to move at once: waiting for the next block to grow back is the whole penalty.
     * The blocks after the checkpoint have to be earned again, at the same places.
     */
    private void respawn(Player player) {
        UUID id = player.getUniqueId();
        Run run = runs.get(id);
        int reached = race.step(id);
        race.reset(id);
        race.step(id, run.checkpoint, tick);
        for (int i = run.checkpoint + 1; i <= reached + 1; i++) {
            fill(run, i, Material.AIR);
        }
        if (run.forming != null) {
            run.forming.remove();
        }
        player.setVelocity(new Vector());
        player.teleport(standing(run, run.checkpoint));
        player.playSound(player, Sound.ENTITY_PLAYER_TELEPORT, 0.5f, 1.2f);
        form(run, run.checkpoint + 1, settings.resetDelayTicks());
        updateStandings();
    }

    private void removeMarkers(Run run) {
        run.label.remove();
        run.arrow.remove();
    }

    private void updateStandings() {
        hud.rows(race.ranked(), id -> race.hasFinished(id)
                ? RaceTracker.time(race.finishTick(id)) : race.step(id) + "/" + settings.jumpCount(), race::hasLeft);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        race.leave(id);
        removeMarkers(runs.get(id));
        updateStandings();
        if (race.racingCount() == 0 || scope.playerIds().size() < 2) {
            finish();
        }
    }

    private void finish() {
        scope.conclude(RankedResult.of(race.ranked(), coinRewards, bonus, settings.cleanFinishBonusCoins())
                .withRecords(RecordKind.TIME, race.finishTimes()));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }

    /** On top of a block, facing the next one. */
    private Location standing(Run run, int index) {
        Location at = over(run, index);
        Cell next = run.chain.get(index + 1);
        return at.setDirection(new Vector(next.x() + 0.5 - at.getX(), 0.0, next.z() + 0.5 - at.getZ()));
    }

    private Location over(Run run, int index) {
        Cell cell = run.chain.get(index);
        return new Location(world, cell.x() + 0.5, cell.y() + 1.0, cell.z() + 0.5);
    }

    /** The stack size says how many checkpoints are left. */
    private ItemStack flags(int left) {
        ItemStack item = model(Material.RED_BANNER, FLAG_MODEL);
        item.setAmount(left);
        item.editMeta(meta -> meta.itemName(messages.get("minigame.block-jump-item-flag",
                "seconds", Double.toString(settings.checkpointDelayTicks() / 20.0))));
        return item;
    }

    private static ItemStack model(Material material, NamespacedKey model) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setItemModel(model));
        return item;
    }
}
