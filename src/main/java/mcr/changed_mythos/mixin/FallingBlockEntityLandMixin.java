package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentHandler;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 坠落中的抑制容器落地处理（对应原版 FallingBlockEntity.tick 里对 Fallable.onLand 的调用）。
 * <p>
 * Changed Addon 的 {@code ContainmentContainerBlock.onLand} 覆盖自原版接口 {@code Fallable.onLand}，
 * Mixin 注解处理器无法为它定位映射（@Inject 报 Unable to locate obfuscation mapping），
 * 因此改为注入原版 {@link FallingBlockEntity}：
 * <ul>
 *   <li>onLand 调用前：容器内关着玩家且坠落高度 ≥ 3 格且落点无水 → 优先释放玩家，
 *       不再走 Addon 原版 onLand 的摔碎逻辑；</li>
 *   <li>onLand 调用后：刷新该坐标的容器索引。</li>
 * </ul>
 */
@Mixin(FallingBlockEntity.class)
public abstract class FallingBlockEntityLandMixin {
    private static final String ON_LAND_TARGET =
            "Lnet/minecraft/world/level/block/Fallable;onLand(Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/world/entity/item/FallingBlockEntity;)V";

    @Inject(method = "tick", at = @At(value = "INVOKE", target = ON_LAND_TARGET, shift = At.Shift.BEFORE))
    private void changedMythos$beforeOnLand(CallbackInfo ci) {
        FallingBlockEntity falling = (FallingBlockEntity) (Object) this;
        if (!(falling.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(falling.getBlockState().getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        if (falling.blockData == null || !falling.blockData.hasUUID(ContainmentHandler.TAG_CONTAINED_PLAYER)) {
            return;
        }
        BlockPos pos = falling.blockPosition();
        double fallDistance = (double) falling.getStartPos().getY() - falling.getY();
        if (fallDistance >= 3.0D && serverLevel.getFluidState(pos).isEmpty()) {
            ContainmentHandler.releaseFromBlockData(serverLevel, pos, falling.blockData);
        }
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = ON_LAND_TARGET, shift = At.Shift.AFTER))
    private void changedMythos$afterOnLand(CallbackInfo ci) {
        FallingBlockEntity falling = (FallingBlockEntity) (Object) this;
        if (!(falling.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(falling.getBlockState().getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        ContainmentHandler.updateIndexFromBlock(serverLevel, falling.blockPosition());
    }
}
