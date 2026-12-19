package dev.epicc.command;

import dev.epicc.McPartyPlugin;
import dev.epicc.board.BoardSlot;
import dev.epicc.board.BoardSlotRegistry;
import dev.epicc.board.BoardSpaceLayout;
import dev.epicc.board.BoardSpaceType;
import dev.epicc.board.recap.RecapScene;
import dev.epicc.bot.BotService;
import dev.epicc.board.setup.PathSetupService;
import dev.epicc.config.MessageService;
import dev.epicc.config.PluginConfig;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.minigame.ElytraCourse;
import dev.epicc.minigame.ElytraCourseStore;
import dev.epicc.minigame.ElytraDemoCourse;
import dev.epicc.minigame.ElytraRing;
import dev.epicc.minigame.ArenaMap;
import dev.epicc.minigame.ArenaMapStore;
import dev.epicc.minigame.HotPotatoMinigame;
import dev.epicc.minigame.HotPotatoPlaza;
import dev.epicc.minigame.Minigame;
import dev.epicc.minigame.MinigameArenaSpec;
import dev.epicc.minigame.MinigameManager;
import dev.epicc.minigame.ColorChaosMinigame;
import dev.epicc.minigame.ColorChaosSettings;
import dev.epicc.minigame.SpleefMinigame;
import dev.epicc.minigame.SpleefPlatform;
import dev.epicc.minigame.SpleefSettings;
import dev.epicc.minigame.greybox.ColorChaosHall;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.GreyboxMaps;
import dev.epicc.minigame.greybox.SpleefBowl;
import dev.epicc.minigame.greybox.VoxelPainter;
import dev.epicc.party.PartyInstance;
import dev.epicc.party.PartyManager;
import dev.epicc.slime.SlimeWorldService;
import dev.epicc.sound.SoundService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class PartyAdminCommand implements CommandExecutor, TabCompleter {

    private final McPartyPlugin plugin;
    private final BoardSlotRegistry slots;
    private final PathSetupService pathSetup;
    private final MessageService messages;
    private final SoundService sounds;
    private final SlimeWorldService slime;
    private final MinigameManager minigames;
    private final PluginConfig config;
    private final LobbyParkourService lobbyParkour;
    private final ElytraCourseStore elytraCourses;
    private final ArenaMapStore arenaMaps;
    private final ArenaMapCommand mapCommand;
    private final BotCommand botCommand;
    private final PartyManager parties;
    private final Map<UUID, RecapScene> recaps = new HashMap<>();
    private final Map<UUID, Location> elytraPos1 = new HashMap<>();
    private final Map<UUID, Location> elytraPos2 = new HashMap<>();
    private final Map<UUID, String> elytraPos1Course = new HashMap<>();
    private final Map<UUID, String> elytraPos2Course = new HashMap<>();

    public PartyAdminCommand(
            McPartyPlugin plugin,
            BoardSlotRegistry slots,
            PathSetupService pathSetup,
            MessageService messages,
            SoundService sounds,
            SlimeWorldService slime,
            MinigameManager minigames,
            PluginConfig config,
            LobbyParkourService lobbyParkour,
            ElytraCourseStore elytraCourses,
            ArenaMapStore arenaMaps,
            BotService bots,
            PartyManager parties
    ) {
        this.plugin = plugin;
        this.slots = slots;
        this.pathSetup = pathSetup;
        this.messages = messages;
        this.sounds = sounds;
        this.slime = slime;
        this.minigames = minigames;
        this.config = config;
        this.lobbyParkour = lobbyParkour;
        this.elytraCourses = elytraCourses;
        this.arenaMaps = arenaMaps;
        this.mapCommand = new ArenaMapCommand(plugin, arenaMaps, minigames, slime, messages);
        this.botCommand = new BotCommand(bots, parties, minigames, messages);
        this.parties = parties;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            try {
                plugin.reloadPluginConfig();
                messages.send(sender, "admin.reload-ok");
            } catch (Exception e) {
                plugin.getLogger().severe("Config reload failed: " + e.getMessage());
                e.printStackTrace();
                messages.send(sender, "admin.reload-failed");
            }
            return true;
        }

        if (args.length == 0) {
            help(sender);
            return true;
        }

        String group = args[0].toLowerCase(Locale.ROOT);
        if (group.equals("minigame") || group.equals("mg")) {
            handleMinigame(sender, args);
            return true;
        }
        if (group.equals("spleef")) {
            handleSpleef(sender, args);
            return true;
        }
        if (group.equals("colorchaos")) {
            handleColorChaos(sender, args);
            return true;
        }
        if (group.equals("hotpotato")) {
            handleHotPotato(sender, args);
            return true;
        }
        if (group.equals("greybox")) {
            handleGreybox(sender, args);
            return true;
        }
        if (group.equals("bot")) {
            botCommand.handle(sender, args);
            return true;
        }
        if (group.equals("elytra") && args.length >= 2 && args[1].equalsIgnoreCase("generate")) {
            handleElytraGenerate(sender, args);
            return true;
        }
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.players-only-except-reload");
            return true;
        }

        switch (group) {
            case "slot" -> handleSlot(player, args);
            case "path" -> handlePath(player, args);
            case "setlobby" -> setLobby(player);
            case "parkour" -> handleParkour(player, args);
            case "elytra" -> handleElytra(player, args);
            case "map" -> mapCommand.handle(player, args);
            case "recap" -> handleRecap(player, args);
            default -> help(player);
        }
        return true;
    }

    private void handleMinigame(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages.send(sender, "admin.minigame-usage");
            return;
        }
        String minigameId = args[1];
        Optional<Minigame> minigameOpt = minigames.registry().get(minigameId);
        if (minigameOpt.isEmpty()) {
            messages.send(sender, "admin.minigame-not-found", "id", minigameId);
            return;
        }

        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayer(args[2]);
            if (target == null || !target.isOnline()) {
                messages.send(sender, "admin.player-not-found", "name", args[2]);
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            messages.send(sender, "admin.minigame-player-required");
            return;
        }

        Minigame mg = minigameOpt.get();
        messages.send(sender, "admin.minigame-testing", "name", mg.displayName(), "player", target.getName());
        minigames.runSpecific(mg, List.of(target), target.getLocation(),
                result -> messages.send(sender, "admin.minigame-test-done", "player", target.getName()));
    }

    /** Creates the Color Chaos arena template (ground under the floor and the hall around it) and enables the game. */
    private void handleColorChaos(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("generate")) {
            messages.send(sender, "admin.colorchaos-usage");
            return;
        }
        if (!slime.isReady()) {
            messages.send(sender, "admin.spleef-slime-disabled");
            return;
        }
        ColorChaosSettings colorChaos = config.colorChaos();
        if (!colorChaos.isValid()) {
            messages.send(sender, "admin.colorchaos-invalid");
            return;
        }
        String template = colorChaos.arena().template();
        boolean overwrite = args.length >= 3 && args[2].equalsIgnoreCase("overwrite");
        if (!overwrite && slime.listTemplates().contains(template)) {
            messages.send(sender, "admin.spleef-template-exists", "template", template);
            return;
        }

        messages.send(sender, "admin.spleef-generating", "template", template);
        slime.generateTemplate(template, world -> {
            colorChaos.paintGround(world);
            VoxelPainter.paint(world, ColorChaosHall.build(colorChaos));
        }).whenComplete((ignored, error) -> {
            if (error == null) {
                plugin.registerGame(ColorChaosMinigame.ID);
                messages.send(sender, "admin.colorchaos-generated", "template", template);
            } else {
                messages.send(sender, "admin.spleef-generate-failed", "template", template);
            }
        });
    }

    /** Bakes the configured snow layers and the bowl around them into the Spleef template once; clones inherit them. */
    private void handleSpleef(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("generate")) {
            messages.send(sender, "admin.spleef-usage");
            return;
        }
        if (!slime.isReady()) {
            messages.send(sender, "admin.spleef-slime-disabled");
            return;
        }
        SpleefSettings spleef = config.spleef();
        SpleefPlatform platform = spleef.platform();
        if (!spleef.arena().isValid() || !platform.fits(spleef.arena())) {
            messages.send(sender, "admin.spleef-platform-invalid");
            return;
        }
        String template = spleef.arena().template();
        boolean overwrite = args.length >= 3 && args[2].equalsIgnoreCase("overwrite");
        if (!overwrite && slime.listTemplates().contains(template)) {
            messages.send(sender, "admin.spleef-template-exists", "template", template);
            return;
        }

        messages.send(sender, "admin.spleef-generating", "template", template);
        slime.generateTemplate(template, world -> {
            platform.paint(world);
            VoxelPainter.paint(world, SpleefBowl.build(spleef));
        }).whenComplete((ignored, error) -> {
            if (error == null) {
                plugin.registerGame(SpleefMinigame.ID);
                messages.send(sender, "admin.spleef-generated",
                        "template", template, "layers", Integer.toString(platform.layers()));
            } else {
                messages.send(sender, "admin.spleef-generate-failed", "template", template);
            }
        });
    }

    /** Bakes the greybox plaza into the Hot Potato arena template, centered on the configured spawn. */
    private void handleHotPotato(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("generate")) {
            messages.send(sender, "admin.hotpotato-usage");
            return;
        }
        MinigameArenaSpec arena = config.hotPotato().arena();
        if (!arena.isValid() || !HotPotatoPlaza.fits(arena)) {
            messages.send(sender, "admin.hotpotato-invalid");
            return;
        }
        HotPotatoPlaza plaza = new HotPotatoPlaza();
        generate(sender, arena.template(), args.length >= 3 && args[2].equalsIgnoreCase("overwrite"),
                world -> plaza.paint(world, arena), () -> {
                    plugin.registerGame(HotPotatoMinigame.ID);
                    messages.send(sender, "admin.hotpotato-generated", "template", arena.template());
                });
    }

    /** Bakes the demo perch and saves its ring line as course {@code demo}; activating it stays a separate step. */
    private void handleElytraGenerate(CommandSender sender, String[] args) {
        ElytraCourse course = ElytraDemoCourse.course();
        generate(sender, ElytraDemoCourse.TEMPLATE, args.length >= 3 && args[2].equalsIgnoreCase("overwrite"),
                ElytraDemoCourse::paint, () -> {
                    elytraCourses.put(course);
                    messages.send(sender, "admin.elytra-generated",
                            "id", course.id(), "template", ElytraDemoCourse.TEMPLATE,
                            "rings", Integer.toString(course.rings().size()));
                });
    }

    /**
     * {@code generate} bakes a demo map into its own arena template and stores its markers; {@code markers}
     * stores only the markers, for a template generated before or decorated by hand.
     */
    private void handleGreybox(CommandSender sender, String[] args) {
        if (args.length < 3 || !(args[1].equalsIgnoreCase("generate") || args[1].equalsIgnoreCase("markers"))) {
            messages.send(sender, "admin.greybox-usage", "ids", String.join(", ", GreyboxMaps.ids()));
            return;
        }
        Optional<GreyboxMap> found = GreyboxMaps.build(args[2].toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            messages.send(sender, "admin.greybox-unknown",
                    "id", args[2], "ids", String.join(", ", GreyboxMaps.ids()));
            return;
        }
        GreyboxMap map = found.get();
        if (args[1].equalsIgnoreCase("markers")) {
            storeGreyboxMarkers(sender, map);
            return;
        }
        generate(sender, map.template(), args.length >= 4 && args[3].equalsIgnoreCase("overwrite"),
                world -> VoxelPainter.paint(world, map.voxels()), () -> {
                    messages.send(sender, "admin.greybox-generated", "template", map.template());
                    storeGreyboxMarkers(sender, map);
                });
    }

    private void storeGreyboxMarkers(CommandSender sender, GreyboxMap map) {
        arenaMaps.put(ArenaMap.of(map));
        plugin.registerGame(ArenaMap.gameId(map.id()));
        boolean playable = minigames.registry().map(map.id()).isPresent();
        messages.send(sender, playable ? "admin.greybox-markers-saved" : "admin.greybox-markers-saved-off",
                "id", map.id(), "count", Integer.toString(map.markers().size()));
    }

    /** Shared tail of the new template generators: guards, existing-file check, build, then {@code onDone}. */
    private void generate(CommandSender sender, String template, boolean overwrite, Consumer<World> painter, Runnable onDone) {
        if (!slime.isReady()) {
            messages.send(sender, "admin.spleef-slime-disabled");
            return;
        }
        if (!overwrite && slime.listTemplates().contains(template)) {
            messages.send(sender, "admin.spleef-template-exists", "template", template);
            return;
        }

        messages.send(sender, "admin.spleef-generating", "template", template);
        slime.generateTemplate(template, painter).whenComplete((ignored, error) -> {
            if (error == null) {
                onDone.run();
            } else {
                messages.send(sender, "admin.spleef-generate-failed", "template", template);
            }
        });
    }

    private void handleSlot(Player player, String[] args) {
        if (args.length < 2) {
            messages.send(player, "admin.slot-usage");
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "delete" -> {
                if (args.length < 3) {
                    messages.send(player, "admin.slot-delete-usage");
                    return;
                }
                if (slots.delete(args[2])) {
                    messages.send(player, "admin.slot-deleted");
                } else {
                    messages.send(player, "admin.slot-not-found");
                }
            }
            case "list" -> {
                if (slots.all().isEmpty()) {
                    messages.send(player, "admin.slot-none");
                    return;
                }
                for (BoardSlot slot : slots.all()) {
                    String template = slot.slimeTemplate();
                    if (template == null || template.isBlank()) {
                        template = slime.defaultTemplate() + "*";
                    }
                    player.sendMessage(messages.get(
                            "admin.slot-entry",
                            "id", slot.id(),
                            "template", template,
                            "ready", Boolean.toString(slot.isReady()),
                            "free", Boolean.toString(slot.isFree()),
                            "path", Integer.toString(slot.path().size())
                    ));
                }
            }
            default -> messages.send(player, "admin.slot-usage-short");
        }
    }

    private void handlePath(Player player, String[] args) {
        if (args.length < 2) {
            messages.send(player, "admin.path-usage");
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        Optional<Component> err = switch (sub) {
            case "create" -> {
                if (args.length < 3) {
                    yield Optional.of(messages.get("admin.path-create-usage"));
                }
                yield pathSetup.start(player, args[2]);
            }
            case "undo" -> pathSetup.undo(player);
            case "end" -> pathSetup.end(player);
            case "remove" -> {
                if (args.length < 3) {
                    yield Optional.of(messages.get("admin.path-remove-usage"));
                }
                String id = args[2];
                if (slots.delete(id)) {
                    messages.send(player, "admin.path-removed", "name", id.toLowerCase(Locale.ROOT));
                    yield Optional.empty();
                }
                yield Optional.of(messages.get("admin.path-not-found", "name", id.toLowerCase(Locale.ROOT)));
            }
            case "slime" -> {
                if (args.length < 4) {
                    yield Optional.of(messages.get("admin.path-slime-usage"));
                }
                String pathId = args[2].toLowerCase(Locale.ROOT);
                String template = args[3].trim();
                if (slots.get(pathId).isEmpty()) {
                    yield Optional.of(messages.get("admin.path-not-found", "name", pathId));
                }
                List<String> available = slime.listTemplates();
                if (!available.contains(template) && available.stream().noneMatch(t -> t.equalsIgnoreCase(template))) {
                    yield Optional.of(messages.get("admin.path-slime-missing", "template", template));
                }
                // Use exact folder basename casing if present
                String resolved = available.stream()
                        .filter(t -> t.equalsIgnoreCase(template))
                        .findFirst()
                        .orElse(template);
                if (!slots.setSlimeTemplate(pathId, resolved)) {
                    yield Optional.of(messages.get("admin.path-not-found", "name", pathId));
                }
                messages.send(player, "admin.path-slime-set", "name", pathId, "template", resolved);
                yield Optional.empty();
            }
            default -> {
                messages.send(player, "admin.path-usage");
                yield Optional.empty();
            }
        };
        err.ifPresent(player::sendMessage);
    }

    private void handleElytra(Player player, String[] args) {
        if (args.length < 2) {
            messages.send(player, "admin.elytra-usage");
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> {
                if (args.length < 4) {
                    messages.send(player, "admin.elytra-create-usage");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                String template = args[3].trim();
                if (elytraCourses.create(id, player.getWorld().getName(), template)) {
                    messages.send(player, "admin.elytra-created", "id", id, "template", template);
                } else {
                    messages.send(player, "admin.elytra-create-failed", "id", id);
                }
            }
            case "delete" -> {
                if (args.length < 3) {
                    messages.send(player, "admin.elytra-delete-usage");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                if (elytraCourses.delete(id)) {
                    messages.send(player, "admin.elytra-deleted", "id", id);
                } else {
                    messages.send(player, "admin.elytra-not-found", "id", id);
                }
            }
            case "list" -> {
                if (elytraCourses.all().isEmpty()) {
                    messages.send(player, "admin.elytra-none");
                    return;
                }
                for (ElytraCourse course : elytraCourses.all()) {
                    messages.send(player, "admin.elytra-entry",
                            MessageService.ph("id", course.id()),
                            MessageService.ph("template", course.arenaSpec().template()),
                            MessageService.ph("rings", Integer.toString(course.rings().size())),
                            MessageService.ph("ready", Boolean.toString(course.isReady())),
                            MessageService.ph("active", Boolean.toString(course.id().equals(config.elytraCourseId()))));
                }
            }
            case "activate" -> {
                if (args.length < 3) {
                    messages.send(player, "admin.elytra-activate-usage");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                Optional<ElytraCourse> course = elytraCourses.get(id);
                if (course.isEmpty()) {
                    messages.send(player, "admin.elytra-not-found", "id", id);
                    return;
                }
                config.setElytraCourseId(id);
                plugin.reloadPluginConfig();
                messages.send(player, "admin.elytra-activated", "id", id);
            }
            case "spawn" -> {
                Optional<ElytraCourse> course = editableCourse(player, args);
                if (course.isEmpty()) {
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                elytraCourses.update(id, current -> current.withSpawn(player.getLocation()));
                messages.send(player, "admin.elytra-spawn-set", "id", id);
            }
            case "pos1", "pos2" -> {
                Optional<ElytraCourse> course = editableCourse(player, args);
                if (course.isEmpty()) {
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                Map<UUID, Location> selection = sub.equals("pos1") ? elytraPos1 : elytraPos2;
                Map<UUID, String> selectionCourse = sub.equals("pos1") ? elytraPos1Course : elytraPos2Course;
                selection.put(player.getUniqueId(), player.getLocation().clone());
                selectionCourse.put(player.getUniqueId(), id);
                messages.send(player, "admin.elytra-position-set", "position", sub, "id", id);
            }
            case "boundary" -> {
                if (args.length < 3) {
                    messages.send(player, "admin.elytra-course-required");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                Optional<ElytraCourse> course = elytraCourses.get(id);
                Location first = elytraPos1.get(player.getUniqueId());
                Location second = elytraPos2.get(player.getUniqueId());
                if (course.isEmpty()) {
                    messages.send(player, "admin.elytra-not-found", "id", id);
                } else if (first == null || second == null
                        || !id.equals(elytraPos1Course.get(player.getUniqueId()))
                        || !id.equals(elytraPos2Course.get(player.getUniqueId()))) {
                    messages.send(player, "admin.elytra-boundary-required");
                } else if (!sameWorld(course.get(), first) || !sameWorld(course.get(), second)) {
                    messages.send(player, "admin.elytra-wrong-world", "world", course.get().setupWorldName());
                } else {
                    elytraCourses.update(id, current -> current.withBoundary(first, second));
                    messages.send(player, "admin.elytra-boundary-set", "id", id);
                }
            }
            case "ring", "finish" -> {
                Optional<ElytraCourse> course = editableCourse(player, args);
                if (course.isEmpty()) {
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                double radius = config.elytraDefaultRingRadius();
                double shift = 0.0;
                try {
                    if (args.length >= 4) {
                        radius = Double.parseDouble(args[3]);
                    }
                    if (args.length >= 5) {
                        shift = Double.parseDouble(args[4]);
                    }
                } catch (NumberFormatException exception) {
                    radius = Double.NaN;
                }
                ElytraRing ring = ElytraRing.from(player.getEyeLocation(), radius, shift);
                if (!ring.isValid()) {
                    messages.send(player, "admin.elytra-invalid-ring");
                    return;
                }
                elytraCourses.update(id, current -> current.withRing(ring));
                messages.send(player, sub.equals("finish")
                        ? "admin.elytra-finish-added"
                        : "admin.elytra-ring-added", "id", id,
                        "count", Integer.toString(course.get().rings().size() + 1));
            }
            case "undo" -> {
                if (args.length < 3) {
                    messages.send(player, "admin.elytra-course-required");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                Optional<ElytraCourse> course = elytraCourses.get(id);
                if (course.isEmpty()) {
                    messages.send(player, "admin.elytra-not-found", "id", id);
                } else if (course.get().rings().isEmpty()) {
                    messages.send(player, "admin.elytra-no-rings");
                } else {
                    elytraCourses.update(id, ElytraCourse::withoutLastRing);
                    messages.send(player, "admin.elytra-ring-removed", "id", id);
                }
            }
            default -> messages.send(player, "admin.elytra-usage");
        }
    }

    private Optional<ElytraCourse> editableCourse(Player player, String[] args) {
        if (args.length < 3) {
            messages.send(player, "admin.elytra-course-required");
            return Optional.empty();
        }
        String id = args[2].toLowerCase(Locale.ROOT);
        Optional<ElytraCourse> course = elytraCourses.get(id);
        if (course.isEmpty()) {
            messages.send(player, "admin.elytra-not-found", "id", id);
            return Optional.empty();
        }
        if (!player.getWorld().getName().equals(course.get().setupWorldName())) {
            messages.send(player, "admin.elytra-wrong-world", "world", course.get().setupWorldName());
            return Optional.empty();
        }
        return course;
    }

    private static boolean sameWorld(ElytraCourse course, Location location) {
        return location.getWorld() != null
                && location.getWorld().getName().equals(course.setupWorldName());
    }

    private void handleParkour(Player player, String[] args) {
        if (args.length < 2) {
            messages.send(player, "admin.parkour-usage");
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "start" -> {
                if (lobbyParkour.configureStart(player)) {
                    messages.send(player, "admin.parkour-start-set");
                } else {
                    messages.send(player, "admin.parkour-pressure-plate-required");
                }
            }
            case "checkpoint" -> {
                if (lobbyParkour.addCheckpoint(player)) {
                    messages.send(player, "admin.parkour-checkpoint-added", "count",
                            Integer.toString(config.lobbyParkour().checkpoints().size()));
                } else {
                    messages.send(player, "admin.parkour-pressure-plate-required");
                }
            }
            case "goal" -> {
                lobbyParkour.configureGoal(player);
                messages.send(player, "admin.parkour-goal-set");
            }
            case "leaderboard" -> {
                lobbyParkour.configureLeaderboard(player);
                messages.send(player, "admin.parkour-leaderboard-set");
            }
            case "remove-checkpoint" -> {
                if (args.length < 3 || !args[2].matches("\\d+")) {
                    messages.send(player, "admin.parkour-remove-checkpoint-usage");
                    return;
                }
                int index = Integer.parseInt(args[2]) - 1;
                if (config.removeLobbyParkourCheckpoint(index)) {
                    messages.send(player, "admin.parkour-checkpoint-removed", "index", args[2]);
                } else {
                    messages.send(player, "admin.parkour-checkpoint-not-found", "index", args[2]);
                }
            }
            case "clear" -> {
                lobbyParkour.clear(player);
                messages.send(player, "admin.parkour-cleared");
            }
            default -> messages.send(player, "admin.parkour-usage");
        }
    }

    private void setLobby(Player player) {
        config.setLobbySpawn(player.getLocation());
        messages.send(player, "admin.lobby-spawn-set");
    }

    /** Plays the round recap for the caller alone, with random moves on a board: the party's, the named one or the first. */
    private void handleRecap(Player player, String[] args) {
        if (args.length < 2 || !args[1].equalsIgnoreCase("test")) {
            messages.send(player, "admin.help-recap");
            return;
        }
        Optional<BoardSlot> board = args.length >= 3
                ? slots.get(args[2])
                : parties.instanceOf(player.getUniqueId()).map(PartyInstance::slot)
                        .or(() -> slots.all().stream().filter(BoardSlot::isReady).min(Comparator.comparing(BoardSlot::id)));
        if (board.isEmpty() || board.get().path().size() < 2) {
            messages.send(player, "admin.recap-no-board");
            return;
        }
        int count = 8;
        if (args.length >= 4) {
            try {
                count = Math.clamp(Integer.parseInt(args[3]), 1, 16);
            } catch (NumberFormatException e) {
                messages.send(player, "admin.help-recap");
                return;
            }
        }
        BoardSlot slot = board.get();
        int size = slot.path().size();
        BoardSpaceLayout spaces = BoardSpaceLayout.generate(size, slot.id().hashCode(), true);

        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Player> faces = new ArrayList<>(Bukkit.getOnlinePlayers());
        faces.remove(player);
        faces.addFirst(player);
        List<RecapScene.Token> tokens = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            // The second token shares the first one's start and the third stays put, so both cases show up
            int from = i == 1 ? tokens.getFirst().from() : random.nextInt(Math.max(1, size - 14));
            int roll = i == 2 ? 0 : random.nextInt(-3, 13);
            int to = Math.clamp(from + roll, 0, size - 1);
            Player face = faces.get(i % faces.size());
            Component head = Component.object(ObjectContents.playerHead(face.getPlayerProfile())).color(NamedTextColor.WHITE);
            tokens.add(new RecapScene.Token(face.getUniqueId(), head, from, to));
        }
        tokens.sort(Comparator.comparingInt(RecapScene.Token::to));
        List<Integer> normal = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            if (spaces.typeAt(i) == BoardSpaceType.NORMAL) {
                normal.add(i);
            }
        }
        int star = normal.isEmpty() ? -1 : normal.get(random.nextInt(normal.size()));

        RecapScene running = recaps.remove(player.getUniqueId());
        if (running != null) {
            running.cancel();
        }
        UUID id = player.getUniqueId();
        recaps.put(id, RecapScene.play(plugin, messages, sounds, List.of(player), spaces, star, tokens,
                messages.get("board.recap-round", "round", "1"), () -> recaps.remove(id)));
        messages.send(player, "admin.recap-started", "board", slot.id(), "count", Integer.toString(count));
    }

    private void help(CommandSender sender) {
        messages.send(sender, "admin.help-path");
        messages.send(sender, "admin.help-slot");
        messages.send(sender, "admin.help-minigame");
        messages.send(sender, "admin.help-spleef");
        messages.send(sender, "admin.help-colorchaos");
        messages.send(sender, "admin.help-hotpotato");
        messages.send(sender, "admin.help-greybox");
        messages.send(sender, "admin.help-map");
        messages.send(sender, "admin.help-recap");
        messages.send(sender, "admin.help-bot");
        messages.send(sender, "admin.help-setlobby");
        messages.send(sender, "admin.help-parkour");
        messages.send(sender, "admin.help-elytra");
        messages.send(sender, "admin.help-reload");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(List.of("slot", "path", "setlobby", "parkour", "elytra", "minigame", "spleef", "colorchaos", "hotpotato", "greybox", "map", "bot", "recap", "reload"), args[0]);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("bot")) {
            return filter(botCommand.complete(args), args[args.length - 1]);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("map")) {
            return filter(mapCommand.complete(args), args[args.length - 1]);
        }
        if (args.length == 2) {
            String g = args[0].toLowerCase(Locale.ROOT);
            if (g.equals("slot")) {
                return filter(List.of("list", "delete"), args[1]);
            }
            if (g.equals("path")) {
                return filter(List.of("create", "undo", "end", "remove", "slime"), args[1]);
            }
            if (g.equals("parkour")) {
                return filter(List.of("start", "checkpoint", "goal", "leaderboard", "remove-checkpoint", "clear"), args[1]);
            }
            if (g.equals("elytra")) {
                return filter(List.of("create", "delete", "list", "activate", "spawn", "pos1", "pos2",
                        "boundary", "ring", "finish", "undo", "generate"), args[1]);
            }
            if (g.equals("minigame") || g.equals("mg")) {
                return filter(minigames.registry().ids(), args[1]);
            }
            if (g.equals("spleef") || g.equals("colorchaos") || g.equals("hotpotato")) {
                return filter(List.of("generate"), args[1]);
            }
            if (g.equals("greybox")) {
                return filter(List.of("generate", "markers"), args[1]);
            }
            if (g.equals("recap")) {
                return filter(List.of("test"), args[1]);
            }
            return List.of();
        }
        if (args.length == 3) {
            String g = args[0].toLowerCase(Locale.ROOT);
            String s = args[1].toLowerCase(Locale.ROOT);
            if ((g.equals("slot") && s.equals("delete"))
                    || (g.equals("path") && (s.equals("remove") || s.equals("slime")))
                    || (g.equals("recap") && s.equals("test"))) {
                List<String> ids = slots.all().stream().map(BoardSlot::id).sorted().collect(Collectors.toCollection(ArrayList::new));
                return filter(ids, args[2]);
            }
            if ((g.equals("spleef") || g.equals("colorchaos") || g.equals("hotpotato") || g.equals("elytra"))
                    && s.equals("generate")) {
                return filter(List.of("overwrite"), args[2]);
            }
            if (g.equals("greybox") && (s.equals("generate") || s.equals("markers"))) {
                return filter(GreyboxMaps.ids(), args[2]);
            }
            if (g.equals("minigame") || g.equals("mg")) {
                List<String> names = Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                return filter(names, args[2]);
            }
            if (g.equals("elytra") && !s.equals("create")) {
                List<String> ids = elytraCourses.all().stream().map(ElytraCourse::id).toList();
                return filter(ids, args[2]);
            }
            if (g.equals("parkour") && s.equals("remove-checkpoint")) {
                List<String> indices = new ArrayList<>();
                for (int i = 1; i <= config.lobbyParkour().checkpoints().size(); i++) {
                    indices.add(Integer.toString(i));
                }
                return filter(indices, args[2]);
            }
            return List.of();
        }
        if (args.length == 4) {
            String g = args[0].toLowerCase(Locale.ROOT);
            String s = args[1].toLowerCase(Locale.ROOT);
            if (g.equals("path") && s.equals("slime")) {
                return filter(slime.listTemplates(), args[3]);
            }
            if (g.equals("elytra") && s.equals("create")) {
                return filter(slime.listTemplates(), args[3]);
            }
            if (g.equals("greybox") && s.equals("generate")) {
                return filter(List.of("overwrite"), args[3]);
            }
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(p)) {
                out.add(o);
            }
        }
        return out;
    }
}
