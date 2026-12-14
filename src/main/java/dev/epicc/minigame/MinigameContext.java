package dev.epicc.minigame;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.party.PartyInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;

public final class MinigameContext {

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final MinigameEventBus events;
    private final BotService bots;
    private final PartyInstance instance;
    private final List<Player> onlinePlayers;
    private final MinigameArena arena;
    private final int introSeconds;
    private final int endSeconds;
    private final String minigameId;

    public MinigameContext(
            JavaPlugin plugin,
            MessageService messages,
            MinigameEventBus events,
            BotService bots,
            PartyInstance instance,
            List<Player> onlinePlayers,
            MinigameArena arena,
            int introSeconds,
            int endSeconds
    ) {
        this(plugin, messages, events, bots, instance, onlinePlayers, arena, introSeconds, endSeconds, "");
    }

    public MinigameContext(
            JavaPlugin plugin,
            MessageService messages,
            MinigameEventBus events,
            BotService bots,
            PartyInstance instance,
            List<Player> onlinePlayers,
            MinigameArena arena,
            int introSeconds,
            int endSeconds,
            String minigameId
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.events = events;
        this.bots = bots;
        this.instance = instance;
        this.onlinePlayers = List.copyOf(onlinePlayers);
        this.arena = arena;
        this.introSeconds = introSeconds;
        this.endSeconds = endSeconds;
        this.minigameId = minigameId == null ? "" : minigameId;
    }

    public JavaPlugin plugin() { return plugin; }
    public MessageService messages() { return messages; }
    public MinigameEventBus events() { return events; }
    public BotService bots() { return bots; }
    public PartyInstance instance() { return instance; }
    public List<Player> onlinePlayers() { return onlinePlayers; }
    public Optional<MinigameArena> arena() { return Optional.ofNullable(arena); }
    public int introSeconds() { return introSeconds; }
    public int endSeconds() { return endSeconds; }
    public String minigameId() { return minigameId; }
}
