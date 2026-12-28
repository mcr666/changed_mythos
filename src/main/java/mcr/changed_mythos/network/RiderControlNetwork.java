package mcr.changed_mythos.network;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.RiderControlHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * 骑乘接管网络通道：
 * <ul>
 *   <li>{@link RiderInputPacket}：C2S 骑手客户端每 tick 上报的移动输入（横移 / 前进 / 跳跃 / 视角朝向）；</li>
 *   <li>{@link MountInputPacket}：S2C 把校验后的骑手输入转发给被接管玩家本人的客户端做移动预测
 *       （双侧按同一输入行驶，位置报告与服务端计算一致，不产生回弹）。</li>
 * </ul>
 */
public final class RiderControlNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ChangedMythic.CMRL("rider_control"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private RiderControlNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, RiderInputPacket.class,
                RiderInputPacket::encode, RiderInputPacket::decode, RiderInputPacket::handle);
        CHANNEL.registerMessage(1, MountInputPacket.class,
                MountInputPacket::encode, MountInputPacket::decode, MountInputPacket::handle);
    }

    /** 骑手客户端上报输入（client/RiderControlClient 每 tick 调用） */
    public static void sendRiderInput(float sideways, float forward, boolean jump, float yaw) {
        CHANNEL.sendToServer(new RiderInputPacket(sideways, forward, jump, yaw));
    }

    /** 服务端 → 被接管玩家本人客户端：转发校验后的骑手输入 */
    public static void sendMountInput(ServerPlayer mountPlayer, RiderControlHandler.Input input) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> mountPlayer),
                new MountInputPacket(input.sideways(), input.forward(), input.jump(), input.yaw(), input.tick()));
    }

    /** C2S：骑手移动输入 */
    public record RiderInputPacket(float sideways, float forward, boolean jump, float yaw) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeFloat(sideways);
            buf.writeFloat(forward);
            buf.writeBoolean(jump);
            buf.writeFloat(yaw);
        }

        public static RiderInputPacket decode(FriendlyByteBuf buf) {
            return new RiderInputPacket(buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readFloat());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer rider = ctx.get().getSender();
            ctx.get().enqueueWork(() -> {
                if (rider != null) {
                    RiderControlHandler.acceptRiderInput(rider, sideways, forward, jump, yaw);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C：转发给被接管玩家本人客户端的预测输入（tick 为服务端存储时刻） */
    public record MountInputPacket(float sideways, float forward, boolean jump, float yaw, long tick) {
        public MountInputPacket {
            sideways = Mth.clamp(sideways, -1.0F, 1.0F);
            forward = Mth.clamp(forward, -1.0F, 1.0F);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeFloat(sideways);
            buf.writeFloat(forward);
            buf.writeBoolean(jump);
            buf.writeFloat(yaw);
            buf.writeLong(tick);
        }

        public static MountInputPacket decode(FriendlyByteBuf buf) {
            return new MountInputPacket(buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readFloat(), buf.readLong());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> RiderControlHandler.setClientInput(
                            new RiderControlHandler.Input(sideways, forward, jump, yaw, tick, -1))));
            ctx.get().setPacketHandled(true);
        }
    }
}
