package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentHandler;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 被方块收容的玩家碰撞箱缩至极小（{@link ContainmentHandler#CONTAINED_HITBOX_SIZE}）：
 * 攻击射线不再命中玩家本体，可直接挖掉 / 右键收容容器方块。
 * <ul>
 *   <li>{@code defineSynchedData} TAIL：为 Player 注册收容标记
 *       {@link ContainmentHandler#DATA_CONTAINED}（原版同步机制，自动同步到
 *       所有跟踪该实体的客户端，攻击方客户端也据此缩小命中箱）；</li>
 *   <li>{@code getDimensions(Pose)} HEAD：标记生效时返回极小尺寸，服务端与客户端
 *       （攻击射线 / 命中框轮廓）双侧一致；解除收容由 {@code ContainmentHandler#unlock}
 *       清除标记并 refreshDimensions 恢复原碰撞箱。</li>
 * </ul>
 * 注入 Player 而非 Entity：1.20.1 中 Player 覆写了 {@code getDimensions(Pose)}
 * （姿态尺寸），注入 Entity 无法拦截 Player 的调用。
 */
@Mixin(Player.class)
public abstract class PlayerContainedHitboxMixin {

    @Inject(method = "defineSynchedData()V", at = @At("TAIL"))
    private void changedMythos$defineContainedFlag(CallbackInfo ci) {
        ((Player) (Object) this).getEntityData().define(ContainmentHandler.DATA_CONTAINED, false);
    }

    @Inject(method = "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            at = @At("HEAD"), cancellable = true)
    private void changedMythos$containedTinyHitbox(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player self = (Player) (Object) this;
        if (self.getEntityData().get(ContainmentHandler.DATA_CONTAINED)) {
            cir.setReturnValue(EntityDimensions.scalable(
                    ContainmentHandler.CONTAINED_HITBOX_SIZE, ContainmentHandler.CONTAINED_HITBOX_SIZE));
        }
    }
}
