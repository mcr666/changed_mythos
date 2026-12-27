package mcr.changed_mythos.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * 妖兽的残魂 —— 自 MurmolMod（BeastSoulItem）复制。
 * 作为形态注射器配方的核心材料。
 */
public class BeastSoulItem extends Item {
    public BeastSoulItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    }
}
