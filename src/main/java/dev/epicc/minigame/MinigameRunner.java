package dev.epicc.minigame;

import dev.epicc.containment.SlotBoundary;
import dev.epicc.party.PartyInstance;
import dev.epicc.party.PartyPlayArea;
import dev.epicc.party.PartyState;
import dev.epicc.slime.SlimeWorldService;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;

/** Owns one party's reveal animation and mutable minigame session. */
public final class MinigameRunner {
    private final MinigameManager manager;
    private MinigameSession active;
    private MinigameRevealAnimator reveal;
    private long generation;
    private UUID arenaOwner;
    private World arenaWorld;
    private CompletableFuture<Optional<World>> arenaLoad;
    /** Games of the current cycle; one runner lives as long as its party's match. */
    private final Set<String> played = new HashSet<>();
    private String lastPlayed;

    MinigameRunner(MinigameManager manager) { this.manager = manager; }

    /** Runs a game this match has not played yet; after all of them, a new cycle starts. */
    public void runRandom(PartyInstance instance, List<Player> players, ArenaTransitions transitions, Consumer<MinigameResult> done) {
        Minigame next = manager.registry().pickFresh(played, lastPlayed);
        if (!played.add(next.id())) {
            played.clear();
            played.add(next.id());
        }
        lastPlayed = next.id();
        run(next, instance, players, transitions, done);
    }

    /** Plays one of the maps of {@code game}; a single map key plays that map. */
    public void run(Minigame game, PartyInstance instance, List<Player> players, ArenaTransitions transitions,
                    Consumer<MinigameResult> done) {
        cancel();
        List<Minigame> maps = game.maps();
        Minigame definition = maps.get(ThreadLocalRandom.current().nextInt(maps.size()));
        long runGeneration = ++generation;
        AtomicBoolean completed = new AtomicBoolean(false);
        Consumer<MinigameResult> complete = result -> {
            if (!completed.compareAndSet(false, true)) {
                return;
            }
            manager.plugin().getServer().getScheduler().runTask(manager.plugin(), () -> {
                if (isCurrent(runGeneration)) {
                    done.accept(result);
                }
            });
        };
        List<Player> online = List.copyOf(players);
        if (online.isEmpty()) { complete.accept(new MinigameResult()); return; }

        AtomicBoolean arenaReady = new AtomicBoolean(true);
        AtomicBoolean revealFinished = new AtomicBoolean(false);
        AtomicBoolean arenaFailed = new AtomicBoolean(false);
        if (!loadArena(definition, instance, runGeneration, arenaReady, revealFinished, arenaFailed, online,
                transitions, complete)) {
            return; // arena unusable — done already accepted, must not also start the reveal
        }
        reveal = new MinigameRevealAnimator(manager.plugin(), manager.messages(), manager.sounds());
        reveal.start(online, definition, manager.registry().realGames(), () -> {
            if (!isCurrent(runGeneration)) return;
            reveal = null;
            revealFinished.set(true);
            manager.stats().showRecord(definition.mapKey(), online.stream().filter(Player::isOnline).toList());
            if (arenaFailed.get()) {
                complete.accept(new MinigameResult());
                return;
            }
            if (arenaReady.get()) startIfCurrent(definition, instance, runGeneration, online, transitions, complete);
        });
    }

    public void cancel() {
        generation++;
        if (arenaLoad != null) { arenaLoad.cancel(false); arenaLoad = null; }
        if (reveal != null) { reveal.cancel(); reveal = null; }
        if (active != null) { active.cancel(); active = null; }
        unloadArena();
    }

    /** @return false when the arena is unusable and {@code done} has already been accepted. */
    private boolean loadArena(Minigame definition, PartyInstance instance, long runGeneration, AtomicBoolean arenaReady,
                              AtomicBoolean revealFinished, AtomicBoolean arenaFailed, List<Player> online,
                              ArenaTransitions transitions, Consumer<MinigameResult> done) {
        Optional<MinigameArenaSpec> specOpt = definition.arenaSpec();
        if (specOpt.isEmpty()) return true;
        MinigameArenaSpec spec = specOpt.get();
        SlimeWorldService slime = manager.slime();
        if (!spec.isValid() || slime == null || !slime.isReady()) {
            done.accept(new MinigameResult());
            return false;
        }
        arenaReady.set(false);
        UUID owner = instance != null ? instance.id() : UUID.randomUUID();
        arenaLoad = slime.loadCloneAsync(owner, spec.template());
        arenaLoad.thenAccept(worldOpt -> {
            if (!isCurrent(runGeneration)) {
                worldOpt.ifPresent(world -> slime.unloadWorldForInstance(owner, world));
                return;
            }
            if (worldOpt.isEmpty()) {
                arenaFailed.set(true);
                if (revealFinished.get()) {
                    done.accept(new MinigameResult());
                }
                return;
            }
            arenaOwner = owner;
            arenaWorld = worldOpt.get();
            // A player at one edge still sees the far edge and a chunk past it; a small arena needs less than the default
            int span = Math.max(spec.maxX() - spec.minX(), spec.maxZ() - spec.minZ());
            int fit = Math.max(arenaWorld.getSimulationDistance(), Math.ceilDiv(span, 16) + 1);
            if (fit < arenaWorld.getViewDistance()) arenaWorld.setViewDistance(fit);
            arenaReady.set(true);
            slime.keepInViewLoaded(arenaWorld, List.of(new Location(arenaWorld, spec.spawnX(), spec.spawnY(), spec.spawnZ())));
            if (revealFinished.get()) startIfCurrent(definition, instance, runGeneration, online, transitions, done);
        }).exceptionally(error -> {
            // This stage runs inside the load queue's completion, where an exception would vanish without a trace
            if (error.getCause() instanceof CancellationException || !isCurrent(runGeneration)) return null;
            manager.plugin().getLogger().log(Level.SEVERE,
                    "Could not open the arena of '" + definition.mapKey() + "'", error);
            arenaFailed.set(true);
            if (revealFinished.get()) finish(runGeneration, transitions, done, new MinigameResult());
            return null;
        });
        return true;
    }

