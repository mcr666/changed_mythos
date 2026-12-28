package mcr.changed_mythos.mixin;

import mcr.changed_mythos.handler.ContainmentContainerAccess;
import mcr.changed_mythos.handler.ContainmentHandler;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.foxyas.changedaddon.block.entity.ContainmentContainerBlockEntity;
import net.ltxprogrammer.changed.item.LatexFlask;
import net.ltxprogrammer.changed.item.Syringe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 扩展 Changed Addon 的抑制容器方块交互：
 * <ul>
 *   <li>容器内关着玩家 + 空手右键：释放玩家并恢复其原游戏模式；持注射器 / 烧瓶右键：禁用抽取；</li>
 *   <li>容器被破坏 / 爆炸 / 坠落摔碎：优先释放玩家，不再按原逻辑刷出野生实体；</li>
 *   <li>空容器仍走 Addon 原版注射器 / 烧瓶存取形态逻辑；装入玩家改为使用抑制容器物品右键（见 {@link BlockItemPlaceMixin} 与 {@code ContainmentHandler}）。</li>
 * </ul>
 */
@Mixin(ContainmentContainerBlock.class)
public abstract class ContainmentContainerBlockMixin {

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void changedMythos$use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                   BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        ContainmentContainerBlockEntity be = ContainmentHandler.getContainer(level, pos);
        if (be == null) {
            return;
        }
        UUID contained = ((ContainmentContainerAccess) be).getContainedPlayer();
        if (contained == null) {
            // 空容器 / 仅存形态的容器：交给 Addon 原版处理
            return;
        }
        // 容器内关着玩家：客户端直接拦截预测，由服务端判定释放 / 提示
        if (level.isClientSide) {
            cir.setReturnValue(InteractionResult.sidedSuccess(true));
            return;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        boolean syringeLike = stack.getItem() instanceof Syringe || stack.getItem() instanceof LatexFlask;
        if (syringeLike) {
            player.displayClientMessage(Component.translatable("message.changed_mythos.containment.extract_blocked"), true);
            cir.setReturnValue(InteractionResult.FAIL);
            return;
        }
        if (stack.isEmpty() && !player.getUUID().equals(contained)) {
            ContainmentHandler.releaseFromBlock(serverLevel, pos);
            cir.setReturnValue(InteractionResult.CONSUME);
        } else {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /** Forge 补丁方法（非 MCP/SRG 映射方法，生产环境名不变），故 remap = false。 */
    @Inject(method = "onDestroyedByPlayer", at = @At("HEAD"), remap = false)
    private void changedMythos$onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                   boolean willHarvest, FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            ContainmentHandler.releaseFromBlock(serverLevel, pos);
        }
    }

    @Inject(method = "wasExploded", at = @At("HEAD"))
    private void changedMythos$wasExploded(Level level, BlockPos pos, Explosion explosion, CallbackInfo ci) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            ContainmentHandler.releaseFromBlock(serverLevel, pos);
        }
    }
}
