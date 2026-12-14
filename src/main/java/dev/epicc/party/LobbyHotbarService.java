package dev.epicc.party;

import dev.epicc.bot.BotService;
import dev.epicc.config.MessageService;
import dev.epicc.lobby.parkour.LobbyParkourPoint;
import dev.epicc.lobby.parkour.LobbyParkourService;
import dev.epicc.minigame.MinigameRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Optional;

/**
 * Manages interactive hotbar items across Lobby (Minigames, Parkour Top 5, Parkour Warp, Start, Leave),
 * Board (Standings, Minigames), and Endgame (Standings, Play Again, Leave) phases.
 */
public final class LobbyHotbarService {

    public static final String ACTION_MINIGAMES = "minigames";
    public static final String ACTION_PARKOUR_TOP = "parkour_top";
    public static final String ACTION_STANDINGS = "standings";
    public static final String ACTION_PARKOUR = "parkour";
    public static final String ACTION_START = "start";
    public static final String ACTION_REQUEUE = "requeue";
    public static final String ACTION_LEAVE = "leave";

    private static final int SLOT_LOBBY_MINIGAMES = 0;
    private static final int SLOT_LOBBY_PARKOUR_TOP = 1;
    private static final int SLOT_CENTER = 4;
    private static final int SLOT_END_REQUEUE = 5;
    private static final int SLOT_START = 7;
    private static final int SLOT_END_RIGHT = 8;

    private static final int SLOT_BOARD_STANDINGS = 0;
    private static final int SLOT_BOARD_MINIGAMES = 8;

    private static final String KEY_ACTION = "lobby_hotbar_action";

    private final Plugin plugin;
    private final MessageService messages;
    private final BotService bots;
    private final LobbyParkourService lobbyParkour;
    private final MinigameRegistry minigames;

    public LobbyHotbarService(
            Plugin plugin,
            MessageService messages,
            BotService bots,
            LobbyParkourService lobbyParkour,
            MinigameRegistry minigames
    ) {
        this.plugin = plugin;
        this.messages = messages;
        this.bots = bots;
        this.lobbyParkour = lobbyParkour;
        this.minigames = minigames;
    }

    public void giveHotbar(Player player, PartyInstance instance) {
        if (player == null || !player.isOnline() || bots.isBot(player)) {
            return;
        }
        if (instance == null) {
            clearHotbar(player);
            return;
        }
        switch (instance.state()) {
            case WAITING, STARTING -> giveLobbyHotbar(player, instance);
            case PLAYING -> giveBoardHotbar(player);
            case ENDING -> giveEndgameHotbar(player);
            case CLEANUP -> clearHotbar(player);
        }
    }

    public void refreshHotbar(PartyInstance instance) {
        if (instance == null) {
            return;
        }
        for (PartyPlayer member : instance.players()) {
            Player player = plugin.getServer().getPlayer(member.uuid());
            if (player != null && player.isOnline()) {
                giveHotbar(player, instance);
            }
        }
    }

    public void refreshBoardHotbar(PartyInstance instance) {
        if (instance == null || instance.state() != PartyState.PLAYING) {
            return;
        }
        for (PartyPlayer member : instance.players()) {
            Player player = plugin.getServer().getPlayer(member.uuid());
            if (player != null && player.isOnline() && !bots.isBot(player)) {
                giveBoardHotbar(player);
            }
        }
    }

    public void refreshEndgameHotbar(PartyInstance instance) {
        if (instance == null || instance.state() != PartyState.ENDING) {
            return;
        }
        for (PartyPlayer member : instance.players()) {
            Player player = plugin.getServer().getPlayer(member.uuid());
            if (player != null && player.isOnline() && !bots.isBot(player)) {
                giveEndgameHotbar(player);
            }
        }
    }

