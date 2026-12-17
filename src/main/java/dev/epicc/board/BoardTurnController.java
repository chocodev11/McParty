package dev.epicc.board;

import dev.epicc.board.dice.DiceHatService;
import dev.epicc.board.dice.DicePresenter;
import dev.epicc.board.dice.DiceSkin;
import dev.epicc.board.dice.DieSpec;
import dev.epicc.board.economy.BoardEconomy;
import dev.epicc.board.economy.BountyBoard;
import dev.epicc.board.economy.EconomySettings;
import dev.epicc.board.economy.PrepItems;
import dev.epicc.board.economy.PrepPhase;
import dev.epicc.board.economy.ShopItem;
import dev.epicc.board.economy.ShopMenu;
import dev.epicc.board.economy.TargetMenu;
import dev.epicc.board.recap.RecapScene;
import dev.epicc.board.spotlight.SpotlightDirector;
import dev.epicc.board.spotlight.SpotlightMode;
import dev.epicc.board.spotlight.SpotlightSettings;
import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.minigame.MinigameResult;
import dev.epicc.minigame.MinigameRunner;
import dev.epicc.minigame.ArenaTransitions;
import dev.epicc.party.PartyInstance;
import dev.epicc.party.PartyPlayer;
import dev.epicc.party.PartyState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Board round loop: optional prep phase (shop, items) → everyone rolls at once (private dice) →
 * when all settled, hop (concurrent or sequential) → space effects → minigame → coins and bonus dice.
 * Dice hats appear on settle and are cleared before the minigame starts. A forward move that passes
 * the Star space buys a Star when the player can pay; reaching the finish adds bonus stars.
 * The spotlight resolves landings one at a time and films them; the finale (last rounds of a capped
 * match) multiplies space coins, puts a bounty on the leader and can film every hop. Once everyone has hopped,
 * the round recap replays the moves on a pixel map before the minigame is revealed.
 */
public final class BoardTurnController {

