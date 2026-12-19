package dev.epicc.stats;

import dev.epicc.config.MessageService;
import dev.epicc.minigame.MinigameRegistry;
import dev.epicc.minigame.MinigameResult;
import dev.epicc.minigame.RaceTracker;
import dev.epicc.minigame.RecordKind;
import dev.epicc.party.MatchTitle;
import dev.epicc.party.PartyPlayer;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import dev.epicc.stats.StatsStore.MatchOutcome;
import dev.epicc.stats.StatsStore.RecordSubmission;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;

import static dev.epicc.config.MessageService.ph;

/**
 * Keeps careers and minigame records across matches. Store calls run on its database thread; every
 * reply hops back to the main thread before touching players. Without a store everything is a no-op.
 */
public final class StatsService {

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final SoundService sounds;
    private final MinigameRegistry games;
    private final StatsStore store;
    /** Best record per game id, loaded at start and kept current by new server records. */
    private final Map<String, MinigameRecord> serverRecords = new ConcurrentHashMap<>();

    private record Profile(CareerStats career, List<MinigameRecord> records, Map<String, Integer> titles) {
    }

    public StatsService(JavaPlugin plugin, MessageService messages, SoundService sounds, MinigameRegistry games,
                        StatsStore store) {
        this.plugin = plugin;
        this.messages = messages;
        this.sounds = sounds;
        this.games = games;
        this.store = store;
        if (store != null) {
            store.serverRecords().whenComplete((records, error) -> {
                if (error != null) {
                    plugin.getLogger().log(Level.WARNING, "Could not load minigame records", error);
                    return;
                }
                // A record set while this loaded is newer and better
                records.forEach(record -> serverRecords.putIfAbsent(record.gameId(), record));
            });
        }
    }

    /** False when the database could not be opened; every call is then a no-op. */
    public boolean enabled() {
        return store != null;
    }

