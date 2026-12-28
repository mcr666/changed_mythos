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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 抑制容器收容索引（存档持久化，挂在主世界 DimensionDataStorage）：
 * <ul>
 *   <li>记录每个被收容在方块内的玩家 UUID → 所在抑制容器维度与坐标，用于下线重登恢复、跨维度拉回与容器失效检测；</li>
 *   <li>记录被释放时处于离线状态的玩家待恢复游戏模式（下次登录时应用）。</li>
 * </ul>
 */
public class ContainmentIndex extends SavedData {
    private static final String DATA_NAME = "changed_mythos_containment";

    /** 一条收容记录：抑制容器所在维度 + 方块坐标 + 被收容玩家原游戏模式 id */
    public record Binding(ResourceKey<Level> dimension, BlockPos pos, int gameMode) {
    }

    private final Map<UUID, Binding> bindings = new HashMap<>();
    private final Map<UUID, Integer> pendingGameModes = new HashMap<>();

    public static ContainmentIndex get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ContainmentIndex::load, ContainmentIndex::new, DATA_NAME);
    }

    @Nullable
    public Binding get(UUID playerId) {
        return bindings.get(playerId);
    }

    public Map<UUID, Binding> entries() {
        return Collections.unmodifiableMap(bindings);
    }

    public boolean isContained(UUID playerId) {
        return bindings.containsKey(playerId);
    }

    public void bind(UUID playerId, ResourceKey<Level> dimension, BlockPos pos, int gameMode) {
        bindings.put(playerId, new Binding(dimension, pos, gameMode));
        setDirty();
    }

    public void unbind(UUID playerId) {
        if (bindings.remove(playerId) != null) {
            setDirty();
        }
    }

    public void setPendingGameMode(UUID playerId, int gameMode) {
        pendingGameModes.put(playerId, gameMode);
        setDirty();
    }

    /** 取出并清除待恢复游戏模式；没有记录时返回 -1。 */
    public int takePendingGameMode(UUID playerId) {
        Integer value = pendingGameModes.remove(playerId);
        if (value != null) {
            setDirty();
            return value;
        }
        return -1;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        bindings.forEach((playerId, binding) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", playerId);
            entry.putString("Dimension", binding.dimension().location().toString());
            entry.putLong("Pos", binding.pos().asLong());
            entry.putInt("GameMode", binding.gameMode());
            list.add(entry);
        });
        tag.put("Bindings", list);

        ListTag pending = new ListTag();
        pendingGameModes.forEach((playerId, gameMode) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", playerId);
            entry.putInt("GameMode", gameMode);
            pending.add(entry);
        });
        tag.put("PendingGameModes", pending);
        return tag;
    }

    private static ContainmentIndex load(CompoundTag tag) {
        ContainmentIndex data = new ContainmentIndex();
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
                    ResourceKey.create(Registries.DIMENSION, dimId), BlockPos.of(entry.getLong("Pos")),
                    entry.contains("GameMode") ? entry.getInt("GameMode") : -1));
        }
        ListTag pending = tag.getList("PendingGameModes", Tag.TAG_COMPOUND);
        for (int i = 0; i < pending.size(); i++) {
            CompoundTag entry = pending.getCompound(i);
            if (entry.hasUUID("Player")) {
                data.pendingGameModes.put(entry.getUUID("Player"), entry.getInt("GameMode"));
            }
        }
        return data;
    }
}
