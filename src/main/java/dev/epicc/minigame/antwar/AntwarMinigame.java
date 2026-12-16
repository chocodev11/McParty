package dev.epicc.minigame.antwar;

import dev.epicc.config.MessageService;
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
import dev.epicc.minigame.RankedResult;
import dev.epicc.minigame.antwar.AntwarLayout.Cell;
import dev.epicc.minigame.greybox.Marker;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Antwar: everyone starts in a sealed burrow with a queen core. Ore turns straight into gear, TNT and hearts; once
 * the colonies are revealed, whoever loses their queen is out, even while standing.
 */
public final class AntwarMinigame implements Minigame, MinigameSession, MatchListener {

    public static final String ID = "antwar";
    private static final NamespacedKey CORE_MODEL = new NamespacedKey("mcparty", "queen_core");
    private static final NamespacedKey SCOUT_MODEL = new NamespacedKey("mcparty", "scout_pulse");
    private static final int SWORD_SLOT = 0;
    private static final int PICKAXE_SLOT = 1;
    private static final int TNT_SLOT = 2;
    private static final int SCOUT_SLOT = 3;
    private static final int SCOUT_COOLDOWN_TICKS = 20;
    private static final int SCOUT_FOLLOW_TICKS = 2;
    /** Cells of the {@code queen_bar_<lit>} health bar sprites. */
    private static final int QUEEN_BAR_CELLS = 10;
    /** Each queen turn packet interpolates this long; a step must stay below 180° for slerp. */
    private static final int QUEEN_SPIN_PERIOD_TICKS = 5;
    private static final float QUEEN_CALM_STEP = (float) Math.toRadians(12.0);
    private static final float QUEEN_ALARM_STEP = (float) Math.toRadians(45.0);
    private static final float FULL_TURN = (float) (Math.PI * 2.0);
    /** How long after her cooldown a hit queen keeps spinning fast. */
    private static final long QUEEN_ALARM_TICKS = 30L;
    /** Ore rewards pop up under the crosshair, short enough to keep up with a digger. */
    private static final Title.Times POPUP = Title.Times.times(Duration.ZERO, Duration.ofMillis(600),
            Duration.ofMillis(250));
    /** How long the reveal title stays up with the default times; rewards wait in the action bar meanwhile. */
    private static final long REVEAL_TITLE_TICKS = 100L;
    /** Places tried for a piece of ore that grows back, before it waits another second. */
    private static final int REGROW_TRIES = 60;
    private static final Set<Material> ROCK = Set.of(Material.STONE, Material.ANDESITE, Material.TUFF,
            Material.DEEPSLATE, Material.GRANITE);

    private static final class Colony {
        private final UUID owner;
        private final int burrow;
        private Gear gear = Gear.NONE;
        private int lives;
        private int coreHealth;
        private TextDisplay label;
        private ItemDisplay queen;
        private int kills;
        private int oreValue;
        private int goldCoins;
        /** Match tick from which the queen can be hurt again. */
        private long hurtReadyAt;
        private float spin;

        private Colony(UUID owner, int burrow, int lives, int coreHealth) {
            this.owner = owner;
            this.burrow = burrow;
            this.lives = lives;
            this.coreHealth = coreHealth;
        }
    }

    private record Hit(UUID attacker, long tick) {
    }

    private final AntwarSettings settings;
    private final ArenaMap map;
    private final AntwarLayout layout;
    private final List<Integer> coinRewards;
    private final Random random = new Random();

    private final Map<UUID, Colony> colonies = new LinkedHashMap<>();
    private final Map<UUID, Hit> lastHits = new HashMap<>();

    private Plugin plugin;
    private MessageService messages;
    private MatchScope scope;
    private MatchHud hud;
    private EliminationTracker elimination;
    private World world;
    private long tick;
    private int ticksLeft;

    public AntwarMinigame(AntwarSettings settings, ArenaMap map, AntwarLayout layout, List<Integer> coinRewards) {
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
        return "Antwar";
    }

