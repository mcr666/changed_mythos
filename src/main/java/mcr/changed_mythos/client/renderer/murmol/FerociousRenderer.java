package mcr.changed_mythos.client.renderer.murmol;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.models.murmol.LatexFerocious;
import net.ltxprogrammer.changed.entity.BasicPlayerInfo;
import mcr.changed_mythos.entity.murmol.FerociousEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.ltxprogrammer.changed.client.renderer.AdvancedHumanoidRenderer;
import net.ltxprogrammer.changed.client.renderer.layers.LatexParticlesLayer;
import mcr.changed_mythos.client.renderer.model.armor.MurmolFormArmorModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * FerociousEntity 渲染器 —— 自 MurmolMod 移植。
 * 头盔使用 MurmolFormArmorModel 渲染，其余槽位无护甲；body 包裹骨骼变换在 setupRotations 之后施加。
 */
public class FerociousRenderer extends AdvancedHumanoidRenderer<FerociousEntity, LatexFerocious> {
    private final LatexFerocious formModel;

    public FerociousRenderer(EntityRendererProvider.Context context) {
        super(context, new LatexFerocious(context.bakeLayer(LatexFerocious.LAYER_LOCATION)),
                MurmolFormArmorModel.MODEL_SET,
                // 影子半径随体型缩放（0.5 × 1.5）；模型/碰撞箱缩放由 Changed 原生 SCALE 属性管线统一处理
                0.75F);
        this.formModel = this.model;
        this.addLayer(new LatexParticlesLayer<>(this, this.model));
    }

    /** 与 Changed 幼崽等非人形形态一致：游泳 / 爬行 / 鞘翅飞行时不把身体翻转 90°。 */
    @Override
    protected boolean isEntityUprightType(@NotNull FerociousEntity entity) {
        return false;
    }

    @Override
    protected void setupRotations(FerociousEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick) {
        super.setupRotations(entity, poseStack, bob, bodyYaw, partialTick);
        this.formModel.applyBodyRenderTransform(entity, poseStack, entity.tickCount + partialTick);
    }

    /** Changed 设计的 BPI 渲染缩放钩子（0.15.7 为空实现）：以脚底为原点、先缩放再 setupRotations（对齐 Murmol 顺序）。 */
    @Override
    protected void scaleForBPI(FerociousEntity entity, BasicPlayerInfo bpi, PoseStack poseStack) {
        super.scaleForBPI(entity, bpi, poseStack);
        float scale = bpi.getSize(entity) * entity.mythosScale();
        if (scale != 1.0F) {
            poseStack.scale(scale, scale, scale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(FerociousEntity entity) {
        return ChangedMythic.CMRL("textures/entities/murmol/ferocious.png");
    }
}
