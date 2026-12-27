package mcr.changed_mythos.compat.jei;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.init.ChangedMythicForms;
import mcr.changed_mythos.init.ChangedMythicItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 兼容：登记照妖镜合成配方（4 祭物 + 妖兽残魂 → 对应形态信物），
 * 使 JEI 中可按物品查看配方（R/U 键）并显示照妖镜作为催化剂。
 */
@JeiPlugin
public class ChangedMythicJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ChangedMythic.CMRL("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new YaogaoMirrorRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<ItemStack> fuels = List.of(
                new ItemStack(ChangedMythicItems.BEAST_SOUL.get()),
                new ItemStack(ChangedMythicItems.LOST_REMNANT_SOUL.get()));
        List<YaogaoMirrorRecipe> recipes = new ArrayList<>();
        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
            Item token = ChangedMythicItems.tokenFor(def.id());
            if (token == null) {
                continue;
            }
            List<ItemStack> sacrifices = def.sacrifices().stream().map(ItemStack::new).toList();
            recipes.add(new YaogaoMirrorRecipe(def.id(), sacrifices, fuels, new ItemStack(token)));
        }
        registration.addRecipes(YaogaoMirrorRecipeCategory.RECIPE_TYPE, recipes);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ChangedMythicItems.YAOGAO_MIRROR.get()),
                YaogaoMirrorRecipeCategory.RECIPE_TYPE);
    }
}