    public void clearHotbar(Player player) {
        if (player == null) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isLobbyItem(inv.getItem(i))) {
                inv.clear(i);
            }
        }
    }

    public Optional<String> actionOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                stack.getItemMeta().getPersistentDataContainer().get(actionKey(), PersistentDataType.STRING)
        );
    }

    public boolean isLobbyItem(ItemStack stack) {
        return actionOf(stack).isPresent();
    }

    public void openParkourTop(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
        ParkourLeaderboardMenu.open(player, messages, lobbyParkour);
    }

    public void openMinigamesInfo(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
        MinigamesInfoMenu.open(player, messages, minigames);
    }

    public void openStandings(Player player, PartyInstance instance) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
        StandingsMenu.open(player, messages, instance);
    }

    public void warpToParkour(Player player) {
        LobbyParkourPoint start = lobbyParkour.definition().start();
        if (start == null) {
            return;
        }
        player.teleport(start.teleportLocation(player.getLocation()));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.65f, 1.3f);
        messages.send(player, "lobby.parkour-warped");
    }

    private void giveLobbyHotbar(Player player, PartyInstance instance) {
        if (lobbyParkour.isRunning(player.getUniqueId())) {
            return;
        }
        clearHotbar(player);
        PlayerInventory inv = player.getInventory();
        inv.setItem(SLOT_LOBBY_MINIGAMES, item(
                "ui_gamepad",
                "lobby.item-minigames",
                "lobby.item-minigames-lore",
                ACTION_MINIGAMES
        ));
        inv.setItem(SLOT_LOBBY_PARKOUR_TOP, item(
                "ui_trophy",
                "lobby.item-trophy",
                "lobby.item-trophy-lore",
                ACTION_PARKOUR_TOP
        ));
        if (lobbyParkour.definition().start() != null) {
            inv.setItem(SLOT_CENTER, item(
                    "ui_restart",
                    "lobby.item-parkour",
                    "lobby.item-parkour-lore",
                    ACTION_PARKOUR
            ));
        }
        if (instance.isHost(player.getUniqueId()) || player.hasPermission("mcparty.admin")) {
            inv.setItem(SLOT_START, item(
                    "ui_start",
                    "lobby.item-start",
                    "lobby.item-start-lore",
                    ACTION_START
            ));
        }
        inv.setItem(SLOT_END_RIGHT, item(
                "ui_leave",
                "lobby.item-leave",
                "lobby.item-leave-lore",
                ACTION_LEAVE
        ));
    }

    private void giveBoardHotbar(Player player) {
        clearHotbar(player);
        PlayerInventory inv = player.getInventory();
        inv.setItem(SLOT_BOARD_STANDINGS, item(
                "ui_trophy",
                "board.item-standings",
                "board.item-standings-lore",
                ACTION_STANDINGS
        ));
        inv.setItem(SLOT_BOARD_MINIGAMES, item(
                "ui_gamepad",
                "lobby.item-minigames",
                "lobby.item-minigames-lore",
                ACTION_MINIGAMES
        ));
    }

    private void giveEndgameHotbar(Player player) {
        clearHotbar(player);
        PlayerInventory inv = player.getInventory();
        inv.setItem(SLOT_BOARD_STANDINGS, item(
                "ui_trophy",
                "board.item-standings",
                "board.item-standings-lore",
                ACTION_STANDINGS
        ));
        inv.setItem(SLOT_END_REQUEUE, item(
                "ui_play_again",
                "party.item-play-again",
                "party.item-play-again-lore",
                ACTION_REQUEUE
        ));
        inv.setItem(SLOT_END_RIGHT, item(
                "ui_leave",
                "lobby.item-leave",
                "lobby.item-leave-lore",
                ACTION_LEAVE
        ));
    }

    private ItemStack item(String model, String nameKey, String loreKey, String action) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> {
            meta.displayName(clearItalic(messages.get(nameKey)));
            meta.lore(List.of(clearItalic(messages.get(loreKey))));
            meta.setItemModel(new NamespacedKey("mcparty", model));
            meta.getPersistentDataContainer().set(actionKey(), PersistentDataType.STRING, action);
        });
        return stack;
    }

    private NamespacedKey actionKey() {
        return new NamespacedKey(plugin, KEY_ACTION);
    }

    private static Component clearItalic(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }
}
