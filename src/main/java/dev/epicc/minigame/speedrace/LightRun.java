package dev.epicc.minigame.speedrace;

import dev.epicc.config.MessageService;
import dev.epicc.minigame.MatchHud;
import dev.epicc.minigame.MatchScope;
import dev.epicc.minigame.RaceTracker;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.speedrace.LightSchedule.Phase;
import dev.epicc.minigame.speedrace.LightSchedule.Span;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * The lights of one Red Light match: paints the lamps, shows the phase on the boss bar and catches racers who move
 * under a red light. A racer's spot is taken once their grace after the red has run out; after that they may drift
 * {@link RedLightSettings#tolerance()} blocks. The progress of the bar stays full, or it would give away when the
 * amber comes.
 */
final class LightRun {

    /** How one phase looks and sounds. */
    private record Look(String label, BossBar.Color color, Material lamp, Sound sound, float pitch) {
    }

    private record Spot(double x, double z) {
    }

    private static final Map<Phase, Look> LOOKS = Map.of(
            Phase.GREEN, new Look("minigame.red-light-green", BossBar.Color.GREEN, Material.LIME_CONCRETE,
                    Sound.BLOCK_NOTE_BLOCK_PLING, 2.0f),
            Phase.AMBER, new Look("minigame.red-light-amber", BossBar.Color.YELLOW, Material.YELLOW_CONCRETE,
                    Sound.BLOCK_NOTE_BLOCK_BELL, 1.2f),
            Phase.RED, new Look("minigame.red-light-red", BossBar.Color.RED, Material.RED_CONCRETE,
                    Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f));

    private final RedLightSettings settings;
    private final List<Marker> lamps;
    private final MatchScope scope;
    private final MatchHud hud;
    private final MessageService messages;
    private final RaceTracker race;
    private final World world;
    private final Consumer<Player> sendBack;
    private final LightSchedule schedule;
    /** Tick from which a racer's spot is kept, set when a red begins. */
    private final Map<UUID, Long> armedAt = new HashMap<>();
    private final Map<UUID, Spot> spots = new HashMap<>();
    private Span span = new Span(Phase.GREEN, 0, false);
    private long now;
    private long spanStart;
    private int left;

    /** @param sendBack puts a caught racer back at their last checkpoint, standing still for the penalty */
    LightRun(LightRule rule, MatchScope scope, MatchHud hud, MessageService messages, RaceTracker race, World world,
             Consumer<Player> sendBack) {
        this.settings = rule.settings();
        this.lamps = rule.lamps();
        this.scope = scope;
        this.hud = hud;
        this.messages = messages;
        this.race = race;
        this.world = world;
        this.sendBack = sendBack;
        this.schedule = new LightSchedule(settings, ThreadLocalRandom.current().nextLong());
        // A lamp far from the racers sits in a chunk that unloads, and a clone never saves what was painted on it
        Set<Long> chunks = new HashSet<>();
        for (Marker lamp : lamps) {
            Location at = new Location(world, lamp.x(), lamp.y(), lamp.z());
            if (chunks.add(Chunk.getChunkKey(at.getBlockX() >> 4, at.getBlockZ() >> 4))) {
                scope.keepLoaded(at, this::paint);
            }
        }
    }

    RedLightSettings settings() {
        return settings;
    }

    Phase phase() {
        return span.phase();
    }

    /** Tick, counted from the start, at which the current phase began; changes with every phase. */
    long phaseStart() {
        return spanStart;
    }

    long now() {
        return now;
    }

    /** Opens the first green. */
    void start() {
        enter(schedule.next());
    }

    void tick() {
        now++;
        if (--left <= 0) {
            enter(schedule.next());
        }
        if (span.phase() != Phase.RED) {
            return;
        }
        for (Player player : scope.onlinePlayers()) {
            UUID id = player.getUniqueId();
            // a held racer cannot move, and their spot is taken when the hold is over
            if (!race.isRacing(id) || scope.held(id) || now < armedAt.getOrDefault(id, Long.MAX_VALUE)) {
                continue;
            }
            Location at = player.getLocation();
            Spot spot = spots.get(id);
            if (spot == null) {
                spots.put(id, new Spot(at.getX(), at.getZ()));
            } else if (settings.moved(spot.x(), spot.z(), at.getX(), at.getZ())) {
                caught(player);
            }
        }
    }

    /** A racer who was moved on purpose, such as back to a checkpoint, keeps the red from where they stand now. */
    void rebase(UUID id) {
        spots.remove(id);
    }

    private void enter(Span next) {
        span = next;
        left = next.ticks();
        spanStart = now;
        Look look = LOOKS.get(next.phase());
        paint();
        hud.bar(messages.get(look.label()), 1.0f, look.color());
        for (Player player : scope.onlinePlayers()) {
            player.playSound(player, look.sound(), 0.8f, look.pitch());
            if (next.phase() == Phase.RED) {
                armedAt.put(player.getUniqueId(), now + settings.graceFor(player.getPing()));
            }
        }
        if (next.phase() == Phase.RED) {
            spots.clear();
        }
    }

    private void paint() {
        Material lamp = LOOKS.get(span.phase()).lamp();
        for (Marker marker : lamps) {
            new Location(world, marker.x(), marker.y(), marker.z()).getBlock().setType(lamp, false);
        }
    }

    private void caught(Player player) {
        scope.broadcast("minigame.red-light-caught", MessageService.ph("player", player.getName()));
        player.sendActionBar(messages.get("minigame.red-light-caught-self"));
        sendBack.accept(player);
    }
}
