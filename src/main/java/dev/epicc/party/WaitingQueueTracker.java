package dev.epicc.party;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.sound.Sfx;
import dev.epicc.sound.SoundService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Manages waiting-room boss bars and Cytooxien-style dynamic auto-start countdowns for
 * hostless matchmade parties.
 */
final class WaitingQueueTracker {

    private final JavaPlugin plugin;
    private final PluginConfig config;
    private final MessageService messages;
    private final SoundService sounds;
    private final BotService bots;
    private final Map<UUID, QueueCountdown> countdowns = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> lobbyBars = new ConcurrentHashMap<>();

    WaitingQueueTracker(JavaPlugin plugin, PluginConfig config, MessageService messages, SoundService sounds,
                        BotService bots) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.sounds = sounds;
        this.bots = bots;
    }

    void sync(PartyInstance instance, Consumer<PartyInstance> startAction) {
        if (instance == null || instance.state() != PartyState.WAITING) {
            if (instance != null) {
                clearParty(instance);
            }
            return;
        }
        if (!hasHuman(instance)) {
            cancelCountdown(instance.id(), false, instance);
            return;
        }

        if (instance.hostId().isPresent()) {
            cancelCountdown(instance.id(), false, instance);
            showWaitingBar(instance, messages.bossPanel(messages.get(
                    "party.queue-bar-host",
                    "id", instance.shortId(),
                    "count", Integer.toString(instance.playerCount()),
                    "max", Integer.toString(instance.settings().maxPlayers())
            )), 0.0f, BossBar.Color.WHITE);
            return;
        }

        int count = instance.playerCount();
        int min = instance.settings().minPlayers();
        int max = instance.settings().maxPlayers();
        if (!config.autoStartEnabled() || count < min) {
            cancelCountdown(instance.id(), true, instance);
            showWaitingBar(instance, messages.bossPanel(messages.get(
                    "party.queue-bar-waiting",
                    "count", Integer.toString(count),
                    "min", Integer.toString(min),
                    "max", Integer.toString(max)
            )), 0.0f, BossBar.Color.WHITE);
            return;
        }

        int target = targetWaitSeconds(count, min, max);
        QueueCountdown existing = countdowns.get(instance.id());
        if (existing != null) {
            if (target < existing.secondsLeft) {
                existing.secondsLeft = target;
                existing.totalSeconds = Math.max(target, existing.totalSeconds);
                updateCountdownBar(instance, existing);
            }
            return;
        }

        QueueCountdown countdown = new QueueCountdown(target, target);
        countdowns.put(instance.id(), countdown);
        updateCountdownBar(instance, countdown);
        countdown.task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (instance.state() != PartyState.WAITING || !hasHuman(instance)
                    || instance.playerCount() < instance.settings().minPlayers()) {
                sync(instance, startAction);
                return;
            }
            countdown.secondsLeft--;
            if (countdown.secondsLeft <= 0) {
                countdowns.remove(instance.id());
                countdown.cancel();
                clearPartyBars(instance);
                startAction.accept(instance);
                return;
            }
            updateCountdownBar(instance, countdown);
            if (countdown.secondsLeft <= 5) {
                float pitch = 1.0f + (5 - countdown.secondsLeft) * 0.1f;
                for (PartyPlayer pp : instance.players()) {
                    Player p = onlineHuman(pp.uuid());
                    if (p != null) {
                        sounds.play(p, Sfx.LOBBY_QUEUE_TICK, pitch);
                    }
                }
            }
        }, 20L, 20L);
    }

    void clearPlayer(Player player) {
        if (player == null) {
            return;
        }
        BossBar bar = lobbyBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
    }

    void clearParty(PartyInstance instance) {
        if (instance == null) {
            return;
        }
        cancelCountdown(instance.id(), false, instance);
        clearPartyBars(instance);
    }

    void shutdown() {
        for (QueueCountdown countdown : countdowns.values()) {
            countdown.cancel();
        }
        countdowns.clear();
        for (Map.Entry<UUID, BossBar> entry : lobbyBars.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                player.hideBossBar(entry.getValue());
            }
        }
        lobbyBars.clear();
    }

    private void updateCountdownBar(PartyInstance instance, QueueCountdown countdown) {
        showWaitingBar(instance, messages.bossPanel(messages.get(
                "party.queue-bar-countdown",
                "seconds", Integer.toString(countdown.secondsLeft),
                "count", Integer.toString(instance.playerCount()),
                "max", Integer.toString(instance.settings().maxPlayers())
        )), 0.0f, BossBar.Color.WHITE);
    }

    private void showWaitingBar(PartyInstance instance, Component name, float progress, BossBar.Color color) {
        for (PartyPlayer pp : instance.players()) {
            Player player = onlineHuman(pp.uuid());
            if (player == null) {
                continue;
            }
            BossBar bar = lobbyBars.get(player.getUniqueId());
            if (bar == null) {
                bar = BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS);
                lobbyBars.put(player.getUniqueId(), bar);
                player.showBossBar(bar);
            } else {
                bar.name(name);
                bar.progress(progress);
                bar.color(color);
            }
        }
    }

    private void clearPartyBars(PartyInstance instance) {
        for (PartyPlayer pp : instance.players()) {
            Player player = plugin.getServer().getPlayer(pp.uuid());
            if (player != null) {
                clearPlayer(player);
            } else {
                lobbyBars.remove(pp.uuid());
            }
        }
    }

    private void cancelCountdown(UUID partyId, boolean notifyIfCancelled, PartyInstance instance) {
        QueueCountdown removed = countdowns.remove(partyId);
        if (removed != null) {
            removed.cancel();
            if (notifyIfCancelled && instance != null) {
                instance.broadcast(messages.get("party.auto-start-cancelled"));
            }
        }
    }

    private int targetWaitSeconds(int count, int min, int max) {
        if (count >= max) {
            return config.autoStartFullSeconds();
        }
        int halfThreshold = Math.max(min + 1, (max + 1) / 2);
        if (count >= halfThreshold) {
            return config.autoStartHalfFullSeconds();
        }
        return config.autoStartWaitSeconds();
    }

    private boolean hasHuman(PartyInstance instance) {
        for (PartyPlayer pp : instance.players()) {
            if (!bots.isBot(pp.uuid())) {
                return true;
            }
        }
        return false;
    }

    private Player onlineHuman(UUID playerId) {
        if (bots.isBot(playerId)) {
            return null;
        }
        Player p = plugin.getServer().getPlayer(playerId);
        return p != null && p.isOnline() ? p : null;
    }

    private static final class QueueCountdown {
        int secondsLeft;
        int totalSeconds;
        BukkitTask task;

        QueueCountdown(int secondsLeft, int totalSeconds) {
            this.secondsLeft = secondsLeft;
            this.totalSeconds = Math.max(1, totalSeconds);
        }

        void cancel() {
            if (task != null) {
                task.cancel();
                task = null;
            }
        }
    }
}
