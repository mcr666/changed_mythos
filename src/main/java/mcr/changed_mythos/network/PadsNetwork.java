package mcr.changed_mythos.network;

import mcr.changed_mythos.ChangedMythic;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 魔法肉球渲染标记网络通道：
 * S2C 通知玩家本人与追踪者客户端该玩家当前的肉垫渲染状态（true=显示 / false=隐藏，
 * 由生长标记 + /mythos paw 开关共同决定）。
 */
public final class PadsNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ChangedMythic.CMRL("pads"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private PadsNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, GrownPacket.class,
                GrownPacket::encode, GrownPacket::decode, GrownPacket::handle);
    }

    /** 发送该玩家当前的肉垫渲染状态给本人与所有追踪者（含他人肉垫渲染所需）。 */
    public static void sendPads(ServerPlayer player, boolean value) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new GrownPacket(player.getUUID(), value));
    }

    public record GrownPacket(UUID playerId, boolean value) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(playerId);
            buf.writeBoolean(value);
        }

        public static GrownPacket decode(FriendlyByteBuf buf) {
            return new GrownPacket(buf.readUUID(), buf.readBoolean());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> mcr.changed_mythos.client.PadsClient.markPads(playerId, value)));
            context.setPacketHandled(true);
        }
    }
}
