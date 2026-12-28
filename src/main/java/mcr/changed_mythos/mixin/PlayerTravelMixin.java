package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.RiderControlHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 被骑乘的形态玩家（狰 / 黯忿变身后）的骑乘接管（对齐 ssc-extras 的 DrakeRidingPlayerMixin）：
 * <ul>
 *   <li>{@code travel} 入参替换为骑手输入向量（RiderControlHandler.playerTravel：服务端与
 *       被接管玩家本人客户端双侧按同一输入行驶，避免位置回弹；接管关闭或输入过期时原样放行）；</li>
 *   <li>{@code tick} 尾部：形态玩家潜行时让骑手下鞍（先松开再按下触发，对齐 ssc-extras 的
 *       ejectReady 逻辑），形态玩家可随时主动甩下骑乘者。</li>
 * </ul>
 */
@Mixin(Player.class)
public abstract class PlayerTravelMixin {
    @Unique
    private boolean changedMythos$ejectReady;

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 changedMythos$riderControlTravel(Vec3 own) {
        return RiderControlHandler.playerTravel((Player) (Object) this, own);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void changedMythos$ejectRider(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide
                || self.getFirstPassenger() == null
                || !RiderControlHandler.isMountFormPlayer(self)) {
            changedMythos$ejectReady = false;
            return;
        }
        if (!self.isShiftKeyDown()) {
            changedMythos$ejectReady = true;
        } else if (changedMythos$ejectReady) {
            self.ejectPassengers();
            changedMythos$ejectReady = false;
        }
    }
}
