package mcr.changed_mythos.client.renderer.model.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mcr.changed_mythos.ChangedMythic;
import net.ltxprogrammer.changed.client.animations.Limb;
import net.ltxprogrammer.changed.client.renderer.animate.AnimatorPresets;
import net.ltxprogrammer.changed.client.renderer.animate.HumanoidAnimator;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.ltxprogrammer.changed.client.renderer.model.armor.ArmorModel;
import net.ltxprogrammer.changed.client.renderer.model.armor.ArmorModelSet;
import net.ltxprogrammer.changed.client.renderer.model.armor.LatexHumanoidArmorModel;
import net.ltxprogrammer.changed.client.tfanimations.HelperModel;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Murmol 系列形态专用护甲模型 —— 仅头盔槽位渲染：
 * 几何为原版人形盔甲网格（HumanoidModel.createMesh，64×32），渲染 HEAD 槽位时把
 * 形态模型 Head 骨骼的实时姿态（含 Murmol Bedrock 动画驱动的位移/旋转/缩放）绝对
 * 同步到头盔骨骼（head + hat），其余槽位保持 ArmorNoneModel 的无护甲行为。
 * 形态模型 Head 枢轴与原版人形一致 (0,0,0)，标准 8px 头盒可直接重合；
 * 头盔随 body 包裹变换与体型缩放自动对齐（渲染器 setupRotations 之后的图层共用坐标系）。
 */
public class MurmolFormArmorModel extends LatexHumanoidArmorModel<ChangedEntity, MurmolFormArmorModel> {
    public static final ArmorModelSet<ChangedEntity, MurmolFormArmorModel> MODEL_SET =
            ArmorModelSet.of(ChangedMythic.CMRL("armor_murmol_form"),
                    MurmolFormArmorModel::createArmorLayer, MurmolFormArmorModel::new);

    private final ModelPart Head;
    private final ModelPart Hat;
    private final ModelPart Torso;
    private final ModelPart LeftArm;
    private final ModelPart RightArm;
    private final ModelPart LeftLeg;
    private final ModelPart RightLeg;
    private final HumanoidAnimator<ChangedEntity, MurmolFormArmorModel> animator;

    public MurmolFormArmorModel(ModelPart root, ArmorModel model) {
        super(root, model);
        this.Head = root.getChild("head");
        this.Hat = root.getChild("hat");
        this.Torso = root.getChild("body");
        this.LeftArm = root.getChild("left_arm");
        this.RightArm = root.getChild("right_arm");
        this.LeftLeg = root.getChild("left_leg");
        this.RightLeg = root.getChild("right_leg");

        this.animator = HumanoidAnimator.of(this)
                .addPreset(AnimatorPresets.humanLike(Head, Torso, LeftArm, RightArm, LeftLeg, RightLeg));
    }

    public static LayerDefinition createArmorLayer(ArmorModel layer) {
        return LayerDefinition.create(HumanoidModel.createMesh(layer.dualDeformation, 0.0F), 64, 32);
    }

    @Override
    public HumanoidAnimator<ChangedEntity, MurmolFormArmorModel> getAnimator(ChangedEntity entity) {
        return animator;
    }

    @Override
    public void setupAnim(@NotNull ChangedEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        Hat.copyFrom(Head);
    }

    @Override
    public void renderForSlot(ChangedEntity entity, RenderLayerParent<? super ChangedEntity, ?> parent,
                              ItemStack stack, EquipmentSlot slot, PoseStack poseStack, VertexConsumer buffer,
                              int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        // 仅头盔：其余槽位保持无护甲（NOOP）
        if (slot != EquipmentSlot.HEAD || !(parent.getModel() instanceof AdvancedHumanoidModel<?> form)) {
            return;
        }
        // 头盔绝对跟随形态 Head 骨骼（含动画位移/旋转/缩放），仅强制可见
        // （不同步 visible 之外的字段差异；copyFrom 覆盖 x/y/z/三轴旋转/三轴缩放）
        Head.copyFrom(form.getHead());
        Hat.copyFrom(form.getHead());
        Head.visible = true;
        Hat.visible = true;

        poseStack.pushPose();
        scaleForSlot(parent, slot, poseStack);
        Head.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        Hat.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        poseStack.popPose();
    }

    @Override
    public ModelPart getArm(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? this.LeftArm : this.RightArm;
    }

    @Override
    public ModelPart getLeg(HumanoidArm leg) {
        return leg == HumanoidArm.LEFT ? this.LeftLeg : this.RightLeg;
    }

    @Override
    public ModelPart getHead() {
        return this.Head;
    }

    @Override
    public ModelPart getTorso() {
        return this.Torso;
    }

    @Nullable
    @Override
    public HelperModel getTransfurHelperModel(Limb limb) {
        return null;
    }
}
