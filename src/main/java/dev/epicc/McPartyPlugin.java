package dev.epicc;

import dev.epicc.board.BoardSlotRegistry;
import dev.epicc.bot.BotService;
import dev.epicc.board.PathHopMover;
import dev.epicc.board.dice.DiceClickListener;
import dev.epicc.board.dice.DiceHatService;
import dev.epicc.board.dice.DicePresenter;
import dev.epicc.board.economy.PrepListener;
import dev.epicc.board.setup.PathSetupListener;
import dev.epicc.board.setup.PathSetupService;
import dev.epicc.command.PartyAdminCommand;
import dev.epicc.command.PartyCommand;
import dev.epicc.command.HologramCommand;
import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.containment.BoundaryListener;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaMapStore;
import dev.epicc.minigame.ColorChaosMinigame;
import dev.epicc.minigame.ColorChaosSettings;
import dev.epicc.minigame.DummyMinigame;
import dev.epicc.minigame.ElytraCourse;
import dev.epicc.minigame.ElytraCourseStore;
import dev.epicc.minigame.ElytraMinigame;
import dev.epicc.minigame.HotPotatoMinigame;
import dev.epicc.minigame.HotPotatoSettings;
import dev.epicc.minigame.MapRotation;
import dev.epicc.minigame.MapVariant;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameEventBus;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.minigame.MinigameRegistry;
import dev.epicc.minigame.SpleefMinigame;
import dev.epicc.minigame.SpleefSettings;
import dev.epicc.minigame.antwar.AntwarLayout;
import dev.epicc.minigame.antwar.AntwarMinigame;
import dev.epicc.minigame.blockjump.BlockJumpLayout;
import dev.epicc.minigame.blockjump.BlockJumpMinigame;
import dev.epicc.minigame.brawl.BrawlLayout;
import dev.epicc.minigame.brawl.BrawlMinigame;
import dev.epicc.minigame.chairs.ChairsLayout;
import dev.epicc.minigame.chairs.ChairsMinigame;
import dev.epicc.minigame.kingofthehill.HillLayout;
import dev.epicc.minigame.kingofthehill.KingOfTheHillMinigame;
import dev.epicc.minigame.lasertag.LaserTagLayout;
import dev.epicc.minigame.lasertag.LaserTagMinigame;
import dev.epicc.minigame.shootingrange.ShootingRangeLayout;
import dev.epicc.minigame.shootingrange.ShootingRangeMinigame;
import dev.epicc.minigame.skywars.MiniSkywarsMinigame;
import dev.epicc.minigame.skywars.SkywarsLayout;
import dev.epicc.minigame.speedrace.LightRule;
import dev.epicc.minigame.speedrace.SpeedRaceLayout;
import dev.epicc.minigame.speedrace.SpeedRaceMinigame;
import dev.epicc.minigame.sumo.SumoLayout;
import dev.epicc.minigame.sumo.SumoMinigame;
import dev.epicc.minigame.wardenescape.WardenEscapeMinigame;
import dev.epicc.minigame.wardenescape.WardenLayout;
import dev.epicc.hologram.HologramService;
import dev.epicc.lobby.parkour.LobbyParkourListener;
import dev.epicc.lobby.parkour.ParkourLeaderboardEntry;
import dev.epicc.lobby.parkour.ParkourLeaderboardStore;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.lobby.parkour.SqliteParkourLeaderboardStore;
import dev.epicc.party.LobbyHotbarListener;
import dev.epicc.party.LobbyHotbarService;
import dev.epicc.party.LobbyMatchmaker;
import dev.epicc.party.PartyHudService;
import dev.epicc.party.PartyManager;
import dev.epicc.party.PartyProtectionListener;
import dev.epicc.player.PlayerSessionService;
import dev.epicc.resourcepack.ResourcePackListener;
import dev.epicc.resourcepack.FontImageService;
import dev.epicc.resourcepack.ResourcePackService;
import dev.epicc.seamless.SeamlessWorldChangeService;
import dev.epicc.slime.SlimeFallDamageListener;
import dev.epicc.slime.SlimeWorldService;
import dev.epicc.sound.SoundService;
import dev.epicc.stats.SqliteStatsStore;
import dev.epicc.stats.StatsService;
import dev.epicc.stats.StatsStore;
import dev.epicc.store.InMemoryInstanceStore;
import dev.epicc.tablist.TabListService;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

