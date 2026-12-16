package dev.epicc.minigame;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * How a racer sees the other racers: plainly, translucent or not at all. Plain and translucent are chosen per
 * viewer, so with PacketEvents the invisible bit of the other racers' entity flags is rewritten on its way to that
 * viewer; translucent then comes from the HUD team, which sees friendly invisibles. Without PacketEvents a viewer
 * can only hide the others.
 */
public final class RacerSight {

    public enum Mode { SHOWN, FADED, HIDDEN }

    private static final byte INVISIBLE = 0x20;

    /** Entity ids of the racers one viewer sees, and whether they reach that viewer with the invisible bit. */
    private record View(boolean invisible, Set<Integer> racers) {
    }

    private final Map<UUID, View> views = new ConcurrentHashMap<>();
    private final boolean packets;

    public RacerSight(boolean packetEvents) {
        this.packets = packetEvents;
        if (packetEvents) {
            RacerSightListener.register(this);
        }
    }

    public boolean canFade() {
        return packets;
    }

    /** Main thread. Re-sends every racer, so their flags reach the viewer rewritten. */
    public void apply(Plugin plugin, Player viewer, Collection<Player> racers, Mode mode) {
        UUID id = viewer.getUniqueId();
        if (mode == Mode.HIDDEN || !packets) {
            views.remove(id);
        } else {
            Set<Integer> ids = racers.stream().map(Player::getEntityId).collect(Collectors.toUnmodifiableSet());
            views.put(id, new View(mode == Mode.FADED, ids));
        }
        for (Player racer : racers) {
            viewer.hidePlayer(plugin, racer);
            if (mode != Mode.HIDDEN) {
                viewer.showPlayer(plugin, racer);
            }
        }
    }

    public void forget(UUID viewer) {
        views.remove(viewer);
    }

    boolean watching(UUID viewer) {
        return views.containsKey(viewer);
    }

    /** The entity flags this viewer gets for this entity. Netty thread. */
    byte flagsFor(UUID viewer, int entityId, byte flags) {
        View view = views.get(viewer);
        if (view == null || !view.racers().contains(entityId)) {
            return flags;
        }
        return (byte) (view.invisible() ? flags | INVISIBLE : flags & ~INVISIBLE);
    }
}
