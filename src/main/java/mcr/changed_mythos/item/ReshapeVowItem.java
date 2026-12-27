package mcr.changed_mythos.item;

import mcr.changed_mythos.handler.VowBindings;
import mcr.changed_mythos.handler.VowRestraintHandler;
import mcr.changed_mythos.network.VowNetwork;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 契约之证（复用 MurmolMod reshape_vow 贴图）：
 * <ul>
 *   <li>手持右键栏杆（栅栏 / 栅栏门 / 铁栏杆）→ 将该栏杆坐标与维度写入物品 NBT，
 *       物品获得附魔闪光与「已选中x,y,z（坐标）」提示；</li>
 *   <li>再右键已兽化的玩家（任意 Changed 形态）→ 将其拴在该栏杆上，
 *       行动限制与 ssc-extras 的 restrained 一致（见 {@link VowRestraintHandler}）；</li>
 *   <li>已兽化玩家自己手持并潜行右键空气 → 将自己拴在选中的栏杆上；</li>
 *   <li>对已拴在所选栏杆上的玩家再次右键 → 解除拴缚（被拴者自身受限制无法使用物品）。</li>
 * </ul>
 */
public class ReshapeVowItem extends Item {
    /** 选中栏杆的 BlockPos（asLong） */
    public static final String TAG_POS = "VowFencePos";
    /** 选中栏杆所在维度（ResourceLocation 字符串） */
    public static final String TAG_DIM = "VowFenceDim";
    /** 拴缚半径（格，以栏杆中心为圆心的水平距离） */
    public static final double RANGE = 4.0D;

    public ReshapeVowItem(Properties properties) {
        super(properties);
    }

    /** 是否为可被选中的「栏杆」方块：各类栅栏、栅栏门与原版铁栏杆。 */
    public static boolean isRailing(BlockState state) {
        Block block = state.getBlock();
        return block instanceof FenceBlock || block instanceof FenceGateBlock || block == Blocks.IRON_BARS;
    }

    public static boolean hasSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_POS) && tag.contains(TAG_DIM);
    }

    @Nullable
    public static BlockPos selectedPos(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_POS) ? BlockPos.of(tag.getLong(TAG_POS)) : null;
    }

    @Nullable
    public static ResourceKey<Level> selectedDimension(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_DIM)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(TAG_DIM));
        return id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
    }

    public static void clearSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(TAG_POS);
            tag.remove(TAG_DIM);
        }
    }

    /** 已选中栏杆时带附魔闪光。 */
    @Override
    public boolean isFoil(ItemStack stack) {
        return hasSelection(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        BlockPos pos = selectedPos(stack);
        if (pos != null && hasSelection(stack)) {
            tooltip.add(Component.translatable("tooltip.changed_mythos.reshape_vow.selected",
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !isRailing(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack stack = context.getItemInHand();
            CompoundTag tag = stack.getOrCreateTag();
            tag.putLong(TAG_POS, pos.asLong());
            tag.putString(TAG_DIM, level.dimension().location().toString());
            player.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.selected",
                    pos.getX(), pos.getY(), pos.getZ()), true);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 已兽化玩家自己手持时潜行右键空气：把自己拴在选中的栏杆上。 */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !hasSelection(stack)) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }
        return new InteractionResultHolder<>(toggleBind(serverPlayer, serverPlayer, stack), stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!hasSelection(stack) || !(target instanceof Player targetPlayer) || targetPlayer == player) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer binder) || !(targetPlayer instanceof ServerPlayer bound)) {
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        return toggleBind(binder, bound, stack);
    }

    /** 服务端执行：将目标拴到当前选中的栏杆；若已拴在同一栏杆则解除。 */
    private static InteractionResult toggleBind(ServerPlayer actor, ServerPlayer target, ItemStack stack) {
        net.minecraft.server.MinecraftServer server = actor.getServer();
        if (server == null) {
            return InteractionResult.CONSUME;
        }
        if (!ProcessTransfur.isPlayerTransfurred(target)) {
            actor.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.not_transfurred"), true);
            return InteractionResult.CONSUME;
        }
        if (target.isSpectator()) {
            return InteractionResult.CONSUME;
        }
        BlockPos pos = selectedPos(stack);
        ResourceKey<Level> dimension = selectedDimension(stack);
        ServerLevel fenceLevel = dimension == null ? null : server.getLevel(dimension);
        if (pos == null || fenceLevel == null || !isRailing(fenceLevel.getBlockState(pos))) {
            clearSelection(stack);
            actor.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.invalid_fence"), true);
            return InteractionResult.CONSUME;
        }
        VowBindings data = VowBindings.get(server);
        VowBindings.Binding existing = data.get(target.getUUID());
        boolean self = actor == target;
        if (existing != null && existing.dimension().equals(dimension) && existing.pos().equals(pos)) {
            // 对已拴在同一栏杆上的目标再次使用：解除拴缚
            data.unbind(target.getUUID());
            VowNetwork.sendBound(target, false);
            VowNetwork.broadcastBindings(server);
            if (!self) {
                actor.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.untied"), true);
            }
            target.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.released"), true);
            target.level().playSound(null, target.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            return InteractionResult.CONSUME;
        }
        data.bind(target.getUUID(), dimension, pos);
        VowRestraintHandler.teleportBesideFence(target, fenceLevel, pos);
        VowNetwork.sendBound(target, true);
        VowNetwork.broadcastBindings(server);
        if (!self) {
            actor.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.tied",
                    pos.getX(), pos.getY(), pos.getZ()), true);
        }
        target.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.bound",
                pos.getX(), pos.getY(), pos.getZ()), true);
        target.level().playSound(null, target.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResult.CONSUME;
    }
}
