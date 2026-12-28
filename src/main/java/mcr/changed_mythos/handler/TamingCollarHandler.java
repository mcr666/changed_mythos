package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import net.ltxprogrammer.changed.data.AccessorySlotType;
import net.ltxprogrammer.changed.data.AccessorySlots;
import net.ltxprogrammer.changed.init.ChangedAccessorySlots;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * 驯服项圈的主从控制（对齐 Changed Addon 已驯服胶兽，使用 Changed 饰品栏系统）：
 * <ul>
 *   <li>项圈自带绑定诅咒，穿戴者无法自行取下或替换，只能由其他玩家潜行空手右键取下；</li>
 *   <li>其他玩家手持项圈右键目标玩家可为其戴上并成为主人；也可由目标自行穿戴后，由其他玩家空手右键认主；</li>
 *   <li>空手右键已戴项圈的玩家：打开径向控制界面（对齐 Exp2 分离后胶兽的 TamedLatexScreen）——
 *       界面内可查看背包、主人可切换跟随 / 待命与工作模式（待命 / 钓鱼 / 挖矿，各模式只能做各模式的事）、
 *       其他玩家可取下项圈；</li>
 *   <li>跟随状态下自动被牵引向主人，距离 ≥ 12 格时直接传送到主人身边（同 Changed 的 {@code LandFollowOwnerGoal}）。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TamingCollarHandler {
    /** 项圈 NBT：主人 UUID */
    public static final String TAG_OWNER = "Owner";
    /** 项圈 NBT：是否跟随主人 */
    public static final String TAG_FOLLOWING = "Following";
    /** 项圈 NBT：工作模式（0=待命，1=钓鱼，2=挖矿） */
    public static final String TAG_WORK = "WorkMode";
    public static final int WORK_NONE = 0;
    public static final int WORK_FISHING = 1;
    public static final int WORK_MINING = 2;
    /** 与主人距离超过该值时直接传送到主人身边（对齐 LandFollowOwnerGoal） */
    private static final double TELEPORT_DISTANCE = 12.0D;
    /** 超过该距离开始被牵引向主人（格） */
    private static final double FOLLOW_START_DISTANCE = 2.0D;
    /** 每次牵引的最大水平位移（格） */
    private static final double PULL_STEP = 0.5D;

    private TamingCollarHandler() {
    }

    public static void ensureBindingCurse(ItemStack stack) {
        if (!EnchantmentHelper.hasBindingCurse(stack)) {
            stack.enchant(Enchantments.BINDING_CURSE, 1);
        }
    }

    /** 获取玩家饰品栏中已装备的驯服项圈；未穿戴时返回空物品。 */
    public static ItemStack getWornCollar(Player player) {
        return AccessorySlots.getForEntity(player).map(slots -> {
            for (var entry : slots.getItems().toList()) {
                if (entry.getItem() instanceof RestraintAccessoryItem item
                        && item.getKind() == RestraintAccessoryItem.Kind.TAMING_COLLAR) {
                    return entry;
                }
            }
            return ItemStack.EMPTY;
        }).orElse(ItemStack.EMPTY);
    }

    /** 找到玩家饰品栏中佩戴驯服项圈的槽位类型；未穿戴时返回 null。 */
    private static AccessorySlotType findCollarSlot(Player player) {
        return AccessorySlots.getForEntity(player).map(slots -> {
            for (var entry : slots.getItems().toList()) {
                if (entry.getItem() instanceof RestraintAccessoryItem item
                        && item.getKind() == RestraintAccessoryItem.Kind.TAMING_COLLAR) {
                    return slots.getSlotTypes().filter(s -> slots.getItem(s).orElse(ItemStack.EMPTY) == entry)
                            .findFirst().orElse(null);
                }
            }
            return null;
        }).orElse(null);
    }

    /** 清除项圈上的主人与跟随状态（取下时调用）。 */
    public static void clearControlTag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(TAG_OWNER);
            tag.remove(TAG_FOLLOWING);
        }
    }

    /** 检查指定玩家的饰品栏中是否存在带绑定诅咒的物品。 */
    private static boolean hasBindingCurseEquipped(Player player) {
        return AccessorySlots.getForEntity(player).map(slots -> {
            for (var stack : slots.getItems().toList()) {
                if (EnchantmentHelper.hasBindingCurse(stack)) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    /** 手持驯服项圈右键目标玩家：为对方戴上项圈并成为主人（服务端）。 */
    public static InteractionResult putOnTarget(ServerPlayer actor, ServerPlayer victim, InteractionHand hand, ItemStack stack) {
        if (victim.isSpectator()) {
            return InteractionResult.FAIL;
        }
        // 检查目标饰品栏中是否有带绑定诅咒的物品（防止绕过）
        if (hasBindingCurseEquipped(victim)) {
            actor.displayClientMessage(Component.translatable("message.changed_mythos.accessory.binding_curse"), true);
            return InteractionResult.FAIL;
        }
        ItemStack collar = stack.copy();
        collar.setCount(1);
        ensureBindingCurse(collar);
        CompoundTag tag = collar.getOrCreateTag();
        tag.putUUID(TAG_OWNER, actor.getUUID());
        tag.putBoolean(TAG_FOLLOWING, true);

        AccessorySlots slots = AccessorySlots.getForEntity(victim).orElse(null);
        AccessorySlotType neck = ChangedAccessorySlots.NECK.get();
        if (slots == null || !slots.hasSlot(neck) || !slots.isItemAllowedWithOthers(neck, collar)) {
            // 目标当前形态没有颈部饰品栏位（或不允许放入项圈）
            actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.cannot_equip"), true);
            return InteractionResult.FAIL;
        }
        // 替换颈部栏位原有饰品（非绑定诅咒物品退回操作者背包）
        ItemStack displaced = slots.getItem(neck).orElse(ItemStack.EMPTY);
        slots.setItem(neck, collar);
        if (!displaced.isEmpty() && !actor.getInventory().add(displaced)) {
            actor.drop(displaced, false);
        }

        if (!actor.isCreative()) {
            stack.shrink(1);
        }
        actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.put_on",
                victim.getDisplayName()), true);
        victim.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.put_on_target",
                actor.getDisplayName()), true);
        victim.level().playSound(null, victim.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResult.CONSUME;
    }

    // HIGHEST + receiveCanceled：其他模组（如社交类 GUI）可能在更高优先级拦截玩家右键
    // 并取消事件，导致低优先级收不到；这里必须接收已取消事件并在其后重新打开项圈界面覆盖
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        handleEntityInteract(event, event.getEntity(), event.getTarget(), event.getItemStack());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        handleEntityInteract(event, event.getEntity(), event.getTarget(), event.getItemStack());
    }

    private static void handleEntityInteract(PlayerInteractEvent event, Player actor, Entity targetEntity, ItemStack stack) {
        if (!stack.isEmpty() || !(targetEntity instanceof Player target) || target == actor) {
            return;
        }
        ItemStack collar = getWornCollar(target);
        if (collar.isEmpty()) {
            return;
        }
        if (!(actor instanceof ServerPlayer serverActor)) {
            // 客户端仅做预测取消，避免继续发送不带位置的交互包导致服务端重复处理
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        if (!(target instanceof ServerPlayer serverTarget)) {
            return;
        }
        // 空手右键：打开径向控制界面（对齐 Exp2 分离后胶兽的 TamedLatexScreen），
        // 跟随 / 工作模式 / 取下项圈均在界面内操作；
        // 若其他模组已抢先打开了自己的界面，这里再次 openScreen 覆盖为项圈界面
        if (!(serverActor.containerMenu instanceof mcr.changed_mythos.menu.CollaredPlayerMenu)) {
            mcr.changed_mythos.menu.CollaredPlayerMenu.open(serverActor, serverTarget);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }

    /** 获取玩家项圈的当前工作模式（未穿戴 / 无 NBT 时为待命）。 */
    public static int getWorkMode(Player player) {
        CompoundTag tag = getWornCollar(player).getTag();
        return tag != null ? tag.getInt(TAG_WORK) : WORK_NONE;
    }

    /** 仅主人可切换工作模式（待命 → 钓鱼 → 挖矿 → 待命），切换后提示。 */
    public static boolean cycleWorkMode(ServerPlayer actor, ServerPlayer target, ItemStack collar) {
        CompoundTag tag = collar.getOrCreateTag();
        if (tag.hasUUID(TAG_OWNER) && !tag.getUUID(TAG_OWNER).equals(actor.getUUID())) {
            return false;
        }
        int mode = (tag.getInt(TAG_WORK) + 1) % 3;
        tag.putInt(TAG_WORK, mode);
        actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.work_set",
                Component.translatable("gui.changed_mythos.collared_player.work."
                        + (mode == WORK_FISHING ? "fishing" : mode == WORK_MINING ? "mining" : "none"))), true);
        return true;
    }

    /** 其他玩家潜行空手右键：取下项圈并清除主人 / 跟随状态。 */
    public static boolean removeCollar(ServerPlayer actor, ServerPlayer target, ItemStack collar) {
        AccessorySlotType slot = findCollarSlot(target);
        if (slot == null) {
            return false;
        }

        ItemStack removed = collar.copy();
        removed.setCount(1);
        clearControlTag(removed);
        ensureBindingCurse(removed);

        AccessorySlots.getForEntity(target).ifPresent(slots -> slots.setItem(slot, ItemStack.EMPTY));

        if (!actor.getInventory().add(removed)) {
            actor.drop(removed, false);
        }
        actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.removed"), true);
        target.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.removed_target",
                actor.getDisplayName()), true);
        target.level().playSound(null, target.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** 无主时认主并开始跟随；有主时仅主人可切换跟随 / 待命。 */
    public static boolean claimOrToggle(ServerPlayer actor, ServerPlayer target, ItemStack collar) {
        CompoundTag tag = collar.getOrCreateTag();
        if (!tag.hasUUID(TAG_OWNER)) {
            tag.putUUID(TAG_OWNER, actor.getUUID());
            tag.putBoolean(TAG_FOLLOWING, true);
            actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.tamed",
                    target.getDisplayName()), true);
            target.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.tamed_target",
                    actor.getDisplayName()), true);
            return true;
        }
        UUID ownerId = tag.getUUID(TAG_OWNER);
        if (!ownerId.equals(actor.getUUID())) {
            MinecraftServer server = actor.getServer();
            ServerPlayer owner = server == null ? null : server.getPlayerList().getPlayer(ownerId);
            String ownerName = owner != null ? owner.getScoreboardName() : ownerId.toString();
            actor.displayClientMessage(Component.translatable("message.changed_mythos.taming_collar.not_owner",
                    ownerName), true);
            return true;
        }
        boolean following = !tag.getBoolean(TAG_FOLLOWING);
        tag.putBoolean(TAG_FOLLOWING, following);
        actor.displayClientMessage(Component.translatable(following
                ? "text.changed.tamed.follow" : "text.changed.tamed.wander", target.getDisplayName()), true);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        ItemStack collar = getWornCollar(player);
        if (collar.isEmpty() || !collar.hasTag()) {
            return;
        }
        CompoundTag tag = collar.getTag();
        if (tag == null || !tag.hasUUID(TAG_OWNER) || !tag.getBoolean(TAG_FOLLOWING)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ServerPlayer owner = server.getPlayerList().getPlayer(tag.getUUID(TAG_OWNER));
        if (owner == null || owner == player || owner.isSpectator() || owner.level() != player.level()) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()) {
            return;
        }
        double distSqr = player.distanceToSqr(owner);
        if (distSqr >= TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
            teleportNearOwner(player, owner);
        } else if (distSqr > FOLLOW_START_DISTANCE * FOLLOW_START_DISTANCE && player.tickCount % 2 == 0) {
            pullTowardOwner(player, owner);
        }
    }

    /** 距离过远时传送到主人身边（优先 2~3 格外的可站立空位）。 */
    private static void teleportNearOwner(ServerPlayer player, ServerPlayer owner) {
        ServerLevel level = owner.serverLevel();
        BlockPos origin = owner.blockPosition();
        BlockPos destination = origin;
        for (int i = 0; i < 12; i++) {
            int ox = (level.random.nextBoolean() ? 1 : -1) * (2 + level.random.nextInt(2));
            int oz = (level.random.nextBoolean() ? 1 : -1) * (2 + level.random.nextInt(2));
            int oy = level.random.nextInt(3) - 1;
            BlockPos candidate = origin.offset(ox, oy, oz);
            if (level.getBlockState(candidate).getCollisionShape(level, candidate).isEmpty()
                    && level.getBlockState(candidate.above()).getCollisionShape(level, candidate.above()).isEmpty()) {
                destination = candidate;
                break;
            }
        }
        player.teleportTo(level, destination.getX() + 0.5D, destination.getY(), destination.getZ() + 0.5D,
                player.getYRot(), player.getXRot());
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        player.fallDistance = 0.0F;
    }

    /** 跟随状态下每隔 2 tick 把玩家水平牵引向主人一小步（无碰撞时）。 */
    private static void pullTowardOwner(ServerPlayer player, ServerPlayer owner) {
        double dx = owner.getX() - player.getX();
        double dz = owner.getZ() - player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 1.0E-3D) {
            return;
        }
        double step = Math.min(PULL_STEP, Math.max(0.0D, dist - FOLLOW_START_DISTANCE));
        if (step <= 0.0D) {
            return;
        }
        double mx = dx / dist * step;
        double mz = dz / dist * step;
        if (!player.level().noCollision(player, player.getBoundingBox().move(mx, 0.0D, mz))) {
            return;
        }
        if (player.level() instanceof ServerLevel serverLevel) {
            player.teleportTo(serverLevel, player.getX() + mx, player.getY(), player.getZ() + mz,
                    player.getYRot(), player.getXRot());
            player.fallDistance = 0.0F;
        }
    }
}
