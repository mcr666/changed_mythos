package mcr.changed_mythos.item;

import net.ltxprogrammer.changed.entity.TransfurCause;
import net.ltxprogrammer.changed.entity.TransfurContext;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/**
 * 形态胶液注射器：右键开始变身为绑定的形态。
 * 对应 MurmolMod 的形态之魂/唤灵台变身途径；贴图暂用墨糖贴图占位。
 */
public class FormLatexSyringe extends Item {
    private final Supplier<? extends TransfurVariant<?>> variant;

    public FormLatexSyringe(Supplier<? extends TransfurVariant<?>> variant) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        this.variant = variant;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            TransfurVariant<?> target = variant.get();
            if (target != null) {
                ProcessTransfur.progressTransfur(player, 5.0F, target,
                        TransfurContext.hazard(TransfurCause.GRAB_REPLICATE));
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
