package dev.epicc.command;

import dev.epicc.McPartyPlugin;
import dev.epicc.config.MessageService;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaMapStore;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.slime.SlimeWorldService;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * {@code /partyadmin map}: marks the arena of a marker-driven minigame in a hand-built world. Edits are stored at
 * once, but the game only picks them up with {@code apply} (or a reload), when the set is complete.
 */
final class ArenaMapCommand {

    private static final List<String> ACTIONS = List.of("create", "spawn", "pos1", "pos2", "marker", "undo", "name",
            "show", "apply", "delete");
    /** A game id, or {@code <game>@<variant>} for each further map; {@code .} would split the YAML path. */
    private static final Pattern KEY = Pattern.compile("[a-z0-9_]+(@[a-z0-9_]+)?");
    private static final int REACH = 8;

    private final McPartyPlugin plugin;
    private final ArenaMapStore maps;
    private final MinigameManager minigames;
    private final SlimeWorldService slime;
    private final MessageService messages;
    /** Corners per player, keyed by map id and position; kept so that one of them can be moved on its own. */
    private final Map<UUID, Map<String, Location>> corners = new HashMap<>();

    ArenaMapCommand(McPartyPlugin plugin, ArenaMapStore maps, MinigameManager minigames, SlimeWorldService slime,
                    MessageService messages) {
        this.plugin = plugin;
        this.maps = maps;
        this.minigames = minigames;
        this.slime = slime;
        this.messages = messages;
    }

    void handle(Player player, String[] args) {
        if (args.length >= 2 && args[1].equalsIgnoreCase("list")) {
            list(player);
            return;
        }
        if (args.length < 3) {
            messages.send(player, "admin.map-usage");
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (!KEY.matcher(id).matches() || !plugin.acceptsMap(id)) {
            messages.send(player, "admin.map-unknown-game", "id", id, "ids", String.join(", ", plugin.storedMapGames()));
            return;
        }
        String action = args[2].toLowerCase(Locale.ROOT);
        ArenaMap map = maps.get(id).orElse(null);
        if (action.equals("create")) {
            create(player, id, map, args);
            return;
        }
        if (map == null) {
            messages.send(player, "admin.map-missing", "id", id);
            return;
        }
        switch (action) {
            case "show" -> show(player, map);
            case "apply" -> apply(player, id);
            case "name" -> {
                if (args.length < 4) {
                    messages.send(player, "admin.map-usage");
                    return;
                }
                String name = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                maps.put(map.withName(name));
                messages.send(player, "admin.map-named", "id", id, "name", name);
            }
            case "delete" -> {
                maps.delete(id);
                corners.values().forEach(chosen -> chosen.keySet().removeAll(List.of(id + "pos1", id + "pos2")));
                plugin.registerGame(map.gameId());
                messages.send(player, "admin.map-deleted", "id", id);
            }
            case "spawn", "pos1", "pos2", "marker", "undo" -> {
                if (!player.getWorld().getName().equals(map.setupWorld())) {
                    messages.send(player, "admin.map-wrong-world", "id", id, "world", map.setupWorld());
                    return;
                }
                edit(player, map, action, args);
            }
            default -> messages.send(player, "admin.map-usage");
        }
    }

    private void create(Player player, String id, ArenaMap existing, String[] args) {
        if (args.length < 4) {
            messages.send(player, "admin.map-usage");
        } else if (existing != null) {
            messages.send(player, "admin.map-exists", "id", id);
        } else {
            maps.put(ArenaMap.empty(id, player.getWorld().getName(), args[3]));
            messages.send(player, "admin.map-created", "id", id, "template", args[3]);
        }
    }

    private void edit(Player player, ArenaMap map, String action, String[] args) {
        switch (action) {
            case "spawn" -> {
                Location at = player.getLocation();
                maps.put(map.withSpawn(at.getX(), at.getY(), at.getZ(), at.getYaw(), at.getPitch()));
                messages.send(player, "admin.map-spawn-set", "id", map.id());
            }
            case "pos1", "pos2" -> corner(player, map, action);
            case "marker" -> {
                if (args.length < 4) {
                    messages.send(player, "admin.map-usage");
                    return;
                }
                addMarker(player, map, args[3].toLowerCase(Locale.ROOT),
                        args.length >= 5 && args[4].equalsIgnoreCase("block"));
            }
            default -> {
                String kind = args.length >= 4 ? args[3].toLowerCase(Locale.ROOT) : null;
                ArenaMap undone = map.withoutLast(kind);
                if (undone.markers().size() == map.markers().size()) {
                    messages.send(player, "admin.map-nothing-to-undo", "id", map.id());
                    return;
                }
                maps.put(undone);
                messages.send(player, "admin.map-undone", "id", map.id(),
                        "count", Integer.toString(undone.markers().size()));
            }
        }
    }

    /** The boundary is written as soon as both corners are known. */
    private void corner(Player player, ArenaMap map, String action) {
        Map<String, Location> chosen = corners.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>());
        chosen.put(map.id() + action, player.getLocation());
        Location first = chosen.get(map.id() + "pos1");
        Location second = chosen.get(map.id() + "pos2");
        if (first == null || second == null) {
            messages.send(player, "admin.map-corner-set", "id", map.id(), "position", action);
            return;
        }
        maps.put(map.withBoundary(first.getBlockX(), first.getBlockY(), first.getBlockZ(),
                second.getBlockX(), second.getBlockY(), second.getBlockZ()));
        messages.send(player, "admin.map-boundary-set", "id", map.id());
    }

