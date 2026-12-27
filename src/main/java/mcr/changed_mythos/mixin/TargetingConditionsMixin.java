package mcr.changed_mythos.mixin;

import mcr.changed_mythos.ability.KomainuStatueAbilityInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 狛犬石像隐匿（自 MurmolMod TargetingConditionsMixin 移植）：
 * 2 格以外的怪物无法将石像状态的狛犬选为目标。
 */
@Mixin(TargetingConditions.class)
public class TargetingConditionsMixin {

    @Inject(method = "test(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void changed_mythos$statueHide(LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (attacker instanceof Mob
                && attacker.distanceToSqr(target) > 4.0D
                && KomainuStatueAbilityInstance.isInStatue(target)) {
            cir.setReturnValue(false);
        }
    }
}
