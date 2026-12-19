package dev.epicc.minigame;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Players whose own client never sees them burn. Others see their visual fire; their own screen would draw the
 * first-person fire overlay over half the view, so with PacketEvents the on-fire bit is cleared from the copy of
 * their entity flags that reaches them ({@link EntityFlagsListener}).
 */
public final class OwnFire {

    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();
    private final boolean packets;

    OwnFire(boolean packetEvents) {
        this.packets = packetEvents;
    }

    public boolean available() {
        return packets;
    }

    void hide(UUID player) {
        if (packets) {
            hidden.add(player);
        }
    }

    void forget(UUID player) {
        hidden.remove(player);
    }

    /** Netty thread. */
    boolean hidden(UUID player) {
        return hidden.contains(player);
    }
}
