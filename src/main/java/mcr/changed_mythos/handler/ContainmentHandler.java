package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.network.ContainmentNetwork;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.foxyas.changedaddon.block.entity.ContainmentContainerBlockEntity;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.init.ChangedRegistry;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.UUID;

/**
 * 抑制容器收容胶兽玩家的服务端权威逻辑：
 * <ul>
 *   <li>装入：手持抑制容器物品右键已兽化玩家，将玩家装入物品 NBT
 *       （{@code contained_player} / {@code form} / {@code contained_gamemode}）；
 *       也可装入胶兽生物（生物保留原 5 秒转运释放逻辑）；</li>
 *   <li>物品被玩家持有（物品栏）：被收容玩家保持旁观者模式，视角绑定在持有者位置
 *       （服务端每 tick 传送到持有者眼部对应位置）；</li>
 *   <li>物品为掉落物 / 展示框：被收容玩家保持旁观者模式，位置锚定在物品所在位置
 *       （隐身、无碰撞、无敌，随物品移动）；</li>
 *   <li>摆放为方块：不再切换旁观者模式，NBT 转移到方块实体，锁定在容器中心，
 *       视角高度强制为容器高度的 2/3（{@code mixin/PlayerEyeHeightMixin}）；</li>
 *   <li>释放：其他玩家空手右键容器、容器被破坏 / 爆炸 / 坠落摔碎 / 失效、物品丢失，
 *       或 {@code /restraint uncontain} 指令，恢复玩家原游戏模式；
 *       手持装有内容的抑制容器潜行右键（空气 / 方块面 / 实体）可直接放出内容；
 *       容器内关着玩家时禁用注射器抽取；</li>
 *   <li>玩家下线重登时按索引恢复收容 / 待恢复游戏模式。</li>
 * </ul>
 * 客户端输入锁见 {@code ContainmentClientRestraint}。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ContainmentHandler {
    /** 容器方块四周的水平方向（东、西、南、北） */
    private static final int[][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** 物品 / 方块实体 NBT 中记录被收容玩家 UUID 的键 */
    public static final String TAG_CONTAINED_PLAYER = "contained_player";
    /** 物品 / 方块实体 NBT 中记录被收容玩家原游戏模式 id 的键 */
    public static final String TAG_CONTAINED_GAMEMODE = "contained_gamemode";
    /** 物品 NBT 中记录被收容玩家名称的键（用于物品提示） */
    public static final String TAG_CONTAINED_NAME = "contained_name";
    /** 物品 NBT 中记录被装入胶兽生物唯一标识（用于转运计时与匹配物品）的键 */
    public static final String TAG_CAPTURE_ID = "capture_id";
    /** Addon 原版方块实体 NBT 中记录形态的键 */
    public static final String TAG_VARIANT = "form";
    /** 被收容玩家的视角高度：固定为 0.5 格 */
    public static final float CONTAINED_EYE_HEIGHT = 0.5F;
    /**
     * 玩家同步数据标记：处于方块收容状态（含坠落方块携带）。
     * 通过 {@code mixin/PlayerContainedHitboxMixin} 在构造时 define，
     * 自动同步到所有跟踪该实体的客户端，攻击方客户端据此缩小命中箱。
     */
    public static final EntityDataAccessor<Boolean> DATA_CONTAINED =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);
    /** 方块收容时的碰撞箱边长（极小值，攻击射线无法选中被收容玩家） */
    public static final float CONTAINED_HITBOX_SIZE = 0.01F;
    /** 记录每个被收容玩家上一次的物品携带状态（true=持有中，false=掉落/展示），仅用于状态切换提示，不持久化 */
    private static final java.util.Map<UUID, Boolean> LAST_HELD = new java.util.HashMap<>();

    private ContainmentHandler() {
    }

    /** 玩家是否被收容在方块形式的抑制容器中。 */
    public static boolean isContained(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        MinecraftServer server = serverPlayer.getServer();
        return server != null && ContainmentIndex.get(server).isContained(serverPlayer.getUUID());
    }

    /** 玩家是否已被装入抑制容器物品、尚未摆放成方块。 */
    public static boolean isInTransit(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        MinecraftServer server = serverPlayer.getServer();
        return server != null && ContainmentTransit.get(server).isInTransit(serverPlayer.getUUID());
    }

    /** 玩家是否处于任意形式的收容中（方块 / 被持有者携带 / 掉落物或展示框）。 */
    public static boolean isAnyContained(Player player) {
        return isContained(player) || isInTransit(player);
    }

    @Nullable
    public static ContainmentContainerBlockEntity getContainer(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ContainmentContainerBlockEntity be ? be : null;
    }

    private static Vec3 standPos(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
    }

    /** 清除物品上的收容 NBT（释放 / 摆放后调用）。 */
    public static void clearCaptureTag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(TAG_CONTAINED_PLAYER);
        tag.remove(TAG_VARIANT);
        tag.remove(TAG_CONTAINED_GAMEMODE);
        tag.remove(TAG_CONTAINED_NAME);
        tag.remove(TAG_CAPTURE_ID);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    /** 物品是否装有内容（玩家或胶兽生物）。 */
    public static boolean isFilledContainer(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && (tag.hasUUID(TAG_CONTAINED_PLAYER) || tag.hasUUID(TAG_CAPTURE_ID));
    }

    /**
     * 潜行右键（空气 / 方块面 / 实体）放出装有内容的抑制容器：
     * 玩家恢复原游戏模式并在附近现身，胶兽生物在持有者身边重新生成。
     * 客户端同样取消事件，防止容器方块被误放置；成功后播放开瓶音效。
     */
    private static void trySneakRelease(PlayerInteractEvent event, Player actor, ItemStack stack) {
        if (!actor.isShiftKeyDown() || !isFilledContainer(stack)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (actor instanceof ServerPlayer serverActor && tryReleaseWithItem(serverActor, stack)) {
            serverActor.serverLevel().playSound(null, serverActor.blockPosition(),
                    SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
    }

    /** 放出手持的装有内容的抑制容器（物品 tag 与转运记录匹配），返回是否执行了释放。 */
    private static boolean tryReleaseWithItem(ServerPlayer actor, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        MinecraftServer server = actor.getServer();
        if (tag == null || server == null) {
            return false;
        }
        UUID key = tag.hasUUID(TAG_CONTAINED_PLAYER) ? tag.getUUID(TAG_CONTAINED_PLAYER)
                : tag.hasUUID(TAG_CAPTURE_ID) ? tag.getUUID(TAG_CAPTURE_ID) : null;
        if (key == null) {
            return false;
        }
        ContainmentTransit transit = ContainmentTransit.get(server);
        ContainmentTransit.Entry entry = transit.get(key);
        if (entry == null) {
            return false;
        }
        releaseTransit(server, transit, key, new HeldCapture(actor, stack), entry);
        return true;
    }

    /** 将玩家锁定在容器中心（不改变游戏模式；隐身、无碰撞、无敌、清速度；视角高度由 PlayerEyeHeightMixin 强制为容器 2/3）。 */
    private static void lockInside(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        Vec3 target = standPos(pos);
        if (player.level() != level || player.position().distanceToSqr(target) > 1.0E-4D) {
            player.teleportTo(level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.setSprinting(false);
        player.setNoGravity(true);
        player.noPhysics = true;
        player.setInvisible(true);
        player.setInvulnerable(true);
        // 同步收容标记：碰撞箱缩至极小（mixin/PlayerContainedHitboxMixin），攻击射线只能选中容器方块
        player.getEntityData().set(DATA_CONTAINED, true);
        player.refreshDimensions();
    }

    /** 解除玩家的收容锁定状态，可选传送到指定出口。 */
    private static void unlock(ServerPlayer player, @Nullable ServerLevel exitLevel, @Nullable Vec3 exitPos) {
        player.getEntityData().set(DATA_CONTAINED, false);
        player.refreshDimensions();
        player.setNoGravity(false);
        player.noPhysics = false;
        player.setInvisible(false);
        player.setInvulnerable(false);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        if (exitLevel != null && exitPos != null) {
            player.teleportTo(exitLevel, exitPos.x, exitPos.y, exitPos.z, player.getYRot(), player.getXRot());
        }
    }

    /** 恢复被收容前的游戏模式；未记录时回退为生存模式。 */
    private static void restoreGameMode(ServerPlayer player, int gameMode) {
        int mode = gameMode < 0 ? GameType.SURVIVAL.getId() : gameMode;
        player.setGameMode(GameType.byId(mode));
    }

    /**
     * 把装有玩家 / 胶兽生物的抑制容器物品摆放成方块后，将物品 NBT 转移到方块实体（服务端）：
     * 玩家 → 建立收容索引并锁定在容器中；生物 → 仅写入 {@code form} 形态，沿用 Addon 原版展示与破坏刷出逻辑。
     */
    public static void applyCapturedTagToBlock(ServerLevel level, BlockPos pos, CompoundTag tag) {
        ContainmentContainerBlockEntity be = getContainer(level, pos);
        if (be == null) {
            return;
        }
        boolean playerCapture = tag.hasUUID(TAG_CONTAINED_PLAYER);
        UUID captureId = tag.hasUUID(TAG_CAPTURE_ID) ? tag.getUUID(TAG_CAPTURE_ID) : null;
        if (!playerCapture && captureId == null) {
            return;
        }
        String formStr = tag.getString(TAG_VARIANT);
        ResourceLocation formId = formStr.isEmpty() ? null : ResourceLocation.tryParse(formStr);
        TransfurVariant<?> variant = formId == null ? null
                : ChangedRegistry.TRANSFUR_VARIANT.get().getValue(formId);

        be.setTransfurVariant(variant);
        ContainmentContainerAccess access = (ContainmentContainerAccess) be;
        int gameMode = -1;
        if (playerCapture) {
            gameMode = tag.contains(TAG_CONTAINED_GAMEMODE) ? tag.getInt(TAG_CONTAINED_GAMEMODE) : -1;
            access.setContainedPlayer(tag.getUUID(TAG_CONTAINED_PLAYER));
            access.setContainedGameMode(gameMode);
        }
        be.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 3);
        level.updateNeighborsAt(pos, state.getBlock());

        MinecraftServer server = level.getServer();
        if (server != null) {
            if (playerCapture) {
                UUID playerId = tag.getUUID(TAG_CONTAINED_PLAYER);
                ContainmentTransit.get(server).remove(playerId);
                ContainmentIndex.get(server).bind(playerId, level.dimension(), pos, gameMode);
                LAST_HELD.remove(playerId);
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null) {
                    // 方块收容不再使用旁观者模式：先恢复原游戏模式再锁定
                    restoreGameMode(player, gameMode);
                    lockInside(player, level, pos);
                    ContainmentNetwork.sendContained(player, true);
                    player.displayClientMessage(Component.translatable(
                            "message.changed_mythos.containment.placed"), true);
                }
            } else {
                ContainmentTransit.get(server).remove(captureId);
            }
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
        }
    }

    /**
     * 释放指定容器内的玩家并清空容器形态（服务端）：
     * 供空手右键释放、容器被破坏 / 爆炸时调用，同时阻止 Addon 原逻辑刷出野生实体。
     */
    public static boolean releaseFromBlock(ServerLevel level, BlockPos pos) {
        ContainmentContainerBlockEntity be = getContainer(level, pos);
        if (be == null) {
            return false;
        }
        ContainmentContainerAccess access = (ContainmentContainerAccess) be;
        UUID playerId = access.getContainedPlayer();
        if (playerId == null) {
            return false;
        }
        int gameMode = access.getContainedGameMode();
        // 先清空容器（形态 + 收容玩家），Addon 原版 onDestroyedByPlayer / wasExploded 就不会再刷野生实体
        be.setTransfurVariant(null);
        access.setContainedPlayer(null);
        access.setContainedGameMode(-1);
        be.setChanged();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ContainmentContainerBlock) {
            level.sendBlockUpdated(pos, state, state, 3);
            level.updateNeighborsAt(pos, state.getBlock());
        }
        MinecraftServer server = level.getServer();
        if (server != null) {
            ContainmentIndex.get(server).unbind(playerId);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player != null) {
                unlock(player, level, findExitPos(level, pos));
                restoreGameMode(player, gameMode);
                ContainmentNetwork.sendContained(player, false);
                player.displayClientMessage(Component.translatable(
                        "message.changed_mythos.containment.released"), true);
            } else {
                ContainmentIndex.get(server).setPendingGameMode(playerId, gameMode < 0 ? GameType.SURVIVAL.getId() : gameMode);
            }
        }
        return true;
    }

    /** 容器随坠落方块摔碎时，从 blockData 读取被收容玩家并释放（阻止 Addon 刷野生实体）。 */
    public static boolean releaseFromBlockData(ServerLevel level, BlockPos pos, CompoundTag blockData) {
        if (!blockData.hasUUID(TAG_CONTAINED_PLAYER)) {
            return false;
        }
        UUID playerId = blockData.getUUID(TAG_CONTAINED_PLAYER);
        int gameMode = blockData.contains(TAG_CONTAINED_GAMEMODE) ? blockData.getInt(TAG_CONTAINED_GAMEMODE) : -1;
        blockData.remove(TAG_CONTAINED_PLAYER);
        blockData.remove(TAG_VARIANT);
        blockData.remove(TAG_CONTAINED_GAMEMODE);
        MinecraftServer server = level.getServer();
        if (server != null) {
            ContainmentIndex.get(server).unbind(playerId);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player != null) {
                unlock(player, level, findExitPos(level, pos));
                restoreGameMode(player, gameMode);
                ContainmentNetwork.sendContained(player, false);
                player.displayClientMessage(Component.translatable(
                        "message.changed_mythos.containment.released"), true);
            } else {
                ContainmentIndex.get(server).setPendingGameMode(playerId, gameMode < 0 ? GameType.SURVIVAL.getId() : gameMode);
            }
        }
        return true;
    }

    /** 坠落方块落地后容器位置变化，同步更新索引坐标。 */
    public static void updateIndexFromBlock(ServerLevel level, BlockPos pos) {
        ContainmentContainerBlockEntity be = getContainer(level, pos);
        if (be == null) {
            return;
        }
        ContainmentContainerAccess access = (ContainmentContainerAccess) be;
        UUID playerId = access.getContainedPlayer();
        MinecraftServer server = level.getServer();
        if (playerId != null && server != null) {
            ContainmentIndex.get(server).bind(playerId, level.dimension(), pos, access.getContainedGameMode());
        }
    }

    /** 寻找容器旁可站立的空位（优先四周，否则上方一格）。 */
    private static Vec3 findExitPos(ServerLevel level, BlockPos pos) {
        for (int[] side : HORIZONTAL) {
            BlockPos adjacent = pos.offset(side[0], 0, side[1]);
            boolean free = level.getBlockState(adjacent).getCollisionShape(level, adjacent).isEmpty()
                    && level.getBlockState(adjacent.above()).getCollisionShape(level, adjacent.above()).isEmpty();
            if (free) {
                return new Vec3(adjacent.getX() + 0.5D, adjacent.getY(), adjacent.getZ() + 0.5D);
            }
        }
        return new Vec3(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
    }

    // ------------------------------------------------------------------
    // 指令释放：/restraint uncontain
    // ------------------------------------------------------------------

    /**
     * 解除目标玩家的抑制容器收容（物品栏持有 / 掉落物或展示框 / 方块三种状态均可），
     * 成功时将被收容玩家传送到释放者身边（release 为 null 时原地释放）。返回是否执行了释放。
     */
    public static boolean releasePlayer(MinecraftServer server, ServerPlayer target,
                                        @Nullable ServerPlayer releaser) {
        ContainmentTransit transit = ContainmentTransit.get(server);
        ContainmentTransit.Entry entry = transit.get(target.getUUID());
        if (entry != null) {
            HeldCapture held = findCaptureItem(server, target.getUUID());
            releaseTransit(server, transit, target.getUUID(), held, entry);
            teleportToReleaser(target, releaser);
            return true;
        }
        ContainmentIndex.Binding binding = ContainmentIndex.get(server).get(target.getUUID());
        if (binding != null) {
            ServerLevel containerLevel = server.getLevel(binding.dimension());
            boolean released = containerLevel != null && releaseFromBlock(containerLevel, binding.pos());
            if (!released) {
                // 容器方块已丢失：直接解除索引并解锁
                ContainmentIndex.get(server).unbind(target.getUUID());
                unlock(target, null, null);
                restoreGameMode(target, binding.gameMode());
                ContainmentNetwork.sendContained(target, false);
            }
            teleportToReleaser(target, releaser);
            return true;
        }
        return false;
    }

    private static void teleportToReleaser(ServerPlayer target, @Nullable ServerPlayer releaser) {
        if (releaser != null && target.isAlive() && target.level() == releaser.level()
                && target.position().distanceToSqr(releaser.position()) > 4.0D) {
            target.teleportTo(releaser.serverLevel(), releaser.getX(), releaser.getY(), releaser.getZ(),
                    target.getYRot(), target.getXRot());
        }
    }

    // ------------------------------------------------------------------
    // 装入物品：右键已兽化玩家
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        Player actor = event.getEntity();
        if (isContained(actor) || isInTransit(actor)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        tryCaptureWithItem(event, actor, event.getTarget(), event.getItemStack());
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player actor = event.getEntity();
        if (isContained(actor) || isInTransit(actor)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        tryCaptureWithItem(event, actor, event.getTarget(), event.getItemStack());
    }

    /** 手持堆叠的空容器装入目标时只消耗一个：从手上减少一个，返回装填用的单份容器（调用方写好收容 tag 后再入包）。 */
    private static ItemStack takeSingleContainer(ServerPlayer actor, ItemStack stack) {
        if (stack.getCount() <= 1) {
            return stack;
        }
        stack.shrink(1);
        actor.inventoryMenu.broadcastChanges();
        return stack.copyWithCount(1);
    }

    /** 将写好收容 tag 的装填容器放入背包（背包满则掉落脚下）。带 tag 的栈不会与手上剩余空容器合并。 */
    private static void giveFilledContainer(ServerPlayer actor, ItemStack captured) {
        if (!actor.getInventory().add(captured)) {
            actor.drop(captured, false);
        }
        actor.inventoryMenu.broadcastChanges();
    }

    /** 手持抑制容器物品右键已兽化玩家 / 胶兽生物：装入物品（玩家与生物均为 5 秒未摆放自动释放）。 */
    private static void tryCaptureWithItem(PlayerInteractEvent event, Player actor, Entity targetEntity, ItemStack stack) {
        if (!(actor instanceof ServerPlayer serverActor)) {
            return;
        }
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof ContainmentContainerBlock)) {
            return;
        }
        boolean playerTarget = targetEntity instanceof ServerPlayer;
        boolean mobTarget = targetEntity instanceof ChangedEntity;
        if ((!playerTarget && !mobTarget) || targetEntity == serverActor) {
            return;
        }
        CompoundTag existing = stack.getTag();
        if (existing != null && (existing.hasUUID(TAG_CONTAINED_PLAYER) || existing.hasUUID(TAG_CAPTURE_ID))) {
            // 潜行右键实体：放出容器内容；否则静默拒绝（无提示）
            if (serverActor.isShiftKeyDown()) {
                trySneakRelease(event, serverActor, stack);
                if (event.isCanceled()) {
                    return;
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        MinecraftServer server = serverActor.getServer();
        if (server == null) {
            return;
        }
        if (targetEntity instanceof ServerPlayer target) {
            if (!ProcessTransfur.isPlayerTransfurred(target)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                return;
            }
            if (target.isSpectator() || !target.isAlive() || isContained(target) || isInTransit(target)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                return;
            }
            TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(target);
            TransfurVariant<?> variant = instance == null ? null : instance.getParent();
            if (variant == null) {
                return;
            }
            GameType originalMode = target.gameMode.getGameModeForPlayer();
            // 堆叠的空容器只消耗一个：装填后的容器单独一份，剩余空容器留在手上
            ItemStack capturedStack = takeSingleContainer(serverActor, stack);
            CompoundTag tag = capturedStack.getOrCreateTag();
            tag.putUUID(TAG_CONTAINED_PLAYER, target.getUUID());
            tag.putString(TAG_VARIANT, variant.getFormId().toString());
            tag.putInt(TAG_CONTAINED_GAMEMODE, originalMode.getId());
            tag.putString(TAG_CONTAINED_NAME, target.getScoreboardName());
            // 先写 tag 再入包，避免与剩余空容器合并导致收容记录丢失
            giveFilledContainer(serverActor, capturedStack);

            target.setGameMode(GameType.SPECTATOR);
            if (target.isPassenger()) {
                target.stopRiding();
            }
            if (target.isSleeping()) {
                target.stopSleeping();
            }
            // 玩家与生物一致：5 秒内未摆放为方块则自动释放
            ContainmentTransit.get(server).start(target.getUUID(), originalMode.getId(),
                    server.overworld().getGameTime() + ContainmentTransit.CAPTURE_TICKS);
            ContainmentNetwork.sendContained(target, true);
            // 唯一保留的装入提示；预置持有状态避免首 tick notifyState 重复提示「被拾取」
            target.displayClientMessage(Component.translatable(
                    "message.changed_mythos.containment.captured"), true);
            LAST_HELD.put(target.getUUID(), true);
            serverActor.level().playSound(null, target.blockPosition(), SoundEvents.BOTTLE_FILL,
                    SoundSource.PLAYERS, 1.0F, 0.8F);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        // 其他胶兽生物（ChangedEntity）
        ChangedEntity changed = (ChangedEntity) targetEntity;
        if (!changed.isAlive()) {
            return;
        }
        TransfurVariant<?> variant = changed.getSelfVariant();
        if (variant == null) {
            return;
        }
        Component mobName = changed.getDisplayName();
        BlockPos capturePos = changed.blockPosition();
        UUID captureId = UUID.randomUUID();
        String formId = variant.getFormId().toString();
        // 堆叠的空容器只消耗一个：装填后的容器单独一份，剩余空容器留在手上
        ItemStack capturedStack = takeSingleContainer(serverActor, stack);
        CompoundTag tag = capturedStack.getOrCreateTag();
        tag.putUUID(TAG_CAPTURE_ID, captureId);
        tag.putString(TAG_VARIANT, formId);
        tag.putString(TAG_CONTAINED_NAME, mobName.getString());
        // 先写 tag 再入包，避免与剩余空容器合并导致收容记录丢失
        giveFilledContainer(serverActor, capturedStack);
        changed.discard();
        ContainmentTransit.get(server).startMob(captureId, formId, serverActor.level().dimension(), capturePos,
                server.overworld().getGameTime() + ContainmentTransit.CAPTURE_TICKS);
        serverActor.level().playSound(null, capturePos, SoundEvents.BOTTLE_FILL,
                SoundSource.PLAYERS, 1.0F, 0.8F);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }

    // ------------------------------------------------------------------
    // 物品收容状态维护：持有者携带 / 掉落物与展示框锚定 / 物品丢失释放
    // ------------------------------------------------------------------

    private record HeldCapture(ServerPlayer holder, ItemStack stack) {
    }

    /** 世界中掉落物 / 展示框形式的收容容器（记录维度与物品位置） */
    private record WorldCapture(ServerLevel level, Vec3 pos) {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        ContainmentTransit transit = ContainmentTransit.get(server);
        if (transit.entries().isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        for (UUID key : new ArrayList<>(transit.entries().keySet())) {
            ContainmentTransit.Entry entry = transit.get(key);
            if (entry == null) {
                continue;
            }
            if (entry.isMob()) {
                // 胶兽生物保留原 5 秒转运释放逻辑
                HeldCapture heldMob = findCaptureItem(server, key);
                if (heldMob == null || now >= entry.expireGameTime()) {
                    releaseTransit(server, transit, key, heldMob, entry);
                }
                continue;
            }
            ServerPlayer captured = server.getPlayerList().getPlayer(key);
            if (captured == null || !captured.isAlive()) {
                continue;
            }
            HeldCapture held = findCaptureItem(server, key);
            WorldCapture world = held == null ? findCaptureItemInWorld(server, key) : null;
            if (now >= entry.expireGameTime()) {
                // 玩家与生物一致的 5 秒转运时限：到期自动释放（掉落物 / 展示框形式先传回物品所在位置）
                if (world != null) {
                    captured.teleportTo(world.level(), world.pos().x, world.pos().y, world.pos().z,
                            captured.getYRot(), captured.getXRot());
                }
                releaseTransit(server, transit, key, held, entry);
                continue;
            }
            if (held != null) {
                enforceHeld(captured, held);
                continue;
            }
            if (world != null) {
                enforcePinned(captured, world);
            } else {
                // 已被摆放成方块（摆放逻辑会移除记录）；否则为物品丢失 → 自动释放
                releaseTransit(server, transit, key, null, entry);
            }
        }
    }

    /** 物品栏中被持有：保持旁观者模式，视角绑定在持有者位置（眼部高度）。 */
    private static void enforceHeld(ServerPlayer captured, HeldCapture held) {
        if (captured.isUsingItem()) {
            captured.stopUsingItem();
        }
        if (captured.containerMenu != captured.inventoryMenu) {
            captured.closeContainer();
        }
        if (captured.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            captured.setGameMode(GameType.SPECTATOR);
        }
        captured.setNoGravity(true);
        captured.noPhysics = true;
        ServerLevel holderLevel = held.holder().serverLevel();
        // 目标位置 = 持有者眼部高度 - 被收容玩家自身视角高度，使视角与持有者重合
        Vec3 target = held.holder().getEyePosition()
                .subtract(0.0D, CONTAINED_EYE_HEIGHT, 0.0D);
        if (captured.level() != holderLevel || captured.position().distanceToSqr(target) > 1.0E-4D) {
            captured.teleportTo(holderLevel, target.x, target.y, target.z, captured.getYRot(), captured.getXRot());
        }
        captured.setDeltaMovement(Vec3.ZERO);
        captured.fallDistance = 0.0F;
        notifyState(captured, true);
    }

    /**
     * 掉落物 / 展示框：保持旁观者模式（与手持状态一致），位置锚定在物品所在位置。
     */
    private static void enforcePinned(ServerPlayer captured, WorldCapture world) {
        if (captured.isUsingItem()) {
            captured.stopUsingItem();
        }
        if (captured.containerMenu != captured.inventoryMenu) {
            captured.closeContainer();
        }
        if (captured.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            captured.setGameMode(GameType.SPECTATOR);
        }
        captured.setNoGravity(true);
        captured.noPhysics = true;
        Vec3 target = world.pos();
        if (captured.level() != world.level() || captured.position().distanceToSqr(target) > 1.0E-4D) {
            captured.teleportTo(world.level(), target.x, target.y, target.z, captured.getYRot(), captured.getXRot());
        }
        captured.setDeltaMovement(Vec3.ZERO);
        captured.fallDistance = 0.0F;
        notifyState(captured, false);
    }

    /** 状态切换时同步客户端输入锁并发送提示（含重登后的重新同步）。 */
    private static void notifyState(ServerPlayer captured, boolean held) {
        Boolean last = LAST_HELD.put(captured.getUUID(), held);
        if (last == null || last != held) {
            ContainmentNetwork.sendContained(captured, true);
            captured.displayClientMessage(Component.translatable(held
                    ? "message.changed_mythos.containment.picked_up"
                    : "message.changed_mythos.containment.dropped"), true);
        }
    }

    /** 在所有维度的掉落物物品实体与展示框中查找装有指定玩家 / 生物的收容容器。 */
    @Nullable
    private static WorldCapture findCaptureItemInWorld(MinecraftServer server, UUID key) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getEntities().getAll()) {
                if (entity instanceof ItemEntity item && matchesCapture(item.getItem(), key)) {
                    return new WorldCapture(level, item.position());
                }
                if (entity instanceof net.minecraft.world.entity.decoration.ItemFrame frame
                        && matchesCapture(frame.getItem(), key)) {
                    return new WorldCapture(level, frame.position());
                }
            }
        }
        return null;
    }

    @Nullable
    private static HeldCapture findCaptureItem(MinecraftServer server, UUID playerId) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            for (ItemStack stack : player.getInventory().items) {
                if (matchesCapture(stack, playerId)) {
                    return new HeldCapture(player, stack);
                }
            }
            for (ItemStack stack : player.getInventory().offhand) {
                if (matchesCapture(stack, playerId)) {
                    return new HeldCapture(player, stack);
                }
            }
        }
        return null;
    }

    private static boolean matchesCapture(ItemStack stack, UUID key) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return false;
        }
        return (tag.hasUUID(TAG_CONTAINED_PLAYER) && key.equals(tag.getUUID(TAG_CONTAINED_PLAYER)))
                || (tag.hasUUID(TAG_CAPTURE_ID) && key.equals(tag.getUUID(TAG_CAPTURE_ID)));
    }

    private static void releaseTransit(MinecraftServer server, ContainmentTransit transit, UUID key,
                                       @Nullable HeldCapture held, ContainmentTransit.Entry entry) {
        transit.remove(key);
        LAST_HELD.remove(key);
        if (held != null) {
            clearCaptureTag(held.stack());
            held.holder().inventoryMenu.broadcastChanges();
        }
        if (entry.isMob()) {
            releaseMob(server, entry, held);
            return;
        }
        ServerPlayer captured = server.getPlayerList().getPlayer(key);
        if (captured != null) {
            // 解除锚定 / 锁定状态（隐身、无碰撞、无敌等），恢复原游戏模式
            unlock(captured, null, null);
            captured.setGameMode(GameType.byId(entry.originalGameMode()));
            ContainmentNetwork.sendContained(captured, false);
            captured.displayClientMessage(Component.translatable(
                    "message.changed_mythos.containment.released"), true);
        } else {
            ContainmentIndex.get(server).setPendingGameMode(key, entry.originalGameMode());
        }
    }

    /** 释放被装入抑制容器物品的胶兽生物：优先在持有者身边重新生成，否则回到捕捉位置。 */
    private static void releaseMob(MinecraftServer server, ContainmentTransit.Entry entry, @Nullable HeldCapture held) {
        ServerLevel level;
        Vec3 pos;
        if (held != null) {
            level = held.holder().serverLevel();
            pos = held.holder().position();
        } else {
            ResourceLocation dimId = ResourceLocation.tryParse(entry.dimension());
            ServerLevel stored = dimId == null ? null
                    : server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
            if (stored == null) {
                return;
            }
            level = stored;
            pos = Vec3.atCenterOf(BlockPos.of(entry.pos()));
        }
        ResourceLocation formId = entry.mobVariant().isEmpty() ? null : ResourceLocation.tryParse(entry.mobVariant());
        TransfurVariant<?> variant = formId == null ? null : ChangedRegistry.TRANSFUR_VARIANT.get().getValue(formId);
        if (variant == null) {
            return;
        }
        Entity entity = variant.getEntityType().create(level);
        if (entity == null) {
            return;
        }
        entity.moveTo(pos.x, pos.y, pos.z, level.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(entity);
    }

    // ------------------------------------------------------------------
    // 方块收容的 tick 维护
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        // 防自拾取兜底：背包里出现装着自己的容器 → 立即变回掉落物
        sweepSelfContainer(player);
        ContainmentIndex index = ContainmentIndex.get(server);
        ContainmentIndex.Binding binding = index.get(player.getUUID());
        if (binding == null) {
            return;
        }
        ServerLevel containerLevel = server.getLevel(binding.dimension());
        ContainmentContainerBlockEntity be = containerLevel == null ? null : getContainer(containerLevel, binding.pos());
        boolean beMatches = be != null
                && player.getUUID().equals(((ContainmentContainerAccess) be).getContainedPlayer());
        if (!beMatches && player.isAlive()
                && containerLevel != null && isCarriedByFallingContainer(containerLevel, binding.pos(), player.getUUID())) {
            // 容器正在以坠落方块形式下落：保持收容锁定，落地后由 onLand 更新索引或释放
            lockInside(player, containerLevel, binding.pos());
            return;
        }
        boolean valid = player.isAlive()
                && ProcessTransfur.isPlayerTransfurred(player) && beMatches;
        if (!valid) {
            int gameMode = binding.gameMode();
            if (beMatches) {
                ContainmentContainerAccess access = (ContainmentContainerAccess) be;
                gameMode = access.getContainedGameMode();
                be.setTransfurVariant(null);
                access.setContainedPlayer(null);
                access.setContainedGameMode(-1);
                be.setChanged();
                BlockState state = containerLevel.getBlockState(binding.pos());
                containerLevel.sendBlockUpdated(binding.pos(), state, state, 3);
                containerLevel.updateNeighborsAt(binding.pos(), state.getBlock());
            }
            index.unbind(player.getUUID());
            unlock(player, null, null);
            restoreGameMode(player, gameMode);
            ContainmentNetwork.sendContained(player, false);
            player.displayClientMessage(Component.translatable(
                    "message.changed_mythos.containment.released"), true);
            return;
        }
        lockInside(player, containerLevel, binding.pos());
    }

    /** 判断容器是否正以下落中的坠落方块形式携带该玩家（抑制容器底部悬空时会整体下落）。 */
    private static boolean isCarriedByFallingContainer(ServerLevel level, BlockPos pos, UUID playerId) {
        AABB area = new AABB(pos).inflate(4.0D, 32.0D, 4.0D);
        for (FallingBlockEntity falling : level.getEntitiesOfClass(FallingBlockEntity.class, area)) {
            CompoundTag blockData = falling.blockData;
            if (blockData != null && blockData.hasUUID(TAG_CONTAINED_PLAYER)
                    && playerId.equals(blockData.getUUID(TAG_CONTAINED_PLAYER))) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // 被收容 / 被装入玩家的交互限制
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player actor = event.getEntity();
        if (isAnyContained(actor)) {
            event.setUseBlock(Event.Result.DENY);
            event.setUseItem(Event.Result.DENY);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        trySneakRelease(event, actor, event.getItemStack());
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player actor = event.getEntity();
        if (isAnyContained(actor)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        trySneakRelease(event, actor, event.getItemStack());
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!isAnyContained(event.getEntity())) {
            return;
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (isAnyContained(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        if (isAnyContained(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && isAnyContained(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (!isAnyContained(event.getPlayer())) {
            return;
        }
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        event.setCanceled(true);
        if (!event.getPlayer().level().isClientSide) {
            event.getPlayer().getInventory().add(stack);
        }
    }

    // ------------------------------------------------------------------
    // 防自拾取：被收容玩家不能捡起装着自己的容器
    // ------------------------------------------------------------------

    /** 被收容玩家拾取装着自己的抑制容器：取消拾取，物品保持掉落物状态。 */
    @SubscribeEvent
    public static void onItemPickup(net.minecraftforge.event.entity.player.EntityItemPickupEvent event) {
        ItemEntity item = event.getItem();
        CompoundTag tag = item.getItem().getTag();
        if (tag != null && tag.hasUUID(TAG_CONTAINED_PLAYER)
                && tag.getUUID(TAG_CONTAINED_PLAYER).equals(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    /** 兜底：背包中一旦出现装着自己的抑制容器，立即变回掉落物（防止通过其他途径进入背包）。 */
    private static void sweepSelfContainer(ServerPlayer player) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            CompoundTag tag = stack.getTag();
            if (tag != null && tag.hasUUID(TAG_CONTAINED_PLAYER)
                    && tag.getUUID(TAG_CONTAINED_PLAYER).equals(player.getUUID())) {
                inv.removeItemNoUpdate(i);
                ItemEntity drop = new ItemEntity(player.serverLevel(),
                        player.getX(), player.getY(), player.getZ(), stack);
                drop.setPickUpDelay(40);
                player.serverLevel().addFreshEntity(drop);
            }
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
        ContainmentTransit transit = ContainmentTransit.get(server);
        ContainmentTransit.Entry transitEntry = transit.get(player.getUUID());
        if (transitEntry != null) {
            HeldCapture held = findCaptureItem(server, player.getUUID());
            releaseTransit(server, transit, player.getUUID(), held, transitEntry);
        }
        ContainmentIndex index = ContainmentIndex.get(server);
        ContainmentIndex.Binding binding = index.get(player.getUUID());
        if (binding == null) {
            return;
        }
        int gameMode = binding.gameMode();
        ServerLevel containerLevel = server.getLevel(binding.dimension());
        if (containerLevel != null) {
            ContainmentContainerBlockEntity be = getContainer(containerLevel, binding.pos());
            if (be != null && player.getUUID().equals(((ContainmentContainerAccess) be).getContainedPlayer())) {
                ContainmentContainerAccess access = (ContainmentContainerAccess) be;
                gameMode = access.getContainedGameMode();
                be.setTransfurVariant(null);
                access.setContainedPlayer(null);
                access.setContainedGameMode(-1);
                be.setChanged();
                BlockState state = containerLevel.getBlockState(binding.pos());
                containerLevel.sendBlockUpdated(binding.pos(), state, state, 3);
                containerLevel.updateNeighborsAt(binding.pos(), state.getBlock());
            }
        }
        index.unbind(player.getUUID());
        unlock(player, null, null);
        restoreGameMode(player, gameMode);
        ContainmentNetwork.sendContained(player, false);
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        syncContained(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        syncContained(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        syncContained(event.getEntity());
    }

    private static void syncContained(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        MinecraftServer server = serverPlayer.getServer();
        if (server == null) {
            return;
        }
        ContainmentIndex index = ContainmentIndex.get(server);
        int pending = index.takePendingGameMode(serverPlayer.getUUID());
        if (pending >= 0) {
            serverPlayer.setGameMode(GameType.byId(pending));
        }
        ContainmentNetwork.sendContained(serverPlayer, index.isContained(serverPlayer.getUUID()));
    }
}
