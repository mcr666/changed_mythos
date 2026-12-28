package mcr.changed_mythos.client.models.murmol;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.entity.murmol.ChenhuangEntity;
import net.foxyas.changedaddon.entity.api.IAlphaAbleEntity;
import net.ltxprogrammer.changed.client.renderer.animate.HumanoidAnimator;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 乘黄模型 —— 用户在 MurmolMod 基础上修订后的 Blockbench 导出（LatexChenhuang）。
 * 原始导出为 body{torso,head,arms,legs} 嵌套结构，body 层展平后按净偏移
 * 对齐 Changed 人形骨骼约定（Head/Torso/RightArm/LeftArm/RightLeg/LeftLeg），
 * 子部件几何与贴图 UV 以导出文件为准；尾巴 4 节链挂在 Torso 下，
 * 用 AnimatorPresets.wolfTail + Murmol Bedrock 动画驱动。
 */
public class LatexChenhuang extends AdvancedHumanoidModel<ChenhuangEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            ChangedMythic.ChangedMythicModelResourceLocation("latex_cheng_huang");
    /** MurmolMod 的 Bedrock 动画文件（复制到本 mod 资源目录）。 */
    private static final ResourceLocation ANIM_FILE = ChangedMythic.CMRL("player_animations/chen_huang_anim.json");

    public final ModelPart RightLeg;
    public final ModelPart LeftLeg;
    public final ModelPart Head;
    public final ModelPart Torso;
    public final ModelPart RightArm;
    public final ModelPart LeftArm;
    public final ModelPart Tail;
    private final HumanoidAnimator<ChenhuangEntity, LatexChenhuang> animator;
    private final BedrockAnimationPlayer bedrockPlayer;
    private final Map<String, List<ModelPart>> bedrockMapping;
    private final Map<ModelPart, PartPose> bedrockBase;

    public LatexChenhuang(ModelPart root) {
        super(root);
        this.RightLeg = root.getChild("RightLeg");
        this.LeftLeg = root.getChild("LeftLeg");
        this.Head = root.getChild("Head");
        this.Torso = root.getChild("Torso");
        this.RightArm = root.getChild("RightArm");
        this.LeftArm = root.getChild("LeftArm");
        this.Tail = this.Torso.getChild("Tail");

        var tailPrimary = Tail.getChild("TailPrimary");
        var tailSecondary = tailPrimary.getChild("TailSecondary");
        var tailTertiary = tailSecondary.getChild("TailTertiary");
        var tailQuaternary = tailTertiary.getChild("TailQuaternary");

        // 空 animator：Changed 人形动画与 Murmol bedrock 动画叠加会产生错误偏移，
        // 乘黄的骨骼姿态完全由 applyBedrockAnimations 驱动（bedrock 文件已含尾巴动画）
        animator = HumanoidAnimator.of(this);

        // ==== Murmol Bedrock 动画驱动（骨骼名映射：展平后的根骨骼 pivot 与原模型对齐）====
        // 注意："body" 包裹骨骼不在此驱动，其位移/旋转由渲染器 PoseStack 施加（applyBodyRenderTransform），
        // 与 Murmol 的 FeralBedrockPlayerAnimator.applyBodyRenderTransform 语义一致
        this.bedrockPlayer = BedrockAnimationPlayer.get(ANIM_FILE);
        this.bedrockBase = BedrockAnimationPlayer.captureBases(BedrockAnimationPlayer.parts(
                Head, Torso, RightArm, LeftArm, RightLeg, LeftLeg,
                tailPrimary, tailSecondary, tailTertiary, tailQuaternary));
        this.bedrockMapping = new HashMap<>();
        bedrockMapping.put("torso", BedrockAnimationPlayer.parts(Torso));
        bedrockMapping.put("head", BedrockAnimationPlayer.parts(Head));
        bedrockMapping.put("right_arm", BedrockAnimationPlayer.parts(RightArm));
        bedrockMapping.put("left_arm", BedrockAnimationPlayer.parts(LeftArm));
        bedrockMapping.put("right_leg", BedrockAnimationPlayer.parts(RightLeg));
        bedrockMapping.put("left_leg", BedrockAnimationPlayer.parts(LeftLeg));
        bedrockMapping.put("TailPrimary", BedrockAnimationPlayer.parts(tailPrimary));
        bedrockMapping.put("TailSecondary", BedrockAnimationPlayer.parts(tailSecondary));
        bedrockMapping.put("TailTertiary", BedrockAnimationPlayer.parts(tailTertiary));
        bedrockMapping.put("TailQuaternary", BedrockAnimationPlayer.parts(tailQuaternary));
    }

    /** 根据实体状态选择 Murmol 动画名（骨骼驱动与 body 渲染变换共用，保证两侧采样同一动画）。
     *  状态判定复刻 Murmol FeralBedrockPlayerAnimator.animationState：移动按水平速度 + 迟滞阈值，
     *  坠落阈值 deltaMovement.y < -0.08，疾跑直接用 isSprinting。 */
    private static String selectAnimationName(ChenhuangEntity entity, float limbSwingAmount) {
        if (entity.isSleeping()) {
            return "feral_sleep";
        }
        if (entity.isFallFlying()) {
            return "feral_elytra_fly";
        }
        if (entity.isSwimming()) {
            return "feral_swim";
        }
        if (entity.swinging) {
            return "feral_attack";
        }
        if (entity.getAttackAnim(1.0F) > 0.0F) {
            return "feral_attack";
        }
        if (!entity.onGround()) {
            return entity.getDeltaMovement().y < -0.08F ? "feral_fall" : "feral_jump";
        }
        boolean moving = isMovingHorizontally(entity) || limbSwingAmount > 0.02F;
        if (entity.isCrouching()) {
            return moving ? "feral_sneak_walk" : "feral_sneak_idle";
        }
        if (moving) {
            return entity.isSprinting() ? "feral_run" : "feral_walk";
        }
        return "feral_idle";
    }

    /** 水平移动判定（复刻 Murmol：水平速度平方 > 0.0004）。 */
    private static boolean isMovingHorizontally(ChenhuangEntity entity) {
        var movement = entity.getDeltaMovement();
        return movement.x * movement.x + movement.z * movement.z > 0.0004D;
    }

    /** 攻击动画的采样时间（与 setupAnim 骨骼驱动保持一致）。 */
    private static float animationTimeFor(ChenhuangEntity entity, String anim, float ageInTicks) {
        if ("feral_attack".equals(anim)) {
            return (1.0F - entity.swingTime / 6.0F) * 0.5F;
        }
        return ageInTicks / 20.0F;
    }

    /** 根据实体状态施加 Murmol 动画（核心骨骼与尾巴分槽位混合），返回选中的动画名。 */
    private String applyBedrockAnimations(ChenhuangEntity entity, float limbSwingAmount, float ageInTicks) {
        float t = ageInTicks / 20.0F;
        String anim = selectAnimationName(entity, limbSwingAmount);
        if ("feral_attack".equals(anim)) {
            bedrockPlayer.apply(entity, "core", anim, animationTimeFor(entity, anim, ageInTicks), bedrockMapping, bedrockBase, ageInTicks);
            bedrockPlayer.apply(entity, "tail", "tail_walk", t, bedrockMapping, bedrockBase, ageInTicks);
            return anim;
        }
        bedrockPlayer.apply(entity, "core", anim, t, bedrockMapping, bedrockBase, ageInTicks);
        bedrockPlayer.apply(entity, "tail", limbSwingAmount > 0.05F ? "tail_walk" : "tail_idle", t, bedrockMapping, bedrockBase, ageInTicks);
        return anim;
    }

    // ==== body 渲染变换（Murmol FeralBedrockPlayerAnimator.applyBodyRenderTransform 移植）====
    /** 乘黄在 Murmol 未设置 bodyYOffset（默认 0），基准 Z 校准 +1。 */
    private static final float BODY_BASE_Y = 0.0F;
    private static final float BODY_BASE_Z = 1.0F;
    /**
     * 模型像素 → 世界单位换算。Murmol 包装模型渲染时乘 0.938，故其换算为 0.0625 * 0.938；
     * 本 mod 展平模型在标准 1/16 格人形空间（未乘 0.938），必须用 0.0625，否则站立悬空约 0.8 像素。
     */
    private static final float BODY_PIXEL_SCALE = 0.0625F;
    /** 潜行时 body 上移量（模型像素）：蹲伏动画把脚底压低约 1.8 像素，+2 用于把脚底抬回地面。 */
    private static final float CROUCH_RENDER_Y_DELTA = 2.0F;
    /** body 通道静息净值复刻：动画缺失时的回退（向下 13 / 向前 5 模型像素）。 */
    private static final float BODY_FALLBACK_Y = -13.0F;
    private static final float BODY_FALLBACK_Z = -5.0F;

    /**
     * 在渲染器 PoseStack（setupRotations 之后、scale(-1,-1,1) 之前的世界坐标系）上施加
     * body 包裹骨骼的位移/旋转/缩放：先平移到髋部枢轴 (0,0.75,0)，应用 body 通道后复位。
     * 基准偏移复刻 Murmol 乘黄：动画 body 静息 [0,-13,-6] + 基准 [0,+1] = 净值 -13/-5。
     */
    public static void applyBodyRenderTransform(ChenhuangEntity entity, PoseStack poseStack, float ageInTicks) {
        BedrockAnimationPlayer player = BedrockAnimationPlayer.get(ANIM_FILE);
        String anim = selectAnimationName(entity, entity.walkAnimation.speed());
        if (anim == null) {
            return;
        }
        float time = animationTimeFor(entity, anim, ageInTicks);
        Vector3f pos = player.samplePosition(anim, time);
        if (pos == null) {
            pos = new Vector3f(0.0F, BODY_FALLBACK_Y, BODY_FALLBACK_Z);
        }
        Vector3f rot = player.sampleRotation(anim, "body", time);
        Vector3f scale = player.sampleScale(anim, time);
        if (scale != null) {
            poseStack.scale(scale.x(), scale.y(), scale.z());
        }
        float bodyX = pos.x();
        float bodyY = pos.y() + BODY_BASE_Y + (entity.isCrouching() ? CROUCH_RENDER_Y_DELTA : 0.0F);
        float bodyZ = pos.z() + BODY_BASE_Z;
        // alpha 血清：ChangedAddon 的 alpha 渲染缩放施加在 body 变换内侧，补偿量不随之缩放会导致
        // 模型垂直错位（悬空/下陷），因此把 body 位移与髋部枢轴平移同步乘以该系数（非 alpha 恒为 1）。
        float alphaScale = 1.0F;
        if (entity instanceof IAlphaAbleEntity alpha && alpha.isAlpha()) {
            alphaScale = alpha.alphaScaleForRender();
        }
        poseStack.translate(-bodyX * BODY_PIXEL_SCALE * alphaScale,
                bodyY * BODY_PIXEL_SCALE * alphaScale + 0.75F * alphaScale,
                bodyZ * BODY_PIXEL_SCALE * alphaScale);
        if (rot != null) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(rot.z()));
            poseStack.mulPose(Axis.YP.rotationDegrees(-rot.y()));
            poseStack.mulPose(Axis.XP.rotationDegrees(-rot.x()));
        }
        poseStack.translate(0.0F, -0.75F * alphaScale, 0.0F);
    }

    @SuppressWarnings("unused")
    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // ==== Torso（原 body->torso，净偏移 (0,0,0)）====
        PartDefinition torso = partdefinition.addOrReplaceChild("Torso", CubeListBuilder.create().texOffs(48, 0).addBox(-4.0F, 4.8F, -2.6F, 8.0F, 12.0F, 6.0F, new CubeDeformation(0.0F))
                .texOffs(76, 0).addBox(-4.5F, -0.2F, -3.2F, 9.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition backcorn = torso.addOrReplaceChild("backcorn", CubeListBuilder.create().texOffs(104, 120).addBox(-0.3F, -2.5F, 2.45F, 3.0F, 2.0F, 3.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0.4F, 4.75F, 2.75F, -1.5708F, 0.0698F, -0.0436F));

        PartDefinition backcorn_r1 = backcorn.addOrReplaceChild("backcorn_r1", CubeListBuilder.create().texOffs(104, 120).addBox(-0.6F, -2.0F, -0.4F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.35F, -5.55F, 4.85F, -0.8727F, 0.0F, 0.0F));

        PartDefinition backcorn_r2 = backcorn.addOrReplaceChild("backcorn_r2", CubeListBuilder.create().texOffs(104, 120).addBox(-1.3F, -3.0F, -0.7F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(1.5F, -3.5F, 3.95F, -0.4363F, 0.0F, 0.0F));

        PartDefinition backcorn_r3 = backcorn.addOrReplaceChild("backcorn_r3", CubeListBuilder.create().texOffs(104, 120).addBox(-2.0F, -3.0F, -1.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(1.75F, -1.75F, 3.4F, -0.2618F, 0.0F, 0.0F));

        PartDefinition backcorn2 = torso.addOrReplaceChild("backcorn2", CubeListBuilder.create().texOffs(104, 120).addBox(-0.3F, -2.5F, 2.45F, 3.0F, 2.0F, 3.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-2.85F, 4.75F, 2.75F, -1.5708F, -0.0698F, 0.0436F));

        PartDefinition backcorn_r4 = backcorn2.addOrReplaceChild("backcorn_r4", CubeListBuilder.create().texOffs(104, 120).addBox(-0.6F, -2.0F, -0.4F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.35F, -5.55F, 4.85F, -0.8727F, 0.0F, 0.0F));

        PartDefinition backcorn_r5 = backcorn2.addOrReplaceChild("backcorn_r5", CubeListBuilder.create().texOffs(104, 120).addBox(-1.3F, -3.0F, -0.7F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(1.5F, -3.5F, 3.95F, -0.4363F, 0.0F, 0.0F));

        PartDefinition backcorn_r6 = backcorn2.addOrReplaceChild("backcorn_r6", CubeListBuilder.create().texOffs(104, 120).addBox(-2.0F, -3.0F, -1.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(1.75F, -1.75F, 3.4F, -0.2618F, 0.0F, 0.0F));

        PartDefinition backcorn3 = torso.addOrReplaceChild("backcorn3", CubeListBuilder.create(), PartPose.offsetAndRotation(-0.1F, 8.5F, 1.25F, -1.6581F, 0.0698F, -0.0873F));

        PartDefinition backcorn_r7 = backcorn3.addOrReplaceChild("backcorn_r7", CubeListBuilder.create().texOffs(104, 120).addBox(-0.6F, -2.0F, -0.4F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.35F, -5.55F, 4.85F, -0.8727F, 0.0F, 0.0F));

        PartDefinition backcorn_r8 = backcorn3.addOrReplaceChild("backcorn_r8", CubeListBuilder.create().texOffs(104, 120).addBox(-1.3F, -3.0F, -0.7F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(1.5F, -3.5F, 3.95F, -0.4363F, 0.0F, 0.0F));

        PartDefinition backcorn_r9 = backcorn3.addOrReplaceChild("backcorn_r9", CubeListBuilder.create().texOffs(104, 120).addBox(-2.0F, -3.0F, -1.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(1.75F, -1.75F, 3.4F, -0.2618F, 0.0F, 0.0F));

        PartDefinition backcorn4 = torso.addOrReplaceChild("backcorn4", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.35F, 8.3F, 1.25F, -1.6581F, -0.0698F, 0.0873F));

        PartDefinition backcorn_r10 = backcorn4.addOrReplaceChild("backcorn_r10", CubeListBuilder.create().texOffs(104, 120).addBox(-0.6F, -2.0F, -0.4F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.35F, -5.55F, 4.85F, -0.8727F, 0.0F, 0.0F));

        PartDefinition backcorn_r11 = backcorn4.addOrReplaceChild("backcorn_r11", CubeListBuilder.create().texOffs(104, 120).addBox(-1.3F, -3.0F, -0.7F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(1.5F, -3.5F, 3.95F, -0.4363F, 0.0F, 0.0F));

        PartDefinition backcorn_r12 = backcorn4.addOrReplaceChild("backcorn_r12", CubeListBuilder.create().texOffs(104, 120).addBox(-2.0F, -3.0F, -1.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(1.75F, -1.75F, 3.4F, -0.2618F, 0.0F, 0.0F));

        PartDefinition Tail = torso.addOrReplaceChild("Tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 16.3544F, 0.9216F, -1.0472F, 0.0F, 0.0F));

        PartDefinition TailPrimary = Tail.addOrReplaceChild("TailPrimary", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

        PartDefinition TailPrimary_r1 = TailPrimary.addOrReplaceChild("TailPrimary_r1", CubeListBuilder.create().texOffs(0, 89).addBox(-2.0F, 0.75F, -1.5F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.5F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.1781F, 0.0F, 0.0F));

        PartDefinition TailSecondary = TailPrimary.addOrReplaceChild("TailSecondary", CubeListBuilder.create(), PartPose.offset(0.0F, 1.25F, 5.6F));

        PartDefinition TailSecondary_r1 = TailSecondary.addOrReplaceChild("TailSecondary_r1", CubeListBuilder.create().texOffs(16, 89).addBox(-2.5F, -0.45F, -2.0F, 5.0F, 8.0F, 5.0F, new CubeDeformation(0.7F)), PartPose.offsetAndRotation(0.0F, 0.5F, 0.0F, 1.4835F, 0.0F, 0.0F));

        PartDefinition TailTertiary = TailSecondary.addOrReplaceChild("TailTertiary", CubeListBuilder.create(), PartPose.offset(0.0F, 0.75F, 7.1F));

        PartDefinition TailTertiary_r1 = TailTertiary.addOrReplaceChild("TailTertiary_r1", CubeListBuilder.create().texOffs(36, 89).addBox(-2.0F, -0.7F, -1.95F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.6F)), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, 1.8326F, 0.0F, 0.0F));

        PartDefinition TailQuaternary = TailTertiary.addOrReplaceChild("TailQuaternary", CubeListBuilder.create(), PartPose.offset(0.0F, -0.6F, 1.55F));

        PartDefinition TailQuaternary_r1 = TailQuaternary.addOrReplaceChild("TailQuaternary_r1", CubeListBuilder.create().texOffs(52, 89).addBox(-2.0F, -1.2F, -1.95F, 4.0F, 4.0F, 4.0F, new CubeDeformation(-0.4F)), PartPose.offsetAndRotation(0.0F, -0.7F, 3.0F, 2.0071F, 0.0F, 0.0F));

        // ==== Head（原 body->head，净偏移 (0,0,0)）====
        PartDefinition head = partdefinition.addOrReplaceChild("Head", CubeListBuilder.create().texOffs(90, 45).addBox(-1.0F, -1.0F, -4.8F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(80, 45).addBox(-1.5F, -3.0F, -5.4F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(48, 45).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition aHead_r1 = head.addOrReplaceChild("aHead_r1", CubeListBuilder.create().texOffs(96, 45).addBox(-1.0F, -29.625F, -0.95F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 26.0F, 0.6F, 0.1745F, 0.0F, 0.0F));

        PartDefinition LeftEarPivot = head.addOrReplaceChild("LeftEarPivot", CubeListBuilder.create().texOffs(0, 67).addBox(-1.8085F, -13.4613F, 7.591F, 4.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(10, 67).addBox(-1.3126F, -11.035F, 8.2792F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.04F))
                .texOffs(18, 67).addBox(-1.7587F, -14.4192F, 7.5723F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(26, 67).addBox(-1.7587F, -15.4192F, 7.5723F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(32, 67).addBox(-1.3587F, -13.0692F, 8.2723F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.04F)), PartPose.offsetAndRotation(2.9611F, 0.2402F, -11.5213F, -0.4454F, -0.4957F, 0.7974F));

        PartDefinition furLeft = LeftEarPivot.addOrReplaceChild("furLeft", CubeListBuilder.create(), PartPose.offset(0.5F, 1.65F, 0.3F));

        PartDefinition furLeft_r1 = furLeft.addOrReplaceChild("furLeft_r1", CubeListBuilder.create().texOffs(86, 67).mirror().addBox(-9.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)).mirror(false), PartPose.offsetAndRotation(0.9F, -1.1F, -0.9F, 0.0F, 1.5708F, 0.0F));

        PartDefinition furLeft_r2 = furLeft.addOrReplaceChild("furLeft_r2", CubeListBuilder.create().texOffs(80, 67).mirror().addBox(5.1257F, -13.2613F, 5.0235F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)).mirror(false), PartPose.offsetAndRotation(-0.2F, -1.1F, -0.3F, 0.0F, -0.8727F, 0.0F));

        PartDefinition furLeft_r3 = furLeft.addOrReplaceChild("furLeft_r3", CubeListBuilder.create().texOffs(74, 67).mirror().addBox(-8.0365F, -13.2613F, 3.6379F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)).mirror(false), PartPose.offsetAndRotation(1.2F, -1.1F, -0.1F, 0.0F, 0.8727F, 0.0F));

        PartDefinition furLeft_r4 = furLeft.addOrReplaceChild("furLeft_r4", CubeListBuilder.create().texOffs(68, 67).mirror().addBox(-9.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)).mirror(false), PartPose.offsetAndRotation(0.9F, -0.7F, -1.2F, 0.0F, 1.5708F, 0.0F));

        PartDefinition furLeft_r5 = furLeft.addOrReplaceChild("furLeft_r5", CubeListBuilder.create().texOffs(62, 67).mirror().addBox(-9.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)).mirror(false), PartPose.offsetAndRotation(0.9F, -0.3F, -1.5F, 0.0F, 1.5708F, 0.0F));

        PartDefinition furLeft_r6 = furLeft.addOrReplaceChild("furLeft_r6", CubeListBuilder.create().texOffs(56, 67).mirror().addBox(5.1257F, -13.2613F, 5.0772F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)).mirror(false), PartPose.offsetAndRotation(-0.3F, -0.7F, -0.5F, 0.0F, -0.8727F, 0.0F));

        PartDefinition furLeft_r7 = furLeft.addOrReplaceChild("furLeft_r7", CubeListBuilder.create().texOffs(50, 67).mirror().addBox(5.1257F, -13.2613F, 5.065F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)).mirror(false), PartPose.offsetAndRotation(-0.4F, -0.2F, -0.6F, 0.0F, -0.8727F, 0.0F));

        PartDefinition furLeft_r8 = furLeft.addOrReplaceChild("furLeft_r8", CubeListBuilder.create().texOffs(44, 67).mirror().addBox(-8.0365F, -13.2613F, 3.6918F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)).mirror(false), PartPose.offsetAndRotation(1.3F, -0.7F, -0.3F, 0.0F, 0.8727F, 0.0F));

        PartDefinition furLeft_r9 = furLeft.addOrReplaceChild("furLeft_r9", CubeListBuilder.create().texOffs(38, 67).mirror().addBox(-8.0365F, -13.2613F, 3.6794F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)).mirror(false), PartPose.offsetAndRotation(1.4F, -0.2F, -0.4F, 0.0F, 0.8727F, 0.0F));

        PartDefinition RightEarPivot = head.addOrReplaceChild("RightEarPivot", CubeListBuilder.create().texOffs(32, 61).addBox(-2.1915F, -13.4613F, 7.591F, 4.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(42, 61).addBox(-1.5874F, -11.135F, 8.2792F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.04F))
                .texOffs(50, 61).addBox(-1.1913F, -14.4192F, 7.5723F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(58, 61).addBox(-0.1913F, -15.4192F, 7.5723F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(64, 61).addBox(-0.5913F, -13.0692F, 8.2723F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.04F)), PartPose.offsetAndRotation(-2.9342F, 0.233F, -11.5471F, -0.4454F, 0.4957F, -0.7974F));

        PartDefinition furRight = RightEarPivot.addOrReplaceChild("furRight", CubeListBuilder.create(), PartPose.offset(-0.5F, 1.75F, 0.3F));

        PartDefinition furRight_r1 = furRight.addOrReplaceChild("furRight_r1", CubeListBuilder.create().texOffs(118, 61).addBox(7.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)), PartPose.offsetAndRotation(-0.9F, -1.1F, -0.9F, 0.0F, -1.5708F, 0.0F));

        PartDefinition furRight_r2 = furRight.addOrReplaceChild("furRight_r2", CubeListBuilder.create().texOffs(112, 61).addBox(-7.1257F, -13.2613F, 5.0235F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)), PartPose.offsetAndRotation(0.2F, -1.1F, -0.3F, 0.0F, 0.8727F, 0.0F));

        PartDefinition furRight_r3 = furRight.addOrReplaceChild("furRight_r3", CubeListBuilder.create().texOffs(106, 61).addBox(6.0365F, -13.2613F, 3.6379F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3002F)), PartPose.offsetAndRotation(-1.2F, -1.1F, -0.1F, 0.0F, -0.8727F, 0.0F));

        PartDefinition furRight_r4 = furRight.addOrReplaceChild("furRight_r4", CubeListBuilder.create().texOffs(100, 61).addBox(7.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)), PartPose.offsetAndRotation(-0.9F, -0.7F, -1.2F, 0.0F, -1.5708F, 0.0F));

        PartDefinition furRight_r5 = furRight.addOrReplaceChild("furRight_r5", CubeListBuilder.create().texOffs(94, 61).addBox(7.591F, -13.2613F, -1.7085F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(-0.9F, -0.3F, -1.5F, 0.0F, -1.5708F, 0.0F));

        PartDefinition furRight_r6 = furRight.addOrReplaceChild("furRight_r6", CubeListBuilder.create().texOffs(88, 61).addBox(-7.1257F, -13.2613F, 5.0772F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)), PartPose.offsetAndRotation(0.3F, -0.7F, -0.5F, 0.0F, 0.8727F, 0.0F));

        PartDefinition furRight_r7 = furRight.addOrReplaceChild("furRight_r7", CubeListBuilder.create().texOffs(82, 61).addBox(-7.1257F, -13.2613F, 5.065F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(0.4F, -0.2F, -0.6F, 0.0F, 0.8727F, 0.0F));

        PartDefinition furRight_r8 = furRight.addOrReplaceChild("furRight_r8", CubeListBuilder.create().texOffs(76, 61).addBox(6.0365F, -13.2613F, 3.6918F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3001F)), PartPose.offsetAndRotation(-1.3F, -0.7F, -0.3F, 0.0F, -0.8727F, 0.0F));

        PartDefinition furRight_r9 = furRight.addOrReplaceChild("furRight_r9", CubeListBuilder.create().texOffs(70, 61).addBox(6.0365F, -13.2613F, 3.6794F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(-1.4F, -0.2F, -0.4F, 0.0F, -0.8727F, 0.0F));

        PartDefinition CheekFur = head.addOrReplaceChild("CheekFur", CubeListBuilder.create(), PartPose.offset(-2.0F, 19.25F, -23.75F));

        PartDefinition LeftCheek = CheekFur.addOrReplaceChild("LeftCheek", CubeListBuilder.create(), PartPose.offset(5.0F, 1.25F, 0.0F));

        PartDefinition LeftCheek_r1 = LeftCheek.addOrReplaceChild("LeftCheek_r1", CubeListBuilder.create().texOffs(25, 61).addBox(0.44F, -3.0F, -1.0F, 0.01F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.95F, -21.15F, 22.25F, 0.1309F, 0.3403F, 0.0F));

        PartDefinition LeftCheek_r2 = LeftCheek.addOrReplaceChild("LeftCheek_r2", CubeListBuilder.create().texOffs(17, 61).addBox(0.44F, -2.0F, -1.0F, 0.01F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.85F, -21.25F, 20.95F, -0.1047F, 0.4451F, 0.0F));

        PartDefinition RightCheek = CheekFur.addOrReplaceChild("RightCheek", CubeListBuilder.create(), PartPose.offset(-1.0F, 1.25F, 0.0F));

        PartDefinition RightCheek_r1 = RightCheek.addOrReplaceChild("RightCheek_r1", CubeListBuilder.create().texOffs(25, 61).mirror().addBox(-0.46F, -3.0F, -1.0F, 0.01F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-0.95F, -21.15F, 22.25F, 0.1309F, -0.3403F, 0.0F));

        PartDefinition RightCheek_r2 = RightCheek.addOrReplaceChild("RightCheek_r2", CubeListBuilder.create().texOffs(17, 61).mirror().addBox(-0.46F, -2.0F, -1.0F, 0.01F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-0.85F, -21.25F, 20.95F, -0.1047F, -0.4451F, 0.0F));

        PartDefinition headfur2 = head.addOrReplaceChild("headfur2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.45F, -8.25F, -1.0036F, 0.0F, 0.0F));

        PartDefinition headfur2_r1 = headfur2.addOrReplaceChild("headfur2_r1", CubeListBuilder.create().texOffs(116, 45).addBox(-1.0F, -14.1758F, -5.2462F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 5.0F, -2.4F, -0.2356F, 0.0F, 0.0F));

        PartDefinition headfur2_r2 = headfur2.addOrReplaceChild("headfur2_r2", CubeListBuilder.create().texOffs(108, 45).addBox(-1.0F, -16.1758F, -5.2462F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 5.0F, -1.5F, -0.2356F, 0.0F, 0.0F));

        PartDefinition headfur2_r3 = headfur2.addOrReplaceChild("headfur2_r3", CubeListBuilder.create().texOffs(100, 45).addBox(-1.0F, -14.1758F, -5.2462F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 3.75F, -1.75F, -0.2356F, 0.0F, 0.0F));

        // ==== RightArm（原 body->right_arm，净偏移 (-5,2,0)）====
        PartDefinition right_arm = partdefinition.addOrReplaceChild("RightArm", CubeListBuilder.create().texOffs(108, 0).addBox(-3.0F, -2.0197F, -1.6284F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(0, 18).addBox(-3.0F, 7.8757F, -2.3076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(16, 45).addBox(-3.0F, 7.8757F, -1.8076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(16, 73).addBox(-3.0F, 7.3757F, -1.8076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(0, 73).addBox(-3.0F, 7.3757F, -2.3076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F)), PartPose.offset(-5.1F, 2.0F, 0.0F));

        PartDefinition paw2 = right_arm.addOrReplaceChild("paw2", CubeListBuilder.create().texOffs(16, 18).addBox(4.0F, -0.48F, -0.48F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(20, 18).addBox(1.2F, -0.48F, -0.48F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(24, 18).addBox(2.0F, -0.48F, 0.12F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(28, 18).addBox(3.2F, -0.48F, 0.12F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(32, 18).addBox(2.0F, -0.58F, -2.28F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 9.6602F, -1.1484F, 0.0F, 3.1416F, 0.0F));

        PartDefinition legfur2 = right_arm.addOrReplaceChild("legfur2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.75F, 0.6F, 3.85F, 0.4363F, 0.0F, 0.0F));

        PartDefinition legfur_r1 = legfur2.addOrReplaceChild("legfur_r1", CubeListBuilder.create().texOffs(85, 39).addBox(-2.75F, -1.5F, 0.0F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 4.0F, -3.15F, -0.2356F, 0.0F, 0.0F));

        PartDefinition legfur_r2 = legfur2.addOrReplaceChild("legfur_r2", CubeListBuilder.create().texOffs(77, 39).addBox(-2.75F, -1.5F, 0.0F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 2.5F, -2.5F, -0.2356F, 0.0F, 0.0F));

        // ==== LeftArm（原 body->left_arm，净偏移 (5,2,0)）====
        PartDefinition left_arm = partdefinition.addOrReplaceChild("LeftArm", CubeListBuilder.create().texOffs(40, 18).addBox(-1.0F, -2.0197F, -1.6284F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(80, 18).addBox(-1.0F, 7.8757F, -2.3076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(108, 67).addBox(-1.0F, 7.3757F, -1.8076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(92, 67).addBox(-1.0F, 7.3757F, -2.3076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F))
                .texOffs(32, 45).addBox(-1.0F, 7.8757F, -1.8076F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.1F)), PartPose.offset(5.1F, 2.0F, 0.0F));

        PartDefinition paw1 = left_arm.addOrReplaceChild("paw1", CubeListBuilder.create().texOffs(56, 18).addBox(-4.0F, -0.58F, -2.28F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(64, 18).addBox(-3.1F, -0.48F, 0.12F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(68, 18).addBox(-4.1F, -0.48F, 0.12F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(72, 18).addBox(-5.1F, -0.48F, -0.48F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(76, 18).addBox(-2.1F, -0.48F, -0.48F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-2.0F, 9.6602F, -1.1484F, 0.0F, -3.1416F, 0.0F));

        PartDefinition legfur = left_arm.addOrReplaceChild("legfur", CubeListBuilder.create(), PartPose.offsetAndRotation(-0.75F, 0.6F, 3.85F, 0.4363F, 0.0F, 0.0F));

        PartDefinition legfur_r3 = legfur.addOrReplaceChild("legfur_r3", CubeListBuilder.create().texOffs(86, 39).addBox(-0.25F, -1.5F, 0.0F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 4.0F, -3.15F, -0.2356F, 0.0F, 0.0F));

        PartDefinition legfur_r4 = legfur.addOrReplaceChild("legfur_r4", CubeListBuilder.create().texOffs(78, 39).addBox(-0.25F, -1.5F, 0.0F, 3.0F, 2.0F, 0.01F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 2.5F, -2.5F, -0.2356F, 0.0F, 0.0F));

        // ==== RightLeg（原 body->right_leg，净偏移 (-2,12,0)）====
        // 微小占位立方体：Changed TransfurAnimator 要求肢体根骨骼至少有 1 个直接立方体，
        // 否则变身插值 matchCubeCount 会产生 1:0 失衡导致 IndexOutOfBoundsException。
        // 须用 0.01 微尺寸而非 0 尺寸：LatexParticlesLayer 按视觉体积加权随机采样立方体，
        // 全零权重立方体会使 getRandomCubeWeighted 越界崩溃（运行期随机触发）。
        PartDefinition right_leg = partdefinition.addOrReplaceChild("RightLeg", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, 0.0F, 0.01F, 0.01F, 0.01F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, 12.0F, 0.0F));

        PartDefinition RightCalf_r1_r1 = right_leg.addOrReplaceChild("RightCalf_r1_r1", CubeListBuilder.create().texOffs(112, 18).addBox(-4.49F, -9.375F, 0.4F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(-3.0F, 7.6724F, 6.3425F, 2.2689F, 0.0F, 3.1416F));

        PartDefinition RightArch_r1_r1 = right_leg.addOrReplaceChild("RightArch_r1_r1", CubeListBuilder.create().texOffs(0, 34).addBox(-4.5F, -7.7F, -1.025F, 4.0F, 6.0F, 3.0F, new CubeDeformation(-0.005F)), PartPose.offsetAndRotation(-3.0F, 12.5984F, -0.1515F, -2.7925F, 0.0F, 3.1416F));

        PartDefinition RightPad_r1 = right_leg.addOrReplaceChild("RightPad_r1", CubeListBuilder.create().texOffs(14, 34).addBox(-4.5F, -2.0F, -1.8F, 4.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 12.0257F, -0.3326F, -3.1416F, 0.0F, 3.1416F));

        PartDefinition RightThigh_r1_r1 = right_leg.addOrReplaceChild("RightThigh_r1_r1", CubeListBuilder.create().texOffs(96, 18).addBox(-4.5F, -13.5F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 11.8057F, -3.0295F, -0.2182F, 0.0F, 0.0F));

        PartDefinition bone5 = right_leg.addOrReplaceChild("bone5", CubeListBuilder.create().texOffs(32, 34).addBox(-10.0F, 9.2F, 0.3F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(36, 34).addBox(-13.0F, 9.2F, 0.3F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(40, 34).addBox(-12.0F, 9.2F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(44, 34).addBox(-11.0F, 9.2F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(48, 34).addBox(-12.0F, 9.1F, -1.9F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.5F, 2.0257F, -1.5826F, -3.1416F, 0.0F, 3.1416F));

        // ==== LeftLeg（原 body->left_leg，净偏移 (2,12,0)）====
        PartDefinition left_leg = partdefinition.addOrReplaceChild("LeftLeg", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, 0.0F, 0.01F, 0.01F, 0.01F, new CubeDeformation(0.0F)), PartPose.offset(2.0F, 12.0F, 0.0F));

        PartDefinition LeftCalf_r1_r1 = left_leg.addOrReplaceChild("LeftCalf_r1_r1", CubeListBuilder.create().texOffs(72, 34).addBox(0.49F, -9.375F, 0.4F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(3.0F, 7.6724F, 6.3425F, 2.2689F, 0.0F, 3.1416F));

        PartDefinition LeftArch_r1_r1 = left_leg.addOrReplaceChild("LeftArch_r1_r1", CubeListBuilder.create().texOffs(88, 34).addBox(0.5F, -7.7F, -1.025F, 4.0F, 6.0F, 3.0F, new CubeDeformation(-0.005F)), PartPose.offsetAndRotation(3.0F, 12.5984F, -0.1515F, -2.7925F, 0.0F, 3.1416F));

        PartDefinition LeftPad_r1 = left_leg.addOrReplaceChild("LeftPad_r1", CubeListBuilder.create().texOffs(102, 34).addBox(0.5F, -2.0F, -1.8F, 4.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 12.0257F, -0.3326F, -3.1416F, 0.0F, 3.1416F));

        PartDefinition LeftThigh_r1_r1 = left_leg.addOrReplaceChild("LeftThigh_r1_r1", CubeListBuilder.create().texOffs(56, 34).addBox(0.5F, -13.5F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 11.8057F, -3.0295F, -0.2182F, 0.0F, 0.0F));

        PartDefinition bone6 = left_leg.addOrReplaceChild("bone6", CubeListBuilder.create().texOffs(120, 34).addBox(12.0F, 9.2F, 0.3F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(124, 34).addBox(9.0F, 9.2F, 0.3F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(0, 45).addBox(10.0F, 9.2F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(4, 45).addBox(11.0F, 9.2F, 0.9F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
                .texOffs(8, 45).addBox(10.0F, 9.1F, -1.9F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(11.5F, 2.0257F, -1.5826F, -3.1416F, 0.0F, 3.1416F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override
    public void setupAnim(@NotNull ChenhuangEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // 先施加 bedrock 动画（内部先复位核心骨骼到绑定位姿，再按通道写入并做过渡混合）；
        // 不调用 animator.setupAnim / super.setupAnim：Changed 人形动画会叠加产生错误偏移
        String anim = applyBedrockAnimations(entity, limbSwingAmount, ageInTicks);

        // 头部视线在动画之后叠加（bedrock apply 会复位骨骼）：动画未驱动 head 旋转通道时
        // 按原版视线跟随（Murmol applyHeadLook 语义）；feral_sleep 含 head 旋转通道，
        // 睡觉头部姿态由动画驱动，动画缺失时回退到手动睡觉姿态
        if (!bedrockPlayer.hasRotationChannel(anim, "head")) {
            if (entity.isSleeping()) {
                this.Head.xRot = 0.0F;
                this.Head.yRot = -2.0943952F;
                this.Head.zRot = Mth.cos(ageInTicks * 0.027F) / 22.0F;
            } else {
                this.Head.xRot = headPitch * ((float) Math.PI / 180F);
                this.Head.yRot = netHeadYaw * ((float) Math.PI / 180F);
                this.Head.zRot = 0.0F;
            }
        }
    }

    public ModelPart getArm(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? this.LeftArm : this.RightArm;
    }

    public ModelPart getLeg(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? this.LeftLeg : this.RightLeg;
    }

    public ModelPart getHead() {
        return this.Head;
    }

    public ModelPart getTorso() {
        return Torso;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        RightLeg.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        LeftLeg.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        Head.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        Torso.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        RightArm.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        LeftArm.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public HumanoidAnimator<ChenhuangEntity, LatexChenhuang> getAnimator(ChenhuangEntity entity) {
        return animator;
    }
}
