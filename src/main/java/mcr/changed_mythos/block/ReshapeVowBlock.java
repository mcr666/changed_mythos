package mcr.changed_mythos.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * 契约之证方块（无方块实体、无掉落表，由契约之证物品潜行右键放置）：
 * 有激活状态——被拴实体存在时（拴缚锚点指向该方块）为激活态，
 * 水平四面贴图由石台面切换为兽首浮雕（feral_altar），顶面 / 底面不变。
 * 激活状态的切换由 {@code VowRestraintHandler#refreshAnchor} 依据拴缚记录驱动。
 */
public class ReshapeVowBlock extends Block {
    public static final BooleanProperty ACTIVATED = BooleanProperty.create("activated");

    public ReshapeVowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVATED, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVATED);
    }
}
