package mcr.changed_mythos.client.screen;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.block.YaogaoMirrorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 照妖镜界面渲染：5 格仿发射器布局（四角祭物 + 中心妖兽残魂）+ 下方玩家背包/快捷栏。
 * 贴图为 176×166，必须按实际贴图尺寸做 UV 映射（默认 7 参 blit 按 256×256 采样会放大背景）。
 */
public class YaogaoMirrorScreen extends AbstractContainerScreen<YaogaoMirrorMenu> {
    private static final ResourceLocation TEXTURE = ChangedMythic.CMRL("textures/gui/yaogao_mirror.png");
    private static final int TEXTURE_WIDTH = 176;
    private static final int TEXTURE_HEIGHT = 166;

    public YaogaoMirrorScreen(YaogaoMirrorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = TEXTURE_WIDTH;
        this.imageHeight = TEXTURE_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        guiGraphics.blit(TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
