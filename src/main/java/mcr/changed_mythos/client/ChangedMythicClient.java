package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.renderer.model.armor.MurmolFormArmorModel;
import mcr.changed_mythos.client.screen.CollaredPlayerInventoryScreen;
import mcr.changed_mythos.client.screen.CollaredPlayerScreen;
import mcr.changed_mythos.client.screen.YaogaoMirrorScreen;
import mcr.changed_mythos.init.ChangedMythicItems;
import mcr.changed_mythos.init.ChangedMythicMenus;
import net.ltxprogrammer.changed.client.renderer.layers.AccessoryLayer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端注册：界面绑定 + 爪尖饰品渲染器注册（走 Changed 原生 AccessoryLayer 体系，
 * 未兽化玩家、Murmol 形态与 Changed 人形胶兽统一渲染）+ 肉垫渲染层挂载（default/slim 玩家皮肤）。
 * （形态胶液注射器使用 Changed 原版 changed:latex_syringe，其着色由 Changed 自带 ItemColor 处理）
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ChangedMythicClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ChangedMythicMenus.YAOGAO_MIRROR.get(), YaogaoMirrorScreen::new);
            MenuScreens.register(ChangedMythicMenus.COLLARED_PLAYER.get(), CollaredPlayerScreen::new);
            MenuScreens.register(ChangedMythicMenus.COLLARED_PLAYER_INVENTORY.get(), CollaredPlayerInventoryScreen::new);
            AccessoryLayer.registerRenderer(ChangedMythicItems.NETHERITE_CLAW_TIPS.get(), ClawTipsAccessoryRenderer::new);
        });
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        MurmolFormArmorModel.MODEL_SET.registerDefinitions(event::registerLayerDefinition);
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new PadsLayer(renderer));
            }
        }
    }
}
