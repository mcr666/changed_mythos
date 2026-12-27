package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.entity.murmol.ChenhuangEntity;
import mcr.changed_mythos.entity.murmol.DarkFuryEntity;
import mcr.changed_mythos.entity.murmol.FerociousEntity;
import mcr.changed_mythos.entity.murmol.KomainuEntity;
import mcr.changed_mythos.entity.murmol.LuohongEntity;
import mcr.changed_mythos.entity.murmol.MossBeastEntity;
import net.foxyas.changedaddon.init.ChangedAddonAbilities;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.init.ChangedAbilities;
import net.ltxprogrammer.changed.init.ChangedRegistry;
import net.ltxprogrammer.changed.init.ChangedVariantFeatures;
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
 *  - 悬停飞行(翅膀形态) → .glide() / .extraJumps(n)，或自定义 Ability
 *  - 整体换模型(文鳐) → 模型重排进人形骨骼 + .quadrupedal().cameraZOffset()
 *  - 石像状态(狛犬)  → 自定义 Ability（参考 Changed Addon 的 Ability 实现方式）
 *  - 属性修饰符      → 实体类 setAttributes() 中设置基础值
 */
public class ChangedMythicTransfurVariants {
    public static final DeferredRegister<TransfurVariant<?>> REGISTRY =
            ChangedRegistry.TRANSFUR_VARIANT.createDeferred(ChangedMythic.MODID);

    // ==== 已移植形态 ====

    /** 乘黄形态：夜视 + 挥爪（复用 Changed Addon 的爪子能力 changed_addon:claws：切换爪击状态、空手攻击横扫、破坏树叶/羊毛加速）+ 嘴叼物品（对应 Murmol 模型的 mouth_item 概念，由 Changed 的 LatexItemInHandLayer 挂在 Head 锚点渲染）。 */
    public static final RegistryObject<TransfurVariant<ChenhuangEntity>> CHEN_HUANG =
            REGISTRY.register("form_cheng_huang", () -> TransfurVariant.Builder.of(ChangedMythicEntities.CHEN_HUANG)
                    .nightVision()
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .holdItemsInMouth()
                    .build());

    /** 落瓣春花：夜视 + 挥爪（Changed Addon 的 changed_addon:claws）+ 嘴叼物品。 */
    public static final RegistryObject<TransfurVariant<LuohongEntity>> LUOHONG =
            REGISTRY.register("form_luohong", () -> TransfurVariant.Builder.of(ChangedMythicEntities.LUOHONG)
                    .nightVision()
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .holdItemsInMouth()
                    .build());

    /** 苔叶兽：夜视 + 挥爪 + 散落孢子（周围一圈随机洒落孢子花粒子）+ 嘴叼物品。 */
    public static final RegistryObject<TransfurVariant<MossBeastEntity>> MOSS_BEAST =
            REGISTRY.register("form_moss_beast", () -> TransfurVariant.Builder.of(ChangedMythicEntities.MOSS_BEAST)
                    .nightVision()
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .addAbility(ChangedMythicAbilities.SPORE_SCATTER)
                    .holdItemsInMouth()
                    .build());

    /** 狛犬：夜视 + 挥爪 + 嘴叼物品 + 石像状态（静止 5 秒化作石像，自 MurmolMod 移植）+ 自动石化开关能力。 */
    public static final RegistryObject<TransfurVariant<KomainuEntity>> KOMAINU =
            REGISTRY.register("form_komainu", () -> TransfurVariant.Builder.of(ChangedMythicEntities.KOMAINU)
                    .nightVision()
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .holdItemsInMouth()
                    .addAbility(ChangedMythicAbilities.KOMAINU_STATUE)
                    .addAbility(ChangedMythicAbilities.KOMAINU_AUTO_STATUE)
                    .build());

    /** 狰：夜视 + 挥爪 + 飞行（同 Changed 背翼飞行胶兽：翼拍能力 + 创造飞行 + 滑翔，背翼能力树见 winged_back 标签）+ 嘴叼物品。 */
    public static final RegistryObject<TransfurVariant<FerociousEntity>> FEROCIOUS =
            REGISTRY.register("form_ferocious", () -> TransfurVariant.Builder.of(ChangedMythicEntities.FEROCIOUS)
                    .nightVision()
                    .glide()
                    .addVariantFeature(ChangedVariantFeatures.FLIGHT, 1.0)
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .addAbility(ChangedAbilities.WING_FLAP)
                    .holdItemsInMouth()
                    .build());

    /** 黯忿：夜视 + 挥爪 + 飞行（同 Changed 背翼飞行胶兽：翼拍能力 + 创造飞行 + 滑翔，背翼能力树见 winged_back 标签）+ 嘴叼物品。 */
    public static final RegistryObject<TransfurVariant<DarkFuryEntity>> DARK_FURY =
            REGISTRY.register("form_dark_fury", () -> TransfurVariant.Builder.of(ChangedMythicEntities.DARK_FURY)
                    .nightVision()
                    .glide()
                    .addVariantFeature(ChangedVariantFeatures.FLIGHT, 1.0)
                    .addAbility(ChangedAddonAbilities.CLAWS)
                    .addAbility(ChangedAbilities.WING_FLAP)
                    .holdItemsInMouth()
                    .build());

    /** 是否为本 mod 注册的任一形态（嘴叼第一人称 / FPM 联动共用判定）。 */
    public static boolean isMythosVariant(TransfurVariant<?> variant) {
        return variant == CHEN_HUANG.get()
                || variant == LUOHONG.get()
                || variant == MOSS_BEAST.get()
                || variant == KOMAINU.get()
                || variant == FEROCIOUS.get()
                || variant == DARK_FURY.get();
    }

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }
}
