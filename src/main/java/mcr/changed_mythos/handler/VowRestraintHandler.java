package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.block.ReshapeVowBlock;
import mcr.changed_mythos.item.ReshapeVowItem;
import mcr.changed_mythos.network.VowNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 契约之证拴缚的服务端权威限制（行为对齐 ssc-extras 的 restrained）：
 * <ul>
 *   <li>玩家或生物触碰契约之证方块即被拴在该方块中心（也可由指令拴在栏杆上，
 *       或用契约之证右键选中栏杆后右键玩家拴缚——三种途径共用同一拴缚存档）；
 *       允许在锚点方块中心 {@link ReshapeVowItem#RANGE} 格球形半径内自由移动（含 y 高度），
 *       越界则沿连线拉回球面并清零速度，跨维度会被拉回锚点所在维度；
 *       锚点方块被破坏 / 玩家死亡 / 切旁观者时自动解除；</li>
 *   <li>被拴玩家获得挖掘疲劳 I，且只能挖掘拴住自己的那个锚点方块；
 *       其余破坏方块、右键方块 / 物品 / 实体、左键方块、攻击实体、使用物品等交互全部取消；</li>
 *   <li>丢弃物品会被拦截并退回背包；已打开的容器会被关闭。</li>
 *   <li>创造模式被拴玩家仅受移动范围限制，交互不受影响。</li>
 * </ul>
 * 客户端输入锁见 {@code VowClientRestraint}。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VowRestraintHandler {
    /** 栏杆四周的水平方向（东、西、南、北） */
    private static final int[][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** 拴缚时吸附到栏杆旁的水平距离（格） */
    private static final double BESIDE_DISTANCE = 1.1D;
    /** 各玩家通过右键栏杆选中的拴缚锚点（仅服务端会话内有效） */
    private static final Map<UUID, BlockPos> SELECTED_ANCHORS = new java.util.HashMap<>();

    private VowRestraintHandler() {
    }

    /** 记录玩家选中的拴缚锚点（右键栏杆 / 契约之证方块时调用）。 */
    public static void setSelected(Player player, BlockPos pos) {
        SELECTED_ANCHORS.put(player.getUUID(), pos.immutable());
    }

    /** 取出并清除玩家选中的锚点（拴缚成功后调用）。 */
    @Nullable
    private static BlockPos takeSelected(ServerPlayer player) {
        return SELECTED_ANCHORS.remove(player.getUUID());
    }

    public static boolean isBound(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        MinecraftServer server = serverPlayer.getServer();
        return server != null && VowBindings.get(server).isBound(serverPlayer.getUUID());
    }

    /** 交互类限制判定：创造模式玩家被拴时仅受移动范围限制，不受交互限制。 */
    private static boolean interactionLocked(Player player) {
        return isBound(player) && !player.isCreative();
    }

    /** 将玩家吸附到栏杆旁（优先选择靠近玩家一侧的空位）。 */
    public static void teleportBesideFence(ServerPlayer player, ServerLevel fenceLevel, BlockPos pos) {
        Vec3 anchor = Vec3.atCenterOf(pos);
        double dx = player.getX() - anchor.x;
        double dz = player.getZ() - anchor.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        boolean sameLevel = player.level() == fenceLevel;
        double dirX = len < 1.0E-3D || !sameLevel ? 1.0D : dx / len;
        double dirZ = len < 1.0E-3D || !sameLevel ? 0.0D : dz / len;
        double bestDot = Double.NEGATIVE_INFINITY;
        double sideX = dirX;
        double sideZ = dirZ;
        for (int[] side : HORIZONTAL) {
            BlockPos adjacent = pos.offset(side[0], 0, side[1]);
            boolean free = fenceLevel.getBlockState(adjacent).getCollisionShape(fenceLevel, adjacent).isEmpty()
                    && fenceLevel.getBlockState(adjacent.above()).getCollisionShape(fenceLevel, adjacent.above()).isEmpty();
            if (!free) {
                continue;
            }
            double dot = side[0] * dirX + side[1] * dirZ;
            if (dot > bestDot) {
                bestDot = dot;
                sideX = side[0];
                sideZ = side[1];
            }
        }
        player.teleportTo(fenceLevel, anchor.x + sideX * BESIDE_DISTANCE, pos.getY(),
                anchor.z + sideZ * BESIDE_DISTANCE, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        VowBindings data = VowBindings.get(server);
        // 每 100 tick 清理一次死亡 / 已移除的生物拴缚记录（玩家在下方逻辑中处理）
        if (server.getTickCount() % 100 == 0) {
            for (Map.Entry<UUID, VowBindings.Binding> entry : new ArrayList<>(data.entries().entrySet())) {
                if (server.getPlayerList().getPlayer(entry.getKey()) != null) {
                    continue;
                }
                ServerLevel level = server.getLevel(entry.getValue().dimension());
                Entity entity = level == null ? null : level.getEntity(entry.getKey());
                if (entity != null && (!entity.isAlive() || entity.isRemoved())) {
                    data.unbind(entry.getKey());
                    VowNetwork.broadcastBindings(server);
                    refreshAnchor(server, entry.getValue().dimension(), entry.getValue().pos());
                }
            }
        }
        VowBindings.Binding binding = data.get(player.getUUID());
        if (binding == null) {
            // 未拴缚：触碰契约之证方块即被拴在其中心
            bindIfTouching(player, server, data);
            return;
        }
        ServerLevel fenceLevel = server.getLevel(binding.dimension());
        boolean valid = player.isAlive() && !player.isSpectator()
                && fenceLevel != null && ReshapeVowItem.isAnchor(fenceLevel.getBlockState(binding.pos()));
        if (!valid) {
            data.unbind(player.getUUID());
            VowNetwork.sendBound(player, false);
            VowNetwork.broadcastBindings(server);
            refreshAnchor(server, binding.dimension(), binding.pos());
            if (player.isAlive() && !player.isSpectator()) {
                player.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.released"), true);
            }
            return;
        }
        enforce(player, fenceLevel, binding.pos());
    }

    /** 生物（非玩家）触碰契约之证方块即被拴在其中心；每 tick 收束在锚点球形范围内。 */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getEntity().level() instanceof ServerLevel level)
                || event.getEntity() instanceof ServerPlayer
                || !(event.getEntity().isAlive())) {
            return;
        }
        LivingEntity mob = event.getEntity();
        MinecraftServer server = level.getServer();
        VowBindings data = VowBindings.get(server);
        VowBindings.Binding binding = data.get(mob.getUUID());
        if (binding != null) {
            ServerLevel anchorLevel = server.getLevel(binding.dimension());
            if (anchorLevel == null || !ReshapeVowItem.isAnchor(anchorLevel.getBlockState(binding.pos()))) {
                data.unbind(mob.getUUID());
                VowNetwork.broadcastBindings(server);
                refreshAnchor(server, binding.dimension(), binding.pos());
                return;
            }
            if (mob.level() != anchorLevel) {
                mob.changeDimension(anchorLevel);
            }
            // 球形范围收束（含 y 高度），越界沿连线拉回球面并清零速度
            Vec3 anchor = Vec3.atCenterOf(binding.pos());
            Vec3 offset = mob.position().subtract(anchor);
            double distSqr = offset.lengthSqr();
            if (distSqr > ReshapeVowItem.RANGE * ReshapeVowItem.RANGE) {
                Vec3 boundary = anchor.add(offset.scale(ReshapeVowItem.RANGE / Math.sqrt(distSqr)));
                mob.teleportTo(boundary.x, boundary.y, boundary.z);
                mob.setDeltaMovement(Vec3.ZERO);
            }
        } else if (!(mob instanceof ArmorStand)) {
            bindIfTouching(mob, server, data);
        }
    }

    /** 实体（玩家或生物）触碰契约之证方块时拴在该方块中心。 */
    private static void bindIfTouching(Entity entity, MinecraftServer server, VowBindings data) {
        if (entity.isSpectator() || !entity.isAlive() || entity.isPassenger()) {
            return;
        }
        BlockPos anchor = findTouchingAnchor(entity);
        if (anchor == null) {
            return;
        }
        data.bind(entity.getUUID(), entity.level().dimension(), anchor);
        if (entity instanceof ServerPlayer player) {
            VowNetwork.sendBound(player, true);
        }
        VowNetwork.broadcastBindings(server);
        refreshAnchor(server, entity.level().dimension(), anchor);
        entity.level().playSound(null, entity.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /**
     * 刷新契约之证方块的激活状态：存在指向该方块的拴缚锚点时激活（水平四面切换为兽首浮雕），
     * 否则恢复未激活贴图。栏杆锚点无激活状态，自动跳过。
     */
    public static void refreshAnchor(MinecraftServer server, ResourceKey<Level> dimension, BlockPos pos) {
        ServerLevel level = server.getLevel(dimension);
        if (level == null || !(level.getBlockState(pos).getBlock() instanceof ReshapeVowBlock block)) {
            return;
        }
        boolean hasBound = VowBindings.get(server).entries().values().stream()
                .anyMatch(b -> b.dimension().equals(dimension) && b.pos().equals(pos));
        BlockState state = level.getBlockState(pos);
        if (state.getValue(ReshapeVowBlock.ACTIVATED) != hasBound) {
            level.setBlock(pos, state.setValue(ReshapeVowBlock.ACTIVATED, hasBound), 3);
        }
    }

    /** 查找实体包围盒（含站立贴合余量）触碰到的契约之证方块。 */
    @org.jetbrains.annotations.Nullable
    private static BlockPos findTouchingAnchor(Entity entity) {
        AABB box = entity.getBoundingBox().inflate(0.02D);
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (entity.level().getBlockState(pos).is(mcr.changed_mythos.init.ChangedMythicBlocks.RESHAPE_VOW_BLOCK.get())) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static void enforce(ServerPlayer player, ServerLevel fenceLevel, BlockPos pos) {
        Vec3 anchor = Vec3.atCenterOf(pos);
        if (player.level() != fenceLevel) {
            teleportBesideFence(player, fenceLevel, pos);
            player.setDeltaMovement(Vec3.ZERO);
        } else {
            // 范围内自由移动，仅越界时拉回拴绳边界并清零速度（含 y 高度：以栏杆中心为球心的球形范围）
            Vec3 offset = player.position().subtract(anchor);
            double distSqr = offset.lengthSqr();
            if (distSqr > ReshapeVowItem.RANGE * ReshapeVowItem.RANGE) {
                Vec3 boundary = anchor.add(offset.scale(ReshapeVowItem.RANGE / Math.sqrt(distSqr)));
                player.teleportTo(fenceLevel, boundary.x, boundary.y, boundary.z,
                        player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
            }
        }
        if (!player.isCreative()) {
            // 被拴玩家持续获得挖掘疲劳 I
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 0, true, false, true));
            // 创造模式玩家被拴时只受移动范围限制，不做使用/容器限制
            if (player.isUsingItem()) {
                player.stopUsingItem();
            }
            if (player.containerMenu != player.inventoryMenu) {
                player.closeContainer();
            }
        }
    }

    /** 被拴玩家是否允许破坏 / 交互指定坐标（仅锚点方块自身可被挖掘）。 */
    private static boolean allowsBlockAction(ServerPlayer player, Level level, BlockPos pos) {
        if (!interactionLocked(player)) {
            return true;
        }
        MinecraftServer server = player.getServer();
        VowBindings.Binding binding = server == null ? null : VowBindings.get(server).get(player.getUUID());
        return binding != null && binding.dimension().equals(level.dimension()) && binding.pos().equals(pos);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!interactionLocked(event.getEntity())) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!interactionLocked(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        // 手持契约之证右键玩家：拴在其选中的锚点（栏杆 / 契约之证方块）中心
        if (tryBindWithVowItem(event)) {
            return;
        }
        if (!interactionLocked(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    /**
     * 契约之证选中栏杆后的拴缚：手持契约之证右键玩家，将其拴在 {@link #setSelected} 记录的锚点上。
     * 恢复自旧的「选中栏杆 → 右键玩家」流程，与放置契约之证方块并存。
     */
    private static boolean tryBindWithVowItem(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof ServerPlayer actor)
                || !(event.getItemStack().getItem() instanceof ReshapeVowItem)
                || !(event.getTarget() instanceof ServerPlayer target)
                || actor == target) {
            return false;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        BlockPos anchor = takeSelected(actor);
        if (anchor == null) {
            actor.displayClientMessage(Component.translatable(
                    "message.changed_mythos.reshape_vow.no_selection"), true);
            return true;
        }
        ServerLevel anchorLevel = actor.serverLevel();
        if (!ReshapeVowItem.isAnchor(anchorLevel.getBlockState(anchor))) {
            actor.displayClientMessage(Component.translatable(
                    "message.changed_mythos.reshape_vow.anchor_stale"), true);
            return true;
        }
        if (!target.isAlive() || target.isSpectator()
                || !net.ltxprogrammer.changed.process.ProcessTransfur.isPlayerTransfurred(target)) {
            actor.displayClientMessage(Component.translatable(
                    "message.changed_mythos.reshape_vow.not_transfurred"), true);
            return true;
        }
        MinecraftServer server = actor.getServer();
        if (server == null) {
            return true;
        }
        VowBindings.get(server).bind(target.getUUID(), anchorLevel.dimension(), anchor);
        teleportBesideFence(target, anchorLevel, anchor);
        VowNetwork.sendBound(target, true);
        VowNetwork.broadcastBindings(server);
        refreshAnchor(server, anchorLevel.dimension(), anchor);
        target.level().playSound(null, target.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        target.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.bound",
                anchor.getX(), anchor.getY(), anchor.getZ()), true);
        actor.displayClientMessage(Component.translatable("commands.changed_mythos.restraint.vow_bound",
                target.getDisplayName(), anchorLevel.dimension().location().toString(),
                anchor.getX(), anchor.getY(), anchor.getZ()), true);
        return true;
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!interactionLocked(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player
                && allowsBlockAction(player, event.getLevel(), event.getPos())) {
            return;
        }
        if (!interactionLocked(event.getEntity())) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (interactionLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        // 仅允许被拴玩家挖掘拴住自己的锚点方块（其余方块全部取消）
        if (event.getPlayer() instanceof ServerPlayer player
                && event.getLevel() instanceof Level level
                && allowsBlockAction(player, level, event.getPos())) {
            return;
        }
        if (interactionLocked(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && interactionLocked(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (!interactionLocked(event.getPlayer())) {
            return;
        }
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        event.setCanceled(true);
        // 取消 ItemTossEvent 后原物品已从背包移除，这里退回背包避免丢失
        if (!event.getPlayer().level().isClientSide) {
            event.getPlayer().getInventory().add(stack);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        VowBindings data = VowBindings.get(server);
        VowBindings.Binding binding = data.get(player.getUUID());
        if (binding != null) {
            data.unbind(player.getUUID());
            VowNetwork.sendBound(player, false);
            VowNetwork.broadcastBindings(server);
            refreshAnchor(server, binding.dimension(), binding.pos());
        }
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        syncBoundState(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        syncBoundState(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        syncBoundState(event.getEntity());
    }

    private static void syncBoundState(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        MinecraftServer server = serverPlayer.getServer();
        if (server != null) {
            VowNetwork.sendBound(serverPlayer, VowBindings.get(server).isBound(serverPlayer.getUUID()));
            VowNetwork.sendBindingsTo(serverPlayer);
        }
    }
}
