package mcr.changed_mythos.compat.jei;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 照妖镜 JEI 展示用配方：4 个祭物（无序）+ 妖兽残魂类燃料 → 对应形态信物。
 */
public record YaogaoMirrorRecipe(String formId, List<ItemStack> sacrifices, List<ItemStack> fuels, ItemStack output) {
}
