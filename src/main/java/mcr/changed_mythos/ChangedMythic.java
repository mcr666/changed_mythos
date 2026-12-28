package mcr.changed_mythos;

import mcr.changed_mythos.init.ChangedMythicAbilities;
import mcr.changed_mythos.init.ChangedMythicBlocks;
import mcr.changed_mythos.init.ChangedMythicEnchantments;
import mcr.changed_mythos.init.ChangedMythicEntities;
import mcr.changed_mythos.init.ChangedMythicItems;
import mcr.changed_mythos.init.ChangedMythicMenus;
import mcr.changed_mythos.init.ChangedMythicTransfurVariants;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Changed: Mythos —— 将 MurmolMod 的神话形态移植到 Changed mod。
 *
 * 形态清单（来源 D:\Code\MurmolMod）：
 *  - 落瓣春花 luohong      （人形 + 尾巴）
 *  - 乘黄 chenhuang        （人形 + 尾巴 + 属性修饰）✅ 已移植
 *  - 苔叶兽 mossbeast     （人形 + 尾巴）
 *  - 狛犬 komainu         （石像状态特殊能力）
 *  - 文鳐 wenyao          （整体鱼形模型，最后攻坚）
 *  - 狰 ferocious          （人形 + 尾巴）
 *  - 黯忿 darkfury        （人形 + 尾巴）
 *  - 铁锈黄鼠狼 rustweasel（附加形态）
 */
@Mod("changed_mythos")
public class ChangedMythic {
    public static final Logger LOGGER = LogManager.getLogger(ChangedMythic.class);
    public static final String MODID = "changed_mythos";

    public ChangedMythic(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();

        ChangedMythicItems.ITEMS.register(bus);
        ChangedMythicItems.TABS.register(bus);
        ChangedMythicBlocks.REGISTRY.register(bus);
        ChangedMythicMenus.REGISTRY.register(bus);
        ChangedMythicEntities.REGISTRY.register(bus);
        ChangedMythicEntities.ITEMS.register(bus);
        ChangedMythicTransfurVariants.register(bus);
        ChangedMythicAbilities.register(bus);
        ChangedMythicEnchantments.ENCHANTMENTS.register(bus);

        // 契约之证 S2C 同步通道（拴缚状态）
        mcr.changed_mythos.network.VowNetwork.register();
        // 抑制容器 S2C 同步通道（收容状态）
        mcr.changed_mythos.network.ContainmentNetwork.register();
        // 骑乘接管通道（骑手输入 C2S + 预测输入 S2C）
        mcr.changed_mythos.network.RiderControlNetwork.register();
        // 魔法肉球 S2C 通道（肉垫生长标记）
        mcr.changed_mythos.network.PadsNetwork.register();

        // FirstPersonModel 联动（客户端，软依赖）：第一人称兽身后向偏移（自 MurmolMod 移植）
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            mcr.changed_mythos.compat.FPMCompat.register();
        }
    }

    /** 用本模组命名空间(MODID)创建 ResourceLocation。 */
    public static ResourceLocation CMRL(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    /** 创建形态实体的模型层定位（命名空间固定为 MODID，层标识为 "main"）。 */
    public static ModelLayerLocation ChangedMythicModelResourceLocation(String path) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MODID, path), "main");
    }
}
