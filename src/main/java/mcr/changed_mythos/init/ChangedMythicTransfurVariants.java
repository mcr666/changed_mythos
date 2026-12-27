package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.entity.murmol.ChenhuangEntity;
import mcr.changed_mythos.entity.pup.InksugerEntity;
import net.ltxprogrammer.changed.entity.TransfurMode;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.init.ChangedAbilities;
import net.ltxprogrammer.changed.init.ChangedRegistry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 形态（TransfurVariant）注册。移植新形态时在这里登记，注册名以 form_ 开头
 * （与 Changed_Creatures / Changed 原版的命名约定保持一致）。
 *
 * 用法示例（狛犬）：
 * <pre>
 * public static final RegistryObject<TransfurVariant<KomainuEntity>> KOMAINU =
 *         REGISTRY.register("form_komainu", () -> TransfurVariant.Builder.of(ChangedMythicEntities.KOMAINU)
 *                 .addAbility(ChangedAbilities.TOGGLE_NIGHT_VISION)
 *                 .scares(List.of(Creeper.class))
 *                 .build());
 * </pre>
 *
 * Murmol 特性映射速查：
 *  - 悬停飞行(月蛾)  → .glide() / .extraJumps(n)，或自定义 Ability
 *  - 整体换模型(文鳐) → 模型重排进人形骨骼 + .quadrupedal().cameraZOffset()
 *  - 石像状态(狛犬)  → 自定义 Ability（本 mod ability 框架，待建）
 *  - 属性修饰符      → 实体类 setAttributes() 中设置基础值
 */
public class ChangedMythicTransfurVariants {
    public static final DeferredRegister<TransfurVariant<?>> REGISTRY =
            ChangedRegistry.TRANSFUR_VARIANT.createDeferred(ChangedMythic.MODID);

    // ==== 已移植形态 ====

    /** 墨糖形态：夜视、变身后无感染能力、可嘴叼物品。 */
    public static final RegistryObject<TransfurVariant<InksugerEntity>> INK_SUGER_PUP =
            REGISTRY.register("form_ink_suger", () -> TransfurVariant.Builder.of(ChangedMythicEntities.INK_SUGER_PUP)
                    .nightVision()
                    .addAbility(ChangedAbilities.TOGGLE_NIGHT_VISION)
                    .transfurMode(TransfurMode.NONE)
                    .holdItemsInMouth()
                    .build());

    /** 乘黄形态：夜视 + 嘴叼物品（对应 Murmol 模型的 mouth_item 概念，由 Changed 的 LatexItemInHandLayer 挂在 Head 锚点渲染）。 */
    public static final RegistryObject<TransfurVariant<ChenhuangEntity>> CHEN_HUANG =
            REGISTRY.register("form_cheng_huang", () -> TransfurVariant.Builder.of(ChangedMythicEntities.CHEN_HUANG)
                    .nightVision()
                    .addAbility(ChangedAbilities.TOGGLE_NIGHT_VISION)
                    .holdItemsInMouth()
                    .build());

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }
}