    /** At the player's feet, or with {@code block} on the block they look at, such as a chest. */
    private void addMarker(Player player, ArenaMap map, String kind, boolean onBlock) {
        Block block = onBlock ? player.getTargetBlockExact(REACH) : player.getLocation().getBlock();
        if (block == null) {
            messages.send(player, "admin.map-no-block");
            return;
        }
        double y = onBlock ? block.getY() : player.getLocation().getY();
        ArenaMap marked = map.withMarker(new Marker(kind, block.getX() + 0.5, y, block.getZ() + 0.5,
                Math.round(player.getYaw())));
        maps.put(marked);
        messages.send(player, "admin.map-marker-added", "id", map.id(), "kind", kind,
                "count", Integer.toString(marked.markers(kind).size()));
    }

    private void apply(Player player, String id) {
        plugin.registerGame(ArenaMap.gameId(id));
        boolean playable = minigames.registry().map(id).isPresent();
        messages.send(player, playable ? "admin.map-applied" : "admin.map-not-playable", "id", id);
    }

    private void show(Player player, ArenaMap map) {
        Map<String, Integer> counts = new TreeMap<>();
        map.markers().forEach(marker -> counts.merge(marker.kind(), 1, Integer::sum));
        StringBuilder kinds = new StringBuilder();
        counts.forEach((kind, count) -> kinds.append(kinds.isEmpty() ? "" : ", ").append(kind).append(" ×").append(count));
        messages.send(player, "admin.map-entry",
                MessageService.ph("id", map.id()),
                MessageService.ph("name", map.name().isEmpty() ? "-" : map.name()),
                MessageService.ph("template", map.arena().template()),
                MessageService.ph("world", map.setupWorld()),
                MessageService.ph("arena", Boolean.toString(map.arena().isValid())),
                MessageService.ph("markers", kinds.isEmpty() ? "-" : kinds.toString()),
                MessageService.ph("playable", Boolean.toString(minigames.registry().map(map.id()).isPresent())));
    }

    private void list(Player player) {
        if (maps.all().isEmpty()) {
            messages.send(player, "admin.map-none");
            return;
        }
        maps.all().forEach(map -> show(player, map));
    }

    /** Suggestions for the last argument, unfiltered; {@code args[0]} is {@code map}. */
    List<String> complete(String[] args) {
        if (args.length == 2) {
            return Stream.of(Stream.of("list"), plugin.storedMapGames().stream(), maps.all().stream().map(ArenaMap::id))
                    .flatMap(Function.identity()).distinct().toList();
        }
        if (args.length == 3) {
            return ACTIONS;
        }
        String action = args[2].toLowerCase(Locale.ROOT);
        if (args.length == 4 && action.equals("create")) {
            return slime.listTemplates();
        }
        if (args.length == 4 && (action.equals("marker") || action.equals("undo"))) {
            return maps.get(args[1]).map(map -> map.markers().stream().map(Marker::kind).distinct().toList())
                    .orElse(List.of());
        }
        return args.length == 5 && action.equals("marker") ? List.of("block") : List.of();
    }
}
