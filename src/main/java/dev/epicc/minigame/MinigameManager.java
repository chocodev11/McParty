package dev.epicc.minigame;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.slime.SlimeWorldService;
import dev.epicc.sound.SoundService;
import dev.epicc.stats.StatsService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Global minigame catalogue and configuration. Each party receives its own
 * {@link MinigameRunner}, which owns the mutable state for one active run.
 */
public final class MinigameManager {

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final SoundService sounds;
    private final MinigameRegistry registry;
    private final SlimeWorldService slime;
    private final MinigameEventBus events;
    private final BotService bots;
    private final StatsService stats;
    private int introSeconds;
    private int endSeconds;
    private Map<String, MatchRules.Overrides> rules = Map.of();

    public MinigameManager(
            JavaPlugin plugin,
            MessageService messages,
            SoundService sounds,
            MinigameRegistry registry,
            SlimeWorldService slime,
            MinigameEventBus events,
            BotService bots,
            StatsService stats,
            int introSeconds,
            int endSeconds,
            Map<String, MatchRules.Overrides> rules
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.sounds = sounds;
        this.registry = registry;
        this.slime = slime;
        this.events = events;
        this.bots = bots;
        this.stats = stats;
        reconfigure(introSeconds, endSeconds, rules);
    }

    /** INTRO and END lengths and the rule tuning per game id, for sessions started from now on. */
    public void reconfigure(int introSeconds, int endSeconds, Map<String, MatchRules.Overrides> rules) {
        this.introSeconds = introSeconds;
        this.endSeconds = endSeconds;
        this.rules = rules;
    }

    public void detach(Player player) {
        events.detach(player);
    }

    public MinigameRegistry registry() {
        return registry;
    }

    public MinigameRunner createRunner() {
        return new MinigameRunner(this);
    }

    /**
     * Runs one game outside any party, for admin tests: everyone enters the arena at its spawn; at the end the bots
     * leave and the others return to {@code home} before the arena is unloaded.
     */
    public void runSpecific(Minigame minigame, List<Player> players, Location home, Consumer<MinigameResult> done) {
        ArenaTransitions transitions = new ArenaTransitions(
                (arena, entered) -> {
                    players.forEach(player -> player.teleport(arena.playArea().spawn()));
                    entered.run();
                },
                left -> {
                    for (Player player : players) {
                        if (bots.isBot(player)) {
                            bots.remove(player.getUniqueId());
                        } else {
                            player.teleport(home);
                        }
                    }
                    left.run();
                });
        createRunner().run(minigame, null, players, transitions, done);
    }

    JavaPlugin plugin() {
        return plugin;
    }

    MessageService messages() {
        return messages;
    }

    SoundService sounds() {
        return sounds;
    }

    MatchRules.Overrides rules(String minigameId) {
        return rules.getOrDefault(minigameId, MatchRules.Overrides.NONE);
    }

    MinigameEventBus events() {
        return events;
    }

    BotService bots() {
        return bots;
    }

    SlimeWorldService slime() {
        return slime;
    }

    StatsService stats() {
        return stats;
    }

    int introSeconds() {
        return introSeconds;
    }

    int endSeconds() {
        return endSeconds;
    }

}
