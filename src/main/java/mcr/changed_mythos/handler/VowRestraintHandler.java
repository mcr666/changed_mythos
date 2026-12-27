package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.item.ReshapeVowItem;
import mcr.changed_mythos.network.VowNetwork;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 契约之证拴缚的服务端权威限制（行为对齐 ssc-extras 的 restrained）：
 * <ul>
 *   <li>允许拴缚玩家在栏杆中心 {@link ReshapeVowItem#RANGE} 格半径内自由移动（范围内不干预物理），
 *       越界则拉回边界并清零速度，跨维度会被拉回栏杆所在维度；
 *       栏杆被破坏 / 目标失去兽化 / 死亡 / 切旁观者时自动解除；</li>
 *   <li>取消其破坏方块、右键方块 / 物品 / 实体、左键方块、攻击实体、使用物品等交互；</li>
 *   <li>丢弃物品会被拦截并退回背包；已打开的容器会被关闭。</li>
 * </ul>
 * 客户端输入锁见 {@code VowClientRestraint}。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VowRestraintHandler {
    /** 栏杆四周的水平方向（东、西、南、北） */
    private static final int[][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** 拴缚时吸附到栏杆旁的水平距离（格） */
    private static final double BESIDE_DISTANCE = 1.1D;

    private VowRestraintHandler() {
    }

    public static boolean isBound(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        MinecraftServer server = serverPlayer.getServer();
        return server != null && VowBindings.get(server).isBound(serverPlayer.getUUID());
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
        VowBindings.Binding binding = data.get(player.getUUID());
        if (binding == null) {
            return;
        }
        ServerLevel fenceLevel = server.getLevel(binding.dimension());
        boolean valid = player.isAlive() && !player.isSpectator()
                && ProcessTransfur.isPlayerTransfurred(player)
                && fenceLevel != null && ReshapeVowItem.isRailing(fenceLevel.getBlockState(binding.pos()));
        if (!valid) {
            data.unbind(player.getUUID());
            VowNetwork.sendBound(player, false);
            VowNetwork.broadcastBindings(server);
            if (player.isAlive() && !player.isSpectator()) {
                player.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.released"), true);
            }
            return;
        }
        enforce(player, fenceLevel, binding.pos());
    }

    private static void enforce(ServerPlayer player, ServerLevel fenceLevel, BlockPos pos) {
        Vec3 anchor = Vec3.atCenterOf(pos);
        if (player.level() != fenceLevel) {
            teleportBesideFence(player, fenceLevel, pos);
            player.setDeltaMovement(Vec3.ZERO);
        } else {
            double dx = player.getX() - anchor.x;
            double dz = player.getZ() - anchor.z;
            double distSqr = dx * dx + dz * dz;
            // 范围内自由移动，仅越界时拉回拴绳边界并清零速度
            if (distSqr > ReshapeVowItem.RANGE * ReshapeVowItem.RANGE) {
                double dist = Math.sqrt(distSqr);
                player.teleportTo(fenceLevel,
                        anchor.x + dx / dist * ReshapeVowItem.RANGE,
                        player.getY(),
                        anchor.z + dz / dist * ReshapeVowItem.RANGE,
                        player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
            }
        }
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!isBound(event.getEntity())) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!isBound(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!isBound(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!isBound(event.getEntity())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!isBound(event.getEntity())) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (isBound(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        if (isBound(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && isBound(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (!isBound(event.getPlayer())) {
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
        if (data.isBound(player.getUUID())) {
            data.unbind(player.getUUID());
            VowNetwork.sendBound(player, false);
            VowNetwork.broadcastBindings(server);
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
