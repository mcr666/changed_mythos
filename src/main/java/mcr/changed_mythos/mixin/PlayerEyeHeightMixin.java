package mcr.changed_mythos.mixin;

import mcr.changed_mythos.client.ContainmentClientRestraint;
import mcr.changed_mythos.handler.ContainmentHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 被收容玩家的视角（眼部）高度强制锁定为抑制容器高度的 2/3：
 * 方块收容时相机位于容器内部；物品栏绑定持有者时相机与持有者眼部重合。
 * 1.20.1 中 {@code getEyeHeight(Pose)} 仅在 {@link Entity} 上声明（Player 继承未覆写），
 * 因此注入目标为 Entity；被收容玩家每次 refreshDimensions 刷新缓存 eyeHeight 字段时生效。
 * 服务端与客户端（相机）双侧生效；客户端判定使用网络同步的收容标记
 * （{@code ContainmentClientRestraint#isContained}），该类仅在客户端分支执行时加载，
 * 服务端不受影响。
 */
@Mixin(Entity.class)
public abstract class PlayerEyeHeightMixin {

    @Inject(method = "getEyeHeight(Lnet/minecraft/world/entity/Pose;)F", at = @At("HEAD"), cancellable = true)
    private void changedMythos$containedEyeHeight(Pose pose, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof Player self)) {
            return;
        }
        boolean contained = self.level().isClientSide
                ? ContainmentClientRestraint.isContained()
                : ContainmentHandler.isContained(self);
        if (contained) {
            cir.setReturnValue(ContainmentHandler.CONTAINED_EYE_HEIGHT);
        }
    }
}
