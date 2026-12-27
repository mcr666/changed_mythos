package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.client.models.murmol.LatexChenhuang;
import mcr.changed_mythos.client.models.pup.ModelInksuger;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 模型层（LayerDefinition）注册。移植 MurmolMod 模型时：
 * 1. 把 MurmolMod 的 XxxModel.createBodyLayer() 几何代码搬进来，
 *    基类改为 Changed 的 AdvancedHumanoidModel，骨骼名对齐（Head/Torso/RightArm/LeftArm/RightLeg/LeftLeg）；
 * 2. 尾巴骨骼挂到 Torso 子节点下（参考 ModelLatexDawnWolf 的 Tail 结构）；
 * 3. 模型类中定义 LAYER_LOCATION = ChangedMythic.ChangedMythicModelResourceLocation("xxx")；
 * 4. 在这里 event.registerLayerDefinition(XxxModel.LAYER_LOCATION, XxxModel::createBodyLayer)。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ChangedMythicModels {
    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModelInksuger.LAYER_LOCATION, ModelInksuger::createBodyLayer);
        event.registerLayerDefinition(LatexChenhuang.LAYER_LOCATION, LatexChenhuang::createBodyLayer);
    }
}
