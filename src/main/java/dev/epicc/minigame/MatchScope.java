package dev.epicc.minigame;

import dev.epicc.bot.BotBrain;
import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.containment.SlotBoundary;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Lifetime of one minigame run: the player set, their captured state, every scheduled task,
 * and a one-shot completion. Closing a scope cancels its tasks, restores every player and
 * detaches from {@link MinigameEventBus}, so a session cannot leak state or complete twice.
 * <p>
 * Phases: {@link IntroSequence} freezes the scope until GO, the session runs LIVE, and
 * {@link #conclude} shows the END screen before reporting.
 */
public final class MatchScope {

    private static final Title.Times HOLD_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1200), Duration.ZERO);
    private static final Title.Times HOLD_OVER_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(400), Duration.ofMillis(300));
    private static final Title.Times ELIMINATED_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(2500), Duration.ofMillis(500));

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final SoundService sounds;
    private final MinigameEventBus events;
    private final BotService bots;
    private final MatchListener listener;
    private final MatchRules rules;
    /** Blocks outside it are never broken or placed; null for games without an arena. */
    private final SlotBoundary arena;
    private final Consumer<MinigameResult> done;
    /** Party order — placements and survivor ranking stay deterministic. */
    private final List<UUID> playerIds = new ArrayList<>();
    private final Map<UUID, PlayerStateSnapshot> snapshots = new HashMap<>();
    /** Names captured at open, so rankings can still name players who went offline. */
    private final Map<UUID, String> names = new HashMap<>();
    private final List<BukkitTask> tasks = new ArrayList<>();
    private final List<Runnable> closeActions = new ArrayList<>();
    private final List<Consumer<Player>> detachActions = new ArrayList<>();
    private final Map<UUID, Hold> holds = new HashMap<>();
    private final PlayerRoots roots = new PlayerRoots();
    private final Spectators spectators;
    private final int introSeconds;
    private final int endSeconds;
    private final String minigameId;

    /** A single player held in place until a server tick. */
    private record Hold(int until, int ticks, Component title) {
    }

    private boolean holdsCounted;
    private boolean faded;
    private boolean frozen;
    private boolean concluding;
    private boolean closed;
    /** Server tick of GO, from which an eliminated player's survival time counts. */
    private int liveSince;

    private MatchScope(
            MinigameContext context,
            MatchListener listener,
            MatchRules rules,
            Consumer<MinigameResult> done
    ) {
        this.plugin = context.plugin();
        this.messages = context.messages();
        this.sounds = context.sounds();
        this.events = context.events();
        this.bots = context.bots();
        this.listener = listener;
        this.rules = rules.with(context.ruleOverrides());
        this.arena = context.arena().map(arena -> arena.playArea().boundary()).orElse(null);
        this.done = done;
        this.introSeconds = context.introSeconds();
        this.endSeconds = context.endSeconds();
        this.minigameId = context.minigameId();
        this.spectators = new Spectators(this, plugin, messages);
        this.liveSince = plugin.getServer().getCurrentTick();
    }

    /**
     * Snapshot every player, clear them for a fresh phase and start receiving routed events. Players who may
     * neither break nor place play in adventure mode, so a held click shows no cracks.
     */
    public static MatchScope open(
            MinigameContext context,
            MatchListener listener,
            MatchRules rules,
            Consumer<MinigameResult> done
    ) {
        MatchScope scope = new MatchScope(context, listener, rules, done);
        boolean adventure = !scope.rules.breaking() && !scope.rules.placing();
        for (Player player : context.onlinePlayers()) {
            scope.playerIds.add(player.getUniqueId());
            scope.names.put(player.getUniqueId(), player.getName());
            scope.snapshots.put(player.getUniqueId(), PlayerStateSnapshot.capture(player));
            PlayerStateSnapshot.preparePhase(player);
            if (adventure) {
                player.setGameMode(GameMode.ADVENTURE);
            }
        }
        scope.events.register(scope, scope.playerIds);
        return scope;
    }

    MatchListener listener() {
        return listener;
    }

    /** What the match allows, with the server's tuning from {@code config.yml} applied. */
    public MatchRules rules() {
        return rules;
    }

    public SoundService sounds() {
        return sounds;
    }

    boolean outsideArena(Block block) {
        return arena != null && !arena.isInside(block.getLocation());
    }

    /**
     * Every player of the match can be set on fire with {@link Player#setVisualFire} for the others to see, while
     * their own screen never burns. Kept for the whole match: a flag dropped the moment the fire goes out would let
     * one more flags update through with the fire still set. False without PacketEvents: then nobody may burn.
     */
    public boolean hideOwnFire() {
        if (!events.ownFire().available()) {
            return false;
        }
        playerIds.forEach(events.ownFire()::hide);
        return true;
    }

    boolean frozen() {
        return frozen;
    }

    /**
     * Hold players in place (they can still look around) and swallow gameplay input until
     * {@link #unfreeze()}. Used by INTRO and END; teleports are not affected.
     */
    public void freeze() {
        frozen = true;
        for (Player player : onlinePlayers()) {
            if (!spectating(player.getUniqueId())) {
                roots.add(player);
            }
        }
    }

    public void unfreeze() {
        frozen = false;
        liveSince = plugin.getServer().getCurrentTick();
        onlinePlayers().forEach(roots::release);
    }

    /**
     * Hold one player in place the way {@link #freeze()} holds everyone, such as for a respawn penalty. A subtitle
     * counts the seconds and the experience bar runs empty, so the player sees when they can move again.
     */
    public void hold(Player player, int ticks) {
        hold(player, ticks, Component.empty());
    }

    /** {@link #hold(Player, int)} with a title above the countdown. */
    public void hold(Player player, int ticks, Component title) {
        if (ticks <= 0) {
            return;
        }
        Hold hold = new Hold(plugin.getServer().getCurrentTick() + ticks, ticks, title);
        holds.put(player.getUniqueId(), hold);
        roots.add(player);
        countHold(player, hold);
        if (!holdsCounted) {
            holdsCounted = true;
            repeating(1L, 1L, () -> onlinePlayers().forEach(held -> {
                Hold running = holds.get(held.getUniqueId());
                if (running != null) {
                    countHold(held, running);
                }
            }));
        }
    }

    private void countHold(Player player, Hold hold) {
        int left = Math.max(0, hold.until() - plugin.getServer().getCurrentTick());
        player.setExp((float) left / hold.ticks());
        if (left == 0) {
            holds.remove(player.getUniqueId());
            roots.release(player);
            player.showTitle(Title.title(Component.empty(), messages.get("minigame.hold-over"), HOLD_OVER_TIMES));
            sounds.play(player, Sfx.MINIGAME_HOLD_OVER);
        } else if (left == hold.ticks() || left % 20 == 0) {
            player.showTitle(Title.title(hold.title(),
                    messages.get("minigame.hold", "seconds", Integer.toString(Math.ceilDiv(left, 20))), HOLD_TIMES));
        }
    }

    public boolean held(UUID playerId) {
        return holds.containsKey(playerId);
    }

    void teleported(Player player, Location to) {
        roots.move(player.getUniqueId(), to);
    }

    /** Where a frozen or held player has to go back to, or null. At the end of a match nobody can gain by sliding. */
    Location strayedFrom(Player player, Location to) {
        return concluding ? null : roots.strayedFrom(player.getUniqueId(), to);
    }

    MessageService messages() {
        return messages;
    }

    int introSeconds() {
        return introSeconds;
    }

    String minigameId() {
        return minigameId;
    }

    /** Name at match start; also resolves players who have since gone offline. */
    public String name(UUID playerId) {
        return names.getOrDefault(playerId, "?");
    }

    /** Match roster in party order, including players who have since gone offline. */
    public List<UUID> playerIds() {
        return List.copyOf(playerIds);
    }

    public boolean contains(UUID playerId) {
        return snapshots.containsKey(playerId);
    }

    /** Currently online match players, in party order. */
    public List<Player> onlinePlayers() {
        List<Player> online = new ArrayList<>(playerIds.size());
        for (UUID id : playerIds) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && player.isOnline()) {
                online.add(player);
            }
        }
        return online;
    }

    public BukkitTask repeating(long delayTicks, long periodTicks, Runnable action) {
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, action, delayTicks, periodTicks);
        tasks.add(task);
        return task;
    }

    public BukkitTask later(long delayTicks, Runnable action) {
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, action, delayTicks);
        tasks.add(task);
        return task;
    }

    /** Runs when the scope closes, before players are restored — for match-owned entities. */
    public void onClose(Runnable action) {
        closeActions.add(action);
    }

    /**
     * Every bot in the match plays with a brain of its own, until the scope closes. A brain sits still while the
     * scope is frozen (INTRO, END); dead and spectating bots are skipped by the bot service.
     */
    public void drive(Supplier<BotBrain> brains) {
        for (UUID id : playerIds) {
            if (!bots.isBot(id)) {
                continue;
            }
            BotBrain brain = brains.get();
            bots.think(id, body -> {
                if (frozen) {
                    body.stop();
                    return;
                }
                brain.tick(body);
            });
            onClose(() -> bots.stopThinking(id));
        }
    }

    /** Runs for a player who leaves mid-match, after their state is restored — for per-player UI. */
    public void onDetach(Consumer<Player> action) {
        detachActions.add(action);
    }

    /** Route the entity's events to this match; it is removed when the scope closes. */
    public <T extends Entity> T track(T entity) {
        events.track(entity, this);
        onClose(() -> {
            if (entity.isValid()) {
                entity.remove();
            }
        });
        return entity;
    }

    /**
     * Keep the chunk at {@code at} loaded and ticking until the scope closes. Match entities are not saved, so one
     * spawned further away than the players can see would be gone with its chunk before anyone gets there.
     */
    public void keepLoaded(Location at) {
        World world = at.getWorld();
        if (world.addPluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin)) {
            onClose(() -> world.removePluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin));
        }
    }

    /**
     * {@link #keepLoaded(Location)} without waiting for the chunk: {@code spawn} runs once it is there, at once if it
     * already is. For games that spread entities over a long course, whose chunks would take several ticks to load.
     */
    public void keepLoaded(Location at, Runnable spawn) {
        at.getWorld().getChunkAtAsync(at.getBlockX() >> 4, at.getBlockZ() >> 4, chunk -> {
            if (!closed) {
                keepLoaded(at);
                spawn.run();
            }
        });
    }

    public void broadcast(String messageKey, TagResolver... placeholders) {
        for (Player player : onlinePlayers()) {
            messages.send(player, messageKey, placeholders);
        }
    }

    /** Every player turns translucent, for races where the others must not block the view. */
    public void fadePlayers() {
        faded = true;
        onlinePlayers().forEach(Spectators::fade);
    }

    public boolean faded() {
        return faded;
    }

    /** Everyone plays alone and sees the others only once they spectate. */
    public void hidePlayers() {
        List<Player> players = onlinePlayers();
        for (Player player : players) {
            for (Player other : players) {
                if (other != player) {
                    player.hidePlayer(plugin, other);
                }
            }
        }
    }

    /** Undo every hide between this player and the others, both ways. */
    private void reveal(Player player) {
        for (Player other : onlinePlayers()) {
            if (other != player) {
                other.showPlayer(plugin, player);
                player.showPlayer(plugin, other);
            }
        }
    }

    Spectators spectators() {
        return spectators;
    }

    public boolean spectating(UUID playerId) {
        return spectators.contains(playerId);
    }

    /** Players who are done watch the rest of the match as ghosts, see {@link Spectators}. */
    public void spectate(UUID playerId) {
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return;
        }
        holds.remove(playerId);
        roots.release(player);
        events.sight().forget(playerId);
        spectators.add(player, bots.isBot(playerId));
    }

    /** {@link #spectate} for a player who is out, with the time they lasted as a title. */
    public void eliminate(UUID playerId) {
        spectate(playerId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null) {
            return;
        }
        player.showTitle(Title.title(messages.get("minigame.eliminated-title"),
                messages.get("minigame.eliminated-subtitle", "time",
                        RaceTracker.time(plugin.getServer().getCurrentTick() - liveSince)), ELIMINATED_TIMES));
        sounds.play(player, Sfx.MINIGAME_ELIMINATED);
    }

    public boolean closed() {
        return closed;
    }

    /** Revoke ownership before notifying gameplay, which may finish the match. */
    public void detach(Player player) {
        UUID id = player.getUniqueId();
        PlayerStateSnapshot snapshot = snapshots.remove(id);
        if (snapshot == null || closed) return;
        spectators.remove(player);
        reveal(player);
        roots.release(player);
        holds.remove(id);
        playerIds.remove(id);
        events.unregister(player, this);
        events.sight().forget(id);
        events.ownFire().forget(id);
        PlayerStateSnapshot.preparePhase(player);
        snapshot.restore(player);
        for (Consumer<Player> action : detachActions) {
            action.accept(player);
        }
        listener.onQuit(player);
    }

    /**
     * END phase: stop gameplay, show everyone their placement, then report the result. Later calls
     * are ignored, so a quit during the end screen cannot change a ranking already shown.
     */
    public void conclude(MinigameResult result) {
        if (closed || concluding) {
            return;
        }
        concluding = true;
        for (BukkitTask task : tasks) {
            task.cancel();
        }
        tasks.clear();
        holds.clear();
        freeze();
        if (endSeconds > 0) {
            showPlacements(result);
        }
        // Never report from inside the caller's event: a quitter is still in the arena world
        // during PlayerQuitEvent, and the runner unloads that world on completion
        later(Math.max(1L, endSeconds * 20L), () -> finish(result));
    }

    private void showPlacements(MinigameResult result) {
        List<Map.Entry<UUID, Integer>> podium = result.placements().entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .limit(3)
                .toList();
        Title.Times times = Title.Times.times(
                Duration.ofMillis(200), Duration.ofSeconds(endSeconds), Duration.ofMillis(400)
        );
        for (Player player : onlinePlayers()) {
            Integer place = result.placements().get(player.getUniqueId());
            if (place == null) {
                continue;
            }
            String placeText = Integer.toString(place);
            String coins = Integer.toString(result.coinRewards().getOrDefault(player.getUniqueId(), 0));
            player.showTitle(Title.title(
                    messages.get("minigame.end-title", "place", placeText),
                    messages.get("minigame.end-subtitle", "place", placeText, "coins", coins),
                    times
            ));
            player.sendMessage(Component.empty());
            messages.send(player, "minigame.end-header");
            for (Map.Entry<UUID, Integer> entry : podium) {
                Player entryPlayer = plugin.getServer().getPlayer(entry.getKey());
                Component head = entryPlayer != null
                        ? Component.object(ObjectContents.playerHead(entryPlayer.getPlayerProfile())).color(NamedTextColor.WHITE)
                        : Component.empty();
                messages.send(
                        player,
                        "minigame.end-line",
                        MessageService.ph("place", entry.getValue()),
                        MessageService.ph("head", head),
                        MessageService.ph("player", name(entry.getKey()))
                );
            }
            messages.send(player, "minigame.end-self", "place", placeText, "coins", coins);
            player.sendMessage(Component.empty());
            sounds.play(player, place == 1 ? Sfx.MINIGAME_PLACE_FIRST
                    : place <= 3 ? Sfx.MINIGAME_PLACE_PODIUM : Sfx.MINIGAME_PLACE_OTHER);
        }
    }

    /** Close the scope and report the result. Later calls are ignored. */
    public void finish(MinigameResult result) {
        if (closed) {
            return;
        }
        // The runner must hear the result whatever close throws, or the party stays in the arena
        try {
            close();
        } finally {
            done.accept(result);
        }
    }

    /** Close without reporting a result (session cancelled by the runner). */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        events.unregister(this);
        playerIds.forEach(events.sight()::forget);
        playerIds.forEach(events.ownFire()::forget);
        for (BukkitTask task : tasks) {
            task.cancel();
        }
        tasks.clear();
        // One failing cleanup must not leave the other cleanups or the players behind
        for (Runnable action : closeActions) {
            try {
                action.run();
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE, "A minigame cleanup failed", exception);
            }
        }
        closeActions.clear();
        for (UUID id : playerIds) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || !player.isOnline()) {
                continue;
            }
            try {
                spectators.remove(player);
                reveal(player);
                roots.release(player);
                PlayerStateSnapshot.preparePhase(player);
                PlayerStateSnapshot snapshot = snapshots.get(id);
                if (snapshot != null) {
                    snapshot.restore(player);
                }
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE, "Could not restore " + player.getName() + " after a minigame", exception);
            }
        }
    }
}
