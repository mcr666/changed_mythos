package mcr.changed_mythos.network;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.ContainmentClientRestraint;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * 抑制容器收容状态网络通道：
 * S2C 通知被收容玩家客户端是否处于收容状态（锁定移动与交互输入）。
 */
public final class ContainmentNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ChangedMythic.CMRL("containment"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private ContainmentNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, SyncContainedPacket.class,
                SyncContainedPacket::encode, SyncContainedPacket::decode, SyncContainedPacket::handle);
    }

    public static void sendContained(ServerPlayer player, boolean contained) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncContainedPacket(contained));
    }

    public record SyncContainedPacket(boolean contained) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(contained);
        }

        public static SyncContainedPacket decode(FriendlyByteBuf buf) {
            return new SyncContainedPacket(buf.readBoolean());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ContainmentClientRestraint.setContained(contained)));
            context.setPacketHandled(true);
        }
    }
}
