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
 * {@code getDimensions(pose)} 与 {@code getEyeHeight(pose)}；{@link ChangedEntity#getStandingEyeHeight}
 * = 碰撞箱高度 × {@code getEyeHeightMul(pose)}，且碰撞箱高度会被 {@code getDimensions}
 * 按体型（ChangedAttributes.SCALE + renderScale）动态缩放。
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

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions dims = super.getDimensions(pose);
        if (usesCrouchDimensions(pose)) {
            float scale = this.getScale();
            // Changed 原版蹲下为高-0.3（0.8）、游泳为 宽×宽（0.7×0.7），这里统一改为 Murmol 的 0.9 高（按体型缩放）
            return EntityDimensions.scalable(dims.width, CROUCH_HEIGHT * scale);
        }
        return dims;
    }

    @Override
    protected float getEyeHeightMul(Pose pose) {
        // Changed 的视角高度 = 碰撞箱高 × 系数；这里换成 Murmol 的 1.0 / 0.82（体型 1.0 时）
        return usesCrouchDimensions(pose)
                ? CROUCH_EYE_HEIGHT / CROUCH_HEIGHT
                : STANDING_EYE_HEIGHT / BASE_HEIGHT;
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
