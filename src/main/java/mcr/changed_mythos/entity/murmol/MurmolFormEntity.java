package mcr.changed_mythos.entity.murmol;

import mcr.changed_mythos.mixin.LivingEntityJumpAccessor;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 本 mod 移植形态实体的公共基类。
 *
 * <p>体型缩放走原生机制：形态固定体型经 {@link #getScale()} 注入——
 * Changed 0.15.7 的 {@code ChangedEntity.getDimensions} 原生为
 * {@code 姿势尺寸 × BasicPlayerInfo 体形 × getScale()}，碰撞箱（含蹲下 / 游泳等姿势规则）
 * 与视角高度（基于缩放后的碰撞箱）全链路自动生效；渲染侧使用 Changed 设计的
 * {@code AdvancedHumanoidRenderer.scaleForBPI} 钩子（在 setupRotations 之前施加，
 * 影子由渲染器 shadowRadius 按体型设置），骑乘点由 {@code MythosSaddleMount} 按同源体型计算。
 *
 * <p>数值对齐 MurmolMod 的野性玩家（FeralPlayerDimensionsMixin / FeralPlayerDimensions）：
 * 站立碰撞箱高 1.1、视角 1.0；蹲下 / 游泳 / 滑翔 / 旋转攻击时视角 0.82。
 * 视角高度以体型缩放后的碰撞箱高度为基准换算（如落瓣春花 0.75、狰 1.5、黯忿 1.6）。
 */
public abstract class MurmolFormEntity extends ChangedEntity {
    /** 站立碰撞箱高度（对应实体注册 sized(0.7f, 1.1f)）。 */
    private static final float BASE_HEIGHT = 1.1F;
    /** 站立视角高度（Murmol FERAL_STANDING_EYE_HEIGHT）。 */
    private static final float STANDING_EYE_HEIGHT = 1.0F;
    /** 蹲下 / 游泳 / 滑翔 / 旋转攻击视角高度（Murmol FERAL_CROUCH_EYE_HEIGHT）。 */
    private static final float CROUCH_EYE_HEIGHT = 0.82F;

    protected MurmolFormEntity(EntityType<? extends MurmolFormEntity> type, Level level) {
        super(type, level);
    }

    /** Murmol 的蹲伏类姿势（视角 0.82），碰撞箱姿势规则交给 Changed 原生 getDimensions。 */
    private static boolean usesCrouchEyeHeight(Pose pose) {
        return pose == Pose.CROUCHING
                || pose == Pose.SWIMMING
                || pose == Pose.FALL_FLYING
                || pose == Pose.SPIN_ATTACK;
    }

    /** 形态固定体型（Murmol 属性「体型」加成；由形态子类覆写）。 */
    public float mythosScale() {
        return 1.0F;
    }

    /** 形态固定体型注入原生 getScale：ChangedEntity.getDimensions 原生按 姿势 × BPI 体形 × getScale 缩放碰撞箱。 */
    @Override
    public float getScale() {
        return super.getScale() * this.mythosScale();
    }

    /**
     * 名牌（玩家名）渲染高度跟随体型。
     * 1.20.1 中名牌 Y 偏移来自 {@code Entity#getNameTagOffsetY()}（默认 getBbHeight() + 0.5），
     * 而镜像实体的 getBbHeight 在 Changed 的 refreshDimensions 中复制自底层玩家的碰撞箱维度，
     * 与形态自身的体型缩放脱节；这里改为按本形态缩放后的碰撞箱高度计算，
     * 与原生 {@code getDimensions(Pose)} 共用同一数据源，随 SCALE 属性（形态体型 × BPI 体形）动态变化。
     */
    @Override
    public float getNameTagOffsetY() {
        return this.getDimensions(this.getPose()).height + 0.5F;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        // Changed 0.15.7 的 getEyeHeight(Pose, dims) 为 final，实际可重写的是 getStandingEyeHeight
        // 视角高度 = 碰撞箱高 × 系数；系数对应 Murmol 的 1.0 / 0.82（体型 1.0 时）
        float mul = usesCrouchEyeHeight(pose)
                ? CROUCH_EYE_HEIGHT / BASE_HEIGHT
                : STANDING_EYE_HEIGHT / BASE_HEIGHT;
        return dimensions.height * mul;
    }

    /**
     * 复用 Changed 的护甲槽位限制钩子（TransfurVariantInstance.canWear → ChangedEntity.isItemAllowedInSlot）：
     * 仅允许装备头盔，禁止胸甲、护腿与靴子。
     */
    @Override
    public boolean isItemAllowedInSlot(ItemStack stack, EquipmentSlot slot) {
        if (slot.getType() == EquipmentSlot.Type.ARMOR && slot != EquipmentSlot.HEAD) {
            return false;
        }
        return super.isItemAllowedInSlot(stack, slot);
    }

    // ===== 鞍座骑乘接管（野生形态实体载具）=====
    // 复用 1.20.1 原生 travelRidden 通用骑乘转向机制（LivingEntity.aiStep → travelRidden），
    // 骑手客户端权威行驶并经原版 ServerboundMoveVehiclePacket 同步，无需自定义输入包。

    /** 装鞍的鞍座形态实体：首个骑手玩家获得控制权（未装鞍时骑手仅能乘坐）。 */
    @Override
    public LivingEntity getControllingPassenger() {
        if (this instanceof MythosSaddleMount mount && mount.mythosIsSaddled()
                && this.getFirstPassenger() instanceof Player player) {
            return player;
        }
        return super.getControllingPassenger();
    }

    /** 骑手输入 → 行驶方向（对齐原版 AbstractHorse.getRiddenInput：横移 ×0.5、倒退 ×0.25）。 */
    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 travelVector) {
        if (this instanceof MythosSaddleMount) {
            return new Vec3(rider.xxa * 0.5F, travelVector.y,
                    rider.zza >= 0.0F ? rider.zza : rider.zza * 0.25F);
        }
        return super.getRiddenInput(rider, travelVector);
    }

    /** 行驶速度取实体移速属性（对齐原版 AbstractHorse.getRiddenSpeed）。 */
    @Override
    protected float getRiddenSpeed(Player rider) {
        if (this instanceof MythosSaddleMount) {
            return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        }
        return super.getRiddenSpeed(rider);
    }

    /** 朝向跟随骑手视角、骑手跳跃键触发地面跳跃（对齐原版 AbstractHorse.tickRidden）。 */
    @Override
    protected void tickRidden(Player rider, Vec3 travelVector) {
        super.tickRidden(rider, travelVector);
        if (!(this instanceof MythosSaddleMount)) {
            return;
        }
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.getYRot();
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        if (this.isControlledByLocalInstance()
                && ((LivingEntityJumpAccessor) rider).changedMythos$isJumping()
                && this.onGround()) {
            this.jumpFromGround();
        }
    }
}
