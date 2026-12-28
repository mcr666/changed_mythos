package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcr.changed_mythos.handler.RestraintAccessories;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;

/**
 * 爪尖玩家渲染层 —— 自 SSC-Extras 的 {@code DrakeShoesFeatureRenderer}（Fabric/Yarn）逐行移植：
 * 以 {@code FeatureRenderer}（Mojmap {@code RenderLayer}）挂载在 PlayerRenderer 上，
 * 在正式模型渲染管线内绘制（而非 RenderPlayerEvent.Post），变换与 ssc 完全一致。
 * 穿戴爪尖饰品时在双手绘制爪尖（无龙爪靴，{@code !handShoes} 恒为 true）。
 */
public final class ClawTipsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static ClawTipsModel NORMAL, SLIM;

    public ClawTipsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        // ssc DrakeShoesFeatureRenderer.render：hands = supported(player, true)
        if (player.isSpectator() || player.isInvisible()) return;
        if (!RestraintAccessories.wearing(player, RestraintAccessoryItem.Kind.CLAW_TIPS)) return;
        boolean slim = "slim".equals(player.getModelName());
        if (slim ? SLIM == null : NORMAL == null) {
            if (slim) SLIM = new ClawTipsModel(-1, true); else NORMAL = new ClawTipsModel(-1, false);
        }
        ClawTipsModel model = slim ? SLIM : NORMAL;
        var context = getParentModel();
        // ssc L40-42：renderOriginalLimb(model.leftArm, true, true, slim, !handShoes, ...)（无龙爪靴恒 true）
        model.renderOriginalLimb(context.leftArm, true, true, slim, true, ps, buf, light);
        model.renderOriginalLimb(context.rightArm, false, true, slim, true, ps, buf, light);
    }
}
