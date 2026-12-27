package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.item.BeastSoulItem;
import mcr.changed_mythos.item.FormLatexSyringe;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 物品注册：妖兽的残魂（配方材料）、形态胶液注射器（变身途径）与照妖镜（暂无功能），
 * 以及本 mod 的创造模式物品栏（图标：照妖镜）。
 * 每移植一个新形态，为其追加一个 FormLatexSyringe 注册即可（刷怪蛋自动进入物品栏）。
 */
public class ChangedMythicItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ChangedMythic.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ChangedMythic.MODID);

    /** 妖兽的残魂（自 MurmolMod 复制，配方核心材料）。 */
    public static final RegistryObject<Item> BEAST_SOUL =
            ITEMS.register("beast_soul", BeastSoulItem::new);

    /** 照妖镜：创造模式物品栏图标，功能暂未实装。 */
    public static final RegistryObject<Item> YAOGAO_MIRROR =
            ITEMS.register("yaogao_mirror", () -> new Item(new Item.Properties()));

    /** 乘黄胶液注射器：白胶液 + 妖兽残魂 + 四祭品合成，右键变身为乘黄。 */
    public static final RegistryObject<Item> CHEN_HUANG_LATEX_SYRINGE =
            ITEMS.register("chen_huang_latex_syringe",
                    () -> new FormLatexSyringe(ChangedMythicTransfurVariants.CHEN_HUANG));

    /** 本 mod 创造模式物品栏：照妖镜图标，收录残魂/照妖镜/注射器/全部刷怪蛋。 */
    public static final RegistryObject<CreativeModeTab> MAIN_TAB =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ChangedMythic.MODID))
                    .icon(() -> YAOGAO_MIRROR.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(BEAST_SOUL.get());
                        output.accept(YAOGAO_MIRROR.get());
                        output.accept(CHEN_HUANG_LATEX_SYRINGE.get());
                        ChangedMythicEntities.SPAWN_EGGS.forEach(egg -> output.accept(egg.get()));
                    })
                    .build());
}
