package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentHandler;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 抑制容器物品（{@code changed_addon:containment_container} 的 BlockItem）摆放扩展：
 * 物品内装有玩家时，摆放成方块后把收容 NBT 转移到方块实体（玩家继续保持旁观者并被收容在方块中），
 * 同时清除物品上的 NBT（兼容创造模式不消耗物品的情况）。
 */
@Mixin(BlockItem.class)
public abstract class BlockItemPlaceMixin {
    @Unique
    private static final ThreadLocal<CompoundTag> changedMythos$capturedTag = new ThreadLocal<>();

    @Inject(method = "place", at = @At("HEAD"))
    private void changedMythos$placeHead(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        changedMythos$capturedTag.remove();
        if (context.getLevel().isClientSide) {
            return;
        }
        BlockItem self = (BlockItem) (Object) this;
        if (!(self.getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        CompoundTag tag = context.getItemInHand().getTag();
        if (tag != null && (tag.hasUUID(ContainmentHandler.TAG_CONTAINED_PLAYER)
                || tag.hasUUID(ContainmentHandler.TAG_CAPTURE_ID))) {
            changedMythos$capturedTag.set(tag.copy());
        }
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void changedMythos$placeReturn(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        CompoundTag tag = changedMythos$capturedTag.get();
        changedMythos$capturedTag.remove();
        if (tag == null || context.getLevel().isClientSide) {
            return;
        }
        InteractionResult result = cir.getReturnValue();
        if (result == null || !result.consumesAction()) {
            return;
        }
        BlockPos pos = context.getClickedPos();
        if (!(context.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (!(state.getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        ContainmentHandler.applyCapturedTagToBlock(serverLevel, pos, tag);
        // 创造模式摆放不消耗物品：清除手中物品的收容 NBT，避免重复装入
        ItemStack stack = context.getItemInHand();
        if (!stack.isEmpty()) {
            ContainmentHandler.clearCaptureTag(stack);
            if (context.getPlayer() != null) {
                context.getPlayer().inventoryMenu.broadcastChanges();
            }
        }
    }
}
