package mcr.changed_mythos.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * LivingEntity 跳跃成员访问：
 * <ul>
 *   <li>{@code jumping} 为 protected 字段（骑手跳跃输入，1.20.1 经 ServerboundPlayerInputPacket 在服务端同步），
 *       本 mod 类与 LivingEntity 不同包无法直接读取，用 {@code @Accessor} 暴露；</li>
 *   <li>{@code jumpFromGround()} 为 protected 方法，被接管玩家（Player 载具）的跳跃在
 *       PlayerTravelMixin / RiderControlHandler 中触发，用 {@code @Invoker} 调用。</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public interface LivingEntityJumpAccessor {

    @Accessor("jumping")
    boolean changedMythos$isJumping();

    @Invoker("jumpFromGround")
    void changedMythos$invokeJumpFromGround();
}
