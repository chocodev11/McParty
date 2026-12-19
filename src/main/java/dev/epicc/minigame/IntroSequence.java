package dev.epicc.minigame;

import dev.epicc.config.MessageService;
import dev.epicc.sound.Sfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

/**
 * INTRO phase shared by every minigame: a framed Cytooxien-style rules card goes to chat and
 * players stay frozen while a title with the minigame icon counts down to GO.
 */
public final class IntroSequence {

    /** The last three counts climb the scale toward the GO, indexed by seconds left minus one. */
    private static final float[] COUNT_PITCH = {1.26f, 1.122f, 1.0f};
    private static final Title.Times COUNT_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200));
    private static final Title.Times GO_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(300));

    private IntroSequence() {
    }

    /**
     * @param onGo     starts the game's LIVE logic; every timer of the game counts from here
     * @param rulesKey message with the rules box, sent once to every player
     */
    public static void run(
            MatchScope scope,
            String displayName,
            Runnable onGo,
            String rulesKey,
            TagResolver... placeholders
    ) {
        for (Player player : scope.onlinePlayers()) {
            player.sendMessage(Component.empty());
        }
        scope.broadcast(rulesKey, placeholders);
        for (Player player : scope.onlinePlayers()) {
            player.sendMessage(Component.empty());
        }
        int seconds = scope.introSeconds();
        if (seconds <= 0) {
            onGo.run();
            return;
        }

        scope.freeze();
        for (int elapsed = 0; elapsed < seconds; elapsed++) {
            int left = seconds - elapsed;
            scope.later(elapsed * 20L, () -> countdown(scope, displayName, left));
        }
        scope.later(seconds * 20L, () -> {
            scope.unfreeze();
            MessageService messages = scope.messages();
            Title go = Title.title(
                    messages.get("minigame.intro-go-title", "name", displayName),
                    messages.get("minigame.intro-go-subtitle"),
                    GO_TIMES
            );
            for (Player player : scope.onlinePlayers()) {
                player.showTitle(go);
            }
            scope.sounds().play(scope.onlinePlayers(), Sfx.MINIGAME_GO);
            onGo.run();
        });
    }

    private static void countdown(MatchScope scope, String displayName, int left) {
        MessageService messages = scope.messages();
        Title title = Title.title(
                messages.get("minigame.intro-title", "name", displayName),
                messages.get(
                        "minigame.intro-subtitle",
                        "name", displayName,
                        "seconds", Integer.toString(left)
                ),
                COUNT_TIMES
        );
        for (Player player : scope.onlinePlayers()) {
            player.showTitle(title);
        }
        if (left <= COUNT_PITCH.length) {
            scope.sounds().play(scope.onlinePlayers(), Sfx.MINIGAME_COUNTDOWN, COUNT_PITCH[left - 1]);
        }
    }
}
