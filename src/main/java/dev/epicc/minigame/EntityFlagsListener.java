package dev.epicc.minigame;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlaySendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;

import java.util.List;
import java.util.UUID;

/**
 * Rewrites the entity flags a viewer receives: the invisible bit of other racers ({@link RacerSight}) and the
 * on-fire bit of the viewer's own entity ({@link OwnFire}). Loaded only when PacketEvents is present.
 */
final class EntityFlagsListener extends SimplePacketListenerAbstract {

    private static final byte ON_FIRE = 0x01;

    private final RacerSight sight;
    private final OwnFire ownFire;

    private EntityFlagsListener(RacerSight sight, OwnFire ownFire) {
        super(PacketListenerPriority.NORMAL);
        this.sight = sight;
        this.ownFire = ownFire;
    }

    static void register(RacerSight sight, OwnFire ownFire) {
        PacketEvents.getAPI().getEventManager().registerListener(new EntityFlagsListener(sight, ownFire));
    }

    @Override
    public void onPacketPlaySend(PacketPlaySendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA) {
            return;
        }
        UUID viewer = event.getUser().getUUID();
        if (viewer == null) {
            return;
        }
        boolean racer = sight.watching(viewer);
        boolean fire = ownFire.hidden(viewer);
        if (!racer && !fire) {
            return;
        }
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        int entityId = packet.getEntityId();
        boolean own = fire && entityId == event.getUser().getEntityId();
        if (!racer && !own) {
            return;
        }
        List<EntityData<?>> data = packet.getEntityMetadata();
        for (int i = 0; i < data.size(); i++) {
            if (data.get(i).getIndex() != 0 || !(data.get(i).getValue() instanceof Byte flags)) {
                continue;
            }
            byte rewritten = racer ? sight.flagsFor(viewer, entityId, flags) : flags;
            if (own) {
                rewritten &= ~ON_FIRE;
            }
            if (rewritten != flags) {
                data.set(i, new EntityData<>(0, EntityDataTypes.BYTE, rewritten));
                packet.setEntityMetadata(data);
                event.markForReEncode(true);
            }
        }
    }
}
