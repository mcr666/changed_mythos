package mcr.changed_mythos.mixin;

import mcr.changed_mythos.init.ChangedMythicTransfurVariants;
import net.ltxprogrammer.changed.entity.UseItemMode;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 嘴叼形态空手时显示第一人称手臂。
 *
 * <p>Changed 的 ItemInHandRendererMixin 在形态物品模式为 MOUTH 且主手为空时取消整段
 * 第一人称手部渲染。这里对 {@link TransfurVariantInstance#getItemUseMode} 注入：
 * 本 mod 的嘴叼形态（乘黄）在主手为空时改报 NORMAL——取消条件不再成立，
 * vanilla 走正常路径渲染兽爪手臂；手持物品时仍报 MOUTH，物品照常叼在嘴上。
 *
 * <p>选择该注入点而非去复位 Changed 的 callback.cancel()：注入顺序不可控，
 * 而本方案从取消条件的源头改起，确定性生效。第三人称嘴叼渲染
 * （LatexItemInHandLayer 经 ChangedEntity.getItemUseMode 同样委托到实例方法）
 * 与副手限制（事件层直接读 variant 字段）均不受影响。
 */
@Mixin(value = TransfurVariantInstance.class, remap = false)
public abstract class MouthArmsVariantMixin {

    /** 本 mod 嘴叼形态在主手为空时按 NORMAL 报告物品模式。 */
    @Inject(method = "getItemUseMode", at = @At("RETURN"), cancellable = true)
    private void changed_mythos$normalModeWhenEmptyHanded(CallbackInfoReturnable<UseItemMode> cir) {
        if (cir.getReturnValue() != UseItemMode.MOUTH) {
            return;
        }
        TransfurVariantInstance<?> self = (TransfurVariantInstance<?>) (Object) this;
        if (!ChangedMythicTransfurVariants.isMythosVariant(self.getParent())) {
            return;
        }
        Player host = self.getHost();
        if (host != null && host.getMainHandItem().isEmpty()) {
            cir.setReturnValue(UseItemMode.NORMAL);
        }
    }
}
