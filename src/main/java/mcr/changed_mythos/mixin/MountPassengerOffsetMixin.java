package mcr.changed_mythos.mixin;

import mcr.changed_mythos.entity.murmol.MythosSaddleMount;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 鞍座形态的骑乘点定位：在 {@link MythosSaddleMount#mythosRidingOffset()} 的高度
 * （0.8 × 体型缩放）基础上，沿载具朝向后移 {@link MythosSaddleMount#RIDE_BACK_OFFSET}（0.3 格）。
 *
 * <p>覆盖两类载具（1.20.1 中 {@code positionRider(Entity, MoveFunction)} 仅在 {@link Entity}
 * 上实现，且狰 / 黯忿实体与 Player 均未覆写，故注入 Entity 类）：
 * <ul>
 *   <li>本 mod 实现了 {@link MythosSaddleMount} 的形态实体（狰 / 黯忿实体被直接骑乘）；</li>
 *   <li>变身为上述形态的玩家 —— 服务端乘客骑在底层玩家实体上，客户端由 Changed 原生
 *       MountTransfurPacket 同步为骑乘玩家实体，双侧均按形态覆盖实体的骑乘点定位。</li>
 * </ul>
 * 骑乘点使用形态覆盖实体的 {@code getPassengersRidingOffset()}（0.8 × 体型），
 * 后移方向为载具水平朝向的反方向。
 */
@Mixin(Entity.class)
public abstract class MountPassengerOffsetMixin {

    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At("HEAD"), cancellable = true)
    private void changedMythos$saddleMountPassengerOffset(Entity passenger, Entity.MoveFunction callback, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        ChangedEntity mount = null;
        if (self instanceof MythosSaddleMount && self instanceof ChangedEntity changed) {
            mount = changed;
        } else if (self instanceof Player player) {
            mount = ProcessTransfur.getPlayerTransfurVariantSafe(player)
                    .map(TransfurVariantInstance::getChangedEntity)
                    .filter(form -> form instanceof MythosSaddleMount)
                    .orElse(null);
        }
        if (mount == null || !self.hasPassenger(passenger)) {
            return;
        }
        float yawRad = self.getYRot() * ((float) Math.PI / 180F);
        callback.accept(passenger,
                self.getX() + Math.sin(yawRad) * MythosSaddleMount.RIDE_BACK_OFFSET,
                self.getY() + mount.getPassengersRidingOffset() + passenger.getMyRidingOffset(),
                self.getZ() - Math.cos(yawRad) * MythosSaddleMount.RIDE_BACK_OFFSET);
        ci.cancel();
    }
}
