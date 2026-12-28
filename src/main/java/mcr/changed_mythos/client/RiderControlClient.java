package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.entity.murmol.MythosSaddleMount;
import mcr.changed_mythos.network.RiderControlNetwork;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 骑手客户端输入采集（对齐 ssc-extras DrakeEquipmentClient）：
 * 每客户端 tick 读取键盘移动 / 跳跃 / 视角，仅在骑乘「变身为狰/黯忿形态的其他玩家」时，
 * 于输入变化或每 10 tick 心跳时上报 C2S 输入包（野生形态实体由原生 travelRidden 转向，无需上报）。
 * 服务端会对每次输入做完整校验（装鞍、接管能力、首个乘客），客户端只做粗筛。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, value = Dist.CLIENT)
public final class RiderControlClient {
    private static Entity lastMount;
    private static float lastSide, lastForward, lastYaw;
    private static boolean lastJump;

    private RiderControlClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            lastMount = null;
            return;
        }
        Entity mount = player.getVehicle();
        if (!(mount instanceof Player) || mount == player || !isMountFormMount(mount)) {
            lastMount = null;
            return;
        }
        float side = mc.screen == null ? axis(mc.options.keyRight.isDown(), mc.options.keyLeft.isDown()) : 0.0F;
        float forward = mc.screen == null ? axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0.0F;
        boolean jump = mc.screen == null && mc.options.keyJump.isDown();
        if (mount != lastMount || side != lastSide || forward != lastForward || jump != lastJump
                || Math.abs(player.getYRot() - lastYaw) > 0.5F || player.tickCount % 10 == 0) {
            RiderControlNetwork.sendRiderInput(side, forward, jump, player.getYRot());
            lastMount = mount;
            lastSide = side;
            lastForward = forward;
            lastJump = jump;
            lastYaw = player.getYRot();
        }
    }

    private static float axis(boolean positive, boolean negative) {
        return (positive ? 1.0F : 0.0F) - (negative ? 1.0F : 0.0F);
    }

    /** 载具是否为变身为本 mod 鞍座形态的玩家（狰 / 黯忿） */
    private static boolean isMountFormMount(Entity mount) {
        if (!(mount instanceof Player mountPlayer)) {
            return false;
        }
        TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariantSafe(mountPlayer).orElse(null);
        return instance != null && instance.getChangedEntity() instanceof MythosSaddleMount;
    }
}