    @Override
    public Optional<MinigameArenaSpec> arenaSpec() {
        return Optional.of(map.arena());
    }

    @Override
    public MinigameSession createSession() {
        return new AntwarMinigame(settings, map, layout, coinRewards);
    }

    @Override
    public void start(MinigameContext context, Consumer<MinigameResult> done) {
        plugin = context.plugin();
        messages = context.messages();
        scope = MatchScope.open(context, this, done);
        elimination = new EliminationTracker(scope.playerIds(), coinRewards);
        if (context.arena().isEmpty()) {
            scope.finish(new MinigameResult());
            return;
        }
        world = context.arena().get().playArea().world();

        scope.allowFallDamage();
        scope.lockInventory();
        settle();
        hud = MatchHud.attach(scope, displayName(), true);
        updateStandings();
        IntroSequence.run(scope, displayName(), this::go, "minigame.antwar-started",
                MessageService.ph("dig", settings.digSeconds()),
                MessageService.ph("health", settings.coreHealth()));
    }

    /** One colony per player, as evenly around the nest as the number allows; unused burrows lose their core. */
    private void settle() {
        List<Player> players = new ArrayList<>(scope.onlinePlayers());
        Collections.shuffle(players);
        int[] burrows = ArenaSpawns.spread(layout.spawns().size(), players.size());
        boolean[] used = new boolean[layout.spawns().size()];
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            Colony colony = new Colony(player.getUniqueId(), burrows[i], settings.respawnLives(),
                    settings.coreHealth());
            used[burrows[i]] = true;
            colonies.put(player.getUniqueId(), colony);
            spawnQueen(colony);
            player.teleport(location(layout.spawns().get(burrows[i])));
            player.addPotionEffect(effect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0));
            equip(player, colony.gear);
            player.getInventory().setHeldItemSlot(PICKAXE_SLOT);
        }
        for (int i = 0; i < used.length; i++) {
            if (!used[i]) {
                location(layout.cores().get(i)).getBlock().setType(Material.AIR, false);
            }
        }
    }

    private void spawnQueen(Colony colony) {
        Location at = location(layout.cores().get(colony.burrow));
        colony.queen = scope.track(world.spawn(at.clone().add(0.0, 1.35, 0.0), ItemDisplay.class, spawned -> {
            ItemStack model = new ItemStack(Material.PAPER);
            model.editMeta(meta -> meta.setItemModel(CORE_MODEL));
            spawned.setItemStack(model);
            spawned.setPersistent(false);
        }));
        colony.label = scope.track(world.spawn(at.clone().add(0.0, 2.0, 0.0), TextDisplay.class, spawned -> {
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setShadowed(true);
            spawned.setDefaultBackground(false);
            spawned.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            spawned.setPersistent(false);
        }));
        showHealth(colony);
    }

    private void showHealth(Colony colony) {
        colony.label.text(messages.get("minigame.antwar-queen-label",
                MessageService.ph("player", scope.name(colony.owner)),
                MessageService.ph("bar", healthBar(colony)),
                MessageService.ph("health", colony.coreHealth)));
    }

    private Component healthBar(Colony colony) {
        return messages.image("queen_bar_" + Math.ceilDiv(colony.coreHealth * QUEEN_BAR_CELLS, settings.coreHealth()));
    }

    private void go() {
        ticksLeft = settings.durationSeconds() * 20;
        scope.onlinePlayers().forEach(this::giveScout);
        scope.repeating(1L, 1L, this::tick);
        scope.drive(() -> new AntwarBot(scope::onlinePlayers, elimination::isAlive, this::digging,
                layout.diamonds(), this::openCores));
    }

    /** Cores somebody else still has to lose. */
    private List<Marker> openCores(UUID digger) {
        return colonies.values().stream()
                .filter(colony -> !colony.owner.equals(digger) && colony.coreHealth > 0)
                .map(colony -> layout.cores().get(colony.burrow))
                .toList();
    }

    private boolean digging() {
        return tick < settings.digSeconds() * 20L;
    }

    private void tick() {
        tick++;
        ticksLeft--;
        if (tick == settings.digSeconds() * 20L) {
            reveal();
        }
        if (tick % (settings.scoutPulseSeconds() * 20L) == 0) {
            for (Player player : scope.onlinePlayers()) {
                if (elimination.isAlive(player.getUniqueId())) {
                    giveScout(player);
                }
            }
        }
        if (ticksLeft == settings.suddenDeathSeconds() * 20) {
            scope.broadcast("minigame.antwar-sudden-death");
        }
        if (ticksLeft < settings.suddenDeathSeconds() * 20 && ticksLeft % settings.coreLossTicks() == 0) {
            starveQueens();
        }
        if (tick % QUEEN_SPIN_PERIOD_TICKS == 0) {
            spinQueens();
        }
        showTime();
        if (ticksLeft <= 0) {
            finish();
        }
    }

    private void reveal() {
        for (Player player : scope.onlinePlayers()) {
            if (elimination.isAlive(player.getUniqueId())) {
                player.setGlowing(true);
            }
            player.showTitle(Title.title(messages.get("minigame.antwar-reveal-title"),
                    messages.get("minigame.antwar-reveal-subtitle")));
            player.playSound(player, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.4f);
        }
    }

    /** Every queen loses the same; when several fall together, the better colonies fall later. */
    private void starveQueens() {
        List<Colony> worstFirst = new ArrayList<>(colonies.values());
        worstFirst.removeIf(colony -> !elimination.isAlive(colony.owner));
        worstFirst.sort(Comparator.<Colony>comparingInt(colony -> colony.kills)
                .thenComparingInt(colony -> colony.oreValue));
        for (Colony colony : worstFirst) {
            hurtQueen(colony, 1, null);
        }
    }

    /** Queens turn slowly, and fast for a moment after a landed hit, so a raid shows from across the tunnel. */
    private void spinQueens() {
        for (Colony colony : colonies.values()) {
            if (colony.coreHealth <= 0) {
                continue;
            }
            boolean alarmed = colony.hurtReadyAt > 0 && tick < colony.hurtReadyAt + QUEEN_ALARM_TICKS;
            colony.spin = (colony.spin + (alarmed ? QUEEN_ALARM_STEP : QUEEN_CALM_STEP)) % FULL_TURN;
            colony.queen.setInterpolationDelay(0);
            colony.queen.setInterpolationDuration(QUEEN_SPIN_PERIOD_TICKS);
            colony.queen.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotationY(colony.spin), new Vector3f(1.0f), new Quaternionf()));
        }
    }

    private void showTime() {
        hud.clock(ticksLeft);
        if (tick % 4 != 0) {
            return;
        }
        int dig = settings.digSeconds() * 20;
        int sudden = settings.suddenDeathSeconds() * 20;
        int total = settings.durationSeconds() * 20;
        if (tick < dig) {
            bar("minigame.antwar-bar-dig", dig - tick, dig, BossBar.Color.GREEN);
        } else if (ticksLeft > sudden) {
            bar("minigame.antwar-bar-war", ticksLeft - sudden, total - dig - sudden, BossBar.Color.YELLOW);
        } else {
            bar("minigame.antwar-bar-sudden", ticksLeft, sudden, BossBar.Color.RED);
        }
    }

    private void bar(String messageKey, long ticks, int total, BossBar.Color color) {
        Component label = messages.get(messageKey, "seconds", Long.toString((ticks + 19) / 20));
        hud.bar(label, Math.clamp((float) ticks / total, 0.0f, 1.0f), color);
    }

    private void updateStandings() {
        List<UUID> standing = elimination.standing();
        standing.sort(Comparator.comparing((UUID id) -> !elimination.isAlive(id)).thenComparing(id ->
                elimination.isAlive(id) ? -colonies.get(id).coreHealth * 1000 - colonies.get(id).kills : 0));
        List<MatchHud.Row> rows = new ArrayList<>(standing.size());
        for (int i = 0; i < standing.size(); i++) {
            Colony colony = colonies.get(standing.get(i));
            rows.add(new MatchHud.Row(colony.owner, messages.get("minigame.antwar-side-metric",
                    MessageService.ph("health", colony.coreHealth), MessageService.ph("kills", colony.kills)),
                    i + 1, !elimination.isAlive(colony.owner)));
        }
        hud.rows(rows);
    }

    // --- mining ---

    @Override
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        Colony colony = colonies.get(player.getUniqueId());
        if (scope.held(player.getUniqueId()) || !diggable(block)) {
            event.setCancelled(true);
            return;
        }
        if (digging() && rivalGround(block, colony)) {
            event.setCancelled(true);
            player.sendActionBar(messages.get("minigame.antwar-burrow-protected"));
            return;
        }
        event.setDropItems(false);
        event.setExpToDrop(0);
        Ore ore = Ore.of(block.getType());
        if (ore != null) {
            mined(player, colony, ore);
            regrow(ore, block);
        }
    }

    private boolean diggable(Block block) {
        return layout.inMine(block.getX(), block.getY(), block.getZ()) && coreAt(block) == null;
    }

    private Colony coreAt(Block block) {
        for (Colony colony : colonies.values()) {
            Marker core = layout.cores().get(colony.burrow);
            if (colony.coreHealth > 0 && block.getX() == Math.floor(core.x()) && block.getY() == Math.floor(core.y())
                    && block.getZ() == Math.floor(core.z())) {
                return colony;
            }
        }
        return null;
    }

    /**
     * Whether the block is another colony's ground while digging: its burrow, or so close to its queen that TNT left
     * there could hurt her after the reveal. Burrows nobody lives in are free to dig.
     */
    private boolean rivalGround(Block block, Colony digger) {
        int burrow = layout.burrowAt(block.getX(), block.getY(), block.getZ());
        double reach = settings.tntDamageRadius() + 1.0;
        Location middle = block.getLocation().add(0.5, 0.5, 0.5);
        for (Colony colony : colonies.values()) {
            if (colony != digger && (colony.burrow == burrow
                    || colony.coreHealth > 0 && coreLocation(colony).distanceSquared(middle) <= reach * reach)) {
                return true;
            }
        }
        return false;
    }

    private void mined(Player player, Colony colony, Ore ore) {
        colony.oreValue += ore.value();
        String reward = "minigame.antwar-ore-" + ore.name().toLowerCase(Locale.ROOT);
        switch (ore) {
            case COAL -> give(player, TNT_SLOT, new ItemStack(Material.TNT));
            case IRON -> {
                colony.gear = colony.gear.addIron();
                equip(player, colony.gear);
            }
            case DIAMOND -> {
                colony.gear = colony.gear.addDiamond();
                equip(player, colony.gear);
            }
            case REDSTONE -> {
                AttributeInstance health = player.getAttribute(Attribute.MAX_HEALTH);
                health.setBaseValue(Math.min(settings.maxHearts() * 2.0, health.getBaseValue() + 2.0));
                heal(player, 2.0);
            }
            case COPPER -> {
                heal(player, 4.0);
                player.addPotionEffect(effect(PotionEffectType.REGENERATION, 60, 0));
            }
            case GOLD -> colony.goldCoins += settings.goldCoins();
            case AMETHYST -> giveScout(player);
        }
        Component popup = messages.get(reward, "coins", Integer.toString(settings.goldCoins()));
        long sinceReveal = tick - settings.digSeconds() * 20L;
        if (sinceReveal >= 0 && sinceReveal < REVEAL_TITLE_TICKS) {
            player.sendActionBar(popup);
        } else {
            player.showTitle(Title.title(Component.empty(), popup, POPUP));
        }
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.4f);
    }

    private static void heal(Player player, double amount) {
        player.setHealth(Math.min(player.getHealth() + amount, player.getAttribute(Attribute.MAX_HEALTH).getValue()));
    }

    /** The same ore comes back later, hidden in the rock of the same ring; the hall's nodes return in place. */
    private void regrow(Ore ore, Block mined) {
        Location at = mined.getLocation();
        boolean node = layout.diamonds().stream().anyMatch(diamond -> at.getBlockX() == Math.floor(diamond.x())
                && at.getBlockY() == Math.floor(diamond.y()) && at.getBlockZ() == Math.floor(diamond.z()));
        int ring = layout.ringAt(mined.getX(), mined.getZ());
        scope.later(settings.oreRegenerationSeconds() * 20L, () -> {
            if (node) {
                mined.setType(ore.block(), false);
            } else if (ring >= 0) {
                hide(ore, ring);
            }
        });
    }

    private void hide(Ore ore, int ring) {
        for (int i = 0; i < REGROW_TRIES; i++) {
            Cell cell = layout.randomCell(ring, random);
            Block block = world.getBlockAt(cell.x(), cell.y(), cell.z());
            if (ROCK.contains(block.getType()) && buried(block)) {
                block.setType(ore.block(), false);
                return;
            }
        }
        scope.later(20L, () -> hide(ore, ring));
    }

    private static boolean buried(Block block) {
        for (BlockFace face : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
                BlockFace.EAST, BlockFace.WEST}) {
            if (!block.getRelative(face).getType().isOccluding()) {
                return false;
            }
        }
        return true;
    }

    // --- kit ---

    private static void equip(Player player, Gear gear) {
        PlayerInventory inventory = player.getInventory();
        inventory.setItem(SWORD_SLOT, tool(switch (gear.swordTier()) {
            case 2 -> Material.DIAMOND_SWORD;
            case 1 -> Material.IRON_SWORD;
            default -> Material.STONE_SWORD;
        }));
        ItemStack pickaxe = tool(Material.IRON_PICKAXE);
        pickaxe.addUnsafeEnchantment(Enchantment.EFFICIENCY, gear.pickaxeEfficiency());
        inventory.setItem(PICKAXE_SLOT, pickaxe);
        inventory.setChestplate(switch (gear.chestplateTier()) {
            case 2 -> tool(Material.DIAMOND_CHESTPLATE);
            case 1 -> tool(Material.IRON_CHESTPLATE);
            default -> null;
        });
        inventory.setLeggings(gear.leggings() ? tool(Material.IRON_LEGGINGS) : null);
        inventory.setBoots(gear.boots() ? tool(Material.IRON_BOOTS) : null);
        inventory.setHelmet(gear.helmet() ? tool(Material.IRON_HELMET) : null);
        inventory.setItemInOffHand(gear.shield() ? tool(Material.SHIELD) : null);
    }

    private static ItemStack tool(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setUnbreakable(true));
        return item;
    }

    private static void give(Player player, int slot, ItemStack item) {
        ItemStack held = player.getInventory().getItem(slot);
        item.setAmount(held == null ? 1 : Math.min(held.getAmount() + 1, item.getMaxStackSize()));
        player.getInventory().setItem(slot, item);
    }

    private void giveScout(Player player) {
        ItemStack scout = new ItemStack(Material.AMETHYST_SHARD);
        scout.editMeta(meta -> {
            meta.itemName(messages.get("minigame.antwar-item-scout"));
            meta.setItemModel(SCOUT_MODEL);
        });
        give(player, SCOUT_SLOT, scout);
    }

    private static void takeOne(Player player, int slot) {
        ItemStack held = player.getInventory().getItem(slot);
        if (held != null) {
            held.setAmount(held.getAmount() - 1);
            player.getInventory().setItem(slot, held);
        }
    }

    // --- TNT ---

    /** Only TNT can be placed, and it is lit at once. */
    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        event.setCancelled(true);
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (event.getBlockPlaced().getType() != Material.TNT || scope.held(player.getUniqueId())
                || !layout.inMine(block.getX(), block.getY(), block.getZ())) {
            return;
        }
        Location at = block.getLocation().add(0.5, 0.0, 0.5);
        scope.track(world.spawn(at, TNTPrimed.class, tnt -> {
            tnt.setFuseTicks(settings.tntFuseTicks());
            tnt.setSource(player);
            tnt.setPersistent(false);
        }));
        world.playSound(at, Sound.ENTITY_TNT_PRIMED, 1.0f, 1.0f);
        // The server puts the cancelled item back after this event
        scope.later(1L, () -> takeOne(player, TNT_SLOT));
    }

    @Override
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!(event.getEntity() instanceof TNTPrimed tnt) || !(tnt.getSource() instanceof Player source)) {
            event.blockList().clear();
            return;
        }
        Colony miner = colonies.get(source.getUniqueId());
        Location at = event.getLocation();
        event.setYield(0.0f);
        // A fixed ball instead of the vanilla blast, which hardly dents deepslate
        event.blockList().clear();
        int radius = settings.tntRadius();
        Block middle = at.getBlock();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block block = middle.getRelative(dx, dy, dz);
                    if (dx * dx + dy * dy + dz * dz > radius * radius + 1 || block.getType().isAir()
                            || !diggable(block) || digging() && rivalGround(block, miner)) {
                        continue;
                    }
                    Ore ore = Ore.of(block.getType());
                    if (ore != null) {
                        regrow(ore, block);
                    }
                    event.blockList().add(block);
                }
            }
        }
        if (digging()) {
            return;
        }
        double reach = settings.tntDamageRadius() * settings.tntDamageRadius();
        for (Colony colony : List.copyOf(colonies.values())) {
            if (colony != miner && elimination.isAlive(colony.owner)
                    && coreLocation(colony).distanceSquared(at) <= reach) {
                hurtQueen(colony, settings.tntCoreDamage(), source);
            }
        }
    }

    // --- queens ---

    @Override
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            Colony colony = coreAt(event.getClickedBlock());
            if (colony != null && elimination.isAlive(id)) {
                event.setCancelled(true);
                punchQueen(player, colony);
            }
            return;
        }
        // Placing TNT must not use the block behind it; denying a plain block would cancel the placing too
        Block clicked = event.getClickedBlock();
        if (clicked != null && clicked.getType().isInteractable()) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
        ItemStack item = event.getItem();
        if (event.getAction().isRightClick() && item != null && item.getType() == Material.AMETHYST_SHARD) {
            event.setCancelled(true);
            if (!player.hasCooldown(Material.AMETHYST_SHARD) && !scope.held(id)) {
                player.setCooldown(Material.AMETHYST_SHARD, SCOUT_COOLDOWN_TICKS);
                takeOne(player, SCOUT_SLOT);
                scout(player);
            }
        }
    }

    private void punchQueen(Player attacker, Colony colony) {
        UUID id = attacker.getUniqueId();
        if (colony.owner.equals(id) || scope.held(id)) {
            return;
        }
        if (digging()) {
            attacker.sendActionBar(messages.get("minigame.antwar-burrow-protected"));
            return;
        }
        hurtQueen(colony, 1, attacker);
    }

    /**
     * An attack lands at most once per {@code core-damage-cooldown-ticks}, so neither a pile of TNT nor a crowd of
     * attackers can take a queen down before her owner can answer the alarm. Starving ignores that.
     *
     * @param attacker null when nobody in particular did it
     */
    private void hurtQueen(Colony colony, int damage, Player attacker) {
        if (elimination.aliveCount() < 2) {
            return; // the last queen has won, whatever else goes off in the same tick
        }
        if (attacker != null) {
            if (tick < colony.hurtReadyAt) {
                return;
            }
            colony.hurtReadyAt = tick + settings.coreDamageCooldownTicks();
        }
        colony.coreHealth = Math.max(0, colony.coreHealth - damage);
        Location at = coreLocation(colony);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.0f, 1.2f);
        world.spawnParticle(Particle.CRIT, at, 12, 0.4, 0.4, 0.4, 0.1);
        showHealth(colony);
        if (colony.coreHealth > 0) {
            if (attacker != null) {
                alarm(colony);
            }
            updateStandings();
            return;
        }
        if (attacker != null) {
            colonies.get(attacker.getUniqueId()).kills++;
            scope.broadcast("minigame.antwar-queen-killed",
                    MessageService.ph("player", scope.name(colony.owner)),
                    MessageService.ph("killer", attacker.getName()));
        } else {
            scope.broadcast("minigame.antwar-queen-starved", MessageService.ph("player", scope.name(colony.owner)));
        }
        eliminate(colony);
    }

    private void alarm(Colony colony) {
        for (Player player : scope.onlinePlayers()) {
            if (player.getUniqueId().equals(colony.owner)) {
                player.sendActionBar(messages.get("minigame.antwar-queen-attacked",
                        MessageService.ph("bar", healthBar(colony)),
                        MessageService.ph("health", colony.coreHealth)));
                player.playSound(player, Sound.BLOCK_BELL_USE, 1.0f, 0.7f);
            }
        }
    }

    private void eliminate(Colony colony) {
        Location at = coreLocation(colony);
        colony.coreHealth = 0;
        world.playEffect(at, Effect.STEP_SOUND, Material.RESPAWN_ANCHOR);
        at.getBlock().setType(Material.AIR, false);
        colony.label.remove();
        colony.queen.remove();
        elimination.eliminate(colony.owner);
        if (scope.contains(colony.owner)) {
            for (Player player : scope.onlinePlayers()) {
                if (player.getUniqueId().equals(colony.owner)) {
                    player.setGlowing(false);
                }
            }
            scope.eliminate(colony.owner);
        }
        updateStandings();
        if (elimination.aliveCount() <= 1) {
            finish();
        }
    }

    // --- scouting ---

    /** Outlines only the user sees: every enemy while they are still hidden, every enemy queen afterwards. */
    private void scout(Player scout) {
        world.playSound(scout.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, 1.4f);
        boolean queens = !digging();
        for (Colony colony : colonies.values()) {
            if (colony.owner.equals(scout.getUniqueId()) || !elimination.isAlive(colony.owner)) {
                continue;
            }
            if (queens) {
                outline(scout, location(layout.cores().get(colony.burrow)), 1.02f, 1.02f);
                continue;
            }
            for (Player enemy : scope.onlinePlayers()) {
                if (enemy.getUniqueId().equals(colony.owner)) {
                    follow(outline(scout, enemy.getLocation(), 0.6f, 1.8f), enemy);
                }
            }
        }
        scout.sendActionBar(messages.get(queens ? "minigame.antwar-scout-queens" : "minigame.antwar-scout-enemies"));
    }

    private BlockDisplay outline(Player viewer, Location feet, float width, float height) {
        Location at = feet.clone();
        at.setYaw(0.0f);
        at.setPitch(0.0f);
        BlockDisplay outline = scope.track(world.spawn(at, BlockDisplay.class, spawned -> {
            spawned.setBlock(Material.RED_STAINED_GLASS.createBlockData());
            spawned.setTransformation(new Transformation(new Vector3f(-width / 2.0f, -0.01f, -width / 2.0f),
                    new Quaternionf(), new Vector3f(width, height, width), new Quaternionf()));
            spawned.setGlowing(true);
            spawned.setGlowColorOverride(Color.RED);
            spawned.setTeleportDuration(SCOUT_FOLLOW_TICKS);
            spawned.setVisibleByDefault(false);
            spawned.setPersistent(false);
        }));
        viewer.showEntity(plugin, outline);
        scope.later(settings.scoutGlowSeconds() * 20L, outline::remove);
        return outline;
    }

    private void follow(BlockDisplay outline, Player enemy) {
        scope.later(SCOUT_FOLLOW_TICKS, () -> {
            if (outline.isValid() && elimination.isAlive(enemy.getUniqueId())) {
                Location at = enemy.getLocation();
                at.setYaw(0.0f);
                at.setPitch(0.0f);
                outline.teleport(at);
                follow(outline, enemy);
            }
        });
    }

    // --- fighting ---

    @Override
    public void onDamaged(Player victim, EntityDamageEvent event) {
        UUID id = victim.getUniqueId();
        if (event.isCancelled()) {
            return;
        }
        if (!elimination.isAlive(id) || scope.held(id)) {
            event.setCancelled(true);
            return;
        }
        Entity cause = event.getDamageSource().getCausingEntity();
        boolean byEnemy = cause instanceof Player && cause != victim;
        if (byEnemy && digging()) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamageSource().getDirectEntity() instanceof TNTPrimed tnt) {
            if (tnt.getLocation().distanceSquared(victim.getLocation())
                    > settings.tntDamageRadius() * settings.tntDamageRadius()) {
                event.setCancelled(true);
                return;
            }
            event.setDamage(settings.tntPlayerDamage());
        }
        if (byEnemy) {
            lastHits.put(id, new Hit(cause.getUniqueId(), tick));
        }
        if (event.getFinalDamage() >= victim.getHealth()) {
            event.setCancelled(true);
            die(victim);
        }
    }

    private void die(Player victim) {
        UUID id = victim.getUniqueId();
        Colony colony = colonies.get(id);
        Hit hit = lastHits.remove(id);
        if (hit != null && tick - hit.tick() <= settings.killCreditSeconds() * 20L) {
            colonies.get(hit.attacker()).kills++;
            scope.broadcast("minigame.antwar-kill", MessageService.ph("player", victim.getName()),
                    MessageService.ph("killer", scope.name(hit.attacker())));
        } else {
            scope.broadcast("minigame.antwar-death", MessageService.ph("player", victim.getName()));
        }
        world.spawnParticle(Particle.CLOUD, victim.getLocation().add(0.0, 1.0, 0.0), 20, 0.3, 0.5, 0.3, 0.02);
        if (colony.lives <= 0) {
            scope.broadcast("minigame.antwar-out", MessageService.ph("player", victim.getName()));
            eliminate(colony);
            return;
        }
        colony.lives--;
        colony.gear = colony.gear.loseTop();
        equip(victim, colony.gear);
        victim.getInventory().setItem(TNT_SLOT, null);
        victim.setHealth(victim.getAttribute(Attribute.MAX_HEALTH).getValue());
        victim.setFireTicks(0);
        victim.setFallDistance(0.0f);
        victim.setVelocity(new Vector());
        victim.addPotionEffect(effect(PotionEffectType.BLINDNESS, settings.respawnDelayTicks(), 0));
        victim.teleport(location(layout.spawns().get(colony.burrow)));
        scope.hold(victim, settings.respawnDelayTicks(),
                messages.get("minigame.antwar-respawn-title", "lives", Integer.toString(colony.lives)));
        updateStandings();
    }

    @Override
    public void onPickupItem(Player player, EntityPickupItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onQuit(Player player) {
        if (elimination.isAlive(player.getUniqueId())) {
            eliminate(colonies.get(player.getUniqueId()));
        }
    }

    private void finish() {
        List<UUID> ranked = elimination.ranked(Comparator.<UUID>comparingInt(id -> -colonies.get(id).coreHealth)
                .thenComparingInt(id -> -colonies.get(id).kills)
                .thenComparingInt(id -> -colonies.get(id).oreValue));
        Map<UUID, Integer> bonus = new HashMap<>();
        colonies.forEach((id, colony) -> bonus.put(id, colony.goldCoins + colony.kills * settings.killCoins()));
        scope.conclude(RankedResult.of(ranked, coinRewards, bonus, settings.bonusCoinCap()));
    }

    @Override
    public void cancel() {
        if (scope != null) {
            scope.close();
        }
    }

    private Location coreLocation(Colony colony) {
        return location(layout.cores().get(colony.burrow)).add(0.0, 0.5, 0.0);
    }

    private static PotionEffect effect(PotionEffectType type, int ticks, int amplifier) {
        return new PotionEffect(type, ticks, amplifier, false, false, false);
    }

    private Location location(Marker marker) {
        return new Location(world, marker.x(), marker.y(), marker.z(), marker.yaw(), 0.0f);
    }
}