    /**
     * Adds a finished match to the career of every human in {@code ranked}, best first, with the titles
     * they earned. {@code punished} (may be null) starts their next match punished.
     */
    public void saveMatch(List<PartyPlayer> ranked, Predicate<UUID> isBot, List<MatchTitle.Award> awards,
                          UUID punished) {
        if (store == null) {
            return;
        }
        Map<UUID, List<String>> titles = new HashMap<>();
        for (MatchTitle.Award award : awards) {
            titles.computeIfAbsent(award.playerId(), id -> new ArrayList<>()).add(award.title().id());
        }
        List<MatchOutcome> outcomes = new ArrayList<>(ranked.size());
        for (int i = 0; i < ranked.size(); i++) {
            PartyPlayer player = ranked.get(i);
            if (!isBot.test(player.uuid())) {
                outcomes.add(new MatchOutcome(player.uuid(), player.name(), i == 0,
                        player.stars(), player.coins(), player.minigameWins(),
                        titles.getOrDefault(player.uuid(), List.of()), player.uuid().equals(punished)));
            }
        }
        if (outcomes.isEmpty()) {
            return;
        }
        store.saveMatch(outcomes).whenComplete((ignored, error) -> {
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "Could not save match stats", error);
            }
        });
    }

    /** Hands the players of {@code playerIds} who start this match punished to {@code punished}, on the main thread. */
    public void takePunishments(Collection<UUID> playerIds, Consumer<Set<UUID>> punished) {
        if (store == null || playerIds.isEmpty()) {
            return;
        }
        store.takePunishments(playerIds).whenComplete((ids, error) -> {
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "Could not read punishments", error);
            } else if (!ids.isEmpty()) {
                runSync(() -> punished.accept(ids));
            }
        });
    }

    /** Tells {@code players} the record of the game they are about to play. */
    public void showRecord(String gameId, Collection<Player> players) {
        MinigameRecord record = serverRecords.get(gameId);
        if (record == null) {
            return;
        }
        Component line = messages.get("stats.record-current",
                ph("value", value(record)), ph("player", record.playerName()));
        players.forEach(player -> player.sendMessage(line));
    }

    /** Stores the record values of a finished run and announces personal bests and new server records. */
    public void submitRecords(String gameId, MinigameResult result, Collection<Player> players, Predicate<UUID> isBot) {
        Optional<RecordKind> kind = result.recordKind();
        if (store == null || kind.isEmpty()) {
            return;
        }
        List<Player> audience = List.copyOf(players);
        for (Player player : audience) {
            UUID id = player.getUniqueId();
            Long value = result.records().get(id);
            if (value == null || isBot.test(id)) {
                continue;
            }
            store.submitRecord(gameId, kind.get(), id, player.getName(), value).whenComplete((submission, error) -> {
                if (error != null) {
                    plugin.getLogger().log(Level.WARNING, "Could not save a " + gameId + " record", error);
                    return;
                }
                if (submission.personalBest()) {
                    runSync(() -> announce(submission, player, audience));
                }
            });
        }
    }

    /** Career and personal records of {@code targetName}, or of {@code viewer} when it is null. */
    public void sendProfile(Player viewer, String targetName) {
        if (store == null) {
            messages.send(viewer, "stats.disabled");
            return;
        }
        String shownName = targetName == null ? viewer.getName() : targetName;
        CompletableFuture<Optional<CareerStats>> lookup = targetName == null
                ? store.career(viewer.getUniqueId())
                : store.careerByName(targetName);
        lookup.thenCompose(career -> career
                        .map(found -> store.personalRecords(found.playerId())
                                .thenCombine(store.titles(found.playerId()),
                                        (records, titles) -> Optional.of(new Profile(found, records, titles))))
                        .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty())))
                .whenComplete((profile, error) -> runSync(() -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    if (error != null) {
                        plugin.getLogger().log(Level.WARNING, "Could not load stats of " + shownName, error);
                        messages.send(viewer, "stats.failed");
                    } else if (profile.isEmpty()) {
                        messages.send(viewer, "stats.not-found", "player", shownName);
                    } else {
                        sendProfile(viewer, profile.get());
                    }
                }));
    }

    public void close() {
        if (store != null) {
            store.close();
        }
    }

    private void sendProfile(Player viewer, Profile profile) {
        CareerStats career = profile.career();
        messages.send(viewer, "stats.header", "player", career.playerName());
        messages.send(viewer, "stats.career-games",
                "games", Integer.toString(career.gamesPlayed()), "wins", Integer.toString(career.wins()));
        messages.send(viewer, "stats.career-rewards",
                "stars", Integer.toString(career.stars()), "coins", Integer.toString(career.coins()),
                "minigame_wins", Integer.toString(career.minigameWins()));
        if (!profile.titles().isEmpty()) {
            List<Component> titles = new ArrayList<>(profile.titles().size());
            profile.titles().forEach((id, times) -> titles.add(messages.get("stats.title-entry",
                    ph("title", messages.get("titles." + id)), ph("times", times))));
            messages.send(viewer, "stats.titles", ph("titles", Component.join(JoinConfiguration.commas(true), titles)));
        }
        if (profile.records().isEmpty()) {
            messages.send(viewer, "stats.records-none");
            return;
        }
        messages.send(viewer, "stats.records-header");
        for (MinigameRecord record : profile.records()) {
            MinigameRecord top = serverRecords.get(record.gameId());
            boolean holder = top != null && top.playerId().equals(record.playerId());
            messages.send(viewer, holder ? "stats.records-line-top" : "stats.records-line",
                    ph("game", gameName(record.gameId())), ph("value", value(record)));
        }
    }

    private void announce(RecordSubmission submission, Player player, List<Player> audience) {
        MinigameRecord best = submission.best();
        Component game = Component.text(gameName(best.gameId()));
        if (!submission.serverRecord()) {
            if (player.isOnline()) {
                messages.send(player, "stats.record-personal", ph("game", game), ph("value", value(best)));
                sounds.play(player, Sfx.RECORD_PERSONAL_BEST);
            }
            return;
        }
        serverRecords.put(best.gameId(), best);
        Component line = messages.get("stats.record-server",
                ph("player", best.playerName()), ph("game", game), ph("value", value(best)));
        for (Player member : audience) {
            if (member.isOnline()) {
                member.sendMessage(line);
                sounds.play(member, Sfx.RECORD_SERVER);
            }
        }
    }

    private Component value(MinigameRecord record) {
        String value = Long.toString(record.value());
        return switch (record.kind()) {
            case TIME -> Component.text(RaceTracker.time(record.value()));
            case SCORE -> messages.get("stats.value-score", "value", value);
            case DISTANCE -> messages.get("stats.value-distance", "value", value);
        };
    }

    /** Records are kept per map: a named map shows its name after the game's. */
    private String gameName(String mapKey) {
        return games.map(mapKey)
                .map(map -> map.mapName().isEmpty() ? map.displayName() : map.displayName() + " · " + map.mapName())
                .orElse(mapKey);
    }

    private void runSync(Runnable task) {
        if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }
}
