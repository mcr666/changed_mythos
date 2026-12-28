package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.block.YaogaoMirrorMenu;
import mcr.changed_mythos.menu.CollaredPlayerMenu;
import mcr.changed_mythos.menu.WearerInventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 容器菜单注册：照妖镜界面、驯服项圈径向界面。
 */
public class ChangedMythicMenus {
    public static final DeferredRegister<MenuType<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ChangedMythic.MODID);

    public static final RegistryObject<MenuType<YaogaoMirrorMenu>> YAOGAO_MIRROR =
            REGISTRY.register("yaogao_mirror", () -> IForgeMenuType.create(
                    (id, inv, data) -> new YaogaoMirrorMenu(id, inv, data.readBlockPos())));

    public static final RegistryObject<MenuType<CollaredPlayerMenu>> COLLARED_PLAYER =
            REGISTRY.register("collared_player", () -> IForgeMenuType.create(
                    (id, inv, data) -> new CollaredPlayerMenu(id, inv, data.readVarInt())));

    public static final RegistryObject<MenuType<WearerInventoryMenu>> COLLARED_PLAYER_INVENTORY =
            REGISTRY.register("collared_player_inventory", () -> IForgeMenuType.create(
                    (id, inv, data) -> new WearerInventoryMenu(id, inv, data.readVarInt())));
}
