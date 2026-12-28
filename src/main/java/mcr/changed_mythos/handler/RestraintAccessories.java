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
import net.minecraft.network.chat.Component;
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
    /**
     * 爪尖加成（对齐 ssc-extras 爪棘果满生长数值）：徒手（主手为空）近战伤害 +3（瞬态属性修饰符）；
     * 穿戴时击退抗性 +25%（ssc 脚部爪的最大值）；徒手挖掘速度按石质工具水平加成（BreakSpeed 事件 ×4）。
     */
    private static final java.util.UUID CLAW_TIPS_DAMAGE_ID =
            java.util.UUID.fromString("8f2b1c3d-4e5f-4a6b-8c9d-0e1f2a3b4c5d");
    private static final net.minecraft.world.entity.ai.attributes.AttributeModifier CLAW_TIPS_DAMAGE =
            new net.minecraft.world.entity.ai.attributes.AttributeModifier(CLAW_TIPS_DAMAGE_ID,
                    "changed_mythos_claw_tips", 3.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION);
    private static final java.util.UUID CLAW_TIPS_KNOCKBACK_ID =
            java.util.UUID.fromString("9a3c2d4e-5f60-4b7c-9d0e-1f2a3b4c5d6e");
    private static final net.minecraft.world.entity.ai.attributes.AttributeModifier CLAW_TIPS_KNOCKBACK =
            new net.minecraft.world.entity.ai.attributes.AttributeModifier(CLAW_TIPS_KNOCKBACK_ID,
                    "changed_mythos_claw_tips", 0.25D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION);

    private RestraintAccessories() {
    }

    /** 爪尖徒手挖掘：主手为空时挖掘速度按石质工具水平加成（×4，对齐 ssc 爪棘果的石镐级）。 */
    @SubscribeEvent
    public static void onBreakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        if (player.isSpectator() || !wearing(player, RestraintAccessoryItem.Kind.CLAW_TIPS)
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        event.setNewSpeed(event.getNewSpeed() * 4.0F);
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
        // 挖矿模式下允许挖掘，其余模式禁破坏
        if (collarRestricted(event.getPlayer())
                && TamingCollarHandler.getWorkMode(event.getPlayer()) != TamingCollarHandler.WORK_MINING) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (collarRestricted(event.getEntity())
                && TamingCollarHandler.getWorkMode(event.getEntity()) != TamingCollarHandler.WORK_MINING) {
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

    /** 钓鱼模式下仅允许使用鱼竿右键（待命 / 挖矿模式禁止一切物品右键使用）。 */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (!collarRestricted(player)) {
            return;
        }
        boolean fishingMode = TamingCollarHandler.getWorkMode(player) == TamingCollarHandler.WORK_FISHING
                && event.getItemStack().is(net.minecraft.world.item.Items.FISHING_ROD);
        if (!fishingMode) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && collarRestricted(player)) {
            // 持续使用型物品（弓 / 食物 / 盾等）：钓鱼模式下仅放行鱼竿（鱼竿无持续使用，此处仅兜底）
            boolean fishingMode = TamingCollarHandler.getWorkMode(player) == TamingCollarHandler.WORK_FISHING
                    && event.getItem().is(net.minecraft.world.item.Items.FISHING_ROD);
            if (!fishingMode) {
                event.setCanceled(true);
            }
        }
    }

    /** 佩戴者自身的实体交互（骑乘、交易、上船等）一律禁止——各模式只做各模式的事。 */
    @SubscribeEvent
    public static void onWearerEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() != event.getTarget() && collarRestricted(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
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
        // 爪尖属性加成：按穿戴状态动态挂载 / 移除瞬态修饰符（不持久化，避免状态残留）
        boolean clawTips = !serverPlayer.isSpectator() && wearing(serverPlayer, RestraintAccessoryItem.Kind.CLAW_TIPS);
        // 爪尖占用脚部：穿戴爪尖时无法穿靴子——任何途径装备的靴子立即退回背包（满则掉落）
        if (clawTips) {
            ItemStack boots = serverPlayer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET);
            if (boots.getItem() instanceof net.minecraft.world.item.ArmorItem armor
                    && armor.getEquipmentSlot() == net.minecraft.world.entity.EquipmentSlot.FEET) {
                serverPlayer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY);
                if (!serverPlayer.getInventory().add(boots)) {
                    serverPlayer.drop(boots, false);
                }
                serverPlayer.displayClientMessage(
                        Component.translatable("message.changed_mythos.claw_tips.no_boots"), true);
            }
        }
        var attr = serverPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (attr != null) {
            // 徒手（主手为空）才有攻击加成，对齐爪棘果 handGrowth 只在 EmptySlot.bareMainHand 时生效
            boolean bare = clawTips && serverPlayer.getMainHandItem().isEmpty();
            if (bare && attr.getModifier(CLAW_TIPS_DAMAGE_ID) == null) {
                attr.addTransientModifier(CLAW_TIPS_DAMAGE);
            } else if (!bare && attr.getModifier(CLAW_TIPS_DAMAGE_ID) != null) {
                attr.removeModifier(CLAW_TIPS_DAMAGE_ID);
            }
        }
        var knockback = serverPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            if (clawTips && knockback.getModifier(CLAW_TIPS_KNOCKBACK_ID) == null) {
                knockback.addTransientModifier(CLAW_TIPS_KNOCKBACK);
            } else if (!clawTips && knockback.getModifier(CLAW_TIPS_KNOCKBACK_ID) != null) {
                knockback.removeModifier(CLAW_TIPS_KNOCKBACK_ID);
            }
        }
        if (reinActive(serverPlayer) && serverPlayer.tickCount % 20 == 0) {
            // 致盲缰绳：持续失明，限制视野
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
        }
    }
}
