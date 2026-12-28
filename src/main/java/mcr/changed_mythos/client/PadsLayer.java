package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 肉垫渲染层 —— 自 ssc-extras PawPadDeformation 移植，挂在正式模型渲染管线内
 * （{@code EntityRenderersEvent.AddLayers} 注册到玩家渲染器）：
 * 官方渲染栈自带实体朝向与姿态，肢体骨骼旋转自动跟随（修复事件后处理导致的
 * 世界绝对方向问题）。已长出肉垫（魔法肉球食用）的玩家在双手掌心与双脚脚底
 * 渲染肉垫几何——掌心 1 块 + 三趾下各 1 块（贴图 pad.png，uv 与 ssc 完全一致）。
 */
public final class PadsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public PadsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isSpectator() || player.isInvisible() || !PadsClient.hasPads(player)
                || !FormRenderWhitelist.allowed(player)) {
            return; // 仅白名单形态（未兽化玩家 / 本 mod 形态 / 指定 Changed 系形态）渲染肉垫
        }
        // 骨骼获取：Changed 形态模型（AdvancedHumanoidModel）的 HumanoidModel 字段是空壳骨骼，
        // 必须走其 getArm/getLeg 拿真实动画骨骼；原生 HumanoidModel（未兽化玩家）字段即真实骨骼
        ModelPart[] limbs;
        if (getParentModel() instanceof AdvancedHumanoidModel<?> advanced) {
            limbs = new ModelPart[] {
                    advanced.getArm(HumanoidArm.LEFT), advanced.getArm(HumanoidArm.RIGHT),
                    advanced.getLeg(HumanoidArm.LEFT), advanced.getLeg(HumanoidArm.RIGHT)};
        } else if (getParentModel() instanceof HumanoidModel) {
            HumanoidModel<AbstractClientPlayer> humanoid = getParentModel();
            limbs = new ModelPart[] {humanoid.leftArm, humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg};
        } else {
            return;
        }
        // 粗细臂适配按实际渲染手臂的立方体宽度判定（形态玩家臂宽由形态几何决定，
        // 与皮肤模型无关——细臂皮肤玩家变身宽臂形态后肉垫同样切换为宽版）
        boolean slim = isSlimArm(limbs[0]);
        ModelPart root = PadsClient.pads(slim);
        String[] names = {"left_arm", "right_arm", "left_leg", "right_leg"};
        var consumer = buf.getBuffer(RenderType.entityCutoutNoCull(PadsClient.TEXTURE));
        for (int i = 0; i < limbs.length; i++) {
            ps.pushPose();
            limbs[i].translateAndRotate(ps);
            root.getChild(names[i]).render(ps, consumer, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }

    /** 按手臂子树立方体的最大 X 向宽度判定粗细臂：≥3.5px 为宽臂（4px/多数形态），其余（含 3px 细臂与退化空壳）按细臂。 */
    static boolean isSlimArm(ModelPart arm) {
        final float[] widest = {0.0F};
        arm.visit(new PoseStack(), (pose, name, random, cube) ->
                widest[0] = Math.max(widest[0], Math.abs(cube.maxX - cube.minX)));
        return widest[0] < 3.5F;
    }
}
