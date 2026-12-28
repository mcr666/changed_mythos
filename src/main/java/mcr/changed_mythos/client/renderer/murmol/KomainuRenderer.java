package mcr.changed_mythos.client.renderer.murmol;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.ability.KomainuStatueAbilityInstance;
import mcr.changed_mythos.client.models.murmol.LatexKomainu;
import mcr.changed_mythos.entity.murmol.KomainuEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.ltxprogrammer.changed.client.renderer.AdvancedHumanoidRenderer;
import net.ltxprogrammer.changed.client.renderer.layers.LatexItemInHandLayer;
import net.ltxprogrammer.changed.client.renderer.layers.LatexParticlesLayer;
import net.ltxprogrammer.changed.client.renderer.model.armor.ArmorNoneModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * KomainuEntity 渲染器 —— 自 MurmolMod 移植。
 * Murmol 无护甲配置，沿用 ArmorNoneModel；body 包裹骨骼变换在 setupRotations 之后施加。
 * 石像状态（狛犬能力）：贴图切换为石头 / 苔石（磐座），冻结身体朝向，隐藏手持/嘴叼物品。
 */
public class KomainuRenderer extends AdvancedHumanoidRenderer<KomainuEntity, LatexKomainu> {
    private static final ResourceLocation KOMAINU_TEXTURE = ChangedMythic.CMRL("textures/entities/murmol/komainu.png");
    private static final ResourceLocation STONE_TEXTURE = ChangedMythic.CMRL("textures/entities/murmol/komainu_stone.png");
    private static final ResourceLocation MOSSY_STONE_TEXTURE = ChangedMythic.CMRL("textures/entities/murmol/komainu_mossy_stone.png");

    private final LatexKomainu formModel;

    public KomainuRenderer(EntityRendererProvider.Context context) {
        super(context, new LatexKomainu(context.bakeLayer(LatexKomainu.LAYER_LOCATION)),
                ArmorNoneModel.MODEL_SET,
                0.5F);
        this.formModel = this.model;
        this.addLayer(new LatexParticlesLayer<>(this, this.model));
        // 石像状态隐藏手持/嘴叼物品：原位替换 Changed 默认手持层
        for (int i = 0; i < this.layers.size(); i++) {
            if (this.layers.get(i) instanceof LatexItemInHandLayer<?, ?>) {
                this.layers.set(i, new StatueAwareItemInHandLayer(this, context.getItemInHandRenderer()));
            }
        }
    }

    /** 与 Changed 幼崽等非人形形态一致：游泳 / 爬行 / 鞘翅飞行时不把身体翻转 90°。 */
    @Override
    protected boolean isEntityUprightType(@NotNull KomainuEntity entity) {
        return false;
    }

    @Override
    protected void setupRotations(KomainuEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick) {
        super.setupRotations(entity, poseStack, bob, LatexKomainu.frozenBodyYaw(entity, bodyYaw), partialTick);
        this.formModel.applyBodyRenderTransform(entity, poseStack, entity.tickCount + partialTick);
    }

    @Override
    protected void scale(KomainuEntity entity, PoseStack poseStack, float partialTick) {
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
    public ResourceLocation getTextureLocation(KomainuEntity entity) {
        if (KomainuStatueAbilityInstance.isInStatue(entity)) {
            return KomainuStatueAbilityInstance.isInBanzaStatue(entity) ? MOSSY_STONE_TEXTURE : STONE_TEXTURE;
        }
        return KOMAINU_TEXTURE;
    }

    /** 石像状态下隐藏手持/嘴叼物品的 LatexItemInHandLayer 包装。 */
    private static final class StatueAwareItemInHandLayer extends LatexItemInHandLayer<KomainuEntity, LatexKomainu> {
        StatueAwareItemInHandLayer(RenderLayerParent<KomainuEntity, LatexKomainu> parent, ItemInHandRenderer renderer) {
            super(parent, renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, KomainuEntity entity,
                           float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                           float netHeadYaw, float headPitch) {
            if (KomainuStatueAbilityInstance.isInStatue(entity)) {
                return;
            }
            super.render(poseStack, bufferSource, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
        }
    }
}
