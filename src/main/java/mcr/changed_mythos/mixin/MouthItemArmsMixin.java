package mcr.changed_mythos.mixin;

import mcr.changed_mythos.init.ChangedMythicTransfurVariants;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/**
 * 嘴叼形态空手时显示第一人称手臂。
 *
 * <p>Changed 的 ItemInHandRendererMixin 在 MOUTH 物品模式且主手为空时取消整段第一人称
 * 手部渲染（{@code renderHandsWithItems} HEAD 注入 {@code callback.cancel()}）。
 * 本 mixin 以更高的注入优先级在其之后运行：仅当本 mod 的嘴叼形态（乘黄）处于
 * 取消状态时把取消复位，让 vanilla 走正常路径渲染兽爪手臂
 * （TransfurredPlayerRenderer.renderHand → FormRenderHandler.renderHand）。
 * 持有物品时 Changed 本就不取消，嘴叼行为不受影响。
 *
 * <p>若注入顺序不理想（本 mixin 先于 Changed 运行），isCancelled 为 false 直接返回，
 * 行为退化为 Changed 默认（空手无手臂），无副作用。
 */
@Mixin(value = ItemInHandRenderer.class, priority = 2000)
public abstract class MouthItemArmsMixin {

    /** CallbackInfo 内部的取消标记（Mixin 0.8.5 无公开复位 API，需反射）。 */
    private static Field ciCancelledField;

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void changed_mythos$showArmsWhenEmptyHanded(float partialTicks, PoseStack poseStack,
                                                        MultiBufferSource.BufferSource bufferSource,
                                                        LocalPlayer player, int packedLight, CallbackInfo ci) {
        if (!ci.isCancelled()) {
            return; // Changed 未取消（空手之外的场景），无需干预
        }
        if (!player.getMainHandItem().isEmpty()) {
            return; // 手持物品：Changed 本就不取消，保持其处理逻辑
        }
        if (!ProcessTransfur.isPlayerTransfurred(player)) {
            return;
        }
        var variant = ProcessTransfur.getPlayerTransfurVariant(player);
        if (variant == null || variant.getParent() != ChangedMythicTransfurVariants.CHEN_HUANG.get()) {
            return; // 只对本 mod 的嘴叼形态生效
        }
        // 复位取消状态：vanilla 走正常路径渲染第一人称手臂
        try {
            if (ciCancelledField == null) {
                ciCancelledField = CallbackInfo.class.getDeclaredField("cancelled");
                ciCancelledField.setAccessible(true);
            }
            ciCancelledField.set(ci, false);
        } catch (ReflectiveOperationException ignored) {
            // 字段不可访问时退化为 Changed 默认行为（空手无手臂）
        }
    }
}
