package mcr.changed_mythos.item;

import mcr.changed_mythos.handler.VowRestraintHandler;
import mcr.changed_mythos.init.ChangedMythicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 契约之证（复用 MurmolMod reshape_vow 贴图）：
 * <ul>
 *   <li>潜行右键（空气或方块面）→ 在面前 / 贴面位置放置契约之证方块
 *       （{@link ChangedMythicBlocks#RESHAPE_VOW_BLOCK}，硬度和石头一致、任何工具都无法加速挖掘）；</li>
 *   <li>玩家或生物触碰契约之证方块即被拴在该方块中心（绳结为方块中心位置），
 *       行动限制与 ssc-extras 的 restrained 一致（见 {@link VowRestraintHandler}）；
 *       被拴玩家获得挖掘疲劳 I 且只能挖掘拴住自己的那个方块；
 *       创造模式被拴玩家仅受移动范围限制。</li>
 * </ul>
 */
public class ReshapeVowItem extends Item {
    /** 拴缚半径（格，以锚点方块中心为球心的球形距离，含 y 高度） */
    public static final double RANGE = 4.0D;

    public ReshapeVowItem(Properties properties) {
        super(properties);
    }

    /** 是否为可被选中的「栏杆」方块：各类栅栏、栅栏门与原版铁栏杆。 */
    public static boolean isRailing(BlockState state) {
        Block block = state.getBlock();
        return block instanceof FenceBlock || block instanceof FenceGateBlock || block == Blocks.IRON_BARS;
    }

    /** 是否为有效的拴缚锚点：栏杆或契约之证方块。 */
    public static boolean isAnchor(BlockState state) {
        return isRailing(state) || state.is(ChangedMythicBlocks.RESHAPE_VOW_BLOCK.get());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        // 右键栏杆 / 契约之证方块：选中为拴缚锚点（手持契约之证右键玩家即拴在该锚点中心）
        if (isAnchor(level.getBlockState(clickedPos))) {
            if (!level.isClientSide) {
                VowRestraintHandler.setSelected(player, clickedPos);
                player.displayClientMessage(Component.translatable(
                        "message.changed_mythos.reshape_vow.selected",
                        clickedPos.getX(), clickedPos.getY(), clickedPos.getZ()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // 潜行右键非锚点方块面：贴面放置契约之证方块
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        BlockPos placePos = clickedPos.relative(context.getClickedFace());
        return place(level, placePos);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos placePos = player.blockPosition().relative(player.getDirection());
        return new InteractionResultHolder<>(place(level, placePos), stack);
    }

    /** 服务端放置契约之证方块（位置不可替换时静默失败）。物品不消耗，无提示文本。 */
    private static InteractionResult place(Level level, BlockPos placePos) {
        if (!level.getBlockState(placePos).canBeReplaced()) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.setBlock(placePos, ChangedMythicBlocks.RESHAPE_VOW_BLOCK.get().defaultBlockState(), 3);
            level.playSound(null, placePos, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
