package mcr.changed_mythos.handler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 契约之证拴缚数据（存档持久化，挂在主世界 DimensionDataStorage）：
 * 记录每个被拴玩家 UUID → 目标栏杆所在维度与坐标。
 */
public class VowBindings extends SavedData {
    private static final String DATA_NAME = "changed_mythos_vow_bindings";

    /** 一条拴缚记录：栏杆所在维度 + 方块坐标 */
    public record Binding(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private final Map<UUID, Binding> bindings = new HashMap<>();

    public static VowBindings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(VowBindings::load, VowBindings::new, DATA_NAME);
    }

    @Nullable
    public Binding get(UUID playerId) {
        return bindings.get(playerId);
    }

    /** 只读视图：供网络同步给客户端渲染拴绳。 */
    public Map<UUID, Binding> entries() {
        return java.util.Collections.unmodifiableMap(bindings);
    }

    public boolean isBound(UUID playerId) {
        return bindings.containsKey(playerId);
    }

    public void bind(UUID playerId, ResourceKey<Level> dimension, BlockPos pos) {
        bindings.put(playerId, new Binding(dimension, pos));
        setDirty();
    }

    public void unbind(UUID playerId) {
        if (bindings.remove(playerId) != null) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        bindings.forEach((playerId, binding) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", playerId);
            entry.putString("Dimension", binding.dimension().location().toString());
            entry.putLong("Pos", binding.pos().asLong());
            list.add(entry);
        });
        tag.put("Bindings", list);
        return tag;
    }

    private static VowBindings load(CompoundTag tag) {
        VowBindings data = new VowBindings();
        ListTag list = tag.getList("Bindings", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Player")) {
                continue;
            }
            ResourceLocation dimId = ResourceLocation.tryParse(entry.getString("Dimension"));
            if (dimId == null) {
                continue;
            }
            data.bindings.put(entry.getUUID("Player"), new Binding(
                    ResourceKey.create(Registries.DIMENSION, dimId), BlockPos.of(entry.getLong("Pos"))));
        }
        return data;
    }
}
