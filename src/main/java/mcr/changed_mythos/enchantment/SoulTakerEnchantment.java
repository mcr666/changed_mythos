package mcr.changed_mythos.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 夺灵者（自 MurmolMod「搜魂者」思路移植）：
 * 使用带此附魔的武器击杀敌对生物时，按附魔等级概率掉落「迷失的残魂」
 * （5 级分别对应 5%/10%/15%/20%/25%）。掉落逻辑见 SoulTakerDropHandler。
 * 适用装备：武器（剑/斧），主手槽位。
 */
public class SoulTakerEnchantment extends Enchantment {
    public SoulTakerEnchantment(Enchantment.Rarity rarity, EnchantmentCategory category, EquipmentSlot[] slots) {
        super(rarity, category, slots);
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public int getMinCost(int level) {
        return 5 + (level - 1) * 10;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 20;
    }
}
