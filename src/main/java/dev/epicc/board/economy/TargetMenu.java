package dev.epicc.board.economy;

import dev.epicc.config.MessageService;
import dev.epicc.party.PartyInstance;
import dev.epicc.party.PartyMenuSupport;
import dev.epicc.party.PartyPlayer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** {@code menu_bg} menu of the opponents' heads, for a prep action that needs a target. */
public final class TargetMenu implements InventoryHolder {

    public enum Purpose {
        BOUNTY("bounty"),
        THIEF("thief");

        private final String key;

        Purpose(String key) {
            this.key = key;
        }
    }

    private final UUID partyId;
    private final int round;
    private final Purpose purpose;
    private final Inventory inventory;
    private final Map<Integer, UUID> targets = new HashMap<>();

    public TargetMenu(UUID partyId, int round, Purpose purpose, MessageService messages) {
        this.partyId = partyId;
        this.round = round;
        this.purpose = purpose;
        this.inventory = Bukkit.createInventory(this, PartyMenuSupport.SIZE,
                messages.guiTitle("gui_menu_bg", messages.get("shop.target-title-" + purpose.key)));
    }

    public UUID partyId() {
        return partyId;
    }

    public int round() {
        return round;
    }

    public Purpose purpose() {
        return purpose;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public Optional<UUID> targetAt(int slot) {
        return Optional.ofNullable(targets.get(slot));
    }

    /** Heads of every online opponent, leader first; {@code amount} is the bounty price or the Thief's take. */
    public void render(MessageService messages, PartyInstance instance, BoardEconomy economy, UUID viewer,
                       Predicate<UUID> online, int amount) {
        inventory.clear();
        targets.clear();
        List<PartyPlayer> ranked = new ArrayList<>(instance.players());
        ranked.sort(PartyPlayer.STANDING);
        int index = 0;
        for (PartyPlayer other : ranked) {
            if (other.uuid().equals(viewer) || !online.test(other.uuid())) {
                continue;
            }
            if (index >= PartyMenuSupport.GRID_SLOTS.length) {
                break;
            }
            List<Component> lore = new ArrayList<>(5);
            lore.add(messages.get("shop.target-coins", "coins", Integer.toString(other.coins())));
            lore.add(messages.get("shop.target-stars", "stars", Integer.toString(other.stars())));
            int pot = economy.bounties().pot(other.uuid());
            if (pot > 0) {
                lore.add(messages.get("shop.target-bounty", "coins", Integer.toString(pot)));
            }
            lore.add(Component.empty());
            lore.add(messages.get("shop.target-hint-" + purpose.key, "coins", Integer.toString(amount)));
            int slot = PartyMenuSupport.GRID_SLOTS[index++];
            inventory.setItem(slot, PartyMenuSupport.playerSkull(other.uuid(),
                    messages.get("shop.target-entry", "player", other.name()), lore));
            targets.put(slot, other.uuid());
        }
        PartyMenuSupport.fillFooter(
                inventory,
                messages.get("shop.target-info-" + purpose.key, "coins", Integer.toString(amount)),
                List.of(messages.get("shop.target-info-lore")),
                messages.get("menu.close"),
                List.of(messages.get("menu.close-lore"))
        );
    }

    public static boolean isCloseSlot(int slot) {
        return PartyMenuSupport.isActionSlot(slot);
    }
}
