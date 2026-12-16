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
 * Loaded only when PacketEvents is present (see {@link RacerSight}).
 */
final class RacerSightListener extends SimplePacketListenerAbstract {

    private final RacerSight sight;

    private RacerSightListener(RacerSight sight) {
        super(PacketListenerPriority.NORMAL);
        this.sight = sight;
    }

    static void register(RacerSight sight) {
        PacketEvents.getAPI().getEventManager().registerListener(new RacerSightListener(sight));
    }

    @Override
    public void onPacketPlaySend(PacketPlaySendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA) {
            return;
        }
        UUID viewer = event.getUser().getUUID();
        if (viewer == null || !sight.watching(viewer)) {
            return;
        }
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        List<EntityData<?>> data = packet.getEntityMetadata();
        for (int i = 0; i < data.size(); i++) {
            if (data.get(i).getIndex() != 0 || !(data.get(i).getValue() instanceof Byte flags)) {
                continue;
            }
            byte rewritten = sight.flagsFor(viewer, packet.getEntityId(), flags);
            if (rewritten != flags) {
                data.set(i, new EntityData<>(0, EntityDataTypes.BYTE, rewritten));
                packet.setEntityMetadata(data);
                event.markForReEncode(true);
            }
        }
    }
}
