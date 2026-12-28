package mcr.changed_mythos.client.models.murmol;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import mcr.changed_mythos.entity.murmol.MurmolFormEntity;
import net.foxyas.changedaddon.ability.WingFlapAbility;
import net.foxyas.changedaddon.entity.api.IAlphaAbleEntity;
import net.foxyas.changedaddon.init.ChangedAddonAbilities;
import net.ltxprogrammer.changed.ability.AbstractAbilityInstance;
import net.ltxprogrammer.changed.client.renderer.animate.HumanoidAnimator;
import net.ltxprogrammer.changed.client.renderer.model.AdvancedHumanoidModel;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Murmol 形态模型公共基类（除乘黄外由本类统一驱动）。
 * <p>
 * 几何部分由各形态子类提供（Blockbench body 包裹层展平后的 6 大人形骨骼 + 尾巴/翅膀等附加骨骼），
 * 本类统一负责：
 *  - Murmol Bedrock 动画驱动（core / tail / wings / legs 分槽位混合，复刻 FeralBedrockPlayerAnimator 语义）；
 *  - 姿态烘焙形态（animateCoreBones=false）的烘焙姿态 + 附加动画；
 *  - body 包裹骨骼的渲染位移/旋转（applyBodyRenderTransform，复刻 Murmol 注入点）。
 */
public abstract class MurmolFormModel<T extends ChangedEntity> extends AdvancedHumanoidModel<T> {
    public final ModelPart Head;
    public final ModelPart Torso;
    public final ModelPart RightArm;
    public final ModelPart LeftArm;
    public final ModelPart RightLeg;
    public final ModelPart LeftLeg;

    protected final HumanoidAnimator<T, ?> animator;
    protected final BedrockAnimationPlayer bedrockPlayer;
    /** 动画骨骼名 → 模型部件（key 与 Bedrock 动画 JSON 中的骨骼名一致）。 */
    protected final Map<String, List<ModelPart>> bedrockMapping = new HashMap<>();
    protected final Map<ModelPart, PartPose> bedrockBase = new HashMap<>();

    protected final ResourceLocation animFile;
    /** false = 姿态烘焙形态：核心骨骼保持烘焙姿态，仅附加动画驱动翅膀/尾/腿。 */
    protected final boolean animateCoreBones;
    protected final float bodyYOffset;

    /** 是否存在尾部动画（tail_idle / tail_walk）。 */
    protected boolean hasTail = true;
    /** 是否存在翅膀动画（wings_idle / wings_flying）。 */
    protected boolean hasWings = false;
    /** 是否存在 moth_walk 附加腿动画。 */
    protected boolean hasLegWalk = false;

    /**
     * 模型像素 → 世界单位换算。Murmol 的包装模型渲染时会乘二级翻转系数 0.938，故其像素换算为
     * 0.0625 * 0.938；本 mod 展平后的模型直接使用标准 1/16 格人形空间（未乘 0.938），
     * 因此这里必须是 0.0625，否则 body 位移会少 6.2%，导致站立时整只模型悬空约 0.8 模型像素。
     */
    private static final float BODY_PIXEL_SCALE = 0.0625F;
    /** 潜行时 body 上移量（模型像素）：蹲伏动画把脚底压低约 1.8 像素，+2 用于把脚底抬回地面。 */
    private static final float CROUCH_RENDER_Y_DELTA = 2.0F;
    /** 核心骨骼驱动形态 body 通道基准 Z 校准。 */
    private static final float BODY_BASE_Z = 1.0F;
    /** 包装模型旧骨骼烘焙位移（模型像素）：Y 向下 13 / Z 向前 5。 */
    private static final float BODY_FALLBACK_Y = -13.0F;
    private static final float BODY_FALLBACK_Z = -5.0F;

