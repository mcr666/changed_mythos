package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.item.BeastSoulItem;
import mcr.changed_mythos.item.EverbloomFlowerItem;
import mcr.changed_mythos.item.MagicBeansItem;
import mcr.changed_mythos.item.ReshapeVowItem;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import mcr.changed_mythos.item.YaogaoMirrorItem;
import net.ltxprogrammer.changed.init.ChangedItems;
import net.ltxprogrammer.changed.item.Syringe;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 物品注册：妖兽的残魂（配方材料 / 照妖镜燃料）、各形态信物（灌注用材料）、
 * 照妖镜（右键贴面放置照妖镜方块），以及本 mod 的创造模式物品栏（图标：照妖镜）。
 * 形态胶液注射器直接使用 Changed 原版的 changed:latex_syringe（单物品 + NBT form），
 * 由 Changed 原版的胶液灌注机（changed:infuser）以「胶液原基 + 对应形态信物」合成。
 */
public class ChangedMythicItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ChangedMythic.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ChangedMythic.MODID);

    /** 妖兽的残魂（自 MurmolMod 复制，配方核心材料 / 照妖镜燃料）。 */
    public static final RegistryObject<Item> BEAST_SOUL =
            ITEMS.register("beast_soul", BeastSoulItem::new);

    /** 迷失的残魂（自 MurmolMod 复制）：夺灵者附魔击杀敌对生物概率掉落，可合成妖兽残魂。 */
    public static final RegistryObject<Item> LOST_REMNANT_SOUL =
            ITEMS.register("lost_remnant_soul", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    /** 照妖镜：右键被点击面放置照妖镜方块。 */
    public static final RegistryObject<Item> YAOGAO_MIRROR =
            ITEMS.register("yaogao_mirror", () -> new YaogaoMirrorItem(new Item.Properties().stacksTo(1)));

    /** 磐座（自 MurmolMod 的 BanzaBlock 方块物品）：狛犬右键可吸附并立即进入磐座石像状态。 */
    public static final RegistryObject<Item> BANZA =
            ITEMS.register("banza", () -> new BlockItem(ChangedMythicBlocks.BANZA.get(), new Item.Properties()));

    /** 契约之证：右键栏杆选中坐标，再右键已兽化玩家将其拴在栏杆上（行动限制对齐 ssc-extras）。 */
    public static final RegistryObject<Item> RESHAPE_VOW =
            ITEMS.register("reshape_vow", () -> new ReshapeVowItem(new Item.Properties().stacksTo(1)));

    /** 驯服项圈（自 ssc-extras 移植，changed:neck 饰品槽）：禁止破坏/放置方块与攻击，栅栏门仅 5% 概率挣脱打开。 */
    public static final RegistryObject<Item> TAMING_COLLAR =
            ITEMS.register("taming_collar", () -> new RestraintAccessoryItem(
                    RestraintAccessoryItem.Kind.TAMING_COLLAR,
                    new Item.Properties().stacksTo(1)));

    /** 致盲缰绳（自 ssc-extras 移植，changed:head 饰品槽）：穿戴期间持续失明，限制视野。 */
    public static final RegistryObject<Item> BLINDING_REIN =
            ITEMS.register("blinding_rein", () -> new RestraintAccessoryItem(
                    RestraintAccessoryItem.Kind.BLINDING_REIN,
                    new Item.Properties().stacksTo(1)));

    /** 下界合金爪尖（自 ssc-extras 移植，changed:hands 饰品槽）：穿戴时玩家双手长出爪子（客户端渲染）。 */
    public static final RegistryObject<Item> NETHERITE_CLAW_TIPS =
            ITEMS.register("netherite_claw_tips", () -> new RestraintAccessoryItem(
                    RestraintAccessoryItem.Kind.CLAW_TIPS,
                    new Item.Properties().stacksTo(1)));

    /** 魔法肉球（自 ssc-extras magic_beans 移植的可食用变身道具）：吃下后长出永久肉垫（摔落 -50%、击退抗性 +25%）。 */
    public static final RegistryObject<Item> MAGIC_BEANS =
            ITEMS.register("magic_beans", () -> new MagicBeansItem(new Item.Properties().stacksTo(16)));

    /** 永茂之花：攻击伤害 4、耐久 256 的花之武器，自带夺灵者 III 附魔（任意树叶 + 任意八朵花合成）。 */
    public static final RegistryObject<Item> EVERBLOOM_FLOWER =
            ITEMS.register("fragrant_corsage", () -> new EverbloomFlowerItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** 各形态的信物（<形态id>_token，统一使用 token 贴图，名称「xxx的信物」），由照妖镜方块合成。 */
    public static final Map<String, RegistryObject<Item>> FORM_TOKENS = new LinkedHashMap<>();

    static {
        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
            FORM_TOKENS.put(def.id(), ITEMS.register(def.id() + "_token",
                    () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON))));
        }
    }

    public static Item tokenFor(String formId) {
        RegistryObject<Item> token = FORM_TOKENS.get(formId);
        return token != null ? token.get() : null;
    }

    /** 本 mod 创造模式物品栏：照妖镜图标，收录残魂/照妖镜/各形态信物与注射器/全部刷怪蛋。 */
    public static final RegistryObject<CreativeModeTab> MAIN_TAB =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ChangedMythic.MODID))
                    .icon(() -> YAOGAO_MIRROR.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(LOST_REMNANT_SOUL.get());
                        output.accept(BEAST_SOUL.get());
                        output.accept(YAOGAO_MIRROR.get());
                        output.accept(BANZA.get());
                        output.accept(RESHAPE_VOW.get());
                        output.accept(TAMING_COLLAR.get().getDefaultInstance());
                        output.accept(BLINDING_REIN.get());
                        output.accept(NETHERITE_CLAW_TIPS.get());
                        output.accept(MAGIC_BEANS.get());
                        output.accept(EVERBLOOM_FLOWER.get().getDefaultInstance());
                        // 按物品类型分组排序：信物 → 注射器 → 烧瓶 → 箭矢（每组内按形态顺序）
                        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
                            output.accept(tokenFor(def.id()));
                        }
                        // 与 Changed 形态一致：每个形态自动生成注射器 / 烧瓶 / 箭矢三种形态物品（NBT form）
                        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
                            net.minecraft.resources.ResourceLocation formId = def.getVariant().getFormId();
                            output.accept(Syringe.setVariant(new ItemStack(ChangedItems.LATEX_SYRINGE.get()), formId));
                        }
                        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
                            net.minecraft.resources.ResourceLocation formId = def.getVariant().getFormId();
                            output.accept(Syringe.setVariant(new ItemStack(ChangedItems.LATEX_FLASK.get()), formId));
                        }
                        for (ChangedMythicForms.FormDef def : ChangedMythicForms.ALL) {
                            net.minecraft.resources.ResourceLocation formId = def.getVariant().getFormId();
                            output.accept(Syringe.setVariant(new ItemStack(ChangedItems.LATEX_TIPPED_ARROW.get()), formId));
                        }
                        ChangedMythicEntities.SPAWN_EGGS.forEach(egg -> output.accept(egg.get()));
                    })
                    .build());
}
