package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.ability.KomainuStatueAbilityInstance;
import net.minecraft.client.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 磐座石像移动锁定（仅客户端，自 MurmolMod PetrifyMovementLock 移植）：
 * 磐座石像（右键磐座激活）清零移动/跳跃输入但保留潜行（潜行是磐座石像的解除方式）；
 * 服务端速度清零见 {@link KomainuStatueAbilityInstance#tickIdle()}。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StatueMovementLock {
    private StatueMovementLock() {
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (!KomainuStatueAbilityInstance.isInBanzaStatue(player)) {
            return;
        }
        Input input = event.getInput();
        input.leftImpulse = 0.0F;
        input.forwardImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }
}
