package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.enchantment.SoulTakerEnchantment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 附魔注册。移植新附魔时在这里登记。
 */
public class ChangedMythicEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ChangedMythic.MODID);

    /** 夺灵者：击杀敌对生物概率掉落迷失的残魂（5 级，5%→25%）。 */
    public static final RegistryObject<Enchantment> SOUL_TAKER =
            ENCHANTMENTS.register("soul_taker", () -> new SoulTakerEnchantment(
                    Enchantment.Rarity.UNCOMMON, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND}));
}
