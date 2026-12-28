package mcr.changed_mythos.client.renderer.murmol;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.models.murmol.LatexChenhuang;
import mcr.changed_mythos.entity.murmol.ChenhuangEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.ltxprogrammer.changed.client.renderer.AdvancedHumanoidRenderer;
import net.ltxprogrammer.changed.client.renderer.layers.LatexParticlesLayer;
import net.ltxprogrammer.changed.client.renderer.model.armor.ArmorNoneModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * 乘黄渲染器 —— 自 MurmolMod 移植。
 * Murmol 无护甲配置，沿用 ArmorNoneModel；眼睛细节由贴图直接呈现。
 * body 包裹骨骼变换在 setupRotations 之后施加（世界坐标系），复刻 Murmol 注入点。
 */
public class ChenhuangRenderer extends AdvancedHumanoidRenderer<ChenhuangEntity, LatexChenhuang> {
    public ChenhuangRenderer(EntityRendererProvider.Context context) {
        super(context, new LatexChenhuang(context.bakeLayer(LatexChenhuang.LAYER_LOCATION)),
                ArmorNoneModel.MODEL_SET,
                0.5F);
        this.addLayer(new LatexParticlesLayer<>(this, this.model));
    }

    /** 与 Changed 幼崽等非人形形态一致：游泳 / 爬行 / 鞘翅飞行时不把身体翻转 90°。 */
    @Override
    protected boolean isEntityUprightType(@NotNull ChenhuangEntity entity) {
        return false;
    }

    @Override
    protected void setupRotations(ChenhuangEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick) {
        super.setupRotations(entity, poseStack, bob, bodyYaw, partialTick);
        LatexChenhuang.applyBodyRenderTransform(entity, poseStack, entity.tickCount + partialTick);
    }

    @Override
    protected void scale(ChenhuangEntity entity, PoseStack poseStack, float partialTick) {
        super.scale(entity, poseStack, partialTick);
        // Changed 0.15.7 的 scaleForBPI 为空，且无 getRenderScale()，此处手动应用 BPI 体型
        float bpiSize = entity.getBasicPlayerInfo().getSize(entity);
        if (bpiSize != 1.0F) {
            poseStack.scale(bpiSize, bpiSize, bpiSize);
        }
        float scale = entity.mythosScale();
        if (scale != 1.0F) {
            poseStack.scale(scale, scale, scale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ChenhuangEntity entity) {
        return ChangedMythic.CMRL("textures/entities/murmol/latex_cheng_huang.png");
    }
}