    private static final long MINIGAME_REVEAL_DELAY_TICKS = 25L;
    private static final Title.Times SPACE_TITLE_TIMES =
            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1400), Duration.ofMillis(300));
    // Coin gains count up in COIN_COUNT_FRAMES steps, one every COIN_COUNT_PERIOD ticks
    private static final int COIN_COUNT_FRAMES = 8;
    private static final long COIN_COUNT_PERIOD = 2L;
    private static final Title.Times COIN_FRAME_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(500), Duration.ZERO);
    private static final Title.Times COIN_LANDED_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1400), Duration.ofMillis(300));
    private static final Title.Times RETURN_RANK_TIMES =
            Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(300));
    private static final Title.Times FINALE_TITLE_TIMES =
            Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(3000), Duration.ofMillis(700));

    private record Landing(PartyPlayer player, int from, int to) {
    }

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final MinigameRunner minigameRunner;
    private final Dice dice;
    private final DicePresenter dicePresenter;
    private final DiceHatService diceHats;
    private final PathHopMover pathHopMover;
    private final EconomySettings economySettings;
    private final BoardSpaceSettings spaceSettings;
    private final StarSettings starSettings;
    private final SpotlightSettings spotlightSettings;
    private final FinaleSettings finaleSettings;
    private final SpotlightDirector spotlight;
    private final boolean concurrentHops;
    private final boolean recapEnabled;
    private final BotService bots;
    private final BoardEconomy economy;
    private final BoardSpaceDecorator spaceDecorator;

    private PartyInstance instance;
    private BoardSpaceLayout spaceLayout = BoardSpaceLayout.allNormal(0);
    private BoardStar star = new BoardStar();
    /** Players already paid their finish stars. */
    private final Set<UUID> finishers = new HashSet<>();
    /** Space cues go to the whole party while a spotlight beat resolves a landing. */
    private boolean spotlit;
    private boolean finaleOpened;
    private boolean waitingForRoll;
    private boolean inMinigame;
    private boolean moving;
    private BukkitTask minigameRevealDelayTask;
    private PrepPhase prep;
    private Runnable hudRefresh = () -> { };
    private Runnable boardHotbarRefresh = () -> { };
    private Consumer<Boolean> sidebar = shown -> { };
    private RecapScene recap;
    /** Space each player stood on when this round's hops began, where the recap starts them. */
    private final Map<UUID, Integer> roundStart = new HashMap<>();

    private java.util.function.Consumer<MinigameResult> onRoundEnd;
    private ArenaTransitions arenaTransitions;

    /** Players still expected to finish their roll this round. */
    private final Map<UUID, PartyPlayer> pendingRollers = new LinkedHashMap<>();
    /** Dice each roller is rolling this round, in display order. */
    private final Map<UUID, List<DieSpec>> rollDice = new LinkedHashMap<>();
    /** Settled total per player this round (before hops). */
    private final Map<UUID, Integer> settledRolls = new LinkedHashMap<>();
    private List<UUID> moveQueue = List.of();
    private int moveIndex;

    public BoardTurnController(
            JavaPlugin plugin,
            MessageService messages,
            MinigameManager minigameManager,
            Dice dice,
            DicePresenter dicePresenter,
            DiceHatService diceHats,
            PathHopMover pathHopMover,
            EconomySettings economySettings,
            BoardSpaceSettings spaceSettings,
            StarSettings starSettings,
            SpotlightSettings spotlightSettings,
            FinaleSettings finaleSettings,
            boolean concurrentHops,
            boolean recapEnabled,
            BotService bots
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.minigameRunner = minigameManager.createRunner();
        this.dice = dice;
        this.dicePresenter = dicePresenter;
        this.diceHats = diceHats;
        this.pathHopMover = pathHopMover;
        this.economySettings = economySettings;
        this.spaceSettings = spaceSettings == null ? BoardSpaceSettings.disabled() : spaceSettings;
        this.starSettings = starSettings;
        this.spotlightSettings = spotlightSettings;
        this.finaleSettings = finaleSettings;
        this.spotlight = new SpotlightDirector(plugin, bots, pathHopMover, spotlightSettings.camera());
        this.concurrentHops = concurrentHops;
        this.recapEnabled = recapEnabled;
        this.bots = bots;
        this.economy = new BoardEconomy(economySettings);
        this.spaceDecorator = new BoardSpaceDecorator(plugin);
    }

    public void setHudRefresh(Runnable hudRefresh) {
        this.hudRefresh = hudRefresh == null ? () -> { } : hudRefresh;
    }

    public void setBoardHotbarRefresh(Runnable boardHotbarRefresh) {
        this.boardHotbarRefresh = boardHotbarRefresh == null ? () -> { } : boardHotbarRefresh;
    }

    /** Hides ({@code false}) or shows the party's board sidebar, which the round recap would cover. */
    public void setSidebar(Consumer<Boolean> sidebar) {
        this.sidebar = sidebar == null ? shown -> { } : sidebar;
    }

    public BoardEconomy economy() {
        return economy;
    }

    public void attach(PartyInstance instance, java.util.function.Consumer<MinigameResult> onRoundEnd,
                       ArenaTransitions arenaTransitions) {
        cancelMinigameRevealDelay();
        stopPrep();
        spotlight.wrap();
        cancelRecap();
        spaceDecorator.clear();
        this.instance = instance;
        this.onRoundEnd = onRoundEnd;
        this.arenaTransitions = arenaTransitions;
        this.waitingForRoll = false;
        this.inMinigame = false;
        this.moving = false;
        this.pendingRollers.clear();
        this.rollDice.clear();
        this.settledRolls.clear();
        this.moveQueue = List.of();
        this.moveIndex = 0;
        this.star = new BoardStar();
        this.finishers.clear();
        this.finaleOpened = false;
        if (instance != null && instance.slot() != null) {
            long seed = instance.id().getLeastSignificantBits() ^ instance.slot().id().hashCode();
            this.spaceLayout = BoardSpaceLayout.generate(instance.slot().path().size(), seed, spaceSettings.enabled());
            spaceDecorator.decorate(instance.slot(), this.spaceLayout, spaceSettings.paintPads());
            if (starSettings.enabled()) {
                moveStar();
            }
        } else {
            this.spaceLayout = BoardSpaceLayout.allNormal(0);
        }
    }

    public void startTurns() {
        if (instance == null) {
            return;
        }
        beginRound();
    }

    public boolean isWaitingForRoll(UUID playerId) {
        if (!waitingForRoll || inMinigame || instance == null) {
            return false;
        }
        return pendingRollers.containsKey(playerId) && dicePresenter.isRolling(playerId);
    }

    /** Force-settle visual dice (/party roll) or no-op if not rolling. */
    public boolean roll(Player player) {
        if (!isWaitingForRoll(player.getUniqueId())) {
            return false;
        }
        return dicePresenter.trySettle(player);
    }

    /** Prep hotbar item used; stale items outside the prep phase are removed. */
    public Optional<Component> prepAction(Player player, String action) {
        if (prep == null) {
            PrepItems.strip(plugin, player);
            return Optional.of(messages.get("shop.closed"));
        }
        return prep.hotbarAction(player, action);
    }

    public void shopClick(Player player, ShopMenu menu, int slot) {
        if (prep != null) {
            prep.menuClick(player, menu, slot);
        }
    }

    public void targetClick(Player player, TargetMenu menu, int slot) {
        if (prep != null) {
            prep.targetClick(player, menu, slot);
        }
    }

    public void onPlayerLeft(Player player) {
        spotlight.release(player);
        if (recap != null) {
            recap.release(player);
        }
        if (prep != null) {
            prep.leave(player);
        }
        economy.remove(player.getUniqueId());
    }

    public void stop() {
        stopPrep();
        spotlight.wrap();
        cancelRecap();
        spaceDecorator.clear();
        for (UUID id : new ArrayList<>(pendingRollers.keySet())) {
            dicePresenter.cancel(id);
        }
        pendingRollers.clear();
        rollDice.clear();
        settledRolls.clear();
        if (instance != null) {
            for (PartyPlayer pp : instance.players()) {
                pathHopMover.cancel(pp.uuid());
                diceHats.clear(pp.uuid());
            }
        }
        minigameRunner.cancel();
        cancelMinigameRevealDelay();
        waitingForRoll = false;
        inMinigame = false;
        moving = false;
        instance = null;
        onRoundEnd = null;
    }

    public void beginRound() {
        if (instance == null || instance.state() != PartyState.PLAYING) {
            return;
        }
        stopPrep();
        pendingRollers.clear();
        rollDice.clear();
        settledRolls.clear();
        moveQueue = List.of();
        moveIndex = 0;

        List<Player> online = onlinePlayers();
        if (online.isEmpty()) {
            instance.requestEnd("No online players");
            return;
        }

        int round = instance.round();
        if (!finaleOpened && finaleSettings.opens(round, instance.settings().maxRounds())) {
            finaleOpened = true;
            openFinale(online);
        }
        boolean anyoneCanAct = false;
        for (Player player : online) {
            PartyPlayer partyPlayer = instance.player(player.getUniqueId()).orElse(null);
            if (partyPlayer != null && economy.canAct(partyPlayer, round)) {
                anyoneCanAct = true;
                break;
            }
        }
        if (!anyoneCanAct) {
            boardHotbarRefresh.run();
            startRoll();
            return;
        }
        PrepPhase phase = new PrepPhase(plugin, messages, instance, economy, pathHopMover, round,
                economySettings.prepSeconds(), this::onPrepFinished);
        prep = phase;
        phase.start(online);
        // Bots do not shop
        for (Player player : online) {
            if (bots.isBot(player)) {
                phase.hotbarAction(player, PrepItems.READY);
            }
        }
    }

    private void onPrepFinished() {
        prep = null;
        boardHotbarRefresh.run();
        if (instance != null && instance.state() == PartyState.PLAYING) {
            startRoll();
        }
    }

    private void startRoll() {
        List<Player> online = onlinePlayers();
        if (online.isEmpty()) {
            instance.requestEnd("No online players");
            return;
        }

        waitingForRoll = true;
        instance.broadcast(messages.get("board.roll-all"));

        // Register every roller before starting any: an instant settle must not see an empty queue
        for (Player player : online) {
            UUID id = player.getUniqueId();
            instance.player(id).ifPresent(pp -> {
                pendingRollers.put(id, pp);
                rollDice.put(id, economy.takeRollDice(id, dice));
            });
        }
        for (UUID id : new ArrayList<>(pendingRollers.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            List<DieSpec> specs = rollDice.get(id);
            boolean started = player != null && player.isOnline() && dicePresenter.start(player, specs, faces -> {
                if (instance == null || instance.state() != PartyState.PLAYING) {
                    return;
                }
                onPlayerSettled(id, faces);
            });
            if (!started) {
                // Already had a session or passenger failed — apply instant roll
                onPlayerSettled(id, DieSpec.rollAll(specs));
            } else if (bots.isBot(id)) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> dicePresenter.trySettle(player),
                        ThreadLocalRandom.current().nextInt(20, 61));
            }
        }
    }

    private void onPlayerSettled(UUID playerId, List<Integer> faces) {
        PartyPlayer partyPlayer = pendingRollers.remove(playerId);
        if (partyPlayer == null) {
            // Duplicate settle callback
            return;
        }
        List<DieSpec> specs = rollDice.getOrDefault(playerId, List.of());
        int total = DieSpec.total(faces);
        settledRolls.put(playerId, total);

        if (instance != null) {
            if (faces.size() == 1) {
                instance.broadcast(messages.get(
                        "board.rolled-face",
                        "player", partyPlayer.name(),
                        "roll", Integer.toString(total)
                ));
            } else {
                instance.broadcast(messages.get(
                        "board.rolled-total",
                        MessageService.ph("player", partyPlayer.name()),
                        MessageService.ph("dice", diceText(specs, faces, false)),
                        MessageService.ph("total", total)
                ));
            }
        }

        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null && player.isOnline()) {
            player.sendActionBar(messages.panel(Component.textOfChildren(
                    diceText(specs, faces, true),
                    Component.space(),
                    messages.get("board.rolled-actionbar", "roll", Integer.toString(total))
            )));
        }

        // Wait until everyone who started a roll has finished (presenter already held 1s)
        if (!pendingRollers.isEmpty()) {
            return;
        }

        waitingForRoll = false;
        beginMoves();
    }

    /**
     * Faces as glyphs (action bar) or "3 + 5" coloured numbers (chat, where the 14px glyphs would
     * overlap neighbouring lines). Faces without a glyph fall back to the coloured number.
     */
    private Component diceText(List<DieSpec> specs, List<Integer> faces, boolean glyphs) {
        List<Component> parts = new ArrayList<>(faces.size());
        for (int i = 0; i < faces.size(); i++) {
            DiceSkin skin = i < specs.size() ? specs.get(i).skin() : DiceSkin.STANDARD;
            int face = faces.get(i);
            Optional<String> glyph = glyphs ? skin.assetId(face).filter(messages::hasImage) : Optional.empty();
            parts.add(glyph.map(messages::image).orElseGet(() -> Component.text(face, skin.color())));
        }
        return Component.join(JoinConfiguration.separator(glyphs ? Component.space() : Component.text(" + ")), parts);
    }

    private void beginMoves() {
        if (instance == null || instance.state() != PartyState.PLAYING || instance.slot() == null) {
            return;
        }

        // Hop in party order for anyone who settled
        List<UUID> order = new ArrayList<>();
        for (PartyPlayer pp : instance.players()) {
            if (settledRolls.containsKey(pp.uuid())) {
                order.add(pp.uuid());
            }
        }
        if (order.isEmpty()) {
            scheduleMinigameThenContinue();
            return;
        }

        roundStart.clear();
        for (PartyPlayer pp : instance.players()) {
            roundStart.put(pp.uuid(), pp.boardIndex());
        }
        moveQueue = order;
        moveIndex = 0;
        SpotlightMode mode = spotlightMode();
        if (concurrentHops && mode != SpotlightMode.ALL) {
            hopAllConcurrent(order, mode == SpotlightMode.EVENTS);
        } else {
            hopNext();
        }
    }

    /**
     * Everyone hops at once. With {@code spotlightEvents} the landings wait until all have landed, then
     * resolve one at a time in party order, the notable ones under the spotlight.
     */
    private void hopAllConcurrent(List<UUID> order, boolean spotlightEvents) {
        int lastPathIndex = lastPathIndex();
        List<UUID> hopping = new ArrayList<>();
        for (UUID id : order) {
            Integer roll = settledRolls.get(id);
            PartyPlayer partyPlayer = instance.player(id).orElse(null);
            Player player = plugin.getServer().getPlayer(id);
            if (roll == null || partyPlayer == null || player == null || !player.isOnline()) {
                continue;
            }
            int from = partyPlayer.boardIndex();
            int next = nextIndex(from, roll, lastPathIndex);
            if (next == from) {
                instance.broadcast(messages.get(
                        "board.rolled-stay",
                        "player", partyPlayer.name(),
                        "space", Integer.toString(from)
                ));
                continue;
            }
            hopping.add(id);
        }

        if (hopping.isEmpty()) {
            scheduleMinigameThenContinue();
            return;
        }

        moving = true;
        AtomicInteger remaining = new AtomicInteger(hopping.size());
        AtomicBoolean finishTriggered = new AtomicBoolean(false);
        List<Landing> landings = new ArrayList<>();
        Runnable allLanded = () -> {
            if (!spotlightEvents) {
                finishConcurrentMoves(finishTriggered.get());
                return;
            }
            landings.sort(Comparator.comparingInt(landing -> order.indexOf(landing.player().uuid())));
            resolveLandings(landings, 0, false);
        };
        for (UUID id : hopping) {
            Integer roll = settledRolls.get(id);
            PartyPlayer partyPlayer = instance.player(id).orElse(null);
            Player player = plugin.getServer().getPlayer(id);
            if (roll == null || partyPlayer == null || player == null || !player.isOnline()) {
                if (remaining.decrementAndGet() == 0) {
                    allLanded.run();
                }
                continue;
            }
            int from = partyPlayer.boardIndex();
            int next = nextIndex(from, roll, lastPathIndex);
            partyPlayer.setBoardIndex(next);
            Location dest = instance.slot().path().get(next);
            instance.broadcast(messages.get(
                    next > from ? "board.rolled" : "board.rolled-back",
                    "player", partyPlayer.name(),
                    "roll", Integer.toString(Math.abs(next - from)),
                    "space", Integer.toString(next)
            ));
            Landing landing = new Landing(partyPlayer, from, next);
            if (!spotlightEvents) {
                passStar(partyPlayer, player, from, next);
            }
            pathHopMover.hop(player, dest, () -> {
                if (spotlightEvents) {
                    landings.add(landing);
                } else if (land(landing, false)) {
                    finishTriggered.set(true);
                }
                if (remaining.decrementAndGet() == 0) {
                    allLanded.run();
                }
            });
        }
    }

    private void resolveLandings(List<Landing> landings, int index, boolean reachedFinish) {
        if (instance == null || instance.state() != PartyState.PLAYING) {
            moving = false;
            spotlight.wrap();
            return;
        }
        if (index >= landings.size()) {
            spotlight.wrap();
            finishConcurrentMoves(reachedFinish);
            return;
        }
        resolveLanding(landings.get(index), SpotlightMode.EVENTS, true,
                finished -> resolveLandings(landings, index + 1, reachedFinish || finished));
    }

    private void finishConcurrentMoves(boolean reachedFinish) {
        moving = false;
        if (instance == null || instance.state() != PartyState.PLAYING) {
            return;
        }
        if (reachedFinish) {
            instance.requestEnd("Reached last slot");
            return;
        }
        recapThenMinigame();
    }

    private void hopNext() {
        if (instance == null || instance.state() != PartyState.PLAYING || instance.slot() == null) {
            moving = false;
            spotlight.wrap();
            return;
        }
        if (moveIndex >= moveQueue.size()) {
            moving = false;
            spotlight.wrap();
            recapThenMinigame();
            return;
        }

        UUID id = moveQueue.get(moveIndex);
        Integer roll = settledRolls.get(id);
        PartyPlayer partyPlayer = instance.player(id).orElse(null);
        Player player = plugin.getServer().getPlayer(id);

        if (roll == null || partyPlayer == null || player == null || !player.isOnline()) {
            moveIndex++;
            hopNext();
            return;
        }

        int from = partyPlayer.boardIndex();
        int next = nextIndex(from, roll, lastPathIndex());
        if (next == from) {
            instance.broadcast(messages.get(
                    "board.rolled-stay",
                    "player", partyPlayer.name(),
                    "space", Integer.toString(from)
            ));
            moveIndex++;
            hopNext();
            return;
        }
        partyPlayer.setBoardIndex(next);
        Location dest = instance.slot().path().get(next);

        instance.broadcast(messages.get(
                next > from ? "board.rolled" : "board.rolled-back",
                "player", partyPlayer.name(),
                "roll", Integer.toString(Math.abs(next - from)),
                "space", Integer.toString(next)
        ));
        SpotlightMode mode = spotlightMode();
        // Under the spotlight the Star is bought when the landing resolves, on camera
        boolean deferStar = mode != SpotlightMode.OFF;
        if (!deferStar) {
            passStar(partyPlayer, player, from, next);
        }
        Landing landing = new Landing(partyPlayer, from, next);

        moving = true;
        if (mode == SpotlightMode.ALL) {
            spotlight.followHop(onlinePlayers(), player, player.getLocation(), dest);
        }
        pathHopMover.hop(player, dest, () -> {
            moveIndex++;
            resolveLanding(landing, mode, deferStar, finished -> {
                if (finished) {
                    spotlight.wrap();
                    instance.requestEnd("Reached last slot");
                    return;
                }
                hopNext();
            });
        });
    }

    /**
     * Resolves one landing, inside a spotlight beat when {@code mode} films it, then tells {@code then}
     * whether it reached the finish. {@code EVENTS} films only notable landings, {@code ALL} every one.
     */
    private void resolveLanding(Landing landing, SpotlightMode mode, boolean passStar, Consumer<Boolean> then) {
        // A hop released after the match stopped still calls back
        if (instance == null || instance.state() != PartyState.PLAYING) {
            then.accept(false);
            return;
        }
        Player actor = plugin.getServer().getPlayer(landing.player().uuid());
        boolean notable = notable(landing, passStar);
        if (actor == null || !actor.isOnline() || mode == SpotlightMode.OFF
                || mode == SpotlightMode.EVENTS && !notable) {
            then.accept(land(landing, passStar));
            return;
        }
        AtomicBoolean finished = new AtomicBoolean();
        int ticks = notable ? spotlightSettings.beatTicks() : spotlightSettings.quickTicks();
        spotlight.beat(onlinePlayers(), actor, ticks, () -> {
            spotlit = true;
            try {
                finished.set(land(landing, passStar));
            } finally {
                spotlit = false;
            }
        }, () -> then.accept(finished.get()));
    }

    /** A special space, a Star the player can pay for, the finish or a move back. */
    private boolean notable(Landing landing, boolean passStar) {
        PartyPlayer actor = landing.player();
        int at = actor.boardIndex();
        if (at < landing.from() || at >= lastPathIndex()) {
            return true;
        }
        BoardSpaceType type = spaceLayout.typeAt(at);
        if (spaceSettings.enabled()
                && (type == BoardSpaceType.LUCKY || type == BoardSpaceType.EVENT || type == BoardSpaceType.TRAP)) {
            return true;
        }
        return passStar && starSettings.enabled() && star.passedBy(landing.from(), landing.to())
                && actor.coins() >= starSettings.price();
    }

    /** Star purchase, space effect and finish bonus of one landing; true when it reached the finish. */
    private boolean land(Landing landing, boolean passStar) {
        PartyPlayer actor = landing.player();
        if (instance == null || instance.state() != PartyState.PLAYING || instance.player(actor.uuid()).isEmpty()) {
            return false;
        }
        int lastPathIndex = lastPathIndex();
        if (passStar) {
            passStar(actor, plugin.getServer().getPlayer(actor.uuid()), landing.from(), landing.to());
        }
        if (actor.boardIndex() < lastPathIndex) {
            applyLandingSpaceEffect(actor, actor.boardIndex(), lastPathIndex);
        }
        boolean finished = actor.boardIndex() >= lastPathIndex;
        if (finished) {
            reachFinish(actor);
        }
        hudRefresh.run();
        return finished;
    }

    private int lastPathIndex() {
        return Math.max(0, instance.slot().path().size() - 1);
    }

    private SpotlightMode spotlightMode() {
        return finale() && finaleSettings.spotlightAll() ? SpotlightMode.ALL : spotlightSettings.mode();
    }

    /** Whether this round is one of the finale rounds of a match with a round limit. */
    private boolean finale() {
        return finaleSettings.active(instance.round(), instance.settings().maxRounds());
    }

    /** Announces the finale and hands the last player a free item. */
    private void openFinale(List<Player> online) {
        int rounds = Math.min(finaleSettings.rounds(), instance.settings().maxRounds() - instance.round());
        Title title = Title.title(messages.get("board.finale-title"),
                messages.get("board.finale-subtitle", "rounds", Integer.toString(rounds)), FINALE_TITLE_TIMES);
        for (Player player : online) {
            if (!bots.isBot(player)) {
                player.showTitle(title);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.0f);
            }
        }
        instance.broadcast(messages.get("board.finale-start",
                "rounds", Integer.toString(rounds),
                "multiplier", Integer.toString(Math.max(1, finaleSettings.spaceMultiplier()))));
        if (!finaleSettings.catchUpItem() || instance.players().size() < 2) {
            return;
        }
        PartyPlayer last = instance.players().stream().max(PartyPlayer.STANDING).orElseThrow();
        ShopItem[] pool = ShopItem.values();
        ShopItem gift = pool[ThreadLocalRandom.current().nextInt(pool.length)];
        economy.grantItem(last.uuid(), gift, instance.round());
        instance.broadcast(messages.get("board.finale-catch-up",
                MessageService.ph("player", last.name()),
                MessageService.ph("item", messages.get("shop.names." + gift.id()))));
    }

    private void applyLandingSpaceEffect(PartyPlayer actor, int spaceIndex, int lastPathIndex) {
        if (!spaceSettings.enabled() || instance == null || instance.slot() == null) {
            return;
        }
        BoardSpaceType type = spaceLayout.typeAt(spaceIndex);
        if (type == BoardSpaceType.NORMAL || type == BoardSpaceType.START || type == BoardSpaceType.FINISH) {
            return;
        }
        Player player = plugin.getServer().getPlayer(actor.uuid());
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int multiplier = finaleSettings.multiplier(instance.round(), instance.settings().maxRounds());
        switch (type) {
            case COIN -> {
                int gain = rng.nextInt(spaceSettings.coinMin(), spaceSettings.coinMax() + 1) * multiplier;
                actor.addCoins(gain);
                instance.broadcast(messages.get("board.space-coin-hit",
                        "player", actor.name(), "coins", Integer.toString(gain)));
                cueCoins(player, gain);
            }
            case LUCKY -> applyLuckyEffect(actor, player, lastPathIndex, rng, multiplier);
            case EVENT -> applyEventEffect(actor, player, lastPathIndex, rng, multiplier);
            case TRAP -> applyTrapEffect(actor, player, rng, multiplier);
            default -> { }
        }
    }

    private void applyLuckyEffect(PartyPlayer actor, Player player, int lastPathIndex, ThreadLocalRandom rng,
                                  int multiplier) {
        int roll = rng.nextInt(3);
        if (roll == 0) {
            ShopItem[] pool = ShopItem.values();
            ShopItem gift = pool[rng.nextInt(pool.length)];
            economy.grantItem(actor.uuid(), gift, instance.round());
            Component itemName = messages.get("shop.names." + gift.id());
            instance.broadcast(messages.get("board.space-lucky-item",
                    MessageService.ph("player", actor.name()), MessageService.ph("item", itemName)));
            cueSpace(player, Sound.ENTITY_PLAYER_LEVELUP, 1.4f, Particle.FIREWORK,
                    "board.space-title-lucky", MessageService.ph("item", itemName));
        } else if (roll == 1) {
            int bonus = (spaceSettings.coinMax() + 2) * multiplier;
            actor.addCoins(bonus);
            instance.broadcast(messages.get("board.space-lucky-coins",
                    "player", actor.name(), "coins", Integer.toString(bonus)));
            cueCoins(player, bonus);
        } else {
            int step = rng.nextInt(1, 3);
            int from = actor.boardIndex();
            int next = nextIndex(from, step, lastPathIndex);
            actor.setBoardIndex(next);
            teleportPad(player, next);
            instance.broadcast(messages.get("board.space-lucky-boost",
                    "player", actor.name(), "steps", Integer.toString(step), "space", Integer.toString(next)));
            cueSpace(player, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.2f, Particle.END_ROD,
                    "board.space-title-boost", MessageService.ph("steps", step));
            passStar(actor, player, from, next);
        }
    }

    private void applyEventEffect(PartyPlayer actor, Player player, int lastPathIndex, ThreadLocalRandom rng,
                                  int multiplier) {
        int pick = rng.nextInt(4);
        switch (pick) {
            case 0 -> {
                // Coin Rain: everyone gets +5, actor gets +10
                int rain = 5 * multiplier;
                for (PartyPlayer member : instance.players()) {
                    member.addCoins(member.uuid().equals(actor.uuid()) ? rain * 2 : rain);
                }
                instance.broadcast(messages.get("board.space-event-rain",
                        "player", actor.name(), "coins", Integer.toString(rain)));
                cueAll(Sound.ENTITY_PLAYER_LEVELUP, 1.3f, "board.space-title-rain");
            }
            case 1 -> {
                // Position swap with a random opponent at another space
                List<PartyPlayer> others = instance.players().stream()
                        .filter(p -> !p.uuid().equals(actor.uuid()) && p.boardIndex() != actor.boardIndex())
                        .toList();
                if (others.isEmpty()) {
                    int coins = 8 * multiplier;
                    actor.addCoins(coins);
                    instance.broadcast(messages.get("board.space-coin-hit",
                            "player", actor.name(), "coins", Integer.toString(coins)));
                    cueCoins(player, coins);
                    return;
                }
                PartyPlayer target = others.get(rng.nextInt(others.size()));
                int actorSpace = actor.boardIndex();
                int targetSpace = target.boardIndex();
                actor.setBoardIndex(targetSpace);
                target.setBoardIndex(actorSpace);
                teleportPad(player, targetSpace);
                teleportPad(plugin.getServer().getPlayer(target.uuid()), actorSpace);
                instance.broadcast(messages.get("board.space-event-swap",
                        "player", actor.name(), "target", target.name()));
                cueAll(Sound.ENTITY_ENDERMAN_TELEPORT, 1.1f, "board.space-title-swap",
                        MessageService.ph("head", Component.object(ObjectContents.playerHead(actor.uuid()))
                                .color(NamedTextColor.WHITE)),
                        MessageService.ph("target_head", Component.object(ObjectContents.playerHead(target.uuid()))
                                .color(NamedTextColor.WHITE)));
            }
            case 2 -> {
                // Coin Heist from richest opponent
                PartyPlayer richest = instance.players().stream()
                        .filter(p -> !p.uuid().equals(actor.uuid()) && p.coins() > 0)
                        .max(Comparator.comparingInt(PartyPlayer::coins))
                        .orElse(null);
                if (richest == null) {
                    actor.addCoins(6 * multiplier);
                    instance.broadcast(messages.get("board.space-coin-hit",
                            "player", actor.name(), "coins", Integer.toString(6 * multiplier)));
                    return;
                }
                int stolen = Math.min(8 * multiplier, richest.coins());
                richest.spendCoins(stolen);
                actor.addCoins(stolen);
                actor.addCoinsStolen(stolen);
                richest.addMisfortune();
                instance.broadcast(messages.get("board.space-event-heist",
                        "player", actor.name(), "target", richest.name(), "coins", Integer.toString(stolen)));
                cueAll(Sound.ENTITY_PILLAGER_CELEBRATE, 1.2f, "board.space-title-heist");
            }
            default -> {
                // Gust: other players pushed back 1 space
                for (PartyPlayer member : instance.players()) {
                    if (member.uuid().equals(actor.uuid())) {
                        continue;
                    }
                    int next = nextIndex(member.boardIndex(), -1, lastPathIndex);
                    if (next != member.boardIndex()) {
                        member.addMisfortune();
                    }
                    member.setBoardIndex(next);
                    teleportPad(plugin.getServer().getPlayer(member.uuid()), next);
                }
                instance.broadcast(messages.get("board.space-event-gust", "player", actor.name()));
                cueAll(Sound.ENTITY_BREEZE_WIND_BURST, 0.9f, "board.space-title-gust");
            }
        }
    }

    private void applyTrapEffect(PartyPlayer actor, Player player, ThreadLocalRandom rng, int multiplier) {
        actor.addMisfortune();
        if (actor.coins() >= spaceSettings.trapCoins() && rng.nextBoolean()) {
            int lost = Math.min(spaceSettings.trapCoins() * multiplier, actor.coins());
            actor.spendCoins(lost);
            instance.broadcast(messages.get("board.space-trap-coins",
                    "player", actor.name(), "coins", Integer.toString(lost)));
            cueSpace(player, Sound.BLOCK_ANVIL_LAND, 0.9f, Particle.SMOKE,
                    "board.space-title-trap-coins", MessageService.ph("coins", lost));
        } else {
            int back = rng.nextInt(1, 3);
            int next = nextIndex(actor.boardIndex(), -back, Math.max(0, instance.slot().path().size() - 1));
            int moved = actor.boardIndex() - next;
            actor.setBoardIndex(next);
            teleportPad(player, next);
            instance.broadcast(messages.get("board.space-trap-back",
                    "player", actor.name(), "steps", Integer.toString(moved), "space", Integer.toString(next)));
            cueSpace(player, Sound.ENTITY_CREEPER_PRIMED, 1.0f, Particle.SMOKE,
                    "board.space-title-trap-back", MessageService.ph("steps", moved));
        }
    }

    /** Buys the Star for a forward move from {@code from} to {@code to} that passes it, if affordable. */
    private void passStar(PartyPlayer actor, Player player, int from, int to) {
        if (!starSettings.enabled() || !star.passedBy(from, to)) {
            return;
        }
        String price = Integer.toString(starSettings.price());
        if (!actor.spendCoins(starSettings.price())) {
            if (player != null && player.isOnline() && !bots.isBot(player)) {
                messages.send(player, "board.star-too-poor", "price", price, "coins", Integer.toString(actor.coins()));
            }
            return;
        }
        actor.addStars(1);
        instance.broadcast(messages.get("board.star-bought",
                "player", actor.name(), "price", price, "stars", Integer.toString(actor.stars())));
        cueSpace(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, Particle.TOTEM_OF_UNDYING,
                "board.space-title-star", MessageService.ph("stars", actor.stars()));
        moveStar();
        hudRefresh.run();
    }

    /** Puts the Star on a new space ahead of the last player and announces where. */
    private void moveStar() {
        List<Location> path = instance.slot().path().points();
        int lowest = instance.players().stream().mapToInt(PartyPlayer::boardIndex).min().orElse(0);
        int highest = instance.players().stream().mapToInt(PartyPlayer::boardIndex).max().orElse(0);
        star.relocate(lowest, highest, path.size() - 1,
                i -> spaceLayout.typeAt(i) == BoardSpaceType.NORMAL, ThreadLocalRandom.current());
        if (!star.placed()) {
            instance.setStar(-1, 0);
            spaceDecorator.showStar(null, Component.empty());
            return;
        }
        instance.setStar(star.index(), starSettings.price());
        String price = Integer.toString(starSettings.price());
        spaceDecorator.showStar(path.get(star.index()), messages.get("board.space-label-star", "price", price));
        instance.broadcast(messages.get("board.star-moved",
                "space", Integer.toString(star.index()), "price", price));
    }

    private void reachFinish(PartyPlayer actor) {
        if (!starSettings.enabled() || starSettings.finishBonus() <= 0 || !finishers.add(actor.uuid())) {
            return;
        }
        actor.addStars(starSettings.finishBonus());
        instance.broadcast(messages.get("board.star-finish",
                "player", actor.name(), "bonus", Integer.toString(starSettings.finishBonus()),
                "stars", Integer.toString(actor.stars())));
    }

    private void teleportPad(Player player, int index) {
        if (player == null || !player.isOnline() || instance == null || instance.slot() == null) {
            return;
        }
        List<Location> path = instance.slot().path().points();
        if (index >= 0 && index < path.size()) {
            Location dest = path.get(index).clone();
            dest.setYaw(player.getLocation().getYaw());
            dest.setPitch(0f);
            player.teleport(dest);
        }
    }

    private void cueSpace(Player player, Sound sound, float pitch, Particle particle,
                          String titleKey, TagResolver... placeholders) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (spotlit) {
            // Everyone is watching this player through the spotlight camera
            player.getWorld().spawnParticle(particle, player.getLocation().add(0.0, 1.0, 0.0), 16, 0.4, 0.4, 0.4, 0.05);
            Title title = Title.title(messages.get("board.spotlight-name", "player", player.getName()),
                    messages.get(titleKey, placeholders), SPACE_TITLE_TIMES);
            for (Player viewer : onlinePlayers()) {
                if (!bots.isBot(viewer)) {
                    viewer.playSound(viewer.getLocation(), sound, 0.85f, pitch);
                    viewer.showTitle(title);
                }
            }
            return;
        }
        if (bots.isBot(player)) {
            return;
        }
        player.playSound(player.getLocation(), sound, 0.85f, pitch);
        player.getWorld().spawnParticle(particle, player.getLocation().add(0.0, 1.0, 0.0), 16, 0.4, 0.4, 0.4, 0.05);
        player.showTitle(Title.title(Component.empty(), messages.get(titleKey, placeholders), SPACE_TITLE_TIMES));
    }

    /**
     * Counts a coin gain up in the subtitle with rising ticks, flashes it white when it lands, then lets it settle
     * gold. Shown to whoever {@link #cueSpace} would show it to.
     */
    private void cueCoins(Player player, int coins) {
        if (player == null || !player.isOnline() || (!spotlit && bots.isBot(player))) {
            return;
        }
        player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0.0, 1.0, 0.0),
                16, 0.4, 0.4, 0.4, 0.05);
        List<Player> viewers = spotlit
                ? onlinePlayers().stream().filter(viewer -> !bots.isBot(viewer)).toList()
                : List.of(player);
        Component name = spotlit ? messages.get("board.spotlight-name", "player", player.getName()) : Component.empty();
        int frames = Math.max(1, Math.min(coins, COIN_COUNT_FRAMES));
        AtomicInteger frame = new AtomicInteger();
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            int at = frame.incrementAndGet();
            if (instance == null || at > frames + 1) {
                task.cancel();
                return;
            }
            String key = at == frames ? "board.space-title-coin-flash" : "board.space-title-coin";
            int shown = coins * Math.min(at, frames) / frames;
            Title title = Title.title(name, messages.get(key, MessageService.ph("coins", shown)),
                    at >= frames ? COIN_LANDED_TIMES : COIN_FRAME_TIMES);
            for (Player viewer : viewers) {
                if (!viewer.isOnline()) {
                    continue;
                }
                viewer.showTitle(title);
                if (at == frames) {
                    viewer.playSound(viewer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
                } else if (at < frames) {
                    viewer.playSound(viewer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f,
                            0.8f + 1.0f * at / frames);
                }
            }
        }, 0L, COIN_COUNT_PERIOD);
    }

    private void cueAll(Sound sound, float pitch, String titleKey, TagResolver... placeholders) {
        if (instance == null) {
            return;
        }
        Title title = Title.title(Component.empty(), messages.get(titleKey, placeholders), SPACE_TITLE_TIMES);
        for (PartyPlayer pp : instance.players()) {
            Player p = plugin.getServer().getPlayer(pp.uuid());
            if (p != null && p.isOnline() && !bots.isBot(p)) {
                p.playSound(p.getLocation(), sound, 0.85f, pitch);
                p.showTitle(title);
            }
        }
    }

    /** Board index after moving {@code total} spaces (negative = back), clamped to the path. */
    static int nextIndex(int index, int total, int last) {
        return Math.max(0, Math.min(last, index + total));
    }

    /** Replays the round's moves to the humans of the party, then reveals the minigame. */
    private void recapThenMinigame() {
        if (instance == null || instance.state() != PartyState.PLAYING || recap != null) {
            return;
        }
        List<Player> viewers = new ArrayList<>();
        List<RecapScene.Token> tokens = new ArrayList<>();
        boolean moved = false;
        // Last place first: the leader hops last and sits on top where tokens share a space
        for (PartyPlayer pp : instance.players().stream().sorted(PartyPlayer.STANDING.reversed()).toList()) {
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player == null || !player.isOnline()) {
                continue;
            }
            if (!bots.isBot(player)) {
                viewers.add(player);
            }
            int from = roundStart.getOrDefault(pp.uuid(), pp.boardIndex());
            moved |= from != pp.boardIndex();
            Component head = Component.object(ObjectContents.playerHead(player.getPlayerProfile()))
                    .color(NamedTextColor.WHITE);
            tokens.add(new RecapScene.Token(pp.uuid(), head, from, pp.boardIndex()));
        }
        if (!recapEnabled || viewers.isEmpty() || !moved) {
            scheduleMinigameThenContinue();
            return;
        }
        int rounds = instance.settings().maxRounds();
        int round = instance.round() + 1;
        Component header = rounds > 0
                ? messages.get("board.recap-round-capped",
                        "round", Integer.toString(Math.min(round, rounds)), "rounds", Integer.toString(rounds))
                : messages.get("board.recap-round", "round", Integer.toString(round));
        sidebar.accept(false);
        recap = RecapScene.play(plugin, messages, viewers, spaceLayout, star.placed() ? star.index() : -1, tokens,
                header, () -> {
                    recap = null;
                    sidebar.accept(true);
                    scheduleMinigameThenContinue();
                });
    }

    private void cancelRecap() {
        if (recap == null) {
            return;
        }
        recap.cancel();
        recap = null;
        sidebar.accept(true);
    }

    private void scheduleMinigameThenContinue() {
        if (instance == null || instance.state() != PartyState.PLAYING || minigameRevealDelayTask != null) {
            return;
        }
        minigameRevealDelayTask = plugin.getServer().getScheduler().runTaskLater(
                plugin,
                () -> {
                    minigameRevealDelayTask = null;
                    if (instance != null && instance.state() == PartyState.PLAYING) {
                        startMinigameThenContinue();
                    }
                },
                MINIGAME_REVEAL_DELAY_TICKS
        );
    }

    private void startMinigameThenContinue() {
        if (instance == null) {
            return;
        }
        inMinigame = true;
        waitingForRoll = false;
        for (UUID id : new ArrayList<>(pendingRollers.keySet())) {
            dicePresenter.cancel(id);
        }
        pendingRollers.clear();
        // Hats only live between settle and minigame (not during minigame / next roll wait)
        clearPartyHats();

        List<Player> online = onlinePlayers();
        if (online.isEmpty()) {
            inMinigame = false;
            instance.requestEnd("No online players");
            return;
        }

        instance.broadcast(messages.get("board.round-complete"));
        if (finale() && finaleSettings.leaderBounty() > 0 && instance.players().size() >= 2) {
            PartyPlayer leader = instance.players().stream().min(PartyPlayer.STANDING).orElseThrow();
            economy.bounties().add(leader.uuid(), finaleSettings.leaderBounty());
            instance.broadcast(messages.get("board.finale-leader-bounty",
                    "player", leader.name(),
                    "coins", Integer.toString(finaleSettings.leaderBounty()),
                    "pot", Integer.toString(economy.bounties().pot(leader.uuid()))));
        }
        minigameRunner.runRandom(instance, online, arenaTransitions, result -> {
            if (instance == null) {
                return;
            }
            inMinigame = false;
            if (instance.state() == PartyState.PLAYING) {
                applyRewards(result);
                hudRefresh.run();
            }
            if (onRoundEnd != null) {
                onRoundEnd.accept(result);
            }
        });
    }

    private void applyRewards(MinigameResult result) {
        Map<UUID, Integer> paidByPlayer = new HashMap<>();
        for (BoardEconomy.Payout payout : economy.payout(instance, result)) {
            paidByPlayer.put(payout.playerId(), payout.coins());
            if (payout.doubled()) {
                instance.player(payout.playerId()).ifPresent(pp -> instance.broadcast(messages.get(
                        "board.double-coins-paid",
                        "player", pp.name(),
                        "coins", Integer.toString(payout.coins())
                )));
            }
        }
        Map<UUID, DiceSkin> bonusByPlayer = new HashMap<>();
        for (BoardEconomy.BonusDie bonus : economy.awardBonusDice(instance, result)) {
            bonusByPlayer.put(bonus.playerId(), bonus.skin());
            instance.player(bonus.playerId()).ifPresent(pp -> instance.broadcast(messages.get(
                    "board.bonus-die",
                    MessageService.ph("player", pp.name()),
                    MessageService.ph("place", bonus.place()),
                    MessageService.ph("die", dieName(bonus.skin()))
            )));
        }
        result.placements().forEach((id, place) -> {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || !player.isOnline() || bots.isBot(player)) {
                return;
            }
            DiceSkin bonus = bonusByPlayer.get(id);
            Component subtitle;
            if (bonus != null) {
                subtitle = messages.get("board.return-rank-bonus", MessageService.ph("die", dieName(bonus)));
                player.getWorld().spawnParticle(
                        Particle.HAPPY_VILLAGER,
                        player.getLocation().add(0.0, 1.0, 0.0),
                        18, 0.4, 0.4, 0.4, 0.05
                );
            } else {
                int coins = paidByPlayer.getOrDefault(id, 0);
                subtitle = messages.get("board.return-rank-coins", "coins", Integer.toString(coins));
            }
            player.showTitle(Title.title(
                    messages.get("board.return-rank-title", "place", Integer.toString(place)),
                    subtitle,
                    RETURN_RANK_TIMES
            ));
        });
        settleBounties(result);
    }

    /** Pays every bounty whose target this minigame placed: to the players above them, or back to them. */
    private void settleBounties(MinigameResult result) {
        for (BountyBoard.Claim claim : economy.bounties().settle(result.placements())) {
            PartyPlayer target = instance.player(claim.target()).orElse(null);
            if (target == null) {
                continue;
            }
            String pot = Integer.toString(claim.pot());
            if (claim.kept()) {
                target.addCoins(claim.pot());
                instance.broadcast(messages.get("board.bounty-kept", "player", target.name(), "coins", pot));
                continue;
            }
            List<String> hunters = new ArrayList<>();
            claim.shares().forEach((id, coins) -> instance.player(id).ifPresent(hunter -> {
                hunter.addCoins(coins);
                hunter.addBountyCoins(coins);
                hunters.add(hunter.name());
            }));
            instance.broadcast(messages.get("board.bounty-claimed",
                    "target", target.name(), "coins", pot, "hunters", String.join(", ", hunters)));
        }
    }

    private Component dieName(DiceSkin skin) {
        return ShopItem.forDie(skin)
                .map(item -> messages.get("shop.names." + item.id()))
                .orElseGet(() -> Component.text(skin.name()));
    }

    private void clearPartyHats() {
        if (instance == null) {
            return;
        }
        for (PartyPlayer pp : instance.players()) {
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player != null && player.isOnline()) {
                player.sendActionBar(Component.empty());
            }
            diceHats.clear(pp.uuid());
        }
    }

    private List<Player> onlinePlayers() {
        List<Player> online = new ArrayList<>();
        for (PartyPlayer pp : instance.players()) {
            Player p = plugin.getServer().getPlayer(pp.uuid());
            if (p != null && p.isOnline()) {
                online.add(p);
            }
        }
        return online;
    }

    private void stopPrep() {
        if (prep != null) {
            prep.stop();
            prep = null;
        }
    }

    private void cancelMinigameRevealDelay() {
        if (minigameRevealDelayTask != null) {
            minigameRevealDelayTask.cancel();
            minigameRevealDelayTask = null;
        }
    }
}
