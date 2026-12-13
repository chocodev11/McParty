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
import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.containment.PacketBarrierService;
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
import dev.epicc.store.InstanceStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PartyManager {

    private static final long FIRST_BOARD_DICE_DELAY_TICKS = 100L;

    private final JavaPlugin plugin;
    private final PluginConfig config;
    private final MessageService messages;
    private final InstanceStore store;
    private final PlayerSessionService sessions;
    private final BoardSlotRegistry slots;
    private final MinigameManager minigames;
    private final SlimeWorldService slime;
    private final DicePresenter dicePresenter;
    private final DiceHatService diceHats;
    private final PathHopMover pathHopMover;
    private final PacketBarrierService packetBarriers;
    private final ResourcePackService resourcePacks;
    private final HologramService holograms;
    private final PartyTransitionService transitions;
    private final BotService bots;
    private final Map<UUID, BoardTurnController> controllers = new ConcurrentHashMap<>();
    private LobbyParkourService lobbyParkour;
    private LobbyMatchmaker lobbyMatchmaker;
    private Runnable tabListRefresh = () -> { };


    public PartyManager(
            JavaPlugin plugin,
            PluginConfig config,
            MessageService messages,
            InstanceStore store,
            PlayerSessionService sessions,
            BoardSlotRegistry slots,
            MinigameManager minigames,
            SlimeWorldService slime,
            SeamlessWorldChangeService seamless,
            DicePresenter dicePresenter,
            DiceHatService diceHats,
            PathHopMover pathHopMover,
            PacketBarrierService packetBarriers,
            ResourcePackService resourcePacks,
            HologramService holograms,
            BotService bots
    ) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.store = store;
        this.sessions = sessions;
        this.slots = slots;
        this.minigames = minigames;
        this.slime = slime;
        this.dicePresenter = dicePresenter;
        this.diceHats = diceHats;
        this.pathHopMover = pathHopMover;
        this.packetBarriers = packetBarriers;
        this.resourcePacks = resourcePacks;
        this.holograms = holograms;
        this.bots = bots;
        this.transitions = new PartyTransitionService(seamless);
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

    public void setTabListRefresh(Runnable tabListRefresh) {
        this.tabListRefresh = tabListRefresh == null ? () -> { } : tabListRefresh;
    }

    public Optional<PartyInstance> instanceOf(UUID playerId) {
        return sessions.instanceOf(playerId).flatMap(store::get);
    }

    public boolean consumeTransitionPermit(Player player, Location destination) {
        return transitions.consumeIfAllowed(player, destination);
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
            } else {
                startInstance(instance);
            }
        }

        return Optional.empty();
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
        packetBarriers.clear(playerId);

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
            return Optional.empty();
        }

        if (instance.playerCount() < 2) {
            endInternal(instance);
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
                instance.failStart(token);
                slots.release(instance.id(), templateSlot.id());
                instance.setSlot(null);
                instance.cancelPendingTasks();
                return;
            }

            BoardSlot runtime = templateSlot.forWorld(boardWorldOpt.get());
            instance.setSlot(runtime);
            beginPlaying(instance, token);
            slime.keepInViewLoaded(runtime.world(), runtime.path().points());
        });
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
                Title title = Title.title(
                        messages.get("party.countdown-title", "seconds", Integer.toString(left)),
                        messages.get("party.countdown-subtitle", "seconds", Integer.toString(left)),
                        times
                );
                for (PartyPlayer pp : instance.players()) {
                    Player p = plugin.getServer().getPlayer(pp.uuid());
                    if (p != null && p.isOnline()) {
                        p.showTitle(title);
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

    public void shutdown() {
        for (UUID id : new ArrayList<>(store.all().stream().map(PartyInstance::id).toList())) {
            store.get(id).ifPresent(instance -> cleanup(instance, false));
        }
        controllers.clear();
        dicePresenter.cancelAll();
        diceHats.clearAll();
        pathHopMover.cancelAll();
        sessions.clearAll();
        slots.releaseAll();
        packetBarriers.clearAll();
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
                PlayerStateSnapshot.preparePhase(p);
                online.add(p);
                p.showTitle(startTitle);
            }
        }
        transitions.transitionSeamlessly(online, boardArea, player -> {
            if (instance.state() == PartyState.PLAYING && instance.activePlayArea() == boardArea
                    && !bots.isBot(player)) {
                packetBarriers.show(player, slot);
            }
        });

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
                minigames,
                new Dice(instance.settings().diceMin(), instance.settings().diceMax()),
                dicePresenter,
                diceHats,
                pathHopMover,
                config.economy(),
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
                arena -> enterArena(instance, arena),
                () -> exitArena(instance)
        ));
        controllers.put(instance.id(), controller);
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

    private void endInternal(PartyInstance instance) {
        boolean requeuePlayers = instance.state() == PartyState.PLAYING;
        List<UUID> playerIds = requeuePlayers
                ? onlinePlayers(instance).stream().map(Player::getUniqueId).toList()
                : List.of();
        if (!instance.beginEnding()) return;
        instance.cancelPendingTasks();
        slime.cancelLoads(instance.id());
        BoardTurnController controller = controllers.remove(instance.id());
        if (controller != null) {
            controller.stop();
        }
        announcePodium(instance);
        cleanup(instance);

        if (!playerIds.isEmpty() && lobbyMatchmaker != null) {
            plugin.getServer().getScheduler().runTask(plugin, () -> lobbyMatchmaker.requeue(playerIds));
        }
    }

    private void announcePodium(PartyInstance instance) {
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        ranked.sort(Comparator
                .comparingInt(PartyPlayer::boardIndex).reversed()
                .thenComparing(Comparator.comparingInt(PartyPlayer::coins).reversed()));
        instance.broadcast(messages.get("party.results-header"));
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer pp = ranked.get(i);
            instance.broadcast(messages.get(
                    "party.results-line",
                    "place", Integer.toString(i + 1),
                    "player", pp.name(),
                    "space", Integer.toString(pp.boardIndex()),
                    "coins", Integer.toString(pp.coins())
            ));
        }
    }

    public void cleanup(PartyInstance instance) {
        cleanup(instance, true);
    }

    private void cleanup(PartyInstance instance, boolean animateBoardTransitions) {
        if (!instance.beginCleanup()) return;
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
            packetBarriers.clear(pp.uuid());
            transitions.clear(pp.uuid());
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player != null && player.isOnline() && !bots.isBot(player)) {
                if (lobbyParkour != null) {
                    lobbyParkour.stopSilently(player);
                }
                PrepItems.strip(plugin, player);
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

    private void enterArena(PartyInstance instance, MinigameArena arena) {
        if (instance.state() != PartyState.PLAYING) return;
        instance.setActivePlayArea(arena.playArea());
        // The client drops the whole board world here, so its fake barriers need no restoring
        transitions.transition(onlinePlayers(instance), arena.playArea());
    }

    private void exitArena(PartyInstance instance) {
        PartyPlayArea board = instance.boardPlayArea();
        if (board == null || instance.state() != PartyState.PLAYING) return;
        instance.setActivePlayArea(board);
        for (Player player : onlinePlayers(instance)) {
            Location destination = board.spawn();
            PartyPlayer partyPlayer = instance.player(player.getUniqueId()).orElse(null);
            BoardSlot slot = instance.slot();
            if (partyPlayer != null && slot != null && !slot.path().isEmpty()) {
                destination = slot.path().get(partyPlayer.boardIndex());
            }
            // Path setup stores the administrator's pitch; board returns should stay level.
            destination.setPitch(0f);
            transitions.teleport(player, destination, arrived -> {
                if (instance.state() != PartyState.PLAYING || instance.activePlayArea() != board) {
                    return;
                }
                BoardSlot currentSlot = instance.slot();
                if (currentSlot != null && !bots.isBot(arrived)) {
                    packetBarriers.show(arrived, currentSlot);
                }
            });
        }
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
