package mcr.changed_mythos.client.renderer.murmol;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.models.murmol.LatexMossBeast;
import mcr.changed_mythos.entity.murmol.MossBeastEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.ltxprogrammer.changed.client.renderer.AdvancedHumanoidRenderer;
import net.ltxprogrammer.changed.client.renderer.layers.LatexParticlesLayer;
import net.ltxprogrammer.changed.client.renderer.model.armor.ArmorNoneModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * MossBeastEntity 渲染器 —— 自 MurmolMod 移植。
 * Murmol 无护甲配置，沿用 ArmorNoneModel；body 包裹骨骼变换在 setupRotations 之后施加。
 */
public class MossBeastRenderer extends AdvancedHumanoidRenderer<MossBeastEntity, LatexMossBeast> {
    private final LatexMossBeast formModel;

    public MossBeastRenderer(EntityRendererProvider.Context context) {
        super(context, new LatexMossBeast(context.bakeLayer(LatexMossBeast.LAYER_LOCATION)),
                ArmorNoneModel.MODEL_SET,
                0.5F);
        this.formModel = this.model;
        this.addLayer(new LatexParticlesLayer<>(this, this.model));
    }

    @Override
    protected void setupRotations(MossBeastEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick) {
        super.setupRotations(entity, poseStack, bob, bodyYaw, partialTick);
        this.formModel.applyBodyRenderTransform(entity, poseStack, entity.tickCount + partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(MossBeastEntity entity) {
        return ChangedMythic.CMRL("textures/entities/murmol/moss_beast.png");
    }
}
