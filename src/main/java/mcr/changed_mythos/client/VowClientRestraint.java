package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.network.VowNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 契约之证拴缚的客户端限制（对齐 ssc-extras 的 restrained，但允许在拴绳范围内自由移动）：
 * <ul>
 *   <li>拦截攻击 / 使用 / 拾取方块按键；</li>
 *   <li>吞掉丢弃、交换副手与快捷栏切换按键；</li>
 *   <li>缓存服务端广播的拴缚记录，供 {@link VowRopeRenderer} 渲染拴绳。</li>
 * </ul>
 * 移动与视角不做客户端锁定，越界由服务端 {@code VowRestraintHandler} 拉回。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VowClientRestraint {
    private static boolean bound;
    private static final Map<UUID, VowNetwork.BindingEntry> BINDINGS = new HashMap<>();

    private VowClientRestraint() {
    }

    public static void setBound(boolean value) {
        bound = value;
    }

    public static void setBindings(List<VowNetwork.BindingEntry> entries) {
        BINDINGS.clear();
        for (VowNetwork.BindingEntry entry : entries) {
            BINDINGS.put(entry.player(), entry);
        }
    }

    public static Map<UUID, VowNetwork.BindingEntry> getBindings() {
        return BINDINGS;
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!bound || Minecraft.getInstance().player == null) {
            return;
        }
        // 创造模式玩家被拴时仅受移动范围限制（服务端同步豁免），客户端不拦截按键
        if (Minecraft.getInstance().player.isCreative()) {
            return;
        }
        if (event.isAttack() || event.isUseItem() || event.isPickBlock()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        // START 阶段在 Minecraft.handleKeybinds 之前执行，提前吞掉丢弃 / 换手 / 快捷栏按键
        if (event.phase != TickEvent.Phase.START || !bound) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isCreative()) {
            return;
        }
        while (minecraft.options.keyDrop.consumeClick()) {
        }
        while (minecraft.options.keySwapOffhand.consumeClick()) {
        }
        for (KeyMapping key : minecraft.options.keyHotbarSlots) {
            while (key.consumeClick()) {
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        bound = false;
        BINDINGS.clear();
    }
}