    protected MurmolFormModel(ModelPart root, ResourceLocation animFile, boolean animateCoreBones, float bodyYOffset) {
        super(root);
        this.animFile = animFile;
        this.animateCoreBones = animateCoreBones;
        this.bodyYOffset = bodyYOffset;
        this.Head = root.getChild("Head");
        this.Torso = root.getChild("Torso");
        this.RightArm = root.getChild("RightArm");
        this.LeftArm = root.getChild("LeftArm");
        this.RightLeg = root.getChild("RightLeg");
        this.LeftLeg = root.getChild("LeftLeg");

        // 空 animator：Changed 人形动画会与 Murmol Bedrock 动画叠加产生错误偏移
        this.animator = HumanoidAnimator.of(this);
        this.bedrockPlayer = BedrockAnimationPlayer.get(animFile);

        // 核心六骨骼（动画骨骼名与 Murmol 动画文件一致）
        mapBone("torso", Torso);
        mapBone("head", Head);
        mapBone("right_arm", RightArm);
        mapBone("left_arm", LeftArm);
        mapBone("right_leg", RightLeg);
        mapBone("left_leg", LeftLeg);
    }

    /** 登记一个动画骨骼（key 为 Bedrock 动画里的骨骼名）并采集其绑定位姿。 */
    protected void mapBone(String animBoneName, ModelPart... parts) {
        List<ModelPart> list = new ArrayList<>(parts.length);
        for (ModelPart part : parts) {
            list.add(part);
            bedrockBase.put(part, part.storePose());
        }
        bedrockMapping.put(animBoneName, list);
    }

    /** 全部部件（含子树）还原到 Blockbench 烘焙姿态。 */
    protected void resetAllToBase() {
        Head.getAllParts().forEach(ModelPart::resetPose);
        Torso.getAllParts().forEach(ModelPart::resetPose);
        RightArm.getAllParts().forEach(ModelPart::resetPose);
        LeftArm.getAllParts().forEach(ModelPart::resetPose);
        RightLeg.getAllParts().forEach(ModelPart::resetPose);
        LeftLeg.getAllParts().forEach(ModelPart::resetPose);
    }

