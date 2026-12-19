package dev.epicc.minigame;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.party.PartyInstance;
import dev.epicc.sound.SoundService;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;

public final class MinigameContext {

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final SoundService sounds;
    private final MinigameEventBus events;
    private final BotService bots;
    private final PartyInstance instance;
    private final List<Player> onlinePlayers;
    private final MinigameArena arena;
    private final int introSeconds;
    private final int endSeconds;
    private final String minigameId;
    private final MatchRules.Overrides ruleOverrides;

    public MinigameContext(
            JavaPlugin plugin,
            MessageService messages,
            SoundService sounds,
            MinigameEventBus events,
            BotService bots,
            PartyInstance instance,
            List<Player> onlinePlayers,
            MinigameArena arena,
            int introSeconds,
            int endSeconds,
            String minigameId,
            MatchRules.Overrides ruleOverrides
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.sounds = sounds;
        this.events = events;
        this.bots = bots;
        this.instance = instance;
        this.onlinePlayers = List.copyOf(onlinePlayers);
        this.arena = arena;
        this.introSeconds = introSeconds;
        this.endSeconds = endSeconds;
        this.minigameId = minigameId == null ? "" : minigameId;
        this.ruleOverrides = ruleOverrides;
    }

    public JavaPlugin plugin() { return plugin; }
    public MessageService messages() { return messages; }
    public SoundService sounds() { return sounds; }
    public MinigameEventBus events() { return events; }
    public BotService bots() { return bots; }
    public PartyInstance instance() { return instance; }
    public List<Player> onlinePlayers() { return onlinePlayers; }
    public Optional<MinigameArena> arena() { return Optional.ofNullable(arena); }
    public int introSeconds() { return introSeconds; }
    public int endSeconds() { return endSeconds; }
    public String minigameId() { return minigameId; }
    /** Tuning a server set for this game in {@code config.yml}; {@link MatchScope#open} applies it. */
    public MatchRules.Overrides ruleOverrides() { return ruleOverrides; }
}
