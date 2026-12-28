package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentContainerAccess;
import net.foxyas.changedaddon.block.entity.ContainmentContainerBlockEntity;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * 给 Changed Addon 的抑制容器方块实体追加「被收容玩家 UUID」与「原游戏模式」字段，
 * 随原版 NBT 保存 / 同步 / 坠落方块 blockData 一起持久化。
 */
@Mixin(ContainmentContainerBlockEntity.class)
public abstract class ContainmentContainerBlockEntityMixin implements ContainmentContainerAccess {
    @Unique
    private static final String CHANGED_MYTHOS$CONTAINED_PLAYER = "contained_player";
    @Unique
    private static final String CHANGED_MYTHOS$CONTAINED_GAMEMODE = "contained_gamemode";

    @Unique
    @Nullable
    private UUID changedMythos$containedPlayer;
    @Unique
    private int changedMythos$containedGameMode = -1;

    @Override
    @Nullable
    public UUID getContainedPlayer() {
        return changedMythos$containedPlayer;
    }

    @Override
    public void setContainedPlayer(@Nullable UUID playerId) {
        this.changedMythos$containedPlayer = playerId;
    }

    @Override
    public int getContainedGameMode() {
        return changedMythos$containedGameMode;
    }

    @Override
    public void setContainedGameMode(int gameMode) {
        this.changedMythos$containedGameMode = gameMode;
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void changedMythos$load(CompoundTag tag, CallbackInfo ci) {
        if (tag.hasUUID(CHANGED_MYTHOS$CONTAINED_PLAYER)) {
            this.changedMythos$containedPlayer = tag.getUUID(CHANGED_MYTHOS$CONTAINED_PLAYER);
        } else {
            this.changedMythos$containedPlayer = null;
        }
        this.changedMythos$containedGameMode = tag.contains(CHANGED_MYTHOS$CONTAINED_GAMEMODE)
                ? tag.getInt(CHANGED_MYTHOS$CONTAINED_GAMEMODE) : -1;
        // Addon 原版 load 在 NBT 缺少 form 键时不清空形态字段，导致释放收容后
        // 客户端同步到的 NBT（无 form）仍渲染旧形态——此处强制对齐清空
        if (!tag.contains("form")) {
            ((ContainmentContainerBlockEntity) (Object) this).setTransfurVariant(null);
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void changedMythos$saveAdditional(CompoundTag tag, CallbackInfo ci) {
        if (this.changedMythos$containedPlayer != null) {
            tag.putUUID(CHANGED_MYTHOS$CONTAINED_PLAYER, this.changedMythos$containedPlayer);
            if (this.changedMythos$containedGameMode >= 0) {
                tag.putInt(CHANGED_MYTHOS$CONTAINED_GAMEMODE, this.changedMythos$containedGameMode);
            }
        }
    }
}
