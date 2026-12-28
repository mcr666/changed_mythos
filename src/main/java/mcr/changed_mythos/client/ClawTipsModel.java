package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcr.changed_mythos.ChangedMythic;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 爪尖渲染 —— 完全对齐 ssc-extras 爪棘果（Clawthorn）的网格渲染（{@code ClawDeformation}）：
 * 加载爪棘果爪网格 {@code models/body_morph/clawthorn.json}（贴图 {@code pad.png}），
 * 按爪棘果的 {@code attach} 变换逐根绘制——每只手臂 / 腿 3 根爪，掌侧行与趾根行
 * 对齐爪棘果的生长位（slim 模型间距收窄），穿戴饰品即视为满生长（scale 1）。
 * 变换链与 ssc 逐行一致：肢体骨骼枢轴旋转 → 指位平移 → 网格发射。
 */
public final class ClawTipsModel {
    private static BodyMesh MESH;

    private ClawTipsModel() {
    }

    private static BodyMesh mesh() {
        if (MESH == null) {
            MESH = BodyMesh.load(ChangedMythic.CMRL("models/body_morph/clawthorn.json"),
                    ChangedMythic.CMRL("textures/body_morph/"));
        }
        return MESH;
    }

    /**
     * 第三人称：在指定肢体骨骼（0 leftArm / 1 rightArm / 2 leftLeg / 3 rightLeg）上
     * 绘制 3 根爪棘果式爪尖。ssc {@code ClawDeformation#vanilla} 逐行移植。
     * {@code mythosForm} 为 true 时（本 mod Murmol 形态），后爪整体向外偏移 0.5、向前移 1（模型像素）；
     * {@code changedHumanoid} 为 true 时（Changed 人形胶兽），左脚后爪下移 2、右脚后爪上移 1、均前移 1（模型像素）。
     */
    public static void renderLimb(ModelPart root, int limbIndex, boolean slim, boolean mythosForm,
                                  boolean changedHumanoid, PoseStack ps, MultiBufferSource buf, int light) {
        if (!root.visible) {
            return; // 形态模型中隐藏 / 占位的肢体（如乘黄的 0.01 空壳腿）不绘制爪尖
        }
        var consumer = buf.getBuffer(RenderType.entityCutoutNoCull(mesh().texture()));
        for (int digit = 0; digit < 3; digit++) {
            ps.pushPose();
            root.translateAndRotate(ps);
            attach(limbIndex, digit, slim, mythosForm, changedHumanoid, ps);
            mesh().emit(ps, consumer, light);
            ps.popPose();
        }
    }

    /**
     * 第一人称：按 vanilla renderHand 捕获的手臂姿态（{@code arm.storePose()}）复现
     * 枢轴平移 + 旋转后走同一 {@link #attach} 变换链。
     */
    public static void renderFirstPersonArm(boolean left, PartPose armPose, boolean slim,
                                            PoseStack ps, MultiBufferSource buf, int light) {
        int limbIndex = left ? 0 : 1;
        var consumer = buf.getBuffer(RenderType.entityCutoutNoCull(mesh().texture()));
        for (int digit = 0; digit < 3; digit++) {
            ps.pushPose();
            ps.translate(armPose.x / 16.0F, armPose.y / 16.0F, armPose.z / 16.0F);
            ps.mulPose(new org.joml.Quaternionf().rotationZYX(armPose.zRot, armPose.yRot, armPose.xRot));
            attach(limbIndex, digit, slim, false, false, ps);
            mesh().emit(ps, consumer, light);
            ps.popPose();
        }
    }

    /** ssc ClawDeformation#attach 逐行移植：每根爪在手掌 / 脚底的指位（slim 间距收窄）。
     *  本 mod 形态的后爪附加偏移：向外 0.5（左 +x / 右 −x）、向前 1（−z）；
     *  Changed 人形胶兽的后爪附加偏移：左脚下移 2（+y）、右脚上移 1（净 +1）、均向前 1（−z），均为模型像素。 */
    private static void attach(int limbIndex, int digit, boolean slim,
                               boolean mythosForm, boolean changedHumanoid, PoseStack ps) {
        boolean hand = limbIndex < 2;
        boolean left = limbIndex % 2 == 0;
        float center = hand ? (left ? 1 : -1) * (slim ? 0.5f : 1) : 0;
        float spacing = hand && slim ? 1 : 1.45f;
        float x = center + (digit - 1) * spacing;
        float y = hand ? 9.48f : 11.48f;
        float z = -1.85f;
        if (!hand) {
            if (mythosForm) {
                x += left ? 0.5f : -0.5f;
                z -= 1.0f;
            } else if (changedHumanoid) {
                y += left ? 2.0f : 1.0f; // 右脚爪尖上移 1（净 +1）
                z -= 1.0f;
            }
        }
        ps.translate(x / 16.0F, y / 16.0F, z / 16.0F);
    }
}
