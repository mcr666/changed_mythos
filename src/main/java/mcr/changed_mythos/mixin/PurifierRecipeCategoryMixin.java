package mcr.changed_mythos.mixin;

import mezz.jei.api.gui.drawable.IDrawable;
import net.ltxprogrammer.changed.extension.jei.PurifierRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 同 InfuserRecipeCategoryMixin：Changed v0.16.0 的净化机 JEI 分类也缺少 getBackground()，
 * 查看 changed:purifying 配方会同样崩溃，这里一并补齐。
 */
@Mixin(PurifierRecipeCategory.class)
public abstract class PurifierRecipeCategoryMixin {
    @Unique
    private static final IDrawable changed_mythos$EMPTY_BACKGROUND = new IDrawable() {
        @Override
        public int getWidth() {
            return PurifierRecipeCategory.WIDTH;
        }

        @Override
        public int getHeight() {
            return PurifierRecipeCategory.HEIGHT;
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
