package dev.epicc.party;

import dev.epicc.bot.BotService;
import dev.epicc.board.BoardSlot;
import dev.epicc.board.BoardSlotRegistry;
import dev.epicc.board.BoardTurnController;
import dev.epicc.board.Dice;
import dev.epicc.board.PathHopMover;
import dev.epicc.board.dice.DiceHatService;
import dev.epicc.board.dice.DicePresenter;
import dev.epicc.board.economy.PrepItems;
import dev.epicc.board.economy.ShopMenu;
import dev.epicc.board.economy.TargetMenu;
import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.hologram.HologramService;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.minigame.ArenaTransitions;
import dev.epicc.minigame.MinigameArena;
import dev.epicc.minigame.PlayerStateSnapshot;
import dev.epicc.player.PlayerSessionService;
import dev.epicc.resourcepack.ResourcePackService;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.seamless.SeamlessWorldChangeService;
import dev.epicc.slime.SlimeWorldService;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import dev.epicc.stats.StatsService;
import dev.epicc.store.InstanceStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class PartyManager {

    private static final long FIRST_BOARD_DICE_DELAY_TICKS = 30L;
    /** The last player of a match this size or larger wears the punishment hat next match. */
    private static final int PUNISHMENT_MIN_PLAYERS = 3;

    private final JavaPlugin plugin;
    private final PluginConfig config;
    private final MessageService messages;
    private final SoundService sounds;
    private final InstanceStore store;
    private final PlayerSessionService sessions;
    private final BoardSlotRegistry slots;
    private final MinigameManager minigames;
    private final SlimeWorldService slime;
    private final DicePresenter dicePresenter;
    private final DiceHatService diceHats;
    private final PathHopMover pathHopMover;
    private final ResourcePackService resourcePacks;
    private final HologramService holograms;
    private final PartyTransitionService transitions;
    private final BotService bots;
    private final WaitingQueueTracker waitingQueues;
    private final Map<UUID, BoardTurnController> controllers = new ConcurrentHashMap<>();
    private final Map<UUID, List<BukkitTask>> podiumTasks = new ConcurrentHashMap<>();
    private LobbyParkourService lobbyParkour;
    private LobbyMatchmaker lobbyMatchmaker;
    private PartyHudService partyHud;
    private LobbyHotbarService lobbyHotbar;
    private StatsService stats;
    private Runnable tabListRefresh = () -> { };


    public PartyManager(
            JavaPlugin plugin,
            PluginConfig config,
            MessageService messages,
            SoundService sounds,
            InstanceStore store,
            PlayerSessionService sessions,
            BoardSlotRegistry slots,
            MinigameManager minigames,
            SlimeWorldService slime,
            SeamlessWorldChangeService seamless,
            DicePresenter dicePresenter,
            DiceHatService diceHats,
            PathHopMover pathHopMover,
            ResourcePackService resourcePacks,
            HologramService holograms,
            BotService bots
    ) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.sounds = sounds;
        this.store = store;
        this.sessions = sessions;
        this.slots = slots;
        this.minigames = minigames;
        this.slime = slime;
        this.dicePresenter = dicePresenter;
        this.diceHats = diceHats;
        this.pathHopMover = pathHopMover;
        this.resourcePacks = resourcePacks;
        this.holograms = holograms;
        this.bots = bots;
        this.transitions = new PartyTransitionService(plugin, seamless);
        this.waitingQueues = new WaitingQueueTracker(plugin, config, messages, sounds, bots);
    }

    public JavaPlugin plugin() {
        return plugin;
    }

    public MessageService messages() {
        return messages;
    }

    public void setLobbyParkour(LobbyParkourService lobbyParkour) {
        this.lobbyParkour = lobbyParkour;
    }

    public void setLobbyMatchmaker(LobbyMatchmaker lobbyMatchmaker) {
        this.lobbyMatchmaker = lobbyMatchmaker;
    }

    public void setStats(StatsService stats) {
        this.stats = stats;
    }

    public void setTabListRefresh(Runnable tabListRefresh) {
        this.tabListRefresh = tabListRefresh == null ? () -> { } : tabListRefresh;
    }

    public void setPartyHud(PartyHudService partyHud) {
        this.partyHud = partyHud;
    }

    public void setLobbyHotbar(LobbyHotbarService lobbyHotbar) {
        this.lobbyHotbar = lobbyHotbar;
    }

    public Optional<PartyInstance> instanceOf(UUID playerId) {
        return sessions.instanceOf(playerId).flatMap(store::get);
    }

    public boolean consumeTransitionPermit(Player player, Location destination) {
        return transitions.consumeIfAllowed(player, destination);
    }

    public boolean awaitingTransition(Player player) {
        return transitions.isQueued(player.getUniqueId());
    }

    /** Whether the player stands in the world their party is using now: its lobby, board or arena. */
    public boolean inPlayArea(Player player) {
        return instanceOf(player.getUniqueId())
                .map(PartyInstance::activePlayArea)
                .filter(area -> area.world().equals(player.getWorld()))
                .isPresent();
    }

    public void leaveLobbyParkour(Player player) {
        if (lobbyParkour == null || !lobbyParkour.isRunning(player.getUniqueId())) {
            return;
        }
        lobbyParkour.stopSilently(player);

        Location destination = lobbySpawn(player);
        transitions.teleport(player, destination);
        messages.send(player, "parkour.left");
    }

    public Collection<PartyInstance> all() {
        return store.all();
    }

    public Optional<Component> create(Player host) {
        return createParty(host, Optional.of(host.getUniqueId()), true);
    }

    public Optional<Component> createMatchmade(Player player) {
        return createParty(player, Optional.empty(), false);
    }

    private Optional<Component> createParty(Player player, Optional<UUID> hostId, boolean announce) {
        if (sessions.isInParty(player.getUniqueId())) {
            return Optional.of(messages.get("party.already-in"));
        }
        if (store.size() >= config.maxInstances()) {
            return Optional.of(messages.get("party.limit-reached"));
        }
        PartySettings settings = new PartySettings(
                config.minPlayers(),
                config.maxPlayers(),
                config.startingCoins(),
                config.diceMin(),
                config.diceMax(),
                config.maxRounds()
        );
        PartyInstance instance = new PartyInstance(UUID.randomUUID(), hostId, settings);
        instance.setEndRequestHandler(this::endInternal);
        PartyPlayer pp = new PartyPlayer(player.getUniqueId(), player.getName(), settings.startingCoins());
        instance.addPlayer(pp);
        store.put(instance);
        sessions.bind(player.getUniqueId(), instance.id());
        if (announce) {
            messages.send(player, "party.created", "id", instance.shortId());
        }
        offerResourcePack(player);
        tabListRefresh.run();
        refreshLobbyQueue(instance);
        return Optional.empty();
    }

    public Optional<Component> join(Player player, String shortOrFullId) {
        if (sessions.isInParty(player.getUniqueId())) {
            return Optional.of(messages.get("party.already-in"));
        }
        PartyInstance instance = findByShortId(shortOrFullId).orElse(null);
        if (instance == null) {
            instance = store.all().stream()
                    .filter(i -> i.state() == PartyState.WAITING)
                    .filter(i -> i.playerCount() < i.settings().maxPlayers())
                    .findFirst()
                    .orElse(null);
        }
        if (instance == null) {
            return Optional.of(messages.get("party.no-open"));
        }
        if (instance.state() != PartyState.WAITING) {
            return Optional.of(messages.get("party.already-started"));
        }
        PartyPlayer pp = new PartyPlayer(player.getUniqueId(), player.getName(), instance.settings().startingCoins());
        if (!instance.addPlayer(pp)) {
            return Optional.of(messages.get("party.join-failed"));
        }
        sessions.bind(player.getUniqueId(), instance.id());
        instance.broadcast(messages.get(
                "party.joined",
                "player", player.getName(),
                "count", Integer.toString(instance.playerCount()),
                "max", Integer.toString(instance.settings().maxPlayers())
        ));
        offerResourcePack(player);
        tabListRefresh.run();

        if (instance.playerCount() >= instance.settings().maxPlayers()) {
            Optional<UUID> hostId = instance.hostId();
            if (hostId.isPresent()) {
                Player host = plugin.getServer().getPlayer(hostId.get());
                if (host != null && host.isOnline()) {
                    start(host);
                }
            } else if (!config.autoStartEnabled() || instance.players().stream().allMatch(m -> bots.isBot(m.uuid()))) {
                startInstance(instance);
            }
        }
        refreshLobbyQueue(instance);

        return Optional.empty();
    }

    public void refreshLobbyQueue(PartyInstance instance) {
        waitingQueues.sync(instance, this::startInstance);
        refreshWaitingUi(instance);
    }

    private void refreshWaitingUi(PartyInstance instance) {
        if (instance == null || instance.state() == PartyState.CLEANUP) {
            return;
        }
        if (lobbyHotbar != null && (instance.state() == PartyState.WAITING || instance.state() == PartyState.STARTING)) {
            lobbyHotbar.refreshHotbar(instance);
        }
        if (partyHud != null) {
            partyHud.refresh(instance);
        }
    }

    public Optional<Component> addBot(Player requester) {
        PartyInstance instance = instanceOf(requester.getUniqueId()).orElse(null);
        if (instance == null) {
            return Optional.of(messages.get("party.not-in"));
        }
        if (!instance.isHost(requester.getUniqueId()) && !requester.hasPermission("mcparty.admin")) {
            return Optional.of(messages.get("party.only-host-bots"));
        }
        if (instance.state() != PartyState.WAITING) {
            return Optional.of(messages.get("party.already-started"));
        }
        if (instance.playerCount() >= instance.settings().maxPlayers()) {
            return Optional.of(messages.get("party.join-failed"));
        }
        Player bot = bots.spawn(bots.freeName(), requester.getLocation()).orElse(null);
        if (bot == null) {
            return Optional.of(messages.get("party.bot-failed"));
        }
        Optional<Component> error = join(bot, instance.shortId());
        if (error.isPresent()) {
            bots.remove(bot.getUniqueId());
        }
        return error;
    }

    /** Admin test tool: a hostless party made only of bots, started at once. */
    public Optional<Component> startBotMatch(int count) {
        PartyInstance instance = null;
        for (int i = 0; i < Math.min(count, config.maxPlayers()); i++) {
            Player bot = bots.spawn(bots.freeName(), fallbackLocation()).orElse(null);
            Optional<Component> error = bot == null ? Optional.of(messages.get("party.bot-failed"))
                    : instance == null ? createMatchmade(bot) : join(bot, instance.shortId());
            if (error.isPresent()) {
                if (bot != null) {
                    bots.remove(bot.getUniqueId());
                }
                if (instance != null) {
                    cleanup(instance);
                }
                return error;
            }
            instance = instanceOf(bot.getUniqueId()).orElseThrow();
        }
        return instance != null && instance.state() == PartyState.WAITING ? startInstance(instance) : Optional.empty();
    }

    public Optional<Component> removeBot(Player requester, String name) {
        PartyInstance instance = instanceOf(requester.getUniqueId()).orElse(null);
        if (instance == null) {
            return Optional.of(messages.get("party.not-in"));
        }
        if (!instance.isHost(requester.getUniqueId()) && !requester.hasPermission("mcparty.admin")) {
            return Optional.of(messages.get("party.only-host-bots"));
        }
        if (instance.state() != PartyState.WAITING) {
            return Optional.of(messages.get("party.already-started"));
        }
        Optional<PartyPlayer> bot = instance.players().stream()
                .filter(pp -> bots.isBot(pp.uuid()) && (name == null || pp.name().equalsIgnoreCase(name)))
                .reduce((first, last) -> last);
        if (bot.isEmpty()) {
            return Optional.of(messages.get("party.no-bot"));
        }
        bots.remove(bot.get().uuid());
        instance.broadcast(messages.get("party.left-broadcast", "player", bot.get().name()));
        refreshLobbyQueue(instance);
        return Optional.empty();
    }

    private void offerResourcePack(Player player) {
        if (resourcePacks != null && resourcePacks.isReady() && resourcePacks.sendOnParty() && !bots.isBot(player)) {
            resourcePacks.offerLater(player);
        }
    }

    public Optional<Component> leave(Player player, boolean silent) {
        if (lobbyParkour != null) {
            lobbyParkour.stopSilently(player);
        }
        Optional<PartyInstance> opt = instanceOf(player.getUniqueId());
        if (opt.isEmpty()) {
            return silent ? Optional.empty() : Optional.of(messages.get("party.not-in"));
        }
        PartyInstance instance = opt.get();
        UUID playerId = player.getUniqueId();
        // Drop this player's board visuals without stalling the round: a pending roll is
        // settled (not cancelled) and an active hop still fires its callback.
        dicePresenter.trySettle(player);
        pathHopMover.release(playerId);
        diceHats.clear(playerId);

        if (player.isOnline() && (instance.state() != PartyState.WAITING
                || slime.isInstanceWorld(player.getWorld()))) {
            Location fallback = fallbackLocation();
            if (isBoardWorld(instance, player)) {
                transitions.teleportSeamlessly(player, fallback);
            } else {
                transitions.teleport(player, fallback);
            }
        }
        sessions.unbind(playerId);
        instance.removePlayer(playerId);
        minigames.detach(player);
        // After detach: restoring a minigame snapshot must not bring prep items back
        BoardTurnController controller = controllers.get(instance.id());
        if (controller != null) {
            controller.onPlayerLeft(player);
        }
        PrepItems.strip(plugin, player);
        PunishmentHat.strip(plugin, player);
        if (lobbyHotbar != null) {
            lobbyHotbar.clearHotbar(player);
        }
        if (partyHud != null) {
            partyHud.detach(player);
        }
        waitingQueues.clearPlayer(player);
        tabListRefresh.run();

        if (!silent) {
            messages.send(player, "party.left-self");
            instance.broadcast(messages.get("party.left-broadcast", "player", player.getName()));
        }

        // Bots alone keep no party alive; cleanup removes them
        if (instance.players().stream().allMatch(pp -> bots.isBot(pp.uuid()))) {
            cleanup(instance);
            return Optional.empty();
        }

        if (instance.state() == PartyState.WAITING) {
            if (instance.transferHostIf(player.getUniqueId(), id -> !bots.isBot(id))) {
                instance.hostId().flatMap(instance::player).ifPresent(newHost -> instance.broadcast(
                        messages.get("party.host-transferred", "player", newHost.name())
                ));
            }
            refreshLobbyQueue(instance);
            return Optional.empty();
        }

        if (instance.playerCount() < 2) {
            endInternal(instance);
        } else if (partyHud != null) {
            partyHud.refresh(instance);
        }
        return Optional.empty();
    }

    public Optional<Component> start(Player requester) {
        PartyInstance instance = instanceOf(requester.getUniqueId()).orElse(null);
        if (instance == null) {
            return Optional.of(messages.get("party.not-in"));
        }
        if (!instance.isHost(requester.getUniqueId()) && !requester.hasPermission("mcparty.admin")) {
            return Optional.of(messages.get("party.only-host-start"));
        }
        return startInstance(instance);
    }

    private Optional<Component> startInstance(PartyInstance instance) {
        if (!instance.canStart()) {
            return Optional.of(messages.get(
                    "party.need-players",
                    "min", Integer.toString(instance.settings().minPlayers())
            ));
        }
        if (instance.state() != PartyState.WAITING) {
            return Optional.of(messages.get("party.already-starting"));
        }

        boolean exclusive = !slime.isReady();
        BoardSlot templateSlot = slots.acquire(instance.id(), exclusive).orElse(null);
        if (templateSlot == null) {
            return Optional.of(messages.get("party.no-board-slot"));
        }

        long token = instance.beginStarting();
        if (token < 0) return Optional.of(messages.get("party.already-starting"));
        waitingQueues.clearParty(instance);
        if (partyHud != null) {
            partyHud.refresh(instance);
        }
        instance.setSlot(templateSlot);
        beginCountdown(instance, templateSlot, token);

        return Optional.empty();
    }

    private void loadBoardWorld(PartyInstance instance, BoardSlot templateSlot, long token) {
        final UUID instanceId = instance.id();

        if (!slime.isReady()) {
            instance.setSlot(templateSlot);
            beginPlaying(instance, token);
            return;
        }

        final String boardTemplate = templateSlot.slimeTemplate();
        instance.broadcast(messages.get("party.loading-world"));
        java.util.concurrent.CompletableFuture<Optional<World>> future = slime.loadCloneAsync(instanceId, boardTemplate);
        instance.setWorldLoadFuture(future);
        future.thenAccept(boardWorldOpt -> {
            if (!instance.isStarting(token)) {
                boardWorldOpt.ifPresent(world -> slime.unloadWorldForInstance(instanceId, world));
                return;
            }

            if (boardWorldOpt.isEmpty()) {
                instance.broadcast(messages.get("party.slime-load-failed"));
                failBoardLoad(instance, templateSlot, token);
                return;
            }

            World board = boardWorldOpt.get();
            // Spotlight viewers see the chunks around their own pad, not around the camera
            if (config.slimeBoardViewDistance() > 0) {
                board.setViewDistance(config.slimeBoardViewDistance());
            }
            BoardSlot runtime = templateSlot.forWorld(board);
            instance.setSlot(runtime);
            beginPlaying(instance, token);
            slime.keepInViewLoaded(runtime.world(), runtime.path().points());
        }).exceptionally(error -> {
            // This stage runs inside the load queue's completion, where an exception would vanish without a trace
            if (error.getCause() instanceof CancellationException) return null;
            plugin.getLogger().log(Level.SEVERE, "Party " + instance.shortId() + " could not open its board", error);
            if (instance.isStarting(token)) {
                instance.broadcast(messages.get("party.slime-register-failed"));
                failBoardLoad(instance, templateSlot, token);
                slime.getLoadedWorld(instanceId, boardTemplate)
                        .ifPresent(world -> slime.unloadWorldForInstance(instanceId, world));
            } else if (instance.state() == PartyState.PLAYING) {
                // A half-run beginPlaying never starts the turns
                instance.broadcast(messages.get("party.slime-register-failed"));
                cleanup(instance);
            }
            return null;
        });
    }

    private void failBoardLoad(PartyInstance instance, BoardSlot templateSlot, long token) {
        instance.failStart(token);
        slots.release(instance.id(), templateSlot.id());
        instance.setSlot(null);
        instance.cancelPendingTasks();
    }

    private void beginCountdown(PartyInstance instance, BoardSlot templateSlot, long token) {
        int countdown = config.startCountdownSeconds();
        Title.Times times = Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200));

        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            int left = countdown;

            @Override
            public void run() {
                if (!instance.isStarting(token)) {
                    instance.cancelPendingTasks();
                    return;
                }
                if (left <= 0) {
                    if (instance.countdownTask() != null) {
                        instance.countdownTask().cancel();
                        instance.setCountdownTask(null);
                    }
                    loadBoardWorld(instance, templateSlot, token);
                    return;
                }
                String titleKey = left == 1 ? "party.countdown-title-urgent" : "party.countdown-title";
                Title title = Title.title(
                        messages.get(titleKey, "seconds", Integer.toString(left)),
                        messages.get("party.countdown-subtitle", "seconds", Integer.toString(left)),
                        times
                );
                for (PartyPlayer pp : instance.players()) {
                    Player p = plugin.getServer().getPlayer(pp.uuid());
                    if (p != null && p.isOnline()) {
                        p.showTitle(title);
                        float pitch = Math.min(2.0f, 0.9f + (Math.max(1, countdown) - left) * 0.15f);
                        sounds.play(p, Sfx.LOBBY_COUNTDOWN, pitch);
                    }
                }
                left--;
            }
        }, 0L, 20L);
        instance.setCountdownTask(task);
    }


    public Optional<Component> forceEnd(Player admin, String shortId) {
        PartyInstance instance;
        if (shortId == null || shortId.isBlank()) {
            instance = instanceOf(admin.getUniqueId()).orElse(null);
        } else {
            instance = findByShortId(shortId).orElse(null);
        }
        if (instance == null) {
            return Optional.of(messages.get("party.not-found"));
        }
        endInternal(instance);
        return Optional.empty();
    }

    public Optional<Component> roll(Player player) {
        PartyInstance instance = instanceOf(player.getUniqueId()).orElse(null);
        if (instance == null) {
            return Optional.of(messages.get("party.not-in-short"));
        }
        BoardTurnController controller = controllers.get(instance.id());
        if (controller == null) {
            return Optional.of(messages.get("party.game-not-running"));
        }
        if (!controller.roll(player)) {
            return Optional.of(messages.get("party.not-your-turn"));
        }
        return Optional.empty();
    }

    /** A prep hotbar item was used; stale items outside a running board game are removed. */
    public Optional<Component> prepAction(Player player, String action) {
        BoardTurnController controller = instanceOf(player.getUniqueId())
                .map(instance -> controllers.get(instance.id()))
                .orElse(null);
        if (controller == null) {
            PrepItems.strip(plugin, player);
            return Optional.of(messages.get("shop.closed"));
        }
        return controller.prepAction(player, action);
    }

    public void shopClick(Player player, ShopMenu menu, int slot) {
        boolean member = instanceOf(player.getUniqueId())
                .map(instance -> instance.id().equals(menu.partyId()))
                .orElse(false);
        BoardTurnController controller = controllers.get(menu.partyId());
        if (member && controller != null) {
            controller.shopClick(player, menu, slot);
        }
    }

    public void targetClick(Player player, TargetMenu menu, int slot) {
        boolean member = instanceOf(player.getUniqueId())
                .map(instance -> instance.id().equals(menu.partyId()))
                .orElse(false);
        BoardTurnController controller = controllers.get(menu.partyId());
        if (member && controller != null) {
            controller.targetClick(player, menu, slot);
        }
    }

    public void shutdown() {
        waitingQueues.shutdown();
        for (UUID id : new ArrayList<>(store.all().stream().map(PartyInstance::id).toList())) {
            store.get(id).ifPresent(instance -> cleanup(instance, false));
        }
        controllers.clear();
        dicePresenter.cancelAll();
        diceHats.clearAll();
        pathHopMover.cancelAll();
        sessions.clearAll();
        slots.releaseAll();
        transitions.flushPendingTeleports();
        slime.unloadAll();
    }

    private void beginPlaying(PartyInstance instance, long token) {
        if (!instance.beginPlaying(token)) return;
        BoardSlot slot = instance.slot();
        if (slot == null || !slot.isReady()) {
            instance.broadcast(messages.get("party.slot-invalid"));
            cleanup(instance);
            return;
        }
        holograms.closeLobbyScope(instance.id());
        holograms.openPartyScope(instance.id(), slot.world());

        Title startTitle = Title.title(
                messages.get("party.start-title"),
                messages.get("party.start-subtitle"),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))
        );
        PartyPlayArea boardArea = new PartyPlayArea(slot.world(), slot.spawn(), slot.boundary());
        instance.setBoardPlayArea(boardArea);
        List<Player> online = new ArrayList<>();
        for (PartyPlayer pp : instance.players()) {
            Player p = plugin.getServer().getPlayer(pp.uuid());
            if (p != null && p.isOnline()) {
                if (lobbyParkour != null) {
                    lobbyParkour.stopSilently(p);
                }
                if (lobbyHotbar != null) {
                    lobbyHotbar.clearHotbar(p);
                }
                PlayerStateSnapshot.preparePhase(p);
                p.setGameMode(GameMode.ADVENTURE);
                online.add(p);
                p.showTitle(startTitle);
                sounds.play(p, Sfx.LOBBY_PARTY_START);
            }
        }
        transitions.transitionSeamlessly(online, boardArea);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Optional<World> lobbyOpt = slime.getLoadedWorld(instance.id(), config.lobbySlimeTemplate());
            lobbyOpt.ifPresent(lobbyWorld -> slime.unloadWorldForInstance(instance.id(), lobbyWorld));
            if (lobbyMatchmaker != null) {
                lobbyMatchmaker.clearLobbyWorld(instance.id());
            }
        }, SeamlessWorldChangeService.TELEPORT_DELAY_TICKS + 2L);

        BoardTurnController controller = new BoardTurnController(
                plugin,
                messages,
                sounds,
                minigames,
                new Dice(instance.settings().diceMin(), instance.settings().diceMax()),
                dicePresenter,
                diceHats,
                pathHopMover,
                config.economy(),
                config.boardSpaceSettings(),
                config.starSettings(),
                config.spotlightSettings(),
                config.finaleSettings(),
                config.concurrentHops(),
                config.recapEnabled(),
                bots
        );
        // The controller has already paid coins and bonus dice for this result
        controller.attach(instance, result -> {
            if (instance.state() != PartyState.PLAYING) return;
            instance.incrementRound();
            if (instance.settings().roundLimitReached(instance.round())) {
                instance.broadcast(messages.get("party.max-rounds-reached", "rounds", Integer.toString(instance.round())));
                instance.requestEnd("Round limit reached");
                return;
            }
            Optional.ofNullable(controllers.get(instance.id())).ifPresent(BoardTurnController::beginRound);
        }, new ArenaTransitions(
                (arena, entered) -> enterArena(instance, arena, entered),
                left -> exitArena(instance, left)
        ));
        controllers.put(instance.id(), controller);
        controller.setHudRefresh(() -> {
            if (partyHud != null) {
                partyHud.refresh(instance);
            }
        });
        controller.setBoardHotbarRefresh(() -> {
            if (lobbyHotbar != null) {
                lobbyHotbar.refreshBoardHotbar(instance);
            }
        });
        controller.setSidebar(shown -> {
            if (partyHud != null) {
                partyHud.showSidebar(instance, shown);
            }
        });
        if (partyHud != null) {
            partyHud.refresh(instance);
        }
        if (lobbyHotbar != null) {
            lobbyHotbar.refreshBoardHotbar(instance);
        }
        if (stats != null) {
            List<UUID> humans = online.stream().filter(p -> !bots.isBot(p)).map(Player::getUniqueId).toList();
            stats.takePunishments(humans, punished -> punish(instance, punished));
        }
        // Give the player five seconds in the board before adding dice passengers.
        // Cross-world player teleports with passengers are not supported by Paper.
        final UUID instanceId = instance.id();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (instance.state() != PartyState.PLAYING) {
                return;
            }
            BoardTurnController live = controllers.get(instanceId);
            if (live == null) {
                return;
            }
            live.startTurns();
        }, SeamlessWorldChangeService.TRANSITION_DURATION_TICKS + FIRST_BOARD_DICE_DELAY_TICKS);
    }

    public void requeuePlayer(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PartyInstance instance = instanceOf(player.getUniqueId()).orElse(null);
        if (instance == null || instance.state() != PartyState.ENDING || lobbyMatchmaker == null) {
            return;
        }
        UUID id = player.getUniqueId();
        boolean fadeReturn = slime.isReady() && isBoardWorld(instance, player);
        leave(player, true);
        long delay = fadeReturn ? SeamlessWorldChangeService.TELEPORT_DELAY_TICKS + 2L : 1L;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> lobbyMatchmaker.requeue(List.of(id)), delay);
    }

    private void endInternal(PartyInstance instance) {
        boolean fromPlaying = instance.state() == PartyState.PLAYING;
        List<UUID> playerIds = fromPlaying
                ? onlinePlayers(instance).stream().map(Player::getUniqueId).toList()
                : List.of();
        waitingQueues.clearParty(instance);
        if (!instance.beginEnding()) return;
        instance.cancelPendingTasks();
        slime.cancelLoads(instance.id());
        BoardTurnController controller = controllers.remove(instance.id());
        if (controller != null) {
            controller.stop();
        }
        boolean celebrate = fromPlaying && plugin.isEnabled() && !playerIds.isEmpty();
        announcePodium(instance, celebrate);
        if (celebrate) {
            if (lobbyHotbar != null) {
                lobbyHotbar.refreshEndgameHotbar(instance);
            }
            List<BukkitTask> tasks = new ArrayList<>(2);
            tasks.add(plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (instance.state() == PartyState.ENDING) {
                    launchPodiumFireworks(instance);
                }
            }, 30L));
            tasks.add(plugin.getServer().getScheduler().runTaskLater(
                    plugin,
                    () -> finishEnding(instance, playerIds),
                    100L
            ));
            podiumTasks.put(instance.id(), tasks);
            return;
        }
        finishEnding(instance, playerIds);
    }

    private void finishEnding(PartyInstance instance, List<UUID> candidateRequeueIds) {
        List<UUID> requeueIds = candidateRequeueIds.stream()
                .filter(id -> instance.player(id).isPresent())
                .toList();
        cleanup(instance);
        if (!requeueIds.isEmpty() && lobbyMatchmaker != null && plugin.isEnabled()) {
            // Cleanup's faded board exit teleports to the fallback after TELEPORT_DELAY_TICKS; a lobby
            // that loads (or is already open) sooner would be overridden by it
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> lobbyMatchmaker.requeue(requeueIds),
                    SeamlessWorldChangeService.TELEPORT_DELAY_TICKS + 2L);
        }
    }

    /** Puts the punishment hat on the losers of their last match who start this one. */
    private void punish(PartyInstance instance, Set<UUID> punished) {
        if (instance.state() != PartyState.PLAYING) {
            return;
        }
        for (UUID id : punished) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && player.isOnline() && instance.player(id).isPresent()
                    && PunishmentHat.equip(plugin, messages, player)) {
                instance.broadcast(messages.get("punishment.worn", "player", player.getName()));
                sounds.playAt(player.getLocation(), Sfx.BOARD_PUNISHMENT);
            }
        }
    }

    private void announcePodium(PartyInstance instance, boolean celebrate) {
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        if (ranked.isEmpty()) {
            return;
        }
        ranked.sort(PartyPlayer.STANDING);
        PartyPlayer winner = ranked.getFirst();
        boolean saved = celebrate && stats != null && stats.enabled();
        List<MatchTitle.Award> awards = celebrate ? MatchTitle.award(ranked) : List.of();
        PartyPlayer loser = ranked.getLast();
        boolean punish = saved && ranked.size() >= PUNISHMENT_MIN_PLAYERS && !bots.isBot(loser.uuid());
        // Only a match that was played to its podium counts for careers
        if (saved) {
            stats.saveMatch(ranked, bots::isBot, awards, punish ? loser.uuid() : null);
        }
        int roundsPlayed = instance.settings().roundLimitReached(instance.round())
                ? instance.round()
                : instance.round() + 1;

        instance.broadcast(Component.empty());
        instance.broadcast(messages.get("party.results-header"));
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer pp = ranked.get(i);
            Player entryPlayer = plugin.getServer().getPlayer(pp.uuid());
            Component head = entryPlayer != null
                    ? Component.object(ObjectContents.playerHead(entryPlayer.getPlayerProfile())).color(NamedTextColor.WHITE)
                    : Component.empty();
            instance.broadcast(messages.get(
                    "party.results-line",
                    MessageService.ph("place", i + 1),
                    MessageService.ph("head", head),
                    MessageService.ph("player", pp.name()),
                    MessageService.ph("stars", pp.stars()),
                    MessageService.ph("space", pp.boardIndex()),
                    MessageService.ph("coins", pp.coins())
            ));
        }
        if (!awards.isEmpty()) {
            instance.broadcast(messages.get("party.titles-header"));
            for (MatchTitle.Award award : awards) {
                instance.broadcast(messages.get("party.titles-line",
                        MessageService.ph("title", messages.get("titles." + award.title().id())),
                        MessageService.ph("player", award.playerName()),
                        MessageService.ph("detail", messages.get("title-details." + award.title().id(),
                                "value", Integer.toString(award.value())))));
            }
        }
        if (punish) {
            instance.broadcast(messages.get("punishment.announce", "player", loser.name()));
        }
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer pp = ranked.get(i);
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player == null || !player.isOnline() || bots.isBot(player)) {
                continue;
            }
            String placeText = Integer.toString(i + 1);
            messages.send(
                    player,
                    "party.results-self",
                    MessageService.ph("place", placeText),
                    MessageService.ph("stars", pp.stars()),
                    MessageService.ph("space", pp.boardIndex()),
                    MessageService.ph("coins", pp.coins()),
                    MessageService.ph("wins", pp.minigameWins()),
                    MessageService.ph("rounds", roundsPlayed)
            );
            if (celebrate && stats != null && stats.enabled()) {
                messages.send(player, "party.results-saved",
                        MessageService.ph("stars", pp.stars()), MessageService.ph("coins", pp.coins()));
            }
            if (celebrate) {
                messages.send(player, "party.results-next");
            }
            player.sendMessage(Component.empty());
            if (celebrate) {
                player.showTitle(Title.title(
                        messages.get("party.results-winner-title", "winner", winner.name()),
                        messages.get(
                                "party.results-winner-subtitle",
                                "place", placeText,
                                "stars", Integer.toString(pp.stars()),
                                "space", Integer.toString(pp.boardIndex()),
                                "coins", Integer.toString(pp.coins())
                        ),
                        Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(3800), Duration.ofMillis(500))
                ));
                sounds.play(player, Sfx.BOARD_PODIUM);
            }
        }
        if (celebrate) {
            if (partyHud != null) {
                partyHud.refresh(instance);
            }
            launchPodiumFireworks(instance);
        }
    }

    private void launchPodiumFireworks(PartyInstance instance) {
        if (!plugin.isEnabled()) {
            return;
        }
        FireworkEffect effect = FireworkEffect.builder()
                .with(FireworkEffect.Type.BALL_LARGE)
                .withColor(Color.fromRGB(0xFC, 0xCA, 0x32), Color.AQUA, Color.WHITE)
                .withFade(Color.ORANGE)
                .trail(true)
                .flicker(true)
                .build();
        for (Player player : onlinePlayers(instance)) {
            if (bots.isBot(player)) {
                continue;
            }
            Location base = player.getLocation();
            World world = base.getWorld();
            if (world == null) {
                continue;
            }
            for (int side = -1; side <= 1; side += 2) {
                Location at = base.clone().add(side * 2.5, 3.0, -side * 2.0);
                world.spawn(at, Firework.class, firework -> {
                    FireworkMeta meta = firework.getFireworkMeta();
                    meta.clearEffects();
                    meta.addEffect(effect);
                    meta.setPower(1);
                    firework.setFireworkMeta(meta);
                });
            }
        }
    }

    public void cleanup(PartyInstance instance) {
        cleanup(instance, true);
    }

    private void cleanup(PartyInstance instance, boolean animateBoardTransitions) {
        if (!instance.beginCleanup()) return;
        List<BukkitTask> pendingPodium = podiumTasks.remove(instance.id());
        if (pendingPodium != null) {
            pendingPodium.forEach(BukkitTask::cancel);
        }
        waitingQueues.clearParty(instance);
        if (partyHud != null) {
            partyHud.clearParty(instance.id());
        }
        boolean animateTransitions = animateBoardTransitions && plugin.isEnabled();
        boolean hadBoardWorld = instance.boardPlayArea() != null;
        holograms.closeLobbyScope(instance.id());
        holograms.closePartyScope(instance.id());
        instance.cancelPendingTasks();
        slime.cancelLoads(instance.id());
        BoardTurnController controller = controllers.remove(instance.id());

        if (controller != null) {
            controller.stop();
        }

        for (PartyPlayer pp : instance.players()) {
            dicePresenter.cancel(pp.uuid());
            diceHats.clear(pp.uuid());
            pathHopMover.cancel(pp.uuid());
            transitions.clear(pp.uuid());
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player != null && player.isOnline() && !bots.isBot(player)) {
                if (lobbyParkour != null) {
                    lobbyParkour.stopSilently(player);
                }
                PrepItems.strip(plugin, player);
                PunishmentHat.strip(plugin, player);
                if (lobbyHotbar != null) {
                    lobbyHotbar.clearHotbar(player);
                }
                if (partyHud != null) {
                    partyHud.detach(player);
                }
                Location fallback = fallbackLocation();
                if (animateTransitions && isBoardWorld(instance, player)) {
                    transitions.teleportSeamlessly(player, fallback);
                } else {
                    transitions.teleport(player, fallback);
                }
            }
        }

        sessions.clearInstance(instance.id());
        // A bot has no client to evacuate: it leaves, like a quitting player
        for (PartyPlayer pp : instance.players()) {
            bots.remove(pp.uuid());
        }
        if (lobbyMatchmaker != null) {
            lobbyMatchmaker.clearLobbyWorld(instance.id());
        }

        // Players were explicitly evacuated to the configured persistent fallback above.
        if (animateTransitions && hadBoardWorld) {
            plugin.getServer().getScheduler().runTaskLater(
                    plugin,
                    () -> slime.unloadForInstance(instance.id()),
                    SeamlessWorldChangeService.TELEPORT_DELAY_TICKS + 2L
            );
        } else {
            slime.unloadForInstance(instance.id());
        }

        if (instance.slot() != null) {
            // Release the template slot (runtime copy may not be in the registry)
            slots.release(instance.id(), instance.slot().id());
            instance.setSlot(null);
        }
        instance.clearPlayAreas();
        store.remove(instance.id());
        tabListRefresh.run();
    }

    private void enterArena(PartyInstance instance, MinigameArena arena, Runnable entered) {
        if (instance.state() != PartyState.PLAYING) {
            entered.run();
            return;
        }
        if (partyHud != null) {
            partyHud.setMinigameActive(instance.id(), true);
        }
        List<Player> online = onlinePlayers(instance);
        if (lobbyHotbar != null) {
            for (Player player : online) {
                lobbyHotbar.clearHotbar(player);
            }
        }
        PartyPlayArea area = arena.playArea();
        instance.setActivePlayArea(area);
        transitions.transitionPaced(online, player -> area.spawn(), player -> stillIn(instance, area, player), entered);
    }

    private void exitArena(PartyInstance instance, Runnable left) {
        PartyPlayArea board = instance.boardPlayArea();
        if (board == null || instance.state() != PartyState.PLAYING) {
            left.run();
            return;
        }
        if (partyHud != null) {
            partyHud.setMinigameActive(instance.id(), false);
            partyHud.refresh(instance);
        }
        if (lobbyHotbar != null) {
            lobbyHotbar.refreshBoardHotbar(instance);
        }
        instance.setActivePlayArea(board);
        transitions.transitionPaced(onlinePlayers(instance), player -> {
            Location destination = board.spawn();
            PartyPlayer partyPlayer = instance.player(player.getUniqueId()).orElse(null);
            BoardSlot slot = instance.slot();
            if (partyPlayer != null && slot != null && !slot.path().isEmpty()) {
                destination = slot.path().get(partyPlayer.boardIndex());
            }
            // Path setup stores the administrator's pitch; board returns should stay level.
            destination.setPitch(0f);
            return destination;
        }, player -> stillIn(instance, board, player), left);
    }

    /** A paced turn still applies: the match runs in the same area and the player has not left. */
    private static boolean stillIn(PartyInstance instance, PartyPlayArea area, Player player) {
        return instance.state() == PartyState.PLAYING && instance.activePlayArea() == area
                && instance.player(player.getUniqueId()).isPresent();
    }

    private boolean isBoardWorld(PartyInstance instance, Player player) {
        PartyPlayArea board = instance.boardPlayArea();
        return board != null && board.world().equals(player.getWorld());
    }

    private List<Player> onlinePlayers(PartyInstance instance) {
        List<Player> players = new ArrayList<>();
        for (PartyPlayer pp : instance.players()) {
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player != null && player.isOnline()) players.add(player);
        }
        return players;
    }

    private Location fallbackLocation() {
        World world = plugin.getServer().getWorld(config.fallbackWorld());
        if (world == null) {
            plugin.getLogger().severe("Configured slime.fallback.world is unavailable: " + config.fallbackWorld());
            return plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        }
        return new Location(world, config.fallbackX(), config.fallbackY(), config.fallbackZ(), config.fallbackYaw(), config.fallbackPitch());
    }

    private Location lobbySpawn(Player player) {
        PartyInstance instance = instanceOf(player.getUniqueId()).orElse(null);
        if (instance != null && instance.state() == PartyState.WAITING && instance.activePlayArea() != null) {
            return instance.activePlayArea().spawn();
        }
        World world = Bukkit.getWorld(config.lobbyParkour().fallbackWorld());
        if (world == null) {
            return fallbackLocation();
        }
        return new Location(world, config.lobbySpawnX(), config.lobbySpawnY(), config.lobbySpawnZ(),
                config.lobbySpawnYaw(), config.lobbySpawnPitch());
    }



    private Optional<PartyInstance> findByShortId(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        String lower = id.toLowerCase();
        try {
            UUID full = UUID.fromString(id);
            return store.get(full);
        } catch (IllegalArgumentException ignored) {
            // short id
        }
        return store.all().stream()
                .filter(i -> i.shortId().equalsIgnoreCase(lower) || i.id().toString().startsWith(lower))
                .findFirst();
    }
}
