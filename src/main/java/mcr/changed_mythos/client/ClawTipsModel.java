package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcr.changed_mythos.ChangedMythic;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 爪尖模型 —— 自 SSC-Extras（Fabric/Yarn）的 {@code DrakeShoeModel} 与 {@code DrakeGearModel#clawTips}
 * 逐行移植到 Forge/Mojmap（{@code sscextras/client/DrakeShoeModel.java} → {@code DrakeGearModel.java}）：
 * 按 {@code DrakeShoeModel(-1, slim)} 构建手部铁壳 + 爪尖（贴图 uv 32,0），变换、几何与 ssc 完全一致，
 * 仅渲染爪尖部分（{@code drawPart} 的 clawTips 分支）。
 */
public final class ClawTipsModel {
    private static final ResourceLocation TEXTURE_TIPS = ChangedMythic.CMRL("textures/entity/netherite_claw_tips.png");

    private final Map<String, ModelPart> parts = new HashMap<>();
    private final Map<String, ModelPart> tips = new HashMap<>();

    public ClawTipsModel(int stage, boolean slim) {
        MeshDefinition data = new MeshDefinition();
        List<String> names = new ArrayList<>();
        // ssc DrakeShoeModel 构造循环（本项目只用到手部）
        for (boolean hand : new boolean[]{true}) {
            for (int side : new int[]{-1, 1}) {
                // ssc DrakeShoeModel 构造，stage < 0 分支
                float x = side * (hand ? (slim ? 5.5f : 6f) : 1.9f);
                float y = hand ? (slim ? 11.25f : 11.75f) : -0.3f;
                float z = -2.425f;
                float width = hand && slim ? 3.85f : 4.85f;
                float depth = 4.85f;
                float height = hand ? 3.5f : 2.6f;
                String bone = "biped" + (side < 0 ? "Left" : "Right") + "Arm";
                x = -x;
                var iron = CubeListBuilder.create().texOffs(0, 0);
                iron.addBox(x - width / 2, y, z, width, 0.32f, depth)
                        .addBox(x - width / 2, y, z, 0.3f, height, depth)
                        .addBox(x + width / 2 - 0.3f, y, z, 0.3f, height, depth)
                        .addBox(x - width / 2, y, z, width, height, 0.3f)
                        .addBox(x - width / 2, y + height - 0.3f, z, width, 0.3f, depth)
                        .addBox(x - width / 2, y, z + depth - 0.32f, width, height, 0.32f);
                float toeWidth = width / 3 - 0.14f;
                float toeHeight = 2.1f;   // ssc：hand、stage 非 1
                float toeLength = 1.65f;
                for (int toe = 0; toe < 3; toe++) {
                    iron.addBox(x - width / 2 + 0.07f + toe * width / 3,
                            y + 0.06f, z + depth - 0.4f, toeWidth, toeHeight, toeLength);
                }
                iron.texOffs(0, 32).addBox(x - width * 0.27f, y - 0.12f, z + depth * 0.2f,
                        width * 0.54f, 0.2f, depth * 0.5f);
                for (int toe = 0; toe < 3; toe++) {
                    iron.addBox(x - width / 2 + 0.16f + toe * width / 3,
                            y - 0.12f, z + depth - 0.3f, toeWidth - 0.18f, 0.2f, toeLength * 0.75f);
                }
                float bandHeight = Mth.clamp(height * 0.2f, 0.35f, 0.65f);
                float bandY = y + height - bandHeight - 0.15f;
                iron.texOffs(0, 32)
                        .addBox(x - width / 2 - 0.08f, bandY, z - 0.08f, 0.16f, bandHeight, depth + 0.16f)
                        .addBox(x + width / 2 - 0.08f, bandY, z - 0.08f, 0.16f, bandHeight, depth + 0.16f)
                        .addBox(x - width / 2 - 0.08f, bandY, z - 0.08f, width + 0.16f, bandHeight, 0.16f)
                        .addBox(x - width / 2 - 0.08f, bandY, z + depth - 0.08f, width + 0.16f, bandHeight, 0.16f);
                data.getRoot().addOrReplaceChild(bone, iron, PartPose.ZERO);
                if (stage < 0) {
                    // ssc DrakeShoeModel L95-98：为手部添加爪尖子部件
                    data.getRoot().addOrReplaceChild(bone + "_tips", clawTips(x,
                            y + 0.2f, z + depth - 1.2f,
                            width / 2.85f, toeHeight / 1.25f, toeLength / 1.65f), PartPose.ZERO);
                }
                names.add(bone);
            }
        }
        // ssc TexturedModelData.of(data, 64, 64).createModel()
        ModelPart model = LayerDefinition.create(data, 64, 64).bakeRoot();
        for (String child : names) {
            parts.put(child, model.getChild(child));
            if (model.hasChild(child + "_tips")) {
                tips.put(child, model.getChild(child + "_tips"));
            }
        }
    }

    /** ssc DrakeGearModel.clawTips 逐行移植 */
    private static CubeListBuilder clawTips(float center, float y, float z, float width, float height, float depth) {
        var tipsBuilder = CubeListBuilder.create().texOffs(32, 0);
        tipsBuilder.addBox(center - 1.15f * width, y + 0.59f * height, z - 0.95f * depth,
                2.3f * width, 0.55f * height, 1.3f * depth);
        for (int i = 0; i < 3; i++) {
            tipsBuilder.addBox(center + (i * 0.75f - 1.08f) * width,
                    y, z, 0.66f * width, 0.65f * height, 1.65f * depth);
        }
        return tipsBuilder;
    }

    /** ssc DrakeShoeModel.drawPart 逐行移植（本项目仅渲染爪尖） */
    private void drawPart(String bone, boolean clawTipsFlag, PoseStack ps, MultiBufferSource buf, int light) {
        ModelPart part = (clawTipsFlag ? tips : parts).get(bone);
        if (part != null) {
            part.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEXTURE_TIPS)),
                    light, OverlayTexture.NO_OVERLAY);
        }
    }

    /**
     * ssc DrakeShoeModel.renderOriginalLimb 逐行移植（Yarn {@code limb.rotate(matrices)} = Mojmap
     * {@code translateAndRotate}）：跟随传入手臂骨骼的枢轴与旋转，翻转 + 平移到手掌位置后绘制。
     */
    public void renderOriginalLimb(ModelPart limb, boolean left, boolean hand, boolean slim, boolean clawTipsFlag,
                                   PoseStack ps, MultiBufferSource buf, int light) {
        ps.pushPose();
        limb.translateAndRotate(ps);
        ps.scale(1.0F, -1.0F, -1.0F);
        ps.translate((left ? -1 : 1) * (hand ? 5f : 1.9f) / 16f,
                -(hand ? (slim ? 21.5f : 22f) : 12f) / 16f, 0f);
        drawPart("biped" + (left ? "Left" : "Right") + (hand ? "Arm" : "Leg"), clawTipsFlag, ps, buf, light);
        ps.popPose();
    }
}
