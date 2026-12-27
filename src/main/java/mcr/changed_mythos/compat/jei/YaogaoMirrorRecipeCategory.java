package mcr.changed_mythos.compat.jei;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.init.ChangedMythicItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 照妖镜合成配方的 JEI 分类：布局复刻界面（四角祭物 + 中心妖兽残魂 → 右侧信物）。
 */
public class YaogaoMirrorRecipeCategory implements IRecipeCategory<YaogaoMirrorRecipe> {
    public static final RecipeType<YaogaoMirrorRecipe> RECIPE_TYPE =
            RecipeType.create(ChangedMythic.MODID, "yaogao_mirror", YaogaoMirrorRecipe.class);

    private static final int WIDTH = 116;
    private static final int HEIGHT = 72;
    /** 四角祭物槽位（左上、右上、左下、右下）与中心燃料槽位、输出槽位坐标。 */
    private static final int[][] CORNER_POS = {{12, 8}, {48, 8}, {12, 44}, {48, 44}};
    private static final int[] CENTER_POS = {30, 26};
    private static final int[] OUTPUT_POS = {90, 26};

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slotDrawable;

    public YaogaoMirrorRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(ChangedMythicItems.YAOGAO_MIRROR.get()));
        this.slotDrawable = guiHelper.getSlotDrawable();
    }

    @Override
    public RecipeType<YaogaoMirrorRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.changed_mythos.yaogao_mirror");
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, YaogaoMirrorRecipe recipe, IFocusGroup focuses) {
        builder.setShapeless();
        List<ItemStack> sacrifices = recipe.sacrifices();
        for (int i = 0; i < CORNER_POS.length && i < sacrifices.size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, CORNER_POS[i][0], CORNER_POS[i][1])
                    .setBackground(slotDrawable, -1, -1)
                    .addItemStack(sacrifices.get(i));
        }
        builder.addSlot(RecipeIngredientRole.INPUT, CENTER_POS[0], CENTER_POS[1])
                .setBackground(slotDrawable, -1, -1)
                .addItemStacks(recipe.fuels());
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_POS[0], OUTPUT_POS[1])
                .setBackground(slotDrawable, -1, -1)
                .addItemStack(recipe.output());
    }

    @Override
    public void draw(YaogaoMirrorRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        // 中心槽 → 输出槽 的箭头
        int color = 0xFF8B8B8B;
        guiGraphics.fill(70, 33, 82, 35, color);
        guiGraphics.fill(82, 30, 84, 38, color);
        guiGraphics.fill(84, 32, 86, 36, color);
        guiGraphics.fill(86, 33, 88, 35, color);
    }

    @Override
    public ResourceLocation getRegistryName(YaogaoMirrorRecipe recipe) {
        return ChangedMythic.CMRL("yaogao_mirror/" + recipe.formId());
    }
}
