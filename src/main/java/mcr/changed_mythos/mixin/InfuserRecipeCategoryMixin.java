package mcr.changed_mythos.mixin;

import mezz.jei.api.gui.drawable.IDrawable;
import net.ltxprogrammer.changed.extension.jei.InfuserRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Changed v0.16.0 的 JEI 胶液灌注机分类（InfuserRecipeCategory）未实现 JEI 15.2 要求的
 * getBackground()，在 JEI 中查看任意 changed:infuser 配方会抛 AbstractMethodError 崩溃。
 * 这里向目标类补一个空背景实现（尺寸沿用分类的 WIDTH/HEIGHT）。
 */
@Mixin(InfuserRecipeCategory.class)
public abstract class InfuserRecipeCategoryMixin {
    @Unique
    private static final IDrawable changed_mythos$EMPTY_BACKGROUND = new IDrawable() {
        @Override
        public int getWidth() {
            return InfuserRecipeCategory.WIDTH;
        }

        @Override
        public int getHeight() {
            return InfuserRecipeCategory.HEIGHT;
        }

        @Override
        public void draw(GuiGraphics guiGraphics, int xOffset, int yOffset) {
        }
    };

    @Unique
    public IDrawable getBackground() {
        return changed_mythos$EMPTY_BACKGROUND;
    }
}
