package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.screen.YaogaoMirrorScreen;
import mcr.changed_mythos.init.ChangedMythicMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端注册：照妖镜界面绑定。
 * （形态胶液注射器使用 Changed 原版 changed:latex_syringe，其着色由 Changed 自带 ItemColor 处理）
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ChangedMythicClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ChangedMythicMenus.YAOGAO_MIRROR.get(), YaogaoMirrorScreen::new));
    }
}
