package mcr.changed_mythos.client.screen;

import mcr.changed_mythos.menu.WearerInventoryMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 佩戴者背包只读查看界面：上方为佩戴者背包（锁定），下方为查看者背包（generic_54 三行箱背景）。
 */
public class CollaredPlayerInventoryScreen extends AbstractContainerScreen<WearerInventoryMenu> {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.tryBuild("minecraft", "textures/gui/container/generic_54.png");

    public CollaredPlayerInventoryScreen(WearerInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 168;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 74;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        // 上半：佩戴者背包区（3 行箱体）；下半：查看者背包区
        graphics.blit(BACKGROUND, x, y, 0, 0, this.imageWidth, 3 * 18 + 17, 256, 256);
        graphics.blit(BACKGROUND, x, y + 3 * 18 + 17, 0, 126, this.imageWidth, 96, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX,
                this.inventoryLabelY, 0x404040, false);
    }
}
