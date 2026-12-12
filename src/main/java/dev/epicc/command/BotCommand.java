package dev.epicc.command;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** {@code /partyadmin bot}: spawn and remove bots by hand, for testing a game without other people. */
final class BotCommand {

    private static final List<String> ACTIONS = List.of("spawn", "remove", "list");

    private final BotService bots;
    private final MessageService messages;

    BotCommand(BotService bots, MessageService messages) {
        this.bots = bots;
        this.messages = messages;
    }

    void handle(CommandSender sender, String[] args) {
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case "spawn" -> spawn(sender, args);
            case "remove" -> remove(sender, args);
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
        if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
            return Stream.concat(Stream.of("all"), bots.names().stream()).toList();
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("spawn")) {
            return Bukkit.getWorlds().stream().map(World::getName).toList();
        }
        return List.of();
    }
}
