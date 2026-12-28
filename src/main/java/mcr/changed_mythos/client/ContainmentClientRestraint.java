package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.ContainmentHandler;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 抑制容器收容的客户端限制（对齐 ssc-extras 的 restrained）：
 * <ul>
 *   <li>清零移动 / 跳跃 / 潜行输入（保留视角转动）；</li>
 *   <li>拦截攻击 / 使用 / 拾取方块按键；</li>
 *   <li>吞掉丢弃、交换副手与快捷栏切换按键。</li>
 * </ul>
 * 位置锁定与交互取消由服务端 {@code ContainmentHandler} 权威处理。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ContainmentClientRestraint {
    private static boolean contained;

    private ContainmentClientRestraint() {
    }

    public static void setContained(boolean value) {
        contained = value;
    }

    /** 当前本地玩家是否处于收容状态（服务端同步），供 Mixin 等客户端逻辑读取。 */
    public static boolean isContained() {
        return contained;
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!contained || !(event.getEntity() instanceof LocalPlayer player)) {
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
        input.shiftKeyDown = false;
        // 原版 Player.tick 每 tick 重置 noPhysics = isSpectator()；收容玩家非旁观时在此
        // （aiStep 内、移动碰撞之前）强制跳过客户端碰撞预测，防止容器方块把玩家挤出（服务端每 tick 权威锚定）
        player.noPhysics = true;
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!contained || Minecraft.getInstance().player == null) {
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
        if (event.phase != TickEvent.Phase.START || !contained) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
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
        contained = false;
    }

    /** 装有玩家的抑制容器物品提示：显示已收容的玩家名称。 */
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        CompoundTag tag = stack.getTag();
        if (tag != null && (tag.hasUUID(ContainmentHandler.TAG_CONTAINED_PLAYER)
                || tag.hasUUID(ContainmentHandler.TAG_CAPTURE_ID))) {
            event.getToolTip().add(Component.translatable("tooltip.changed_mythos.containment_container.captured",
                    tag.getString(ContainmentHandler.TAG_CONTAINED_NAME)).withStyle(ChatFormatting.GRAY));
        }
    }
}
