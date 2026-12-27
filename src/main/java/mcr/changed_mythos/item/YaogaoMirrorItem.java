package mcr.changed_mythos.item;

import mcr.changed_mythos.block.YaogaoMirrorBlock;
import mcr.changed_mythos.init.ChangedMythicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 照妖镜物品 —— 参照 MurmolMod 的 TruthMirrorItem：
 * 右键被点击面，将照妖镜方块贴在点击面上放置（FACING = 被点击面法线，类似物品展示框，无需潜行）；
 * 要求被点击面结实、目标位置可替换。
 */
public class YaogaoMirrorItem extends Item {
    public YaogaoMirrorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos clickPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos placePos = clickPos.relative(face);
        if (!level.getBlockState(clickPos).isFaceSturdy(level, clickPos, face)) {
            return InteractionResult.FAIL;
        }
        if (!level.getBlockState(placePos).canBeReplaced()) {
            return InteractionResult.FAIL;
        }
        BlockState blockState = ChangedMythicBlocks.YAOGAO_MIRROR.get().defaultBlockState()
                .setValue(YaogaoMirrorBlock.FACING, face);
        level.setBlock(placePos, blockState, 3);
        level.playSound(player, placePos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
