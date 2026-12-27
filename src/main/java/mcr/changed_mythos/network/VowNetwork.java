package mcr.changed_mythos.network;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.VowBindings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 契约之证网络通道：
 * <ul>
 *   <li>{@link SyncBoundPacket}：S2C 通知被拴玩家客户端是否处于拴缚状态（锁定交互输入）；</li>
 *   <li>{@link SyncBindingsPacket}：S2C 广播全部拴缚记录，供客户端渲染栏杆到玩家的拴绳。</li>
 * </ul>
 */
public final class VowNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ChangedMythic.CMRL("vow"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private VowNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, SyncBoundPacket.class,
                SyncBoundPacket::encode, SyncBoundPacket::decode, SyncBoundPacket::handle);
        CHANNEL.registerMessage(1, SyncBindingsPacket.class,
                SyncBindingsPacket::encode, SyncBindingsPacket::decode, SyncBindingsPacket::handle);
    }

    public static void sendBound(ServerPlayer player, boolean bound) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncBoundPacket(bound));
    }

    /** 将当前全部拴缚记录广播给所有在线玩家（用于客户端渲染拴绳）。 */
    public static void broadcastBindings(MinecraftServer server) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), buildBindingsPacket(server));
    }

    /** 单独给某玩家发送当前全部拴缚记录（登录 / 重生 / 切维度时补发）。 */
    public static void sendBindingsTo(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server != null) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), buildBindingsPacket(server));
        }
    }

    private static SyncBindingsPacket buildBindingsPacket(MinecraftServer server) {
        List<BindingEntry> entries = new ArrayList<>();
        VowBindings.get(server).entries().forEach((playerId, binding) ->
                entries.add(new BindingEntry(playerId, binding.dimension(), binding.pos())));
        return new SyncBindingsPacket(entries);
    }

    public record BindingEntry(UUID player, ResourceKey<Level> dimension, BlockPos pos) {
    }

    public record SyncBoundPacket(boolean bound) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(bound);
        }

        public static SyncBoundPacket decode(FriendlyByteBuf buf) {
            return new SyncBoundPacket(buf.readBoolean());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> mcr.changed_mythos.client.VowClientRestraint.setBound(bound)));
            context.setPacketHandled(true);
        }
    }

    public record SyncBindingsPacket(List<BindingEntry> entries) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(entries.size());
            for (BindingEntry entry : entries) {
                buf.writeUUID(entry.player());
                buf.writeUtf(entry.dimension().location().toString());
                buf.writeLong(entry.pos().asLong());
            }
        }

        public static SyncBindingsPacket decode(FriendlyByteBuf buf) {
            int size = buf.readVarInt();
            List<BindingEntry> entries = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                UUID player = buf.readUUID();
                ResourceLocation dimensionId = ResourceLocation.tryParse(buf.readUtf());
                BlockPos pos = BlockPos.of(buf.readLong());
                if (dimensionId != null) {
                    entries.add(new BindingEntry(player, ResourceKey.create(Registries.DIMENSION, dimensionId), pos));
                }
            }
            return new SyncBindingsPacket(entries);
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> mcr.changed_mythos.client.VowClientRestraint.setBindings(entries)));
            context.setPacketHandled(true);
        }
    }
}
