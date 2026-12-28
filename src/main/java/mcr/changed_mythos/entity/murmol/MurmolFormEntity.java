package mcr.changed_mythos.entity.murmol;

import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 本 mod 移植形态实体的公共基类。
 *
 * <p>碰撞箱与视角（眼睛）高度沿用 Changed 自身的机制：{@code TransfurVariantInstance} 的
 * {@code getDimensions} / {@code getTransfurEyeHeight} 直接读取形态实体的
 * {@code getDimensions(pose)} 与 {@code getStandingEyeHeight(pose, dimensions)}；
 * 碰撞箱与视角高度由 {@code getDimensions} 按 {@link #mythosScale()} 动态缩放
 * （Changed 0.15.7 没有 0.16 的 ChangedAttributes.SCALE 属性，故由本类自行实现体型缩放）。
 *
 * <p>数值对齐 MurmolMod 的野性玩家（FeralPlayerDimensionsMixin / FeralPlayerDimensions）：
 * 站立碰撞箱高 1.1、视角 1.0；蹲下 / 游泳 / 滑翔 / 旋转攻击时碰撞箱高 0.9、视角 0.82。
 * 两者都乘以体型缩放，因此随体型动态变化（如落瓣春花 0.75、狰 1.5、黯忿 1.6）。
 */
public abstract class MurmolFormEntity extends ChangedEntity {
    /** 站立碰撞箱高度（对应实体注册 sized(0.7f, 1.1f)）。 */
    private static final float BASE_HEIGHT = 1.1F;
    /** 蹲下 / 游泳 / 滑翔 / 旋转攻击时碰撞箱高度（Murmol FERAL_CROUCH_HEIGHT）。 */
    private static final float CROUCH_HEIGHT = 0.9F;
    /** 站立视角高度（Murmol FERAL_STANDING_EYE_HEIGHT）。 */
    private static final float STANDING_EYE_HEIGHT = 1.0F;
    /** 蹲下 / 游泳 / 滑翔 / 旋转攻击视角高度（Murmol FERAL_CROUCH_EYE_HEIGHT）。 */
    private static final float CROUCH_EYE_HEIGHT = 0.82F;

    protected MurmolFormEntity(EntityType<? extends MurmolFormEntity> type, Level level) {
        super(type, level);
    }

    /** Murmol usesFeralCrouchDimensions：这些姿势使用 0.9 高的碰撞箱与 0.82 的视角高度。 */
    private static boolean usesCrouchDimensions(Pose pose) {
        return pose == Pose.CROUCHING
                || pose == Pose.SWIMMING
                || pose == Pose.FALL_FLYING
                || pose == Pose.SPIN_ATTACK;
    }

    /** 体型缩放（0.15.7 无 ChangedAttributes.SCALE，由形态子类覆写；渲染、碰撞箱、视角共用）。 */
    public float mythosScale() {
        return 1.0F;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions dims = super.getDimensions(pose);
        float scale = this.mythosScale();
        // Changed 0.15.7 的 super.getDimensions 不携带 BPI 体型因子，这里统一对所有姿势应用
        float sizeFactor = this.getBasicPlayerInfo().getSize(this) * this.getScale();
        float width = dims.width * sizeFactor * scale;
        if (usesCrouchDimensions(pose)) {
            return EntityDimensions.scalable(width, CROUCH_HEIGHT * sizeFactor * scale);
        }
        return EntityDimensions.scalable(width, dims.height * sizeFactor * scale);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        // Changed 0.15.7 的 getEyeHeight(Pose, dims) 为 final，实际可重写的是 getStandingEyeHeight
        // 视角高度 = 碰撞箱高 × 系数；系数对应 Murmol 的 1.0 / 0.82（体型 1.0 时）
        float mul = usesCrouchDimensions(pose)
                ? CROUCH_EYE_HEIGHT / CROUCH_HEIGHT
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
}
