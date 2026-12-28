package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 装有玩家 / 胶兽的抑制容器的物品层全局增强：
 * <ul>
 *   <li>不可堆叠（对齐水桶）：通过 {@link ItemStack#getMaxStackSize()} 限制为 1，
 *       覆盖背包合并、物品实体合并、容器传输等所有堆叠路径；</li>
 *   <li>附魔闪光：通过 {@link ItemStack#hasFoil()} 对装有内容的容器返回 true，
 *       纯 NBT 判定，不写入任何附魔数据，收容 NBT（{@code form} / 名称等）原样保留。</li>
 * </ul>
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMaxStackSizeMixin {

    @Inject(method = "getMaxStackSize()I", at = @At("HEAD"), cancellable = true)
    private void changedMythos$filledContainerNoStack(CallbackInfoReturnable<Integer> cir) {
        CompoundTag tag = ((ItemStack) (Object) this).getTag();
        if (tag != null && (tag.hasUUID(ContainmentHandler.TAG_CONTAINED_PLAYER)
                || tag.hasUUID(ContainmentHandler.TAG_CAPTURE_ID))) {
            cir.setReturnValue(1);
        }
    }

    @Inject(method = "hasFoil()Z", at = @At("HEAD"), cancellable = true)
    private void changedMythos$filledContainerGlint(CallbackInfoReturnable<Boolean> cir) {
        CompoundTag tag = ((ItemStack) (Object) this).getTag();
        if (tag != null && (tag.hasUUID(ContainmentHandler.TAG_CONTAINED_PLAYER)
                || tag.hasUUID(ContainmentHandler.TAG_CAPTURE_ID))) {
            cir.setReturnValue(true);
        }
    }
}