public final class McPartyPlugin extends JavaPlugin {

    private PluginConfig config;
    private MessageService messages;
    private SoundService sounds;
    private FontImageService fontImages;
    private PartyManager partyManager;
    private BoardSlotRegistry slotRegistry;
    private PathSetupService pathSetupService;
    private ResourcePackService resourcePackService;
    private DicePresenter dicePresenter;
    private DiceHatService diceHats;
    private PathHopMover pathHopMover;
    private MinigameManager minigames;
    private MinigameEventBus minigameEvents;
    private DummyMinigame fallbackMinigame;
    private SlimeWorldService slimeWorldService;
    private LobbyParkourService lobbyParkour;
    private ParkourLeaderboardStore parkourLeaderboard;
    private StatsService stats;
    private LobbyMatchmaker lobbyMatchmaker;
    private HologramService holograms;
    private ElytraCourseStore elytraCourses;
    private ArenaMapStore arenaMaps;
    private BotService botService;
    private TabListService tabList;
    private PartyHudService partyHud;
    private LobbyHotbarService lobbyHotbar;

    @Override
    public void onEnable() {
        config = new PluginConfig(this);
        fontImages = new FontImageService(this);
        messages = new MessageService(this, fontImages);
        sounds = new SoundService(this);
        elytraCourses = new ElytraCourseStore(this);
        elytraCourses.load();
        arenaMaps = new ArenaMapStore(this);
        arenaMaps.load();
        botService = new BotService(this);
        getServer().getPluginManager().registerEvents(botService, this);
        try {
            parkourLeaderboard = new SqliteParkourLeaderboardStore(
                    getDataFolder().toPath().resolve(config.databaseSqliteFile()),
                    getLogger()
            );
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE,
                    "Parkour leaderboard is disabled because its SQLite database could not be opened", exception);
        }
        StatsStore statsStore = null;
        try {
            statsStore = new SqliteStatsStore(getDataFolder().toPath().resolve(config.databaseStatsFile()), getLogger());
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE,
                    "Career stats and minigame records are disabled because their SQLite database could not be opened",
                    exception);
        }
        boolean packetEventsReady = Bukkit.getPluginManager().isPluginEnabled("packetevents");
        holograms = new HologramService(
                this,
                config.hologramsEnabled() && packetEventsReady,
                config.hologramsFile(),
                config.hologramScanIntervalTicks(),
                config.hologramDefaultViewRange()
        );
        if (config.hologramsEnabled() && !packetEventsReady) {
            getLogger().warning("Holograms enabled but PacketEvents is unavailable; holograms are disabled");
        }
        PlayerSessionService sessions = new PlayerSessionService();
        InMemoryInstanceStore store = new InMemoryInstanceStore();
        slotRegistry = new BoardSlotRegistry(this);
        slotRegistry.load();

        SeamlessWorldChangeService seamless = new SeamlessWorldChangeService(
                this, config.seamlessWorldChangeEnabled(), fontImages
        );

        resourcePackService = new ResourcePackService(this, config, messages, fontImages);
        resourcePackService.removeLegacySourcePack();
        resourcePackService.start();

        slimeWorldService = new SlimeWorldService(
                this,
                config.slimeEnabled(),
                config.slimeWorldsDirectory(),
                config.slimeTemplateWorld(),
                config.slimeWorldPrefix(),
                config.slimeAllowMonsters(),
                config.slimeAllowAnimals(),
                config.slimePvp(),
                config.slimeViewDistance(),
                config.slimeSimulationDistance()
        );

        // Played only while no real game is registered, so a board round still has a minigame
        fallbackMinigame = new DummyMinigame("dummy", "Dummy", config.dummyDurationSeconds(), config.dummyCoinRewards());
        MinigameRegistry minigameRegistry = new MinigameRegistry(fallbackMinigame);
        registerGames(minigameRegistry);
        minigameEvents = new MinigameEventBus(packetEventsReady);
        stats = new StatsService(this, messages, sounds, minigameRegistry, statsStore);
        minigames = new MinigameManager(
                this,
                messages,
                sounds,
                minigameRegistry,
                slimeWorldService,
                minigameEvents,
                botService,
                stats,
                config.minigameIntroSeconds(),
                config.minigameEndSeconds(),
                config.minigameRules()
        );


        diceHats = new DiceHatService(config.diceHatScale());
        dicePresenter = new DicePresenter(
                this,
                sounds,
                diceHats,
                config.diceSpawnDistance(),
                config.diceInteractSeconds(),
                config.diceSpinIntervalTicks(),
                config.diceSpinScale()
        );
        pathHopMover = new PathHopMover(
                this,
                sounds,
                config.hopUpVelocity(),
                config.hopApexHeight(),
                config.hopRiseMaxSeconds(),
                config.hopFallMaxSeconds()
        );

        partyManager = new PartyManager(
                this, config, messages, sounds, store, sessions, slotRegistry, minigames, slimeWorldService, seamless,
                dicePresenter, diceHats, pathHopMover, resourcePackService, holograms, botService
        );
        tabList = new TabListService(this, config, messages, partyManager);
        partyManager.setTabListRefresh(tabList::refreshMembership);
        partyManager.setStats(stats);
        unloadStaleSlimeWorlds();
        holograms.setScopeVisibility((scopeId, player) -> partyManager.instanceOf(player.getUniqueId())
                .map(instance -> instance.id().equals(scopeId)).orElse(false));
        holograms.registerPlaceholder("mcparty.party_id", context -> partyManager.instanceOf(context.player().getUniqueId())
                .map(instance -> Component.text(instance.shortId())).orElse(Component.empty()));
        holograms.registerPlaceholder("mcparty.party_state", context -> partyManager.instanceOf(context.player().getUniqueId())
                .map(instance -> Component.text(instance.state().name())).orElse(Component.empty()));
        holograms.registerPlaceholder("mcparty.turn", context -> partyManager.instanceOf(context.player().getUniqueId())
                .map(instance -> Component.text(instance.round() + 1)).orElse(Component.empty()));
        holograms.registerPlaceholder("mcparty.coins", context -> partyManager.instanceOf(context.player().getUniqueId())
                .flatMap(instance -> instance.player(context.player().getUniqueId()))
                .map(player -> Component.text(player.coins())).orElse(Component.empty()));
        holograms.registerPlaceholder("mcparty.space", context -> partyManager.instanceOf(context.player().getUniqueId())
                .flatMap(instance -> instance.player(context.player().getUniqueId()))
                .map(player -> Component.text(player.boardIndex())).orElse(Component.empty()));
        lobbyParkour = new LobbyParkourService(this, config, messages, sounds, parkourLeaderboard);
        partyManager.setLobbyParkour(lobbyParkour);
        lobbyParkour.refreshConfiguredWorld();
        partyHud = new PartyHudService(
                this,
                messages,
                botService,
                lobbyParkour,
                partyManager::instanceOf,
                config::slimeTemplateWorld
        );
        lobbyHotbar = new LobbyHotbarService(this, messages, sounds, botService, lobbyParkour, minigames.registry());
        partyManager.setPartyHud(partyHud);
        partyManager.setLobbyHotbar(lobbyHotbar);
        holograms.registerPlaceholder("mcparty.party_players", context -> partyManager.instanceOf(context.player().getUniqueId())
                .map(instance -> Component.text(instance.playerCount())).orElse(Component.text(0)));
        holograms.registerPlaceholder("mcparty.party_max", context -> partyManager.instanceOf(context.player().getUniqueId())
                .map(instance -> Component.text(instance.settings().maxPlayers())).orElse(Component.text(config.maxPlayers())));
        holograms.registerPlaceholder("mcparty.parkour_best", context -> lobbyParkour.cachedBestMs(context.player().getUniqueId())
                .stream().mapToObj(LobbyParkourService::formatTime)
                .<Component>map(Component::text)
                .findFirst()
                .orElseGet(() -> messages.get("parkour.hologram-no-record")));
        for (int rank = 1; rank <= 5; rank++) {
            final int index = rank - 1;
            final String rankLabel = Integer.toString(rank);
            holograms.registerPlaceholder("mcparty.parkour_top_" + rank, context -> {
                List<ParkourLeaderboardEntry> entries = lobbyParkour.cachedTop();
                if (index >= entries.size()) {
                    return messages.get("parkour.hologram-top-empty", "place", rankLabel);
                }
                ParkourLeaderboardEntry entry = entries.get(index);
                return messages.get(
                        "parkour.hologram-top-line",
                        "place", rankLabel,
                        "player", entry.playerName(),
                        "time", LobbyParkourService.formatTime(entry.bestTimeMs())
                );
            });
        }
        holograms.start();
        lobbyMatchmaker = new LobbyMatchmaker(
                this, partyManager, config, messages, slimeWorldService, sessions, lobbyParkour, holograms, botService
        );
        partyManager.setLobbyMatchmaker(lobbyMatchmaker);
        lobbyMatchmaker.configureFallbackWorld();

        // One shared listener for every running minigame session (see MinigameEventBus)
        getServer().getPluginManager().registerEvents(minigameEvents, this);
        getServer().getPluginManager().registerEvents(new BoundaryListener(partyManager, pathHopMover), this);
        getServer().getPluginManager().registerEvents(new DiceClickListener(dicePresenter), this);
        getServer().getPluginManager().registerEvents(new PrepListener(this, partyManager), this);
        getServer().getPluginManager().registerEvents(pathHopMover, this);
        getServer().getPluginManager().registerEvents(new SlimeFallDamageListener(slimeWorldService, minigameEvents), this);
        getServer().getPluginManager().registerEvents(new ResourcePackListener(resourcePackService, botService), this);
        getServer().getPluginManager().registerEvents(tabList, this);
        getServer().getPluginManager().registerEvents(lobbyMatchmaker, this);
        getServer().getPluginManager().registerEvents(
                new PartyProtectionListener(lobbyMatchmaker, partyManager, slimeWorldService, minigameEvents, config), this
        );
        getServer().getPluginManager().registerEvents(new LobbyHotbarListener(lobbyHotbar, partyManager, sounds), this);
        getServer().getPluginManager().registerEvents(
                new LobbyParkourListener(lobbyParkour, partyManager, config.fallbackWorld()), this
        );
        getServer().getPluginManager().registerEvents(holograms, this);
        tabList.start();

        PartyCommand partyCommand = new PartyCommand(partyManager, messages, stats);
        PluginCommand party = getCommand("party");
        if (party != null) {
            party.setExecutor(partyCommand);
            party.setTabCompleter(partyCommand);
        }

        pathSetupService = new PathSetupService(this, slotRegistry, messages);
        getServer().getPluginManager().registerEvents(new PathSetupListener(this, pathSetupService), this);

        PartyAdminCommand adminCommand = new PartyAdminCommand(
                this, slotRegistry, pathSetupService, messages, sounds, slimeWorldService, minigames, config, lobbyParkour,
                elytraCourses, arenaMaps, botService, partyManager
        );
        PluginCommand partyAdmin = getCommand("partyadmin");
        if (partyAdmin != null) {
            partyAdmin.setExecutor(adminCommand);
            partyAdmin.setTabCompleter(adminCommand);
        }

        HologramCommand hologramCommand = new HologramCommand(messages, holograms);
        PluginCommand hologram = getCommand("hologram");
        if (hologram != null) {
            hologram.setExecutor(hologramCommand);
            hologram.setTabCompleter(hologramCommand);
        }

        if (slimeWorldService.isReady()) {
            getLogger().info("McParty enabled (ASP slime worlds active)");
        } else if (config.slimeEnabled()) {
            getLogger().warning("McParty enabled but ASP slime service is not ready — parties fall back to permanent worlds");
        } else {
            getLogger().info("McParty enabled (slime disabled)");
        }
    }

    private void unloadStaleSlimeWorlds() {
        if (!slimeWorldService.isReady()) {
            return;
        }
        World fallbackWorld = getServer().getWorld(config.fallbackWorld());
        Location fallback = fallbackWorld == null
                ? getServer().getWorlds().getFirst().getSpawnLocation()
                : new Location(
                        fallbackWorld,
                        config.fallbackX(), config.fallbackY(), config.fallbackZ(),
                        config.fallbackYaw(), config.fallbackPitch()
                );
        int unloaded = slimeWorldService.unloadStaleInstanceWorlds(fallback);
        if (unloaded > 0) {
            getLogger().info("Unloaded " + unloaded + " stale McParty slime world(s) during startup.");
        }
    }

    /**
     * Reload {@code config.yml} + {@code messages.yml} and re-apply hot settings
     * (party/board/minigame/resource pack). Slime loader + seamless PE hook stay as at enable.
     */
    public void reloadPluginConfig() {
        config.reload();
        fontImages.reload();
        messages.reload();
        sounds.reload();

        diceHats.reconfigure(config.diceHatScale());
        dicePresenter.reconfigure(
                config.diceSpawnDistance(),
                config.diceInteractSeconds(),
                config.diceSpinIntervalTicks(),
                config.diceSpinScale()
        );
        pathHopMover.reconfigure(
                config.hopUpVelocity(),
                config.hopApexHeight(),
                config.hopRiseMaxSeconds(),
                config.hopFallMaxSeconds()
        );
        if (holograms != null) {
            holograms.reconfigure(
                    config.hologramsEnabled() && Bukkit.getPluginManager().isPluginEnabled("packetevents"),
                    config.hologramScanIntervalTicks(),
                    config.hologramDefaultViewRange()
            );
        }
        fallbackMinigame.reconfigure(config.dummyDurationSeconds(), config.dummyCoinRewards());
        minigames.reconfigure(config.minigameIntroSeconds(), config.minigameEndSeconds(), config.minigameRules());
        registerGames(minigames.registry());

        resourcePackService.reload();
        tabList.reload();
        if (partyHud != null) {
            partyHud.reload();
        }
        lobbyParkour.refreshConfiguredWorld();
        lobbyMatchmaker.configureFallbackWorld();
        getLogger().info("Config reloaded");
    }

    private void registerGames(MinigameRegistry registry) {
        registerHotPotato(registry);
        registerSpleef(registry);
        registerElytraMinigame(registry);
        registerColorChaos(registry);
        for (String id : mapGameFactories().keySet()) {
            registerMapGame(registry, id);
        }
    }

    /** The arena of {@code minigame.hot_potato}, then every {@code hot_potato@<variant>} map. */
    private void registerHotPotato(MinigameRegistry registry) {
        HotPotatoSettings settings = config.hotPotato();
        List<Minigame> maps = new ArrayList<>();
        String template = settings.arena().template();
        if (!settings.arena().isValid()) {
            getLogger().severe("Hot Potato's own arena is off: minigame.hot_potato.arena requires a template, spawn, and valid boundary.");
        } else if (slimeWorldService.isReady() && !slimeWorldService.listTemplates().contains(template)) {
            getLogger().warning("Hot Potato's own arena is off: run /partyadmin hotpotato generate to create '" + template + ".slime'.");
        } else {
            maps.add(new HotPotatoMinigame(settings, settings.arena(), List.of(), config.dummyCoinRewards()));
        }
        maps.addAll(storedMaps(HotPotatoMinigame.ID, map -> Optional.of(
                new HotPotatoMinigame(settings, map.arena(), map.markers("spawn"), config.dummyCoinRewards()))));
        registerMaps(registry, HotPotatoMinigame.ID, maps);
    }

    /** The arena of {@code minigame.spleef}, then every {@code spleef@<variant>} map. */
    private void registerSpleef(MinigameRegistry registry) {
        SpleefSettings settings = config.spleef();
        List<Minigame> maps = new ArrayList<>();
        String template = settings.arena().template();
        if (!settings.isValid()) {
            getLogger().severe("Spleef's own arena is off: minigame.spleef.arena is invalid or fall-y is not above boundary.minY.");
        } else if (slimeWorldService.isReady() && !slimeWorldService.listTemplates().contains(template)) {
            getLogger().warning("Spleef's own arena is off: run /partyadmin spleef generate to create '" + template + ".slime'.");
        } else {
            maps.add(new SpleefMinigame(settings, config.dummyCoinRewards()));
        }
        maps.addAll(storedMaps(SpleefMinigame.ID, map -> settings.on(map)
                .map(onMap -> new SpleefMinigame(onMap, config.dummyCoinRewards()))));
        registerMaps(registry, SpleefMinigame.ID, maps);
    }

    private void registerElytraMinigame(MinigameRegistry registry) {
        registry.unregister(ElytraMinigame.ID);
        ElytraCourse course = elytraCourses.get(config.elytraCourseId()).orElse(null);
        if (course != null && course.isReady()) {
            registry.register(new ElytraMinigame(course, config.elytra(), config.dummyCoinRewards()));
        } else {
            getLogger().warning("Elytra Race is disabled: configure a ready course named '"
                    + config.elytraCourseId() + "' in elytra-courses.yml.");
        }
    }

    /** Color Chaos needs its generated template on disk; without it every pick would be an empty round. */
    private void registerColorChaos(MinigameRegistry registry) {
        registry.unregister(ColorChaosMinigame.ID);
        ColorChaosSettings settings = config.colorChaos();
        String template = settings.arena().template();
        if (!settings.isValid()) {
            getLogger().severe("Color Chaos is disabled: minigame.color_chaos must fit a 40x40 floor and the ground below it inside arena.boundary.");
        } else if (!slimeWorldService.listTemplates().contains(template)) {
            getLogger().warning("Color Chaos is disabled: run /partyadmin colorchaos generate to create '" + template + ".slime'.");
        } else {
            registry.register(new ColorChaosMinigame(settings, config.dummyCoinRewards()));
        }
    }

    /** Games whose first arena is in config.yml; their further maps are {@code <id>@<variant>} entries. */
    private static final List<String> CONFIG_ARENA_GAMES = List.of(HotPotatoMinigame.ID, SpleefMinigame.ID);

    /**
     * Minigames whose arena and gameplay points come from {@code minigame-maps.yml}. A factory returns empty
     * when the stored markers do not fit its game.
     */
    private Map<String, Function<ArenaMap, Optional<Minigame>>> mapGameFactories() {
        Map<String, Function<ArenaMap, Optional<Minigame>>> factories = new LinkedHashMap<>();
        factories.put(LaserTagMinigame.ID, map -> LaserTagLayout.parse(map)
                .map(layout -> new LaserTagMinigame(config.laserTag(), map, layout, config.dummyCoinRewards())));
        factories.put(ShootingRangeMinigame.ID, map -> ShootingRangeLayout.parse(map)
                .map(layout -> new ShootingRangeMinigame(config.shootingRange(), map, layout, config.dummyCoinRewards())));
        factories.put(SpeedRaceMinigame.ID, map -> SpeedRaceLayout.parse(map)
                .map(layout -> new SpeedRaceMinigame(config.speedRace(), map, layout, config.dummyCoinRewards())));
        factories.put(LightRule.ID, map -> SpeedRaceLayout.parse(map)
                .map(layout -> new SpeedRaceMinigame(config.speedRace(), map, layout, config.dummyCoinRewards(),
                        new LightRule(config.redLight(), map.markers("light")))));
        factories.put(BlockJumpMinigame.ID, map -> BlockJumpLayout.parse(map)
                .map(layout -> new BlockJumpMinigame(config.blockJump(), map, layout, config.dummyCoinRewards())));
        factories.put(KingOfTheHillMinigame.ID, map -> HillLayout.parse(map)
                .map(layout -> new KingOfTheHillMinigame(config.kingOfTheHill(), map, layout, config.dummyCoinRewards())));
        factories.put(MiniSkywarsMinigame.ID, map -> SkywarsLayout.parse(map)
                .map(layout -> new MiniSkywarsMinigame(config.miniSkywars(), map, layout, config.dummyCoinRewards())));
        factories.put(BrawlMinigame.ID, map -> BrawlLayout.parse(map)
                .map(layout -> new BrawlMinigame(config.brawl(), map, layout, config.dummyCoinRewards())));
        factories.put(WardenEscapeMinigame.ID, map -> WardenLayout.parse(map)
                .map(layout -> new WardenEscapeMinigame(config.wardenEscape(), map, layout, config.dummyCoinRewards())));
        factories.put(AntwarMinigame.ID, map -> AntwarLayout.parse(map)
                .map(layout -> new AntwarMinigame(config.antwar(), map, layout, config.dummyCoinRewards())));
        factories.put(SumoMinigame.ID, map -> SumoLayout.parse(map)
                .map(layout -> new SumoMinigame(config.sumo(), map, layout, config.dummyCoinRewards())));
        factories.put(ChairsMinigame.ID, map -> ChairsLayout.parse(map)
                .map(layout -> new ChairsMinigame(config.musicalChairs(), map, layout, config.dummyCoinRewards())));
        return factories;
    }

    /** Every minigame that reads its arena from {@code minigame-maps.yml}. */
    public Set<String> mapGameIds() {
        return mapGameFactories().keySet();
    }

    private void registerMapGame(MinigameRegistry registry, String id) {
        Function<ArenaMap, Optional<Minigame>> factory = mapGameFactories().get(id);
        if (factory == null) {
            return;
        }
        if (arenaMaps.variants(id).isEmpty()) {
            getLogger().warning("Minigame '" + id + "' is disabled: store its arena with /partyadmin greybox markers "
                    + id + " or the /partyadmin map commands.");
        }
        registerMaps(registry, id, storedMaps(id, factory));
    }

    /** Every map of {@code gameId} in {@code minigame-maps.yml} that its game can play, each logged when not. */
    private List<Minigame> storedMaps(String gameId, Function<ArenaMap, Optional<Minigame>> factory) {
        List<Minigame> playable = new ArrayList<>();
        List<String> templates = slimeWorldService.listTemplates();
        for (ArenaMap map : arenaMaps.variants(gameId)) {
            String key = map.id();
            String template = map.arena().template();
            if (!map.arena().isValid()) {
                getLogger().severe("Map '" + key + "' is off: its arena in minigame-maps.yml needs a template, "
                        + "spawn and valid boundary.");
            } else if (!templates.contains(template)) {
                getLogger().warning("Map '" + key + "' is off: '" + template + ".slime' does not exist "
                        + "(/partyadmin greybox generate " + key + ").");
            } else {
                factory.apply(map).ifPresentOrElse(game -> playable.add(new MapVariant(game, map)), () -> getLogger()
                        .severe("Map '" + key + "' is off: its markers in minigame-maps.yml do not fit the game."));
            }
        }
        return playable;
    }

    /** One registry entry per game, whatever the number of maps, so a match never repeats a game on another map. */
    private static void registerMaps(MinigameRegistry registry, String gameId, List<Minigame> maps) {
        registry.unregister(gameId);
        if (!maps.isEmpty()) {
            registry.register(MapRotation.of(maps));
        }
    }

    /** Whether {@code key} may name a map in {@code minigame-maps.yml}; the first arena of Hot Potato and Spleef is in config.yml. */
    public boolean acceptsMap(String key) {
        String gameId = ArenaMap.gameId(key);
        return mapGameIds().contains(gameId)
                || (CONFIG_ARENA_GAMES.contains(gameId) && key.length() > gameId.length() + 1);
    }

    /** Every game that reads maps from {@code minigame-maps.yml}. */
    public List<String> storedMapGames() {
        List<String> games = new ArrayList<>(mapGameIds());
        games.addAll(CONFIG_ARENA_GAMES);
        return games;
    }

    /**
     * Registers a game again, after one of its maps was stored, generated or deleted, so it joins the rotation
     * without a reload.
     */
    public void registerGame(String gameId) {
        MinigameRegistry registry = minigames.registry();
        switch (gameId) {
            case HotPotatoMinigame.ID -> registerHotPotato(registry);
            case SpleefMinigame.ID -> registerSpleef(registry);
            case ColorChaosMinigame.ID -> registerColorChaos(registry);
            default -> registerMapGame(registry, gameId);
        }
    }

    @Override
    public void onDisable() {
        if (tabList != null) {
            tabList.shutdown();
        }
        if (holograms != null) {
            holograms.shutdown();
        }
        if (lobbyParkour != null) {
            lobbyParkour.shutdown();
        }
        if (parkourLeaderboard != null) {
            parkourLeaderboard.close();
        }
        if (pathSetupService != null) {
            pathSetupService.cancelAll();
        }
        if (partyManager != null) {
            partyManager.shutdown();
        }
        if (stats != null) {
            stats.close();
        }
        if (partyHud != null) {
            partyHud.shutdown();
        }
        if (botService != null) {
            botService.removeAll();
        }
        if (slimeWorldService != null) {
            slimeWorldService.shutdown();
        }
        if (resourcePackService != null) {
            resourcePackService.shutdown();
        }
        if (slotRegistry != null) {
            slotRegistry.save();
        }
        if (elytraCourses != null) {
            elytraCourses.save();
        }
        getLogger().info("McParty disabled");
    }
}
