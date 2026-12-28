package mcr.changed_mythos.handler;

import mcr.changed_mythos.network.PadsNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * 魔法肉球（magic_beans 食用后长出的肉垫）效果处理，对齐 ssc-extras PawPads：
 * 摔落伤害 -50%（{@code fallReduction} 满生长值）、击退抗性 +25%（瞬态属性修饰符）。
 * 生长标记存于玩家 ForgeData（服务端权威，FLAG）；渲染状态 = 生长标记 + /mythos paw
 * 开关覆盖（TAG_RENDER，可隐藏 / 恢复），经 PadsNetwork 同步到客户端渲染肉垫。
 */
@Mod.EventBusSubscriber(modid = "changed_mythos", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PadsHandler {
    public static final String FLAG = "changed_mythos_pads";
    /** /mythos paw 渲染开关覆盖（存在时以此为准，否则跟随 FLAG）。 */
    private static final String TAG_RENDER = "changed_mythos_pads_render";
    private static final UUID PADS_KNOCKBACK_ID =
            UUID.fromString("b4d5e6f7-8091-4c2d-a3e4-f5a6b7c8d9e0");
    private static final AttributeModifier PADS_KNOCKBACK = new AttributeModifier(PADS_KNOCKBACK_ID,
            "changed_mythos_pads", 0.25D, AttributeModifier.Operation.ADDITION);

    private PadsHandler() {
    }

    /** 是否已长出肉垫（服务端读 ForgeData；效果判定用，与渲染开关无关）。 */
    public static boolean hasPads(Player player) {
        return player.getPersistentData().getBoolean(FLAG);
    }

    /** 当前肉垫渲染状态：/mythos paw 覆盖优先，否则跟随生长标记。 */
    private static boolean renderState(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        return data.contains(TAG_RENDER) ? data.getBoolean(TAG_RENDER) : data.getBoolean(FLAG);
    }

    /** 吃下魔法肉球（未长肉垫时）：标记生长（清除渲染覆盖）并同步到本人与追踪者客户端。 */
    public static void growPads(ServerPlayer player) {
        player.getPersistentData().putBoolean(FLAG, true);
        player.getPersistentData().remove(TAG_RENDER);
        PadsNetwork.sendPads(player, true);
        player.displayClientMessage(
                Component.translatable("message.changed_mythos.magic_beans.grown"), true);
    }

    /** 吃下魔法肉球（已长肉垫时）：移除肉垫标记（连同减伤 / 击退抗性效果）并同步。 */
    public static void removePads(ServerPlayer player) {
        player.getPersistentData().putBoolean(FLAG, false);
        player.getPersistentData().remove(TAG_RENDER);
        PadsNetwork.sendPads(player, false);
        player.displayClientMessage(
                Component.translatable("message.changed_mythos.magic_beans.removed"), true);
    }

    /** /mythos paw：开关目标玩家的肉垫渲染（不影响减伤 / 击退抗性效果）。 */
    public static void toggleRender(ServerPlayer player) {
        boolean next = !renderState(player);
        CompoundTag data = player.getPersistentData();
        if (next == data.getBoolean(FLAG)) {
            data.remove(TAG_RENDER);
        } else {
            data.putBoolean(TAG_RENDER, next);
        }
        PadsNetwork.sendPads(player, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.changed_mythos.pads.shown" : "message.changed_mythos.pads.hidden"), true);
    }

    /** 穿戴状态动态挂载 / 移除肉垫击退抗性（+25% 瞬态修饰符，不持久化）。 */
    @SubscribeEvent
    public static void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        var attr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (attr == null) {
            return;
        }
        boolean shouldHave = !player.isSpectator() && hasPads(player);
        if (shouldHave && attr.getModifier(PADS_KNOCKBACK_ID) == null) {
            attr.addTransientModifier(PADS_KNOCKBACK);
        } else if (!shouldHave && attr.getModifier(PADS_KNOCKBACK_ID) != null) {
            attr.removeModifier(PADS_KNOCKBACK_ID);
        }
    }

    /** 肉垫缓冲摔落：摔落伤害 ×0.5（ssc fallReduction 满生长值）。 */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && !player.isSpectator() && hasPads(player)) {
            event.setDamageMultiplier(event.getDamageMultiplier() * 0.5F);
        }
    }

    /** 登录时把肉垫渲染状态同步到本人与追踪者客户端（供肉垫渲染）。 */
    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PadsNetwork.sendPads(player, renderState(player));
        }
    }
}
