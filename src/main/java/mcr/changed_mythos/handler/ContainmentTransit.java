package mcr.changed_mythos.handler;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 抑制容器物品「已装入玩家 / 胶兽生物、尚未摆放成方块」的记录（存档持久化）：
 * <ul>
 *   <li>玩家：以玩家 UUID 为键，记录原游戏模式；物品在玩家物品栏中被持有时保持旁观者并绑定
 *       持有者视角，物品为掉落物 / 展示框时锚定远处；与胶兽生物一致，5 秒内未摆放为方块
 *       则自动释放，仅指令生成的容器（{@code expireGameTime} 传 {@code Long.MAX_VALUE}）无时限；</li>
 *   <li>胶兽生物：以物品 NBT 中的 {@code capture_id} 为键，记录形态 id、捕捉维度 / 坐标 + 自动释放时间，
 *       保留 5 秒未摆放自动释放逻辑。</li>
 * </ul>
 */
public class ContainmentTransit extends SavedData {
    private static final String DATA_NAME = "changed_mythos_containment_transit";
    /** 装入物品后未摆放的自动释放时长（tick） */
    public static final int CAPTURE_TICKS = 100;

    public record Entry(int originalGameMode, long expireGameTime, String mobVariant, String dimension, long pos) {
        public boolean isMob() {
            return !mobVariant.isEmpty();
        }
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static ContainmentTransit get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ContainmentTransit::load, ContainmentTransit::new, DATA_NAME);
    }

    @Nullable
    public Entry get(UUID key) {
        return entries.get(key);
    }

    public boolean isInTransit(UUID key) {
        return entries.containsKey(key);
    }

    public Map<UUID, Entry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    /** 记录被装入物品的玩家。 */
    public void start(UUID playerId, int originalGameMode, long expireGameTime) {
        entries.put(playerId, new Entry(originalGameMode, expireGameTime, "", "", 0L));
        setDirty();
    }

    /** 记录被装入物品的胶兽生物。 */
    public void startMob(UUID captureId, String mobVariant, ResourceKey<Level> dimension, BlockPos pos, long expireGameTime) {
        entries.put(captureId, new Entry(-1, expireGameTime, mobVariant,
                dimension.location().toString(), pos.asLong()));
        setDirty();
    }

    public void remove(UUID key) {
        if (entries.remove(key) != null) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach((key, entry) -> {
            CompoundTag item = new CompoundTag();
            item.putUUID("Key", key);
            item.putInt("GameMode", entry.originalGameMode());
            item.putLong("Expire", entry.expireGameTime());
            item.putString("MobVariant", entry.mobVariant());
            item.putString("Dimension", entry.dimension());
            item.putLong("Pos", entry.pos());
            list.add(item);
        });
        tag.put("Entries", list);
        return tag;
    }

    private static ContainmentTransit load(CompoundTag tag) {
        ContainmentTransit data = new ContainmentTransit();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag item = list.getCompound(i);
            if (!item.hasUUID("Key")) {
                continue;
            }
            data.entries.put(item.getUUID("Key"), new Entry(
                    item.getInt("GameMode"), item.getLong("Expire"),
                    item.getString("MobVariant"), item.getString("Dimension"), item.getLong("Pos")));
        }
        return data;
    }
}
