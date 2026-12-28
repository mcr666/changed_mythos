package mcr.changed_mythos.item;

import mcr.changed_mythos.handler.PadsHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 魔法肉球（自 ssc-extras magic_beans 移植的可食用变身道具）：
 * 吃下后在掌心与脚底切换有无柔软肉垫（永久状态，存于玩家 ForgeData），
 * 效果对齐 ssc PawPads——摔落伤害 -50%、击退抗性 +25%，客户端渲染掌/趾肉垫。
 */
public final class MagicBeansItem extends Item {

    public MagicBeansItem(Properties properties) {
        super(properties.food(new FoodProperties.Builder()
                .nutrition(0).saturationMod(0.0F).alwaysEat().build()));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            if (PadsHandler.hasPads(player)) {
                PadsHandler.removePads(player);
            } else {
                PadsHandler.growPads(player);
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 24;
    }
}
