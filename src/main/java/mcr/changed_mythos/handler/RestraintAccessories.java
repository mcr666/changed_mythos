package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.init.ChangedMythicTransfurVariants;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import net.ltxprogrammer.changed.data.AccessorySlots;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 束缚类饰品的服务端/双端限制（行为移植自 SSC-Extras，仅使用 Changed 饰品栏系统）：
 * <ul>
 *   <li><b>驯服项圈</b>（neck 槽）：无法破坏/放置方块、无法攻击实体、关闭的栅栏门仅 5% 概率挣脱打开；
 *       穿戴者（人类或已兽化玩家）被强制保持四足（匍匐）姿态，无法直立行走
 *       （创造模式同样趴下，仅旁观豁免；本 mod 的四足形态与幼崽形态本身已是趴伏姿态，不受影响）；</li>
 *   <li><b>致盲缰绳</b>（head 槽）：穿戴期间持续失明，限制视野。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RestraintAccessories {
    /** 驯服项圈挣扎打开栅栏门的概率（与 SSC-Extras 一致 5%） */
    private static final double FENCE_GATE_STRUGGLE_CHANCE = 0.05D;
    /** 爪尖近战伤害加成：+5（随穿戴状态动态挂载的瞬态属性修饰符） */
    private static final java.util.UUID CLAW_TIPS_DAMAGE_ID =
            java.util.UUID.fromString("8f2b1c3d-4e5f-4a6b-8c9d-0e1f2a3b4c5d");
    private static final net.minecraft.world.entity.ai.attributes.AttributeModifier CLAW_TIPS_DAMAGE =
            new net.minecraft.world.entity.ai.attributes.AttributeModifier(CLAW_TIPS_DAMAGE_ID,
                    "changed_mythos_claw_tips", 5.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION);

    private RestraintAccessories() {
    }

    /** 检查玩家的 Changed 饰品栏中是否穿戴了指定类型的束缚饰品。 */
    public static boolean wearing(Player player, RestraintAccessoryItem.Kind kind) {
        return AccessorySlots.getForEntity(player).map(slots -> {
            for (var entry : slots.getItems().toList()) {
                if (entry.getItem() instanceof RestraintAccessoryItem item && item.getKind() == kind) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    /** 驯服项圈：非创造/旁观且穿戴中。 */
    public static boolean collarRestricted(Player player) {
        return !player.isCreative() && !player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.TAMING_COLLAR);
    }

    /** 致盲缰绳：存活且非旁观、穿戴中。 */
    public static boolean reinActive(Player player) {
        return player.isAlive() && !player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.BLINDING_REIN);
    }

    /**
     * 玩家当前形态是否本身已是趴伏姿态、无需强制趴下：
     * 本 mod 的四足形态（Murmol 系列）与幼崽形态（形态 ID 含 pup / cub，如 Changed 的狼崽、
     * Changed Creatures 的黑狼幼崽等）自带四足渲染与碰撞箱，强制 SWIMMING 姿态反而会破坏表现。
     */
    public static boolean alreadyQuadruped(Player player) {
        TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(player);
        TransfurVariant<?> variant = instance == null ? null : instance.getParent();
        if (variant == null) {
            return false;
        }
        if (ChangedMythicTransfurVariants.isMythosVariant(variant)) {
            return true;
        }
        String path = variant.getFormId().getPath();
        return path.contains("pup") || path.contains("cub");
    }

    private static void denyBlock(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        if (collarRestricted(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (collarRestricted(event.getEntity())) {
            event.setUseBlock(Event.Result.DENY);
            event.setUseItem(Event.Result.DENY);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (collarRestricted(player)) {
            // 驯服项圈：关闭的栅栏门仅 5% 概率挣脱打开（骰子由服务端掷，客户端放行以便发包）；无法放置方块
            if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
                if (level.isClientSide) {
                    return;
                }
                if (level.getRandom().nextDouble() < FENCE_GATE_STRUGGLE_CHANCE) {
                    return;
                }
                denyBlock(event);
            }
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (collarRestricted(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && collarRestricted(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        // 驯服项圈：穿戴者（人类或已兽化玩家）被强制四足（匍匐）行走（双端同步，避免被原版
        // updatePlayerPose 改回站立；创造模式同样趴下，仅旁观豁免；本 mod 四足形态与幼崽形态豁免）
        if (!player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.TAMING_COLLAR)
                && !alreadyQuadruped(player)
                && player.isAlive() && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
                && player.getPose() != Pose.SWIMMING) {
            player.setPose(Pose.SWIMMING);
            player.refreshDimensions();
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        // 爪尖近战伤害加成：按穿戴状态动态挂载 / 移除瞬态修饰符（不持久化，避免状态残留）
        var attr = serverPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (attr != null) {
            boolean shouldHave = !serverPlayer.isSpectator()
                    && wearing(serverPlayer, RestraintAccessoryItem.Kind.CLAW_TIPS);
            if (shouldHave && attr.getModifier(CLAW_TIPS_DAMAGE_ID) == null) {
                attr.addTransientModifier(CLAW_TIPS_DAMAGE);
            } else if (!shouldHave && attr.getModifier(CLAW_TIPS_DAMAGE_ID) != null) {
                attr.removeModifier(CLAW_TIPS_DAMAGE_ID);
            }
        }
        if (reinActive(serverPlayer) && serverPlayer.tickCount % 20 == 0) {
            // 致盲缰绳：持续失明，限制视野
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
        }
    }
}
