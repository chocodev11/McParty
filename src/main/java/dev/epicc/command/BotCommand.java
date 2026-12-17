package dev.epicc.command;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaTransitions;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.party.PartyManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** {@code /partyadmin bot}: spawn and remove bots by hand, for testing a game without other people. */
final class BotCommand {

    private static final List<String> ACTIONS = List.of("spawn", "remove", "list", "walk", "match", "game");

    private final BotService bots;
    private final PartyManager parties;
    private final MinigameManager minigames;
    private final MessageService messages;

    BotCommand(BotService bots, PartyManager parties, MinigameManager minigames, MessageService messages) {
        this.bots = bots;
        this.parties = parties;
        this.minigames = minigames;
        this.messages = messages;
    }

    void handle(CommandSender sender, String[] args) {
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case "spawn" -> spawn(sender, args);
            case "remove" -> remove(sender, args);
            case "walk" -> walk(sender, args);
            case "match" -> match(sender, args);
            case "game" -> game(sender, args);
            case "list" -> messages.send(sender, "admin.bot-list",
                    "names", bots.names().isEmpty() ? "-" : String.join(", ", bots.names()));
            default -> messages.send(sender, "admin.bot-usage");
        }
    }

    /** {@code spawn [name] [world x y z]}; a player may leave the place out to stand in for it. */
    private void spawn(CommandSender sender, String[] args) {
        String name = args.length >= 3 ? args[2] : bots.freeName();
        Location at = args.length >= 7 ? location(args) : sender instanceof Player player ? player.getLocation() : null;
        if (at == null || bots.spawn(name, at).isEmpty()) {
            messages.send(sender, "admin.bot-spawn-failed", "name", name);
            return;
        }
        messages.send(sender, "admin.bot-spawned", "name", name);
    }

    private Location location(String[] args) {
        World world = Bukkit.getWorld(args[3]);
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(args[4]), Double.parseDouble(args[5]),
                    Double.parseDouble(args[6]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** {@code walk <name> <x> <z>}: a bot runs to a point on the ground and waits there. */
    private void walk(CommandSender sender, String[] args) {
        if (args.length < 5 || bots.idOf(args[2]).isEmpty()) {
            messages.send(sender, "admin.bot-usage");
            return;
        }
        try {
            double x = Double.parseDouble(args[3]);
            double z = Double.parseDouble(args[4]);
            bots.think(bots.idOf(args[2]).get(), body -> body.walkTo(x, z, true));
        } catch (NumberFormatException e) {
            messages.send(sender, "admin.bot-usage");
        }
    }

    /** {@code match [count]}: a party of only bots that starts at once, to watch a game play itself. */
    private void match(CommandSender sender, String[] args) {
        try {
            int count = args.length >= 3 ? Integer.parseInt(args[2]) : 4;
            parties.startBotMatch(count).ifPresent(sender::sendMessage);
        } catch (NumberFormatException e) {
            messages.send(sender, "admin.bot-usage");
        }
    }

    /**
     * {@code game <id> [count]}: one minigame with that many bots, plus the sender if they are a player. The bots
     * leave and the player returns before the arena is unloaded.
     */
    private void game(CommandSender sender, String[] args) {
        Optional<Minigame> game = args.length >= 3 ? minigames.registry().get(args[2]) : Optional.empty();
        if (game.isEmpty()) {
            messages.send(sender, "admin.bot-usage");
            return;
        }
        int count;
        try {
            count = args.length >= 4 ? Integer.parseInt(args[3]) : 3;
        } catch (NumberFormatException e) {
            messages.send(sender, "admin.bot-usage");
            return;
        }
        Location home = sender instanceof Player player ? player.getLocation() : Bukkit.getWorlds().getFirst().getSpawnLocation();
        List<Player> players = new ArrayList<>();
        if (sender instanceof Player player) {
            players.add(player);
        }
        for (int i = 0; i < count; i++) {
            bots.spawn(bots.freeName(), home).ifPresent(players::add);
        }
        ArenaTransitions transitions = new ArenaTransitions(
                (arena, entered) -> {
                    players.forEach(player -> player.teleport(arena.playArea().spawn()));
                    entered.run();
                },
                left -> {
                    players.forEach(player -> {
                        if (bots.isBot(player)) {
                            bots.remove(player.getUniqueId());
                        } else {
                            player.teleport(home);
                        }
                    });
                    left.run();
                });
        minigames.createRunner().run(game.get(), null, players, transitions,
                result -> messages.send(sender, "admin.minigame-test-done", "player", game.get().displayName()));
    }

    private void remove(CommandSender sender, String[] args) {
        if (args.length < 3) {
            messages.send(sender, "admin.bot-usage");
            return;
        }
        var targets = args[2].equalsIgnoreCase("all") ? bots.all() : bots.idOf(args[2]).stream().toList();
        targets.forEach(bots::remove);
        messages.send(sender, "admin.bot-removed", "count", Integer.toString(targets.size()));
    }

    /** Suggestions for the last argument, unfiltered; {@code args[0]} is {@code bot}. */
    List<String> complete(String[] args) {
        if (args.length == 2) {
            return ACTIONS;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("game")) {
            return minigames.registry().ids();
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
            return Stream.concat(Stream.of("all"), bots.names().stream()).toList();
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("spawn")) {
            return Bukkit.getWorlds().stream().map(World::getName).toList();
        }
        return List.of();
    }
}
