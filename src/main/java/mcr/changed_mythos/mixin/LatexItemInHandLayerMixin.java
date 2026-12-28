package mcr.changed_mythos.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import mcr.changed_mythos.ChangedMythic;
import net.ltxprogrammer.changed.client.renderer.layers.LatexItemInHandLayer;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 嘴叼物品渲染位置上移：Changed 的 LatexItemInHandLayer 在 MOUTH 模式下把物品挂在
 * 头部锚点并前伸 (0.06, 0.27, -0.5)。本 mod 形态头部造型较高，叼着的物品位置偏低，
 * 这里仅对本 mod 实体在嘴部物品偏移 translate（ordinal = 0）的 y 分量再上移
 * 4 模型像素（4/16 格 = 0.25 格）。
 * <p>
 * 注意该 translate 位于模型坐标系（与 ModelPart 相同，y 轴向下：y=+0.27 是把物品放在
 * 头部枢轴下方，即嘴部），因此「向上」要减小 y，而不是增大。
 * render 方法里 translate(DDD)V 的顺序：ordinal 0 = 嘴部偏移 (0.06, 0.27, -0.5)，
 * ordinal 1 = 旋转后的收尾微调 (1/16, -2/16, 1/16)。
 */
@Mixin(LatexItemInHandLayer.class)
public abstract class LatexItemInHandLayerMixin {
    /** 上移量：4 模型像素 = 4/16 格 */
    private static final double CHANGED_MYTHOS_MOUTH_Y_OFFSET = 4.0D / 16.0D;

    @Redirect(
            method = "render",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 0))
    private void changed_mythos$raiseMouthItem(PoseStack poseStack, double x, double y, double z,
                                               PoseStack pose, MultiBufferSource bufferSource, int packedLight,
                                               ChangedEntity entity, float limbSwing, float limbSwingAmount,
                                               float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (isMythosEntity(entity)) {
            y -= CHANGED_MYTHOS_MOUTH_Y_OFFSET;
        }
        poseStack.translate(x, y, z);
    }

    private static boolean isMythosEntity(ChangedEntity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return key != null && ChangedMythic.MODID.equals(key.getNamespace());
    }
}
