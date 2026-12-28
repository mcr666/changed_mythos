package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcr.changed_mythos.entity.murmol.MurmolFormEntity;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.LivingEntity;
import net.ltxprogrammer.changed.client.renderer.accessory.AccessoryRenderer;
import net.ltxprogrammer.changed.data.AccessorySlotContext;
import net.ltxprogrammer.changed.entity.ChangedEntity;

/**
 * 爪尖饰品渲染器（Changed 原生 AccessoryRenderer 体系）：
 * 经 {@code AccessoryLayer} 在所有带配件层的渲染器上绘制——未兽化玩家（Changed 的
 * PlayerRendererMixin 注入）、本模组 6 个 Murmol 形态与 Changed 人形胶兽
 * （{@code AdvancedHumanoidRenderer}）。渲染内容为 ssc-extras 爪棘果（Clawthorn）
 * 式网格爪尖（{@link ClawTipsModel}）：双手 + 双脚各 3 根，脚部穿戴盔甲靴时跳过。
 */
public final class ClawTipsAccessoryRenderer implements AccessoryRenderer {

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            AccessorySlotContext<T> slotContext, PoseStack ps, RenderLayerParent<T, M> parent,
            MultiBufferSource buf, int light, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?>)) {
            return;
        }
        LivingEntity wearer = slotContext.wearer();
        // 仅白名单形态（未兽化玩家 / 本 mod 形态 / 指定 Changed 系形态）渲染爪尖
        if (!FormRenderWhitelist.allowed(wearer)) {
            return;
        }
        // 骨骼获取：Changed 形态模型（AdvancedHumanoidModel）的 HumanoidModel 字段是空壳骨骼，
        // 必须走其 getArm/getLeg 拿真实动画骨骼；原生 HumanoidModel 字段即真实骨骼
        ModelPart[] roots;
        if (parent.getModel() instanceof AdvancedHumanoidModel<?> advanced) {
            roots = new ModelPart[] {
                    advanced.getArm(HumanoidArm.LEFT), advanced.getArm(HumanoidArm.RIGHT),
                    advanced.getLeg(HumanoidArm.LEFT), advanced.getLeg(HumanoidArm.RIGHT)};
        } else {
            HumanoidModel<?> humanoid = (HumanoidModel<?>) parent.getModel();
            roots = new ModelPart[] {humanoid.leftArm, humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg};
        }
        // 粗细臂适配按实际渲染手臂的立方体宽度判定（形态玩家臂宽由形态几何决定，
        // 与皮肤模型无关——细臂皮肤玩家变身宽臂形态后爪尖同样切换为宽版）
        boolean slim = PadsLayer.isSlimArm(roots[0]);
        // ssc ClawDeformation.render：双臂 + 双腿（四爪行），脚部被盔甲靴覆盖时跳过；
        // 本 mod Murmol 形态下后爪向外偏移 0.5、向前移 1；Changed 人形胶兽后爪下移 2、向前移 1（模型像素）
        boolean mythosForm = wearer instanceof MurmolFormEntity;
        boolean changedHumanoid = wearer instanceof ChangedEntity && !mythosForm;
        boolean boots = !wearer.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                && wearer.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof ArmorItem;
        for (int i = 0; i < roots.length; i++) {
            if (i >= 2 && boots) {
                continue;
            }
            ClawTipsModel.renderLimb(roots[i], i, slim, mythosForm, changedHumanoid, ps, buf, light);
        }
    }

    /**
     * 第一人称：Changed 的 {@code PlayerRendererMixin#renderHandLayers} 在 vanilla renderHand 尾部
     * 以 {@code arm.storePose()} 捕获的手臂姿态调用本方法（AccessoryLayer 实现 FirstPersonLayer 转发），
     * 按捕获姿态复现第三人称变换链绘制持手侧爪尖。
     */
    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void renderFirstPersonOnArms(
            AccessorySlotContext<T> slotContext, PoseStack ps, RenderLayerParent<T, M> parent,
            MultiBufferSource buf, int light, net.minecraft.world.entity.HumanoidArm arm,
            net.minecraft.client.model.geom.PartPose armPose, float partialTicks) {
        boolean slim = slotContext.wearer() instanceof AbstractClientPlayer player
                && "slim".equals(player.getModelName());
        ClawTipsModel.renderFirstPersonArm(
                arm == net.minecraft.world.entity.HumanoidArm.LEFT, armPose, slim, ps, buf, light);
    }
}
