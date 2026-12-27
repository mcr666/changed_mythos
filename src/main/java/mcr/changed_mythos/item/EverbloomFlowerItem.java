package mcr.changed_mythos.item;

import mcr.changed_mythos.init.ChangedMythicEnchantments;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * 永茂之花：攻击伤害 4（玩家基础 1 + 武器 3）、耐久 256 的花之武器；
 * 由任意树叶 + 任意八朵花合成，自带夺灵者 III 附魔。
 */
public class EverbloomFlowerItem extends SwordItem {
    /** 自带附魔等级：夺灵者 III */
    public static final int BUILT_IN_ENCHANT_LEVEL = 3;

    /** 花之材质：耐久 256，攻击伤害加成 0（玩家基础 1 + 武器 3 = 4）。 */
    public static final Tier EVERBLOOM_TIER = new Tier() {
        @Override
        public int getUses() {
            return 256;
        }

        @Override
        public float getSpeed() {
            return 2.0F;
        }

        @Override
        public float getAttackDamageBonus() {
            return 0.0F;
        }

        @Override
        public int getLevel() {
            return 0;
        }

        @Override
        public int getEnchantmentValue() {
            return 15;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(ItemTags.LEAVES);
        }
    };

    public EverbloomFlowerItem(Properties properties) {
        super(EVERBLOOM_TIER, 3, -2.4F, properties);
    }

    /** 创造模式物品栏 / 默认实例自带夺灵者 III。 */
    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = new ItemStack(this);
        applyBuiltInEnchantment(stack);
        return stack;
    }

    /** 合成获得时自带夺灵者 III。 */
    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        applyBuiltInEnchantment(stack);
    }

    public static void applyBuiltInEnchantment(ItemStack stack) {
        Enchantment soulTaker = ChangedMythicEnchantments.SOUL_TAKER.get();
        if (EnchantmentHelper.getItemEnchantmentLevel(soulTaker, stack) < BUILT_IN_ENCHANT_LEVEL) {
            stack.enchant(soulTaker, BUILT_IN_ENCHANT_LEVEL);
        }
    }
}