    /** 根据实体状态选择 Murmol 核心动画名（复刻 FeralBedrockPlayerAnimator.animationState 的移动/坠落判定）。 */
    protected String selectCoreAnimationName(T entity, float limbSwingAmount) {
        // 狛犬石像状态：固定使用潜行待机动画（雕塑姿态）
        if (isStatueState(entity)) {
            return "feral_sneak_idle";
        }
        if (entity.isSleeping()) {
            return "feral_sleep";
        }
        // 振翅（ChangedAddon WingFlapAbility）按住/蓄力，或玩家创造飞行：直接使用 Murmol 的 feral_fly 动画
        if (isWingFlapping(entity) || isPlayerFlying(entity)) {
            return "feral_fly";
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
        // 具备振翅能力的形态（狰、黯忿）：滑翔或任意空中状态均使用 feral_fly，不再播放坠落/跳跃动画
        if (hasWingFlapAbility(entity) && (entity.isFallFlying() || !entity.onGround())) {
            return "feral_fly";
        }
        if (entity.isFallFlying()) {
            return "feral_elytra_fly";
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
    protected static <T extends ChangedEntity> boolean isMovingHorizontally(T entity) {
        var movement = entity.getDeltaMovement();
        return movement.x * movement.x + movement.z * movement.z > 0.0004D;
    }

    /** 石像状态下的冻结时钟：进入石像时记录当时的 age，之后最多再推进 4 tick（让潜行过渡播完） */
    private static final float STATUE_TRANSITION_TICKS = 4.0F;
    private final Map<T, Float> statueFrozenAges = new WeakHashMap<>();

    /** 该实体当前是否处于石像状态（狛犬）：为 true 时固定潜行待机姿态并冻结动画时钟，默认 false。 */
    protected boolean isStatueState(T entity) {
        return false;
    }

    /** 石像状态下的冻结时钟（复刻 Murmol FeralBedrockPlayerAnimator.effectiveAge 语义）。 */
    protected float effectiveAge(T entity, float ageInTicks) {
        if (!isStatueState(entity)) {
            statueFrozenAges.remove(entity);
            return ageInTicks;
        }
        Float frozen = statueFrozenAges.get(entity);
        if (frozen == null || ageInTicks < frozen) {
            statueFrozenAges.put(entity, ageInTicks);
            return ageInTicks;
        }
        return frozen + Math.min(ageInTicks - frozen, STATUE_TRANSITION_TICKS);
    }

    /** 核心动画的采样时间（攻击动画按挥动进度采样）。 */
    protected static <T extends ChangedEntity> float animationTimeFor(T entity, String anim, float ageInTicks) {
        if ("feral_attack".equals(anim)) {
            return (1.0F - entity.swingTime / 6.0F) * 0.5F;
        }
        return ageInTicks / 20.0F;
    }

    /** 施加全部动画，返回选中的核心动画名（姿态烘焙形态返回 null）。 */
    protected String applyAnimations(T entity, float limbSwing, float limbSwingAmount, float ageInTicks) {
        float t = ageInTicks / 20.0F;
        if (animateCoreBones) {
            String anim = selectCoreAnimationName(entity, limbSwingAmount);
            bedrockPlayer.apply(entity, "core", anim, animationTimeFor(entity, anim, ageInTicks), bedrockMapping, bedrockBase, ageInTicks);
            applyTail(entity, limbSwingAmount, t, ageInTicks);
            applyWings(entity, t, ageInTicks);
            return anim;
        }
        // 姿态烘焙形态：先还原烘焙姿态，再叠加翅膀/尾部/腿附加动画
        resetAllToBase();
        applyWings(entity, t, ageInTicks);
        applyTail(entity, limbSwingAmount, t, ageInTicks);
        if (hasLegWalk && limbSwingAmount > 0.01F) {
            bedrockPlayer.apply(entity, "legs", "moth_walk", limbSwing * 0.03331F, bedrockMapping, bedrockBase, ageInTicks);
        }
        return null;
    }

    private void applyTail(T entity, float limbSwingAmount, float t, float ageInTicks) {
        if (!hasTail) {
            return;
        }
        String tailAnim = limbSwingAmount > 0.05F ? "tail_walk" : "tail_idle";
        bedrockPlayer.apply(entity, "tail", tailAnim, t, bedrockMapping, bedrockBase, ageInTicks);
    }

    private void applyWings(T entity, float t, float ageInTicks) {
        if (!hasWings) {
            return;
        }
        boolean flying = entity.isFallFlying() || !entity.onGround() || isWingFlapping(entity);
        bedrockPlayer.apply(entity, "wings", flying ? "wings_flying" : "wings_idle", t, bedrockMapping, bedrockBase, ageInTicks);
    }

    /** 取渲染实体对应的玩家（玩家兽化时渲染的是带 underlyingPlayer 的 ChangedEntity 镜像）。 */
    @Nullable
    private static Player getPlayer(ChangedEntity entity) {
        if (((Object) entity) instanceof Player player) {
            return player;
        }
        return entity.getUnderlyingPlayer();
    }

    /** 玩家是否处于创造/能力飞行状态（abilities.flying）。 */
    private static boolean isPlayerFlying(ChangedEntity entity) {
        Player player = getPlayer(entity);
        return player != null && player.getAbilities().flying;
    }

    /** 振翅能力（ChangedAddon 的 WingFlapAbility）是否正在按住/蓄力；无该能力的形态恒为 false。 */
    private static boolean isWingFlapping(ChangedEntity entity) {
        AbstractAbilityInstance flap = entity.getAbilityInstance(ChangedAddonAbilities.WING_FLAP_ABILITY.get());
        if (flap == null) {
            return false;
        }
        if (flap.getController().getProgressActive() > 0.0F) {
            return true;
        }
        return flap instanceof WingFlapAbility.AbilityInstance wingFlap
                && (wingFlap.readyToDash || wingFlap.dashPower > 0.0F);
    }

    /** 是否具备振翅能力（ChangedAddon 的 WingFlapAbility，仅狰/黯忿等飞行形态）。 */
    private static boolean hasWingFlapAbility(ChangedEntity entity) {
        return entity.getAbilityInstance(ChangedAddonAbilities.WING_FLAP_ABILITY.get()) != null;
    }

    /** 头部视线（Murmol applyHeadLook 语义）。 */
    protected void applyHeadLook(T entity, float netHeadYaw, float headPitch, float ageInTicks) {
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

    @Override
    public void setupAnim(@NotNull T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        ageInTicks = effectiveAge(entity, ageInTicks);
        String anim = applyAnimations(entity, limbSwing, limbSwingAmount, ageInTicks);
        // 动画未驱动 head 旋转通道时按原版视线跟随
        if (!animateCoreBones || anim == null || !bedrockPlayer.hasRotationChannel(anim, "head")) {
            applyHeadLook(entity, netHeadYaw, headPitch, ageInTicks);
        }
    }

    /**
     * 在渲染器 PoseStack（setupRotations 之后）上施加 body 包裹骨骼的位移/旋转：
     * 先平移到髋部枢轴 (0,0.75,0)，应用 body 通道后复位。
     * 复刻 Murmol FeralBedrockPlayerAnimator.applyBodyRenderTransform 语义。
     */
    public void applyBodyRenderTransform(T entity, PoseStack poseStack, float ageInTicks) {
        float partialTick = ageInTicks - entity.tickCount;
        ageInTicks = effectiveAge(entity, ageInTicks);
        Vector3f pos = null;
        Vector3f rot = null;
        if (animateCoreBones) {
            String anim = selectCoreAnimationName(entity, entity.walkAnimation.speed());
            if (anim != null) {
                float time = animationTimeFor(entity, anim, ageInTicks);
                pos = bedrockPlayer.samplePosition(anim, time);
                rot = bedrockPlayer.sampleRotation(anim, "body", time);
            }
        }
        float baseY;
        float baseZ;
        if (animateCoreBones) {
            baseY = -bodyYOffset;
            baseZ = BODY_BASE_Z;
        } else {
            baseY = BODY_FALLBACK_Y - bodyYOffset;
            baseZ = BODY_FALLBACK_Z;
        }
        float bodyX = pos == null ? 0.0F : pos.x();
        float bodyY = (pos == null ? 0.0F : pos.y()) + baseY
                + (entity.isCrouching() ? CROUCH_RENDER_Y_DELTA : 0.0F);
        float bodyZ = pos == null ? 0.0F : pos.z();
        // 缩放由渲染器的 scaleForBPI 钩子在 setupRotations 之前施加（先缩放后旋转，对齐 Murmol 顺序），
        // 此处的 body 偏移处于已缩放坐标系，会随体型自动缩放，无需再做共轭。
        // alpha 血清：ChangedAddon 在原版 LivingEntityRenderer.scale() 位置（body 变换内侧）施加
        // alphaScaleForRender 统一缩放，body 补偿量不随之缩放会导致模型垂直错位（悬空/下陷），
        // 因此把 body 位移与髋部枢轴平移同步乘以该系数（旋转角度不变，非 alpha 恒为 1）。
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

    @Override
    public ModelPart getArm(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? this.LeftArm : this.RightArm;
    }

    @Override
    public ModelPart getLeg(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? this.LeftLeg : this.RightLeg;
    }

    @Override
    public ModelPart getHead() {
        return this.Head;
    }

    @Override
    public ModelPart getTorso() {
        return this.Torso;
    }

    @Override
    public HumanoidAnimator<T, ?> getAnimator(T entity) {
        return this.animator;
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
}
