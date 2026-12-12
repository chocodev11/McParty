package dev.epicc.bot;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;

import java.net.InetSocketAddress;

/**
 * A connection with nobody on the other end: every outgoing packet is dropped and nothing is ever read, so a bot
 * costs no network and no queue grows behind it. Other plugins that write straight to the channel hit the same
 * sink, which keeps an {@link EmbeddedChannel} from buffering them forever.
 */
final class BotConnection extends Connection {

    /** Id of the last teleport the server asked this player to confirm, or -1. */
    int teleportId = -1;

    BotConnection() {
        super(PacketFlow.SERVERBOUND);
        this.channel = new EmbeddedChannel(new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
                ReferenceCountUtil.release(message);
                promise.setSuccess();
            }
        });
        this.address = new InetSocketAddress("127.0.0.1", 0);
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) {
        if (packet instanceof ClientboundPlayerPositionPacket position) {
            teleportId = position.id();
        }
    }

    @Override
    public void flushChannel() {
    }

    @Override
    public boolean isConnected() {
        return true;
    }

    @Override
    public void setReadOnly() {
    }

    @Override
    public void handleDisconnection() {
    }

    @Override
    public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
    }
}
