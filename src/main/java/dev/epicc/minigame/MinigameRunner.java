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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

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

    public void run(Minigame definition, PartyInstance instance, List<Player> players, ArenaTransitions transitions,
                    Consumer<MinigameResult> done) {
        cancel();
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
        reveal = new MinigameRevealAnimator(manager.plugin(), manager.messages());
        reveal.start(online, definition, manager.registry().realGames(), () -> {
            if (!isCurrent(runGeneration)) return;
            reveal = null;
            revealFinished.set(true);
            manager.stats().showRecord(definition.id(), online.stream().filter(Player::isOnline).toList());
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
            arenaReady.set(true);
            slime.keepInViewLoaded(arenaWorld, List.of(new Location(arenaWorld, spec.spawnX(), spec.spawnY(), spec.spawnZ())));
            if (revealFinished.get()) startIfCurrent(definition, instance, runGeneration, online, transitions, done);
        });
        return true;
    }

    private void startIfCurrent(Minigame definition, PartyInstance instance, long runGeneration, List<Player> online,
                                ArenaTransitions transitions, Consumer<MinigameResult> done) {
        if (!isCurrent(runGeneration) || (instance != null && instance.state() != PartyState.PLAYING)) return;
        List<Player> stillOnline = online.stream()
                .filter(Player::isOnline)
                .filter(player -> instance == null || instance.player(player.getUniqueId()).isPresent())
                .toList();
        if (stillOnline.isEmpty()) { finish(runGeneration, transitions, done, new MinigameResult()); return; }
        MinigameArena arena = createArena(definition.arenaSpec().orElse(null));
        if (arena != null) transitions.enter().accept(arena);
        MinigameSession session = definition.createSession();
        active = session;
        MinigameContext context = new MinigameContext(
                manager.plugin(), manager.messages(), manager.events(), manager.bots(), instance, stillOnline, arena,
                manager.introSeconds(), manager.endSeconds(), definition.id()
        );
        session.start(context, result -> {
            if (!isCurrent(runGeneration) || active != session) return;
            active = null;
            // Admin test runs (no party) never set records
            if (instance != null) {
                manager.stats().submitRecords(definition.id(), result, stillOnline, manager.bots()::isBot);
            }
            finish(runGeneration, transitions, done, result);
        });
    }

    private MinigameArena createArena(MinigameArenaSpec spec) {
        if (spec == null || arenaWorld == null) return null;
        Location spawn = new Location(arenaWorld, spec.spawnX(), spec.spawnY(), spec.spawnZ(), spec.spawnYaw(), spec.spawnPitch());
        SlotBoundary boundary = new SlotBoundary(arenaWorld, spec.minX(), spec.minY(), spec.minZ(), spec.maxX(), spec.maxY(), spec.maxZ());
        return new MinigameArena(spec.template(), new PartyPlayArea(arenaWorld, spawn, boundary));
    }

    private void finish(long runGeneration, ArenaTransitions transitions, Consumer<MinigameResult> done, MinigameResult result) {
        if (!isCurrent(runGeneration)) return;
        transitions.exit().run();
        unloadArena();
        done.accept(result);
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