    private void startIfCurrent(Minigame definition, PartyInstance instance, long runGeneration, List<Player> online,
                                ArenaTransitions transitions, Consumer<MinigameResult> done) {
        if (!isCurrent(runGeneration) || (instance != null && instance.state() != PartyState.PLAYING)) return;
        MinigameArena arena = createArena(definition.arenaSpec().orElse(null));
        if (arena == null) {
            startSession(definition, instance, runGeneration, online, null, transitions, done);
            return;
        }
        // The teleports may spread over a few ticks; the session starts in a tick of its own once everyone is in
        transitions.enter().accept(arena,
                () -> startSession(definition, instance, runGeneration, online, arena, transitions, done));
    }

    private void startSession(Minigame definition, PartyInstance instance, long runGeneration, List<Player> online,
                              MinigameArena arena, ArenaTransitions transitions, Consumer<MinigameResult> done) {
        if (!isCurrent(runGeneration) || (instance != null && instance.state() != PartyState.PLAYING)) return;
        List<Player> stillOnline = online.stream()
                .filter(Player::isOnline)
                .filter(player -> instance == null || instance.player(player.getUniqueId()).isPresent())
                .toList();
        if (stillOnline.isEmpty()) { finish(runGeneration, transitions, done, new MinigameResult()); return; }
        MinigameSession session = definition.createSession();
        active = session;
        MinigameContext context = new MinigameContext(
                manager.plugin(), manager.messages(), manager.sounds(), manager.events(), manager.bots(), instance,
                stillOnline, arena, manager.introSeconds(), manager.endSeconds(), definition.id(),
                manager.rules(definition.id())
        );
        try {
            session.start(context, result -> {
                if (!isCurrent(runGeneration) || active != session) return;
                active = null;
                finish(runGeneration, transitions, done, result);
                // Admin test runs (no party) never set records; saved after finish so a failure cannot hold the party
                if (instance != null) {
                    manager.stats().submitRecords(definition.mapKey(), result, stillOnline, manager.bots()::isBot);
                }
            });
        } catch (RuntimeException exception) {
            manager.plugin().getLogger().log(Level.SEVERE,
                    "Minigame '" + definition.mapKey() + "' failed to start", exception);
            if (!isCurrent(runGeneration) || active != session) return;
            active = null;
            session.cancel();
            finish(runGeneration, transitions, done, new MinigameResult());
        }
    }

    private MinigameArena createArena(MinigameArenaSpec spec) {
        if (spec == null || arenaWorld == null) return null;
        Location spawn = new Location(arenaWorld, spec.spawnX(), spec.spawnY(), spec.spawnZ(), spec.spawnYaw(), spec.spawnPitch());
        SlotBoundary boundary = new SlotBoundary(arenaWorld, spec.minX(), spec.minY(), spec.minZ(), spec.maxX(), spec.maxY(), spec.maxZ());
        return new MinigameArena(spec.template(), new PartyPlayArea(arenaWorld, spawn, boundary));
    }

    private void finish(long runGeneration, ArenaTransitions transitions, Consumer<MinigameResult> done, MinigameResult result) {
        if (!isCurrent(runGeneration)) return;
        World world = arenaWorld;
        UUID owner = arenaOwner;
        arenaWorld = null;
        arenaOwner = null;
        // The completed future holds the world too
        arenaLoad = null;
        transitions.exit().accept(() -> {
            // The payout runs next tick; the world unload waits for the one after
            if (world != null && owner != null) {
                manager.plugin().getServer().getScheduler().runTaskLater(manager.plugin(),
                        () -> manager.slime().unloadWorldForInstance(owner, world), 2L);
            }
            done.accept(result);
        });
    }

    private void unloadArena() {
        // Force-cancel can run before players are evacuated; party cleanup unloads those
        // worlds via the instance mapping, so skip instead of logging a refusal.
        if (arenaWorld != null && arenaOwner != null && arenaWorld.getPlayers().isEmpty()) {
            manager.slime().unloadWorldForInstance(arenaOwner, arenaWorld);
        }
        arenaWorld = null;
        arenaOwner = null;
    }

    private boolean isCurrent(long runGeneration) { return generation == runGeneration; }
}
