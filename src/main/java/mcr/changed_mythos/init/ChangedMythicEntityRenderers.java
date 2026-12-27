package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.renderer.murmol.ChenhuangRenderer;
import mcr.changed_mythos.client.renderer.murmol.DarkFuryRenderer;
import mcr.changed_mythos.client.renderer.murmol.FerociousRenderer;
import mcr.changed_mythos.client.renderer.murmol.KomainuRenderer;
import mcr.changed_mythos.client.renderer.murmol.LuohongRenderer;
import mcr.changed_mythos.client.renderer.murmol.MossBeastRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 实体渲染器注册。移植新形态时在这里登记渲染器。
 *
 * 用法示例（狛犬，参考 Changed_Creatures 的 LatexDawnWolfRenderer）：
 * <pre>
 * event.registerEntityRenderer(ChangedMythicEntities.KOMAINU.get(), KomainuRenderer::new);
 * </pre>
 * 渲染器继承 Changed 的 AdvancedHumanoidRenderer&lt;T, M&gt;，叠层常用：
 * LatexParticlesLayer / TransfurCapeLayer / CustomEyesLayer / GasMaskLayer。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ChangedMythicEntityRenderers {
    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ChangedMythicEntities.CHEN_HUANG.get(), ChenhuangRenderer::new);
        event.registerEntityRenderer(ChangedMythicEntities.LUOHONG.get(), LuohongRenderer::new);
        event.registerEntityRenderer(ChangedMythicEntities.MOSS_BEAST.get(), MossBeastRenderer::new);
        event.registerEntityRenderer(ChangedMythicEntities.KOMAINU.get(), KomainuRenderer::new);
        event.registerEntityRenderer(ChangedMythicEntities.FEROCIOUS.get(), FerociousRenderer::new);
        event.registerEntityRenderer(ChangedMythicEntities.DARK_FURY.get(), DarkFuryRenderer::new);
    }
}
