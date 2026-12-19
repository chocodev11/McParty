package dev.epicc.config;

import dev.epicc.board.BoardSpaceSettings;
import dev.epicc.board.FinaleSettings;
import dev.epicc.board.StarSettings;
import dev.epicc.board.economy.EconomySettings;
import dev.epicc.board.economy.ShopItem;
import dev.epicc.board.spotlight.SpotlightMode;
import dev.epicc.board.spotlight.SpotlightSettings;
import dev.epicc.minigame.ColorChaosSettings;
import dev.epicc.minigame.ElytraSettings;
import dev.epicc.minigame.HotPotatoSettings;
import dev.epicc.minigame.MatchRules;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.SpleefPlatform;
import dev.epicc.minigame.SpleefSettings;
import dev.epicc.minigame.antwar.AntwarSettings;
import dev.epicc.minigame.blockjump.BlockJumpSettings;
import dev.epicc.minigame.brawl.BrawlMode;
import dev.epicc.minigame.brawl.BrawlSettings;
import dev.epicc.minigame.chairs.ChairsSettings;
import dev.epicc.minigame.kingofthehill.HillSettings;
import dev.epicc.minigame.lasertag.LaserTagSettings;
import dev.epicc.minigame.shootingrange.ShootingRangeSettings;
import dev.epicc.minigame.shootingrange.TargetKind;
import dev.epicc.minigame.skywars.LootTable;
import dev.epicc.minigame.skywars.SkywarsSettings;
import dev.epicc.minigame.speedrace.RedLightSettings;
import dev.epicc.minigame.speedrace.SpeedRaceSettings;
import dev.epicc.minigame.sumo.SumoSettings;
import dev.epicc.minigame.wardenescape.WardenSettings;
import dev.epicc.lobby.parkour.LobbyParkourDefinition;
import dev.epicc.lobby.parkour.LobbyParkourPoint;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PluginConfig {

    private final JavaPlugin plugin;

    private int minPlayers;
    private int maxPlayers;
    private int maxInstances;
    private int startCountdownSeconds;
    private boolean autoStartEnabled;
    private int autoStartWaitSeconds;
    private int autoStartHalfFullSeconds;
    private int autoStartFullSeconds;
    private int startingCoins;
    private int maxRounds;
    private int diceMin;
    private int diceMax;
    private int diceInteractSeconds;
    private int diceSpinIntervalTicks;
    private double diceSpawnDistance;
    private float diceSpinScale;
    private float diceHatScale;
    private double hopUpVelocity;
    private double hopApexHeight;
    private double hopRiseMaxSeconds;
    private double hopFallMaxSeconds;
    private boolean concurrentHops;
    private boolean recapEnabled;
    private boolean boardSpacesEnabled;
    private int boardSpaceCoinMin;
    private int boardSpaceCoinMax;
    private int boardSpaceTrapCoins;
    private boolean boardSpacePaintPads;
    private StarSettings stars;
    private SpotlightSettings spotlight;
    private FinaleSettings finale;
    private EconomySettings economy;
    private int dummyDurationSeconds;
    private List<Integer> dummyCoinRewards;
    private int minigameIntroSeconds;
    private int minigameEndSeconds;
    private Map<String, MatchRules.Overrides> minigameRules;

    private HotPotatoSettings hotPotato;

    private SpleefSettings spleef;
    private ColorChaosSettings colorChaos;
    private LaserTagSettings laserTag;
    private ShootingRangeSettings shootingRange;
    private SpeedRaceSettings speedRace;
    private RedLightSettings redLight;
    private BlockJumpSettings blockJump;
    private HillSettings kingOfTheHill;
    private SkywarsSettings miniSkywars;
    private BrawlSettings brawl;
    private WardenSettings wardenEscape;
    private AntwarSettings antwar;
    private SumoSettings sumo;
    private ChairsSettings musicalChairs;

    private String elytraCourseId;
    private ElytraSettings elytra;
    private double elytraDefaultRingRadius;

    private boolean seamlessWorldChangeEnabled;

    private boolean resourcePackEnabled;
    private String resourcePackMode;
    private String resourcePackSendOn;
    private boolean resourcePackRequired;
    private boolean resourcePackKickOnDecline;
    private int resourcePackSendDelayTicks;
    private String resourcePackExternalUrl;
    private String resourcePackExternalSha1;
    private String resourcePackLocalZipName;
    private String resourcePackLocalBind;
    private int resourcePackLocalPort;
    private String resourcePackLocalPublicUrl;

    private boolean tabListEnabled;
    private int tabListRefreshTicks;
    private boolean tabListPartyOnly;
    private String tabListHeader;
    private String tabListFooter;
    private String tabListPlayerName;
    private String tabListHostPlayerName;

    private String databaseSqliteFile;
    private String databaseStatsFile;

    private boolean slimeEnabled;
    private String slimeWorldsDirectory;
    private String slimeTemplateWorld;
    private String slimeWorldPrefix;
    private boolean slimeAllowMonsters;
    private boolean slimeAllowAnimals;
    private boolean slimePvp;
    private int slimeViewDistance;
    private int slimeBoardViewDistance;
    private int slimeSimulationDistance;
    private String fallbackWorld;
    private double fallbackX, fallbackY, fallbackZ;
    private float fallbackYaw, fallbackPitch;

    private String lobbySlimeTemplate;
    private double lobbySpawnX;
    private double lobbySpawnY;
    private double lobbySpawnZ;
    private float lobbySpawnYaw;
    private float lobbySpawnPitch;
    private int lobbyBoundMinX;
    private int lobbyBoundMinY;
    private int lobbyBoundMinZ;
    private int lobbyBoundMaxX;
    private int lobbyBoundMaxY;
    private int lobbyBoundMaxZ;
    private String lobbyParkourCourseId;
    private LobbyParkourDefinition lobbyParkour;

    private boolean hologramsEnabled;
    private String hologramsFile;
    private int hologramScanIntervalTicks;
    private float hologramDefaultViewRange;

    public PluginConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        reload();
    }

    /**
     * Re-read {@code config.yml} from disk into this instance.
     * Callers must re-apply values to services that snapshot config at construction.
     */
    public void reload() {
        plugin.reloadConfig();
        FileConfiguration c = plugin.getConfig();

        minPlayers = c.getInt("party.min-players", 2);
        maxPlayers = c.getInt("party.max-players", 8);
        maxInstances = c.getInt("party.max-instances", 12);
        startCountdownSeconds = c.getInt("party.start-countdown-seconds", 5);
        autoStartEnabled = c.getBoolean("party.auto-start.enabled", true);
        autoStartWaitSeconds = Math.max(3, c.getInt("party.auto-start.wait-seconds", 30));
        autoStartHalfFullSeconds = Math.max(3, c.getInt("party.auto-start.half-full-seconds", 15));
        autoStartFullSeconds = Math.max(1, c.getInt("party.auto-start.full-seconds", 5));
        startingCoins = c.getInt("party.starting-coins", 10);
        maxRounds = Math.max(0, c.getInt("party.max-rounds", 15));
        diceMin = c.getInt("board.dice-min", 1);
        diceMax = c.getInt("board.dice-max", 6);
        diceInteractSeconds = c.getInt("board.dice-interact-seconds", 8);
        diceSpinIntervalTicks = c.getInt("board.dice-spin-interval-ticks", 4);
        diceSpawnDistance = c.getDouble("board.dice-spawn-distance", 2.5);
        diceSpinScale = (float) c.getDouble("board.dice-spin-scale", 0.7);
        diceHatScale = (float) c.getDouble("board.dice-hat-scale", 0.8);
        hopUpVelocity = c.getDouble("board.hop-up-velocity", 1.25);
        hopApexHeight = Math.max(2.0, c.getDouble("board.hop-apex-height", 8.0));
        hopRiseMaxSeconds = c.getDouble("board.hop-rise-max-seconds", 2.0);
        hopFallMaxSeconds = c.getDouble("board.hop-fall-max-seconds", 4.0);
        concurrentHops = c.getBoolean("board.concurrent-hops", true);
        recapEnabled = c.getBoolean("board.recap.enabled", true);
        boardSpacesEnabled = c.getBoolean("board.spaces.enabled", true);
        boardSpaceCoinMin = Math.max(1, c.getInt("board.spaces.coin-min", 5));
        boardSpaceCoinMax = Math.max(boardSpaceCoinMin, c.getInt("board.spaces.coin-max", 10));
        boardSpaceTrapCoins = Math.max(1, c.getInt("board.spaces.trap-coins", 6));
        boardSpacePaintPads = c.getBoolean("board.spaces.paint-pads", true);
        stars = new StarSettings(
                c.getBoolean("board.stars.enabled", true),
                Math.max(0, c.getInt("board.stars.price", 20)),
                Math.max(0, c.getInt("board.stars.finish-bonus", 1))
        );
        spotlight = new SpotlightSettings(
                SpotlightMode.parse(c.getString("board.spotlight.mode"), SpotlightMode.EVENTS),
                c.getBoolean("board.spotlight.camera", true),
                Math.clamp(c.getInt("board.spotlight.beat-ticks", 50), 12, 200),
                Math.clamp(c.getInt("board.spotlight.quick-ticks", 24), 12, 200)
        );
        finale = new FinaleSettings(
                Math.max(0, c.getInt("board.finale.rounds", 3)),
                Math.max(1, c.getInt("board.finale.space-multiplier", 2)),
                Math.max(0, c.getInt("board.finale.leader-bounty", 20)),
                c.getBoolean("board.finale.spotlight-all", true),
                c.getBoolean("board.finale.catch-up-item", true)
        );
        Map<ShopItem, Integer> shopPrices = new EnumMap<>(ShopItem.class);
        for (ShopItem item : ShopItem.values()) {
            shopPrices.put(item, Math.max(0, c.getInt("board.shop.prices." + item.id(), item.defaultPrice())));
        }
        economy = new EconomySettings(
                c.getBoolean("board.placement-bonus-dice", true),
                c.getBoolean("board.shop.enabled", true),
                Math.clamp(c.getInt("board.prep-seconds", 8), 3, 60),
                Math.max(0, c.getInt("board.shop.price-increase-percent", 50)),
                Math.max(0, c.getInt("board.shop.max-purchases-per-round", 1)),
                Math.max(0, c.getInt("board.shop.max-uses-per-round", 1)),
                c.getBoolean("board.shop.usable-same-round", true),
                shopPrices,
                Math.max(0, c.getInt("board.bounty.price", 15)),
                Math.max(0, c.getInt("board.shop.thief-coins", 12))
        );

        dummyDurationSeconds = c.getInt("minigame.dummy-duration-seconds", 5);
        List<Integer> rewards = c.getIntegerList("minigame.dummy-coin-rewards");
        dummyCoinRewards = rewards.isEmpty() ? List.of(20, 16, 14, 12, 10, 9, 8, 7) : new ArrayList<>(rewards);
        minigameIntroSeconds = Math.clamp(c.getInt("minigame.intro-seconds", 5), 0, 30);
        minigameEndSeconds = Math.clamp(c.getInt("minigame.end-seconds", 3), 0, 15);
        minigameRules = readMinigameRules(c.getConfigurationSection("minigame"));

        MinigameArenaSpec hotPotatoArena = new MinigameArenaSpec(
                c.getString("minigame.hot_potato.arena.template", "hot_potato_arena"),
                c.getDouble("minigame.hot_potato.arena.spawn.x", Double.NaN),
                c.getDouble("minigame.hot_potato.arena.spawn.y", Double.NaN),
                c.getDouble("minigame.hot_potato.arena.spawn.z", Double.NaN),
                (float) c.getDouble("minigame.hot_potato.arena.spawn.yaw", 0),
                (float) c.getDouble("minigame.hot_potato.arena.spawn.pitch", 0),
                c.getInt("minigame.hot_potato.arena.boundary.minX", Integer.MAX_VALUE),
                c.getInt("minigame.hot_potato.arena.boundary.minY", Integer.MAX_VALUE),
                c.getInt("minigame.hot_potato.arena.boundary.minZ", Integer.MAX_VALUE),
                c.getInt("minigame.hot_potato.arena.boundary.maxX", Integer.MIN_VALUE),
                c.getInt("minigame.hot_potato.arena.boundary.maxY", Integer.MIN_VALUE),
                c.getInt("minigame.hot_potato.arena.boundary.maxZ", Integer.MIN_VALUE)
        );
        int fuseSeconds = Math.max(5, c.getInt("minigame.hot_potato.fuse-seconds", 20));
        hotPotato = new HotPotatoSettings(
                hotPotatoArena,
                Math.max(0.0, c.getDouble("minigame.hot_potato.spawn-radius", 4.0)),
                fuseSeconds,
                Math.max(0, c.getInt("minigame.hot_potato.fuse-step-seconds", 2)),
                Math.clamp(c.getInt("minigame.hot_potato.min-fuse-seconds", 10), 5, fuseSeconds),
                Math.max(1, c.getInt("minigame.hot_potato.break-ticks", 50)),
                Math.max(1, c.getInt("minigame.hot_potato.players-per-potato", 4)),
                Math.max(0.3, c.getDouble("minigame.hot_potato.throw-speed", 1.3)),
                c.getInt("minigame.hot_potato.runner-speed-amplifier", 1),
                c.getInt("minigame.hot_potato.holder-speed-amplifier", 2),
                Math.max(0, c.getInt("minigame.hot_potato.milk-tea.count", 1)),
                Math.max(1, c.getInt("minigame.hot_potato.milk-tea.seconds", 3)) * 20,
                Math.clamp(c.getInt("minigame.hot_potato.milk-tea.speed-amplifier", 3), 0, 9)
        );

        List<Material> spleefFloorMaterials = new ArrayList<>();
        for (String name : c.getStringList("minigame.spleef.floor-materials")) {
            Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
            if (material == null || !material.isBlock()) {
                plugin.getLogger().warning("Unknown Spleef floor material: " + name);
                continue;
            }
            if (!spleefFloorMaterials.contains(material)) {
                spleefFloorMaterials.add(material);
            }
        }
        if (spleefFloorMaterials.isEmpty()) {
            spleefFloorMaterials.add(Material.SNOW_BLOCK);
        }
        MinigameArenaSpec spleefArena = new MinigameArenaSpec(
                c.getString("minigame.spleef.arena.template", "spleef_arena"),
                c.getDouble("minigame.spleef.arena.spawn.x", Double.NaN),
                c.getDouble("minigame.spleef.arena.spawn.y", Double.NaN),
                c.getDouble("minigame.spleef.arena.spawn.z", Double.NaN),
                (float) c.getDouble("minigame.spleef.arena.spawn.yaw", 0),
                (float) c.getDouble("minigame.spleef.arena.spawn.pitch", 0),
                c.getInt("minigame.spleef.arena.boundary.minX", Integer.MAX_VALUE),
                c.getInt("minigame.spleef.arena.boundary.minY", Integer.MAX_VALUE),
                c.getInt("minigame.spleef.arena.boundary.minZ", Integer.MAX_VALUE),
                c.getInt("minigame.spleef.arena.boundary.maxX", Integer.MIN_VALUE),
                c.getInt("minigame.spleef.arena.boundary.maxY", Integer.MIN_VALUE),
                c.getInt("minigame.spleef.arena.boundary.maxZ", Integer.MIN_VALUE)
        );
        SpleefPlatform spleefPlatform = new SpleefPlatform(
                (int) Math.floor(spleefArena.spawnX()),
                (int) Math.floor(spleefArena.spawnZ()),
                c.getInt("minigame.spleef.platform.radius", 16),
                c.getInt("minigame.spleef.platform.bottom-y", 64),
                c.getInt("minigame.spleef.platform.layer-gap", 10),
                c.getInt("minigame.spleef.platform.layers", 3),
                spleefFloorMaterials.getFirst()
        );
        spleef = new SpleefSettings(
                Math.max(1, c.getInt("minigame.spleef.timeout-seconds", 120)),
                c.getDouble("minigame.spleef.fall-y", 61.0),
                Math.max(0.0, c.getDouble("minigame.spleef.spawn-radius", 7.0)),
                spleefArena,
                List.copyOf(spleefFloorMaterials),
                spleefPlatform,
                Math.max(0.0, c.getDouble("minigame.spleef.knockback", 1.4)),
                Math.max(1, c.getInt("minigame.spleef.powerup.spawn-interval-seconds", 8)),
                Math.max(1, c.getInt("minigame.spleef.powerup.max-active", 2)),
                Math.max(1, c.getInt("minigame.spleef.creeper.spawn-interval-seconds", 6)),
                Math.max(0, c.getInt("minigame.spleef.creeper.max-alive", 4)),
                Math.max(1, c.getInt("minigame.spleef.creeper.explosion-radius", 2)),
                Math.max(1, c.getInt("minigame.spleef.creeper.fuse-ticks", 30)),
                Math.max(1, c.getInt("minigame.spleef.creeper.auto-ignite-seconds", 10))
        );

        int colorChaosFloorSize = c.getInt("minigame.color_chaos.floor-size", 0);
        colorChaos = new ColorChaosSettings(
                new MinigameArenaSpec(
                        c.getString("minigame.color_chaos.arena.template", "color_chaos_arena"),
                        c.getDouble("minigame.color_chaos.arena.spawn.x", Double.NaN),
                        c.getDouble("minigame.color_chaos.arena.spawn.y", Double.NaN),
                        c.getDouble("minigame.color_chaos.arena.spawn.z", Double.NaN),
                        (float) c.getDouble("minigame.color_chaos.arena.spawn.yaw", 0),
                        (float) c.getDouble("minigame.color_chaos.arena.spawn.pitch", 0),
                        c.getInt("minigame.color_chaos.arena.boundary.minX", Integer.MAX_VALUE),
                        c.getInt("minigame.color_chaos.arena.boundary.minY", Integer.MAX_VALUE),
                        c.getInt("minigame.color_chaos.arena.boundary.minZ", Integer.MAX_VALUE),
                        c.getInt("minigame.color_chaos.arena.boundary.maxX", Integer.MIN_VALUE),
                        c.getInt("minigame.color_chaos.arena.boundary.maxY", Integer.MIN_VALUE),
                        c.getInt("minigame.color_chaos.arena.boundary.maxZ", Integer.MIN_VALUE)
                ),
                c.getInt("minigame.color_chaos.floor-y", 64),
                // "auto" (or anything else) reads as 0: the size follows the player count
                colorChaosFloorSize == 24 || colorChaosFloorSize == 32 || colorChaosFloorSize == 40
                        ? colorChaosFloorSize : 0,
                Math.max(10, c.getInt("minigame.color_chaos.first-delay-ticks", 80)),
                Math.max(10, c.getInt("minigame.color_chaos.min-delay-ticks", 30)),
                Math.max(0, c.getInt("minigame.color_chaos.delay-step-ticks", 5)),
                Math.max(1, c.getInt("minigame.color_chaos.max-rounds", 12)),
                Math.max(10, c.getInt("minigame.color_chaos.timeout-seconds", 75)),
                Math.max(10, c.getInt("minigame.color_chaos.drop-hold-ticks", 40)),
                Math.max(1, c.getInt("minigame.color_chaos.paint-ticks", 10)),
                Math.max(1, c.getInt("minigame.color_chaos.harder-every-rounds", 3)),
                Math.clamp(c.getInt("minigame.color_chaos.floor-colors.start", 3), 2, 8),
                Math.clamp(c.getInt("minigame.color_chaos.floor-colors.max", 6), 2, 8),
                Math.clamp(c.getInt("minigame.color_chaos.shape-size.start", 5), 2, 8),
                Math.clamp(c.getInt("minigame.color_chaos.shape-size.min", 2), 2, 8),
                Math.max(1, c.getInt("minigame.color_chaos.powerups.first-round", 2)),
                Math.max(1, c.getInt("minigame.color_chaos.powerups.every-rounds", 3)),
                Math.max(0, c.getInt("minigame.color_chaos.powerups.max-on-floor", 2))
        );

        laserTag = new LaserTagSettings(
                Math.max(10, c.getInt("minigame.laser_tag.duration-seconds", 90)),
                Math.max(1, c.getInt("minigame.laser_tag.hit-score", 1)),
                Math.max(1, c.getInt("minigame.laser_tag.miss-cooldown-ticks", 12)),
                Math.max(1, c.getInt("minigame.laser_tag.hit-cooldown-ticks", 3)),
                Math.clamp(c.getDouble("minigame.laser_tag.laser-range", 45.0), 4.0, 128.0),
                Math.clamp(c.getDouble("minigame.laser_tag.ray-size", 0.2), 0.0, 1.0),
                Math.max(1, c.getInt("minigame.laser_tag.respawn-delay-ticks", 10)),
                Math.max(0, c.getInt("minigame.laser_tag.spawn-protection-ticks", 40)),
                Math.max(0.0, c.getDouble("minigame.laser_tag.spawn-los-check-blocks", 15.0)),
                c.getBoolean("minigame.laser_tag.melee-tag", true),
                intMap(c, "minigame.laser_tag.streak-coins", Map.of(3, 1, 5, 1, 7, 1)),
                Math.max(0, c.getInt("minigame.laser_tag.streak-bonus-cap", 3)),
                c.getBoolean("minigame.laser_tag.night-vision", true),
                Math.clamp(c.getInt("minigame.laser_tag.speed-amplifier", 1), -1, 4),
                Math.max(0, c.getInt("minigame.laser_tag.frenzy-seconds", 15)),
                Math.max(0.0, c.getDouble("minigame.laser_tag.jump-pad.forward", 0.6)),
                Math.max(0.0, c.getDouble("minigame.laser_tag.jump-pad.up", 0.95)),
                Math.max(0, c.getInt("minigame.laser_tag.smoke-grenade.count", 1)),
                Math.max(1, c.getInt("minigame.laser_tag.smoke-grenade.seconds", 6)) * 20,
                Math.clamp(c.getDouble("minigame.laser_tag.smoke-grenade.radius", 3.0), 1.0, 8.0)
        );

        Map<TargetKind, Integer> targetPoints = new EnumMap<>(TargetKind.class);
        for (TargetKind kind : TargetKind.values()) {
            targetPoints.put(kind, c.getInt("minigame.shooting_range.points." + kind.key(), kind.defaultPoints()));
        }
        shootingRange = new ShootingRangeSettings(
                Math.max(10, c.getInt("minigame.shooting_range.duration-seconds", 60)),
                Math.max(1, c.getInt("minigame.shooting_range.target-refresh-ticks", 20)),
                Math.max(0, c.getInt("minigame.shooting_range.targets-base", 6)),
                Math.max(0, c.getInt("minigame.shooting_range.targets-per-player", 2)),
                Math.max(1, c.getInt("minigame.shooting_range.targets-cap", 24)),
                Map.copyOf(targetPoints),
                Math.clamp(c.getInt("minigame.shooting_range.penalty-percent", 10), 0, 100),
                Math.clamp(c.getDouble("minigame.shooting_range.rail-speed", 0.1), 0.0, 1.0),
                Math.max(1, c.getInt("minigame.shooting_range.golden.interval-seconds", 10)),
                Math.max(1, c.getInt("minigame.shooting_range.golden.lifetime-seconds", 6)),
                Math.max(0, c.getInt("minigame.shooting_range.golden.coins", 2)),
                Math.max(0.0, c.getDouble("minigame.shooting_range.golden.run-half-length", 5.0)),
                Math.clamp(c.getDouble("minigame.shooting_range.golden.speed", 0.25), 0.0, 1.0),
                Math.max(1, c.getInt("minigame.shooting_range.powerups.interval-seconds", 15)),
                Math.max(0, c.getInt("minigame.shooting_range.powerups.max-on-deck", 2)),
                Math.max(1, c.getInt("minigame.shooting_range.powerups.double-points-seconds", 8)),
                Math.max(1, c.getInt("minigame.shooting_range.powerups.rapid-fire-seconds", 8)),
                Math.max(1, c.getInt("minigame.shooting_range.accuracy-bonus.min-shots", 15)),
                Math.clamp(c.getDouble("minigame.shooting_range.accuracy-bonus.min-ratio", 0.6), 0.0, 1.0),
                Math.max(0, c.getInt("minigame.shooting_range.accuracy-bonus.coins", 2)),
                Math.max(0, c.getInt("minigame.shooting_range.bonus-coin-cap", 8))
        );

        speedRace = new SpeedRaceSettings(
                Math.max(10, c.getInt("minigame.speed_race.timeout-seconds", 75)),
                Math.max(1, c.getInt("minigame.speed_race.finish-grace-seconds", 20)),
                Math.max(0, c.getInt("minigame.speed_race.reset-penalty-ticks", 20)),
                Math.max(1, c.getInt("minigame.speed_race.reset-cooldown-ticks", 60)),
                Math.clamp(c.getInt("minigame.speed_race.base-speed-amplifier", 1), 0, 9),
                c.getBoolean("minigame.speed_race.invisible-racers", true),
                Math.clamp(c.getInt("minigame.speed_race.coin-boost.amplifier", 2), 0, 9),
                Math.max(1, c.getInt("minigame.speed_race.coin-boost.ticks", 30)),
                Math.clamp(c.getInt("minigame.speed_race.boost-pad.amplifier", 2), 0, 9),
                Math.max(1, c.getInt("minigame.speed_race.boost-pad.ticks", 20)),
                Math.clamp(c.getDouble("minigame.speed_race.trampoline.forward", 1.6), 0.0, 4.0),
                Math.clamp(c.getDouble("minigame.speed_race.trampoline.up", 0.9), 0.0, 4.0),
                Math.clamp(c.getDouble("minigame.speed_race.fan-lift", 0.6), 0.1, 2.0),
                Math.max(0, c.getInt("minigame.speed_race.pickup-bonus-coins", 1)),
                Math.max(0, c.getInt("minigame.speed_race.clean-run-bonus-coins", 2)),
                Math.max(0, c.getInt("minigame.speed_race.bonus-coin-cap", 10))
        );

        int[] green = ticksRange(c, "minigame.red_light.green-ticks", 40, 120);
        int[] red = ticksRange(c, "minigame.red_light.red-ticks", 40, 80);
        redLight = new RedLightSettings(
                Math.max(10, c.getInt("minigame.red_light.duration-seconds", 90)),
                green[0],
                green[1],
                Math.clamp(c.getDouble("minigame.red_light.fake-green-chance", 0.2), 0.0, 1.0),
                Math.max(1, c.getInt("minigame.red_light.amber-ticks", 12)),
                red[0],
                red[1],
                Math.max(0, c.getInt("minigame.red_light.grace-ticks", 10)),
                Math.clamp(c.getDouble("minigame.red_light.tolerance", 0.25), 0.0, 2.0)
        );

        blockJump = new BlockJumpSettings(
                Math.max(10, c.getInt("minigame.hopper.timeout-seconds", 75)),
                Math.max(1, c.getInt("minigame.hopper.finish-grace-seconds", 15)),
                Math.clamp(c.getInt("minigame.hopper.jump-count", 24), 6, 36),
                Math.clamp(c.getInt("minigame.hopper.start-height", 12), 11, 24),
                Math.max(3, c.getInt("minigame.hopper.generate-delay-ticks", 6)),
                Math.max(0, c.getInt("minigame.hopper.max-checkpoints", 3)),
                Math.max(0, c.getInt("minigame.hopper.checkpoint-delay-ticks", 20)),
                Math.max(1, c.getInt("minigame.hopper.reset-delay-ticks", 25)),
                Math.max(0, c.getInt("minigame.hopper.clean-finish-bonus-coins", 2)),
                Math.max(0, c.getInt("minigame.hopper.conical-hat.count", 2)),
                Math.max(1, c.getInt("minigame.hopper.conical-hat.glide-ticks", 50))
        );

        kingOfTheHill = new HillSettings(
                Math.max(10, c.getInt("minigame.king_of_the_hill.match-seconds", 150)),
                Math.max(1, c.getInt("minigame.king_of_the_hill.hill-hold-seconds", 12)),
                Math.max(0, c.getInt("minigame.king_of_the_hill.overtime-max-seconds", 10)),
                Math.clamp(c.getInt("minigame.king_of_the_hill.bridge-blocks", 32), 1, 64),
                Math.max(1, c.getInt("minigame.king_of_the_hill.respawn-hold-ticks", 20)),
                Math.clamp(c.getDouble("minigame.king_of_the_hill.anti-trap-margin", 1.0), 0.0, 4.0),
                Math.clamp(c.getDouble("minigame.king_of_the_hill.punch.push", 0.5), 0.0, 3.0),
                Math.clamp(c.getDouble("minigame.king_of_the_hill.punch.lift", 0.36), 0.0, 2.0),
                Math.max(0, c.getInt("minigame.king_of_the_hill.clog.count", 3)),
                Math.clamp(c.getDouble("minigame.king_of_the_hill.clog.push", 1.4), 0.0, 3.0),
                Math.clamp(c.getDouble("minigame.king_of_the_hill.clog.lift", 0.5), 0.0, 2.0),
                Math.max(1, c.getInt("minigame.king_of_the_hill.hill-coins.per-seconds", 4)),
                Math.max(0, c.getInt("minigame.king_of_the_hill.hill-coins.cap", 3))
        );

        int skywarsDuration = Math.max(30, c.getInt("minigame.mini_skywars.duration-seconds", 90));
        int skywarsGrace = Math.clamp(c.getInt("minigame.mini_skywars.grace-seconds", 15), 1, skywarsDuration - 2);
        String kitBlockName = nullToEmpty(c.getString("minigame.mini_skywars.kit.block", "bricks"));
        Material kitBlock = Material.matchMaterial(kitBlockName);
        if (kitBlock == null || !kitBlock.isBlock() || !kitBlock.isItem()) {
            plugin.getLogger().warning("Unknown Mini Skywars kit block: " + kitBlockName);
            kitBlock = Material.BRICKS;
        }
        miniSkywars = new SkywarsSettings(
                skywarsDuration,
                skywarsGrace,
                Math.clamp(c.getInt("minigame.mini_skywars.border-shrink-start-seconds", 45), skywarsGrace + 1,
                        skywarsDuration - 1),
                Math.max(2.0, c.getDouble("minigame.mini_skywars.border.start-size", 96.0)),
                Math.max(1.0, c.getDouble("minigame.mini_skywars.border.end-size", 20.0)),
                Math.max(0.0, c.getDouble("minigame.mini_skywars.border.damage-amount", 1.0)),
                Math.max(0.0, c.getDouble("minigame.mini_skywars.border.damage-buffer", 0.0)),
                kitBlock,
                Math.clamp(c.getInt("minigame.mini_skywars.kit.amount", 32), 1, 64),
                Math.max(3, c.getInt("minigame.mini_skywars.height-cap-above-center", 18)),
                Math.max(0.0, c.getDouble("minigame.mini_skywars.height-cap-damage", 4.0)),
                Math.clamp(c.getDouble("minigame.mini_skywars.snowball-push", 0.5), 0.0, 3.0),
                Math.max(0, c.getInt("minigame.mini_skywars.kill-credit-seconds", 8)),
                Math.max(0, c.getInt("minigame.mini_skywars.levels-per-kill", 3)),
                Math.max(0, c.getInt("minigame.mini_skywars.kill-bonus-coins", 1)),
                Math.max(0, c.getInt("minigame.mini_skywars.kill-bonus-cap", 3)),
                lootTable(c, "minigame.mini_skywars.loot.t1"),
                lootTable(c, "minigame.mini_skywars.loot.t2"),
                lootTable(c, "minigame.mini_skywars.loot.t3")
        );

        brawl = new BrawlSettings(
                BrawlMode.parse(c.getString("minigame.brawl.mode"), BrawlMode.RANDOM),
                Math.max(10, c.getInt("minigame.brawl.duration-seconds", 150)),
                Math.max(0, c.getInt("minigame.brawl.respawn-hold-ticks", 30)),
                Math.max(0, c.getInt("minigame.brawl.spawn-protection-ticks", 40)),
                Math.max(0.0, c.getDouble("minigame.brawl.spawn-los-check-blocks", 15.0)),
                Math.max(0, c.getInt("minigame.brawl.kill-credit-seconds", 8)),
                Math.clamp(c.getDouble("minigame.brawl.pit-radius", 4.5), 1.0, 30.0),
                Math.max(0, c.getInt("minigame.brawl.pit-bonus", 1)),
                Math.max(1, c.getInt("minigame.brawl.streak-bounty", 3)),
                Math.clamp(c.getDouble("minigame.brawl.kill-heal", 8.0), 0.0, 40.0),
                Math.max(0, c.getInt("minigame.brawl.kill-arrows", 1)),
                Math.clamp(c.getInt("minigame.brawl.sword-arrows", 6), 1, 64)
        );

        wardenEscape = new WardenSettings(
                Math.max(20, c.getInt("minigame.warden_escape.time-limit-seconds", 150)),
                Math.max(60, c.getInt("minigame.warden_escape.head-start-ticks", 90)),
                Math.max(0.5, c.getDouble("minigame.warden_escape.start-speed", 4.6)),
                Math.max(0.5, c.getDouble("minigame.warden_escape.final-speed", 11.0)),
                Math.max(1, c.getInt("minigame.warden_escape.final-speed-seconds", 90)),
                Math.max(5.0, c.getDouble("minigame.warden_escape.leash", 30.0)),
                Math.max(0, c.getInt("minigame.warden_escape.surge-ticks", 40)),
                Math.max(1, c.getInt("minigame.warden_escape.boost-cooldown-ticks", 200)),
                Math.max(0, c.getInt("minigame.warden_escape.boost-ticks", 40)),
                Math.clamp(c.getDouble("minigame.warden_escape.boost-push", 1.1), 0.0, 3.0),
                Math.max(0, c.getInt("minigame.warden_escape.echo-shard-coins", 1)),
                Math.max(0, c.getInt("minigame.warden_escape.echo-shard-cap", 5)),
                Math.max(0, c.getInt("minigame.warden_escape.firecracker.count", 1)),
                Math.max(1, c.getInt("minigame.warden_escape.firecracker.stun-ticks", 30)),
                Math.clamp(c.getDouble("minigame.warden_escape.firecracker.radius", 6.0), 1.0, 16.0)
        );

        int antwarDuration = Math.max(30, c.getInt("minigame.antwar.duration-seconds", 120));
        int antwarDig = Math.clamp(c.getInt("minigame.antwar.preparation-seconds", 25), 1, antwarDuration - 10);
        antwar = new AntwarSettings(
                antwarDuration,
                antwarDig,
                Math.max(0, c.getInt("minigame.antwar.respawn-lives", 1)),
                Math.max(1, c.getInt("minigame.antwar.respawn-delay-ticks", 60)),
                Math.max(1, c.getInt("minigame.antwar.ore-regeneration-seconds", 8)),
                Math.max(1, c.getInt("minigame.antwar.scout-pulse-seconds", 20)),
                Math.max(1, c.getInt("minigame.antwar.scout-glow-seconds", 5)),
                Math.max(1, c.getInt("minigame.antwar.core-health", 20)),
                Math.max(0, c.getInt("minigame.antwar.core-damage-cooldown-ticks", 10)),
                Math.max(1, c.getInt("minigame.antwar.tnt.fuse-ticks", 40)),
                Math.clamp(c.getInt("minigame.antwar.tnt.radius", 2), 0, 5),
                Math.max(0.0, c.getDouble("minigame.antwar.tnt.damage-radius", 3.0)),
                Math.max(0.0, c.getDouble("minigame.antwar.tnt.player-damage", 6.0)),
                Math.max(0, c.getInt("minigame.antwar.tnt.core-damage", 2)),
                Math.clamp(c.getInt("minigame.antwar.sudden-death.last-seconds", 20), 1,
                        antwarDuration - antwarDig - 1),
                Math.max(1, c.getInt("minigame.antwar.sudden-death.core-loss-every-ticks", 40)),
                Math.max(10, c.getInt("minigame.antwar.max-hearts", 12)),
                Math.max(0, c.getInt("minigame.antwar.kill-credit-seconds", 8)),
                Math.max(0, c.getInt("minigame.antwar.gold-ore-coins", 2)),
                Math.max(0, c.getInt("minigame.antwar.kill-bonus-coins", 1)),
                Math.max(0, c.getInt("minigame.antwar.bonus-coin-cap", 6))
        );

        sumo = new SumoSettings(
                Math.max(20, c.getInt("minigame.sumo.duration-seconds", 90)),
                Math.clamp(c.getDouble("minigame.sumo.push", 0.55), 0.0, 3.0),
                Math.clamp(c.getDouble("minigame.sumo.lift", 0.36), 0.0, 2.0),
                Math.clamp(c.getDouble("minigame.sumo.sprint-multiplier", 1.4), 1.0, 3.0),
                Math.max(0, c.getInt("minigame.sumo.hit-immunity-ticks", 8)),
                Math.max(1, c.getInt("minigame.sumo.shrink-after-seconds", 20)),
                Math.max(1, c.getInt("minigame.sumo.shrink-every-seconds", 5)),
                Math.max(1.0, c.getDouble("minigame.sumo.min-radius", 3.0)),
                Math.clamp(c.getInt("minigame.sumo.floor-depth", 2), 1, 8),
                Math.max(0, c.getInt("minigame.sumo.kill-credit-seconds", 6))
        );

        List<Integer> chairsMusic = c.getIntegerList("minigame.musical_chairs.music-seconds");
        int chairsMusicMin = chairsMusic.size() == 2 ? Math.max(1, chairsMusic.get(0)) : 6;
        int chairsMusicMax = chairsMusic.size() == 2 ? Math.max(chairsMusicMin, chairsMusic.get(1)) : 12;
        List<Key> chairsSongs = new ArrayList<>();
        List<String> chairsSongNames = c.contains("minigame.musical_chairs.songs")
                ? c.getStringList("minigame.musical_chairs.songs")
                : List.of("music_disc.pigstep", "music_disc.otherside", "music_disc.chirp", "music_disc.blocks");
        for (String name : chairsSongNames) {
            NamespacedKey song = NamespacedKey.fromString(name);
            if (song == null || Registry.SOUNDS.get(song) == null) {
                plugin.getLogger().warning("Unknown Musical Chairs song: " + name);
                continue;
            }
            chairsSongs.add(song);
        }
        musicalChairs = new ChairsSettings(
                chairsMusicMin,
                chairsMusicMax,
                Math.max(0, c.getInt("minigame.musical_chairs.arm-ticks", 15)),
                Math.max(1, c.getInt("minigame.musical_chairs.claim-seconds", 4)) * 20,
                Math.max(1, c.getInt("minigame.musical_chairs.result-ticks", 40)),
                Math.clamp(c.getDouble("minigame.musical_chairs.out-per-round", 0.34), 0.0, 1.0),
                Math.clamp(c.getDouble("minigame.musical_chairs.push", 0.45), 0.0, 3.0),
                Math.clamp(c.getDouble("minigame.musical_chairs.lift", 0.3), 0.0, 2.0),
                Math.max(30, c.getInt("minigame.musical_chairs.max-seconds", 150)),
                List.copyOf(chairsSongs)
        );

        elytraCourseId = nullToEmpty(c.getString("minigame.elytra_race.course", "default"));
        if (elytraCourseId.isBlank()) {
            elytraCourseId = "default";
        }
        elytra = new ElytraSettings(
                Math.max(30, c.getInt("minigame.elytra_race.timeout-seconds", 120)),
                Math.max(1, c.getInt("minigame.elytra_race.finish-grace-seconds", 25)),
                Math.clamp(c.getDouble("minigame.elytra_race.ring-push", 0.2), 0.0, 2.0),
                Math.clamp(c.getDouble("minigame.elytra_race.center-push", 0.45), 0.0, 2.0),
                Math.max(0, c.getInt("minigame.elytra_race.center-bonus-coins", 1)),
                Math.max(0, c.getInt("minigame.elytra_race.bonus-coin-cap", 10))
        );
        elytraDefaultRingRadius = Math.max(0.5, c.getDouble("minigame.elytra_race.default-ring-radius", 3.0));

        seamlessWorldChangeEnabled = c.getBoolean("seamless-world-change.enabled", true);

        resourcePackEnabled = c.getBoolean("resource-pack.enabled", true);
        resourcePackMode = c.getString("resource-pack.mode", "local");
        resourcePackSendOn = c.getString("resource-pack.send-on", "party");
        resourcePackRequired = c.getBoolean("resource-pack.required", false);
        resourcePackKickOnDecline = c.getBoolean("resource-pack.kick-on-decline", false);
        resourcePackSendDelayTicks = Math.max(0, c.getInt("resource-pack.send-delay-ticks", 20));
        resourcePackExternalUrl = nullToEmpty(c.getString("resource-pack.external.url"));
        resourcePackExternalSha1 = nullToEmpty(c.getString("resource-pack.external.sha1")).toLowerCase();
        resourcePackLocalZipName = c.getString("resource-pack.local.zip-name", "mcparty.zip");
        resourcePackLocalBind = c.getString("resource-pack.local.bind", "0.0.0.0");
        resourcePackLocalPort = c.getInt("resource-pack.local.port", 8163);
        resourcePackLocalPublicUrl = nullToEmpty(c.getString("resource-pack.local.public-url"));

        tabListEnabled = c.getBoolean("tablist.enabled", true);
        tabListRefreshTicks = Math.max(1, c.getInt("tablist.refresh-ticks", 20));
        tabListPartyOnly = c.getBoolean("tablist.party-only", true);
        tabListHeader = tabListLines(c, "tablist.header");
        tabListFooter = tabListLines(c, "tablist.footer");
        tabListPlayerName = nullToEmpty(c.getString(
                "tablist.player-name",
                "<gray>STONE</gray> <dark_gray>|</dark_gray> <white><player></white><board>"
        ));
        tabListHostPlayerName = nullToEmpty(c.getString(
                "tablist.host-player-name",
                "<aqua><bold>DIAMOND</bold></aqua> <dark_gray>|</dark_gray> <white><player></white><board>"
        ));

        databaseSqliteFile = nullToEmpty(c.getString("database.sqlite-file", "parkour.db"));
        if (databaseSqliteFile.isBlank()) {
            databaseSqliteFile = "parkour.db";
        }
        databaseStatsFile = nullToEmpty(c.getString("database.stats-file", "stats.db"));
        if (databaseStatsFile.isBlank()) {
            databaseStatsFile = "stats.db";
        }

        slimeEnabled = c.getBoolean("slime.enabled", true);
        slimeWorldsDirectory = c.getString("slime.worlds-directory", "slime_worlds");
        slimeTemplateWorld = c.getString("slime.template-world", "party_board");
        slimeWorldPrefix = c.getString("slime.world-prefix", "party-");
        slimeAllowMonsters = c.getBoolean("slime.allow-monsters", false);
        slimeAllowAnimals = c.getBoolean("slime.allow-animals", false);
        slimePvp = c.getBoolean("slime.pvp", true);
        slimeViewDistance = chunkDistance(c.getInt("slime.view-distance", 0));
        slimeBoardViewDistance = chunkDistance(c.getInt("slime.board-view-distance", 8));
        slimeSimulationDistance = chunkDistance(c.getInt("slime.simulation-distance", 3));
        fallbackWorld = c.getString("slime.fallback.world", "world");
        fallbackX = c.getDouble("slime.fallback.x", 0.5);
        fallbackY = c.getDouble("slime.fallback.y", 64.0);
        fallbackZ = c.getDouble("slime.fallback.z", 0.5);
        fallbackYaw = (float) c.getDouble("slime.fallback.yaw", 0.0);
        fallbackPitch = (float) c.getDouble("slime.fallback.pitch", 0.0);

        lobbySlimeTemplate = c.getString("lobby.slime-template", "lobby_template");
        lobbySpawnX = c.getDouble("lobby.spawn.x", 0.5);
        lobbySpawnY = c.getDouble("lobby.spawn.y", 64.0);
        lobbySpawnZ = c.getDouble("lobby.spawn.z", 0.5);
        lobbySpawnYaw = (float) c.getDouble("lobby.spawn.yaw", 0.0);
        lobbySpawnPitch = (float) c.getDouble("lobby.spawn.pitch", 0.0);
        lobbyBoundMinX = c.getInt("lobby.boundary.minX", -115);
        lobbyBoundMinY = c.getInt("lobby.boundary.minY", 0);
        lobbyBoundMinZ = c.getInt("lobby.boundary.minZ", -100);
        lobbyBoundMaxX = c.getInt("lobby.boundary.maxX", 115);
        lobbyBoundMaxY = c.getInt("lobby.boundary.maxY", 256);
        lobbyBoundMaxZ = c.getInt("lobby.boundary.maxZ", 85);
        lobbyParkourCourseId = nullToEmpty(c.getString("lobby.parkour.course-id", "lobby"));
        if (!lobbyParkourCourseId.matches("[a-z0-9_-]{1,64}")) {
            plugin.getLogger().warning("Invalid lobby.parkour.course-id; using 'lobby'");
            lobbyParkourCourseId = "lobby";
        }
        String parkourWorld = nullToEmpty(c.getString("lobby.parkour.world"));
        if (parkourWorld.isBlank()) {
            parkourWorld = fallbackWorld;
        }
        lobbyParkour = new LobbyParkourDefinition(
                parkourWorld,
                point(c, "lobby.parkour.start"),
                c.getMapList("lobby.parkour.checkpoints").stream()
                        .map(PluginConfig::point)
                        .filter(java.util.Objects::nonNull)
                        .toList(),
                point(c, "lobby.parkour.goal"),
                point(c, "lobby.parkour.leaderboard")
        );

        hologramsEnabled = c.getBoolean("holograms.enabled", true);
        hologramsFile = c.getString("holograms.file", "holograms.yml");
        hologramScanIntervalTicks = Math.max(1, c.getInt("holograms.view-scan-interval-ticks", 10));
        hologramDefaultViewRange = (float) c.getDouble("holograms.default-view-range", 32.0);
    }

    /** A section of whole-number keys to whole numbers, such as a streak → coins table; empty means {@code fallback}. */
    private Map<Integer, Integer> intMap(FileConfiguration config, String path, Map<Integer, Integer> fallback) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            return fallback;
        }
        Map<Integer, Integer> values = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            try {
                values.put(Integer.parseInt(key.trim()), Math.max(0, section.getInt(key)));
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Ignoring non-numeric key '" + key + "' in " + path);
            }
        }
        return values.isEmpty() ? fallback : Map.copyOf(values);
    }

    /** A {@code [min, max]} list of ticks, at least 1 and in order; anything else is {@code low, high}. */
    private static int[] ticksRange(FileConfiguration config, String path, int low, int high) {
        List<Integer> values = config.getIntegerList(path);
        if (values.size() != 2) {
            return new int[]{low, high};
        }
        int min = Math.max(1, Math.min(values.get(0), values.get(1)));
        return new int[]{min, Math.max(min, Math.max(values.get(0), values.get(1)))};
    }

    private LootTable lootTable(FileConfiguration c, String path) {
        List<LootTable.Entry> entries = new ArrayList<>();
        for (String line : c.getStringList(path + ".items")) {
            try {
                LootTable.Entry entry = LootTable.Entry.parse(line);
                entry.items().forEach(LootTable.Loot::stack);
                entries.add(entry);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Ignoring loot in " + path + ".items: " + e.getMessage());
            }
        }
        List<LootTable.Loot> always = new ArrayList<>();
        for (String line : c.getStringList(path + ".always")) {
            try {
                LootTable.Loot loot = LootTable.Loot.parse(line);
                loot.stack();
                always.add(loot);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Ignoring loot in " + path + ".always: " + e.getMessage());
            }
        }
        int minRolls = Math.max(0, c.getInt(path + ".min-rolls"));
        return new LootTable(minRolls, Math.max(minRolls, c.getInt(path + ".max-rolls")), List.copyOf(entries),
                List.copyOf(always));
    }

    /** {@code minigame.<id>.rules} of every game that sets any; keys left out keep the game's own value. */
    private static Map<String, MatchRules.Overrides> readMinigameRules(ConfigurationSection minigames) {
        if (minigames == null) {
            return Map.of();
        }
        Map<String, MatchRules.Overrides> rules = new LinkedHashMap<>();
        for (String id : minigames.getKeys(false)) {
            ConfigurationSection section = minigames.getConfigurationSection(id + ".rules");
            if (section == null) {
                continue;
            }
            rules.put(id, new MatchRules.Overrides(
                    section.isSet("collision") ? section.getBoolean("collision") : null,
                    section.isSet("knockback-horizontal") ? Math.max(0.0, section.getDouble("knockback-horizontal")) : null,
                    section.isSet("knockback-vertical") ? Math.max(0.0, section.getDouble("knockback-vertical")) : null,
                    section.isSet("fall-damage") ? section.getBoolean("fall-damage") : null,
                    section.isSet("regen") ? section.getBoolean("regen") : null,
                    section.isSet("name-tags") ? section.getBoolean("name-tags") : null
            ));
        }
        return Map.copyOf(rules);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private static String tabListLines(FileConfiguration config, String path) {
        return String.join("\n", config.getStringList(path));
    }

    /** 0 (or less) keeps the server default; Paper accepts 2..32 chunks. */
    private static int chunkDistance(int chunks) {
        return chunks <= 0 ? 0 : Math.clamp(chunks, 2, 32);
    }

    public int minPlayers() { return minPlayers; }
    public int maxPlayers() { return maxPlayers; }
    public int maxInstances() { return maxInstances; }
    public int startCountdownSeconds() { return startCountdownSeconds; }
    public boolean autoStartEnabled() { return autoStartEnabled; }
    public int autoStartWaitSeconds() { return autoStartWaitSeconds; }
    public int autoStartHalfFullSeconds() { return autoStartHalfFullSeconds; }
    public int autoStartFullSeconds() { return autoStartFullSeconds; }
    public int startingCoins() { return startingCoins; }
    public int maxRounds() { return maxRounds; }
    public int diceMin() { return diceMin; }
    public int diceMax() { return diceMax; }
    public int diceInteractSeconds() { return diceInteractSeconds; }
    public int diceSpinIntervalTicks() { return diceSpinIntervalTicks; }
    public double diceSpawnDistance() { return diceSpawnDistance; }
    public float diceSpinScale() { return diceSpinScale; }
    public float diceHatScale() { return diceHatScale; }
    public double hopUpVelocity() { return hopUpVelocity; }
    public double hopApexHeight() { return hopApexHeight; }
    public double hopRiseMaxSeconds() { return hopRiseMaxSeconds; }
    public double hopFallMaxSeconds() { return hopFallMaxSeconds; }
    public boolean concurrentHops() { return concurrentHops; }
    public boolean recapEnabled() { return recapEnabled; }
    public BoardSpaceSettings boardSpaceSettings() {
        return new BoardSpaceSettings(boardSpacesEnabled, boardSpaceCoinMin, boardSpaceCoinMax, boardSpaceTrapCoins,
                boardSpacePaintPads);
    }
    public EconomySettings economy() { return economy; }
    public StarSettings starSettings() { return stars; }
    public SpotlightSettings spotlightSettings() { return spotlight; }
    public FinaleSettings finaleSettings() { return finale; }
    public int dummyDurationSeconds() { return dummyDurationSeconds; }
    public List<Integer> dummyCoinRewards() { return dummyCoinRewards; }
    public int minigameIntroSeconds() { return minigameIntroSeconds; }
    public int minigameEndSeconds() { return minigameEndSeconds; }
    public Map<String, MatchRules.Overrides> minigameRules() { return minigameRules; }

    public HotPotatoSettings hotPotato() { return hotPotato; }
    public SpleefSettings spleef() { return spleef; }
    public ColorChaosSettings colorChaos() { return colorChaos; }
    public LaserTagSettings laserTag() { return laserTag; }
    public ShootingRangeSettings shootingRange() { return shootingRange; }
    public SpeedRaceSettings speedRace() { return speedRace; }
    public RedLightSettings redLight() { return redLight; }
    public BlockJumpSettings blockJump() { return blockJump; }
    public HillSettings kingOfTheHill() { return kingOfTheHill; }
    public SkywarsSettings miniSkywars() { return miniSkywars; }
    public BrawlSettings brawl() { return brawl; }
    public WardenSettings wardenEscape() { return wardenEscape; }
    public AntwarSettings antwar() { return antwar; }
    public SumoSettings sumo() { return sumo; }
    public ChairsSettings musicalChairs() { return musicalChairs; }

    public String elytraCourseId() { return elytraCourseId; }
    public ElytraSettings elytra() { return elytra; }
    public double elytraDefaultRingRadius() { return elytraDefaultRingRadius; }

    public boolean seamlessWorldChangeEnabled() { return seamlessWorldChangeEnabled; }

    public boolean resourcePackEnabled() { return resourcePackEnabled; }
    public String resourcePackMode() { return resourcePackMode; }
    public String resourcePackSendOn() { return resourcePackSendOn; }
    public boolean resourcePackRequired() { return resourcePackRequired; }
    public boolean resourcePackKickOnDecline() { return resourcePackKickOnDecline; }
    public int resourcePackSendDelayTicks() { return resourcePackSendDelayTicks; }
    public String resourcePackExternalUrl() { return resourcePackExternalUrl; }
    public String resourcePackExternalSha1() { return resourcePackExternalSha1; }
    public String resourcePackLocalZipName() { return resourcePackLocalZipName; }
    public String resourcePackLocalBind() { return resourcePackLocalBind; }
    public int resourcePackLocalPort() { return resourcePackLocalPort; }
    public String resourcePackLocalPublicUrl() { return resourcePackLocalPublicUrl; }

    public boolean tabListEnabled() { return tabListEnabled; }
    public int tabListRefreshTicks() { return tabListRefreshTicks; }
    public boolean tabListPartyOnly() { return tabListPartyOnly; }
    public String tabListHeader() { return tabListHeader; }
    public String tabListFooter() { return tabListFooter; }
    public String tabListPlayerName() { return tabListPlayerName; }
    public String tabListHostPlayerName() { return tabListHostPlayerName; }

    public String databaseSqliteFile() { return databaseSqliteFile; }
    public String databaseStatsFile() { return databaseStatsFile; }

    public boolean slimeEnabled() { return slimeEnabled; }
    public String slimeWorldsDirectory() { return slimeWorldsDirectory; }
    public String slimeTemplateWorld() { return slimeTemplateWorld; }
    public String slimeWorldPrefix() { return slimeWorldPrefix; }
    public boolean slimeAllowMonsters() { return slimeAllowMonsters; }
    public boolean slimeAllowAnimals() { return slimeAllowAnimals; }
    public boolean slimePvp() { return slimePvp; }
    public int slimeViewDistance() { return slimeViewDistance; }
    public int slimeBoardViewDistance() { return slimeBoardViewDistance; }
    public int slimeSimulationDistance() { return slimeSimulationDistance; }
    public String fallbackWorld() { return fallbackWorld; }
    public double fallbackX() { return fallbackX; }
    public double fallbackY() { return fallbackY; }
    public double fallbackZ() { return fallbackZ; }
    public float fallbackYaw() { return fallbackYaw; }
    public float fallbackPitch() { return fallbackPitch; }

    public String lobbySlimeTemplate() { return lobbySlimeTemplate; }
    public double lobbySpawnX() { return lobbySpawnX; }
    public double lobbySpawnY() { return lobbySpawnY; }
    public double lobbySpawnZ() { return lobbySpawnZ; }
    public float lobbySpawnYaw() { return lobbySpawnYaw; }
    public float lobbySpawnPitch() { return lobbySpawnPitch; }
    public int lobbyBoundMinX() { return lobbyBoundMinX; }
    public int lobbyBoundMinY() { return lobbyBoundMinY; }
    public int lobbyBoundMinZ() { return lobbyBoundMinZ; }
    public int lobbyBoundMaxX() { return lobbyBoundMaxX; }
    public int lobbyBoundMaxY() { return lobbyBoundMaxY; }
    public int lobbyBoundMaxZ() { return lobbyBoundMaxZ; }
    public String lobbyParkourCourseId() { return lobbyParkourCourseId; }
    public LobbyParkourDefinition lobbyParkour() { return lobbyParkour; }

    public boolean hologramsEnabled() { return hologramsEnabled; }
    public String hologramsFile() { return hologramsFile; }
    public int hologramScanIntervalTicks() { return hologramScanIntervalTicks; }
    public float hologramDefaultViewRange() { return hologramDefaultViewRange; }

    public void setLobbySpawn(Location location) {
        lobbySpawnX = location.getX();
        lobbySpawnY = location.getY();
        lobbySpawnZ = location.getZ();
        lobbySpawnYaw = location.getYaw();
        lobbySpawnPitch = location.getPitch();
        plugin.getConfig().set("lobby.spawn.x", lobbySpawnX);
        plugin.getConfig().set("lobby.spawn.y", lobbySpawnY);
        plugin.getConfig().set("lobby.spawn.z", lobbySpawnZ);
        plugin.getConfig().set("lobby.spawn.yaw", lobbySpawnYaw);
        plugin.getConfig().set("lobby.spawn.pitch", lobbySpawnPitch);
        plugin.saveConfig();
    }

    public void setElytraCourseId(String courseId) {
        elytraCourseId = courseId.trim().toLowerCase();
        plugin.getConfig().set("minigame.elytra_race.course", elytraCourseId);
        plugin.saveConfig();
    }

    public void setLobbyParkourStart(String worldName, LobbyParkourPoint point) {
        saveLobbyParkourWorld(worldName);
        plugin.getConfig().set("lobby.parkour.start", pointMap(point));
        plugin.saveConfig();
        lobbyParkour = new LobbyParkourDefinition(worldName, point, lobbyParkour.checkpoints(), lobbyParkour.goal(), lobbyParkour.leaderboard());
    }

    public void addLobbyParkourCheckpoint(LobbyParkourPoint point) {
        List<LobbyParkourPoint> checkpoints = new ArrayList<>(lobbyParkour.checkpoints());
        checkpoints.add(point);
        saveLobbyParkourCheckpoints(checkpoints);
    }

    public boolean removeLobbyParkourCheckpoint(int index) {
        List<LobbyParkourPoint> checkpoints = new ArrayList<>(lobbyParkour.checkpoints());
        if (index < 0 || index >= checkpoints.size()) {
            return false;
        }
        checkpoints.remove(index);
        saveLobbyParkourCheckpoints(checkpoints);
        return true;
    }

    public void setLobbyParkourGoal(String worldName, LobbyParkourPoint point) {
        saveLobbyParkourWorld(worldName);
        plugin.getConfig().set("lobby.parkour.goal", pointMap(point));
        plugin.saveConfig();
        lobbyParkour = new LobbyParkourDefinition(worldName, lobbyParkour.start(), lobbyParkour.checkpoints(), point, lobbyParkour.leaderboard());
    }

    public void setLobbyParkourLeaderboard(String worldName, LobbyParkourPoint point) {
        saveLobbyParkourWorld(worldName);
        plugin.getConfig().set("lobby.parkour.leaderboard", pointMap(point));
        plugin.saveConfig();
        lobbyParkour = new LobbyParkourDefinition(worldName, lobbyParkour.start(), lobbyParkour.checkpoints(), lobbyParkour.goal(), point);
    }

    public void clearLobbyParkour() {
        plugin.getConfig().set("lobby.parkour", null);
        plugin.saveConfig();
        lobbyParkour = new LobbyParkourDefinition("", null, List.of(), null, null);
    }

    private void saveLobbyParkourCheckpoints(List<LobbyParkourPoint> checkpoints) {
        plugin.getConfig().set("lobby.parkour.checkpoints", checkpoints.stream().map(PluginConfig::pointMap).toList());
        plugin.saveConfig();
        lobbyParkour = new LobbyParkourDefinition(
                lobbyParkour.fallbackWorld(), lobbyParkour.start(), checkpoints, lobbyParkour.goal(), lobbyParkour.leaderboard()
        );
    }

    private void saveLobbyParkourWorld(String worldName) {
        plugin.getConfig().set("lobby.parkour.world", worldName);
    }

    private static LobbyParkourPoint point(FileConfiguration config, String path) {
        if (!config.isConfigurationSection(path)) {
            return null;
        }
        return new LobbyParkourPoint(config.getInt(path + ".x"), config.getInt(path + ".y"), config.getInt(path + ".z"));
    }

    private static LobbyParkourPoint point(Map<?, ?> map) {
        Object x = map.get("x");
        Object y = map.get("y");
        Object z = map.get("z");
        if (!(x instanceof Number xNumber) || !(y instanceof Number yNumber) || !(z instanceof Number zNumber)) {
            return null;
        }
        return new LobbyParkourPoint(xNumber.intValue(), yNumber.intValue(), zNumber.intValue());
    }

    private static Map<String, Integer> pointMap(LobbyParkourPoint point) {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("x", point.x());
        out.put("y", point.y());
        out.put("z", point.z());
        return out;
    }
}
