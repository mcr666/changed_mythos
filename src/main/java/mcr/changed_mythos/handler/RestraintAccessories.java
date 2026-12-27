package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
 * 束缚类饰品的服务端/双端限制（行为移植自 SSC-Extras，穿戴位置改为原版装备槽）：
 * <ul>
 *   <li><b>驯服项圈</b>（胸甲槽）：无法破坏/放置方块、无法攻击实体、关闭的栅栏门仅 5% 概率挣脱打开；
 *       已兽化玩家被强制保持四足（匍匐）姿态，无法直立行走；</li>
 *   <li><b>铁制龙爪靴</b>（靴子槽）：强制清空副手，仅主手可食用/饮用物品，无法破坏/放置方块，
 *       方块交互仅允许干草块，主手非空时无法攻击实体，手持物品时无法右键实体；</li>
 *   <li><b>致盲缰绳</b>（头盔槽）：穿戴期间持续失明，限制视野。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RestraintAccessories {
    /** 驯服项圈挣扎打开栅栏门的概率（与 SSC-Extras 一致 5%） */
    private static final double FENCE_GATE_STRUGGLE_CHANCE = 0.05D;

    private RestraintAccessories() {
    }

    public static boolean wearing(Player player, RestraintAccessoryItem.Kind kind) {
        ItemStack stack = player.getItemBySlot(kind.slot());
        return stack.getItem() instanceof RestraintAccessoryItem item && item.getKind() == kind;
    }

    /** 驯服项圈：非创造/旁观且穿戴中。 */
    public static boolean collarRestricted(Player player) {
        return !player.isCreative() && !player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.TAMING_COLLAR);
    }

    /** 铁制龙爪靴：非创造/旁观且穿戴中（束缚双手）。 */
    public static boolean shoesRestricted(Player player) {
        return !player.isCreative() && !player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.DRAKE_SHOES);
    }

    /** 致盲缰绳：存活且非旁观、穿戴中。 */
    public static boolean reinActive(Player player) {
        return player.isAlive() && !player.isSpectator()
                && wearing(player, RestraintAccessoryItem.Kind.BLINDING_REIN);
    }

    private static boolean isConsumable(ItemStack stack) {
        UseAnim action = stack.getUseAnimation();
        return action == UseAnim.EAT || action == UseAnim.DRINK;
    }

    private static void denyBlock(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (collarRestricted(player) || shoesRestricted(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (collarRestricted(player) || shoesRestricted(player)) {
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
                return;
            }
            if (event.getItemStack().getItem() instanceof BlockItem) {
                denyBlock(event);
            }
            return;
        }
        if (shoesRestricted(player)) {
            // 铁制龙爪靴：仅允许与干草块交互，其余方块交互与方块放置全部禁止
            if (!state.is(Blocks.HAY_BLOCK)) {
                denyBlock(event);
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (shoesRestricted(player)
                && !(event.getHand() == InteractionHand.MAIN_HAND && isConsumable(event.getItemStack()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        // 龙爪靴：仅主手可食用/饮用物品
        if (shoesRestricted(player) && !(event.getItem() == player.getMainHandItem() && isConsumable(event.getItem()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (collarRestricted(player)) {
            event.setCanceled(true);
            return;
        }
        // 龙爪靴：主手非空时无法攻击
        if (shoesRestricted(player) && !player.getMainHandItem().isEmpty()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        handleEntityInteract(event);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        handleEntityInteract(event);
    }

    private static void handleEntityInteract(PlayerInteractEvent event) {
        // 龙爪靴：手持非空物品时无法右键实体
        if (shoesRestricted(event.getEntity()) && !event.getItemStack().isEmpty()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        // 驯服项圈：已兽化玩家被强制四足（匍匐）行走（双端同步，避免被原版 updatePlayerPose 改回站立）
        if (collarRestricted(player) && ProcessTransfur.isPlayerTransfurred(player)
                && player.isAlive() && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
                && player.getPose() != Pose.SWIMMING) {
            player.setPose(Pose.SWIMMING);
            player.refreshDimensions();
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (shoesRestricted(serverPlayer)) {
            // 龙爪靴：强制清空副手（退回背包，背包满则掉落）
            ItemStack offhand = serverPlayer.getOffhandItem();
            if (!offhand.isEmpty()) {
                serverPlayer.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                if (!serverPlayer.getInventory().add(offhand)) {
                    serverPlayer.drop(offhand, false);
                }
            }
        }
        if (reinActive(serverPlayer) && serverPlayer.tickCount % 20 == 0) {
            // 致盲缰绳：持续失明，限制视野
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
        }
    }
}
