package mcr.changed_mythos.menu;

import mcr.changed_mythos.handler.TamingCollarHandler;
import mcr.changed_mythos.init.ChangedMythicMenus;
import net.ltxprogrammer.changed.world.inventory.UpdateableMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/**
 * 驯服项圈径向界面菜单（对齐 Changed Addon 已驯服胶兽的 {@code TamedLatexMenu}）：
 * 右键已佩戴项圈的玩家打开径向 GUI，点击选项通过 {@link UpdateableMenu#update} 回传指令。
 * <ul>
 *   <li>切换跟随 / 待命：仅项圈主人可用（无主时先认主）；</li>
 *   <li>取下项圈：穿戴者以外的玩家可用（项圈自带绑定诅咒，穿戴者无法自行取下）。</li>
 * </ul>
 */
public class CollaredPlayerMenu extends AbstractContainerMenu implements UpdateableMenu {
    public final Player player;
    @Nullable
    public final Player wearer;

    public CollaredPlayerMenu(int id, Inventory inventory, Player wearer) {
        super(ChangedMythicMenus.COLLARED_PLAYER.get(), id);
        this.player = inventory.player;
        this.wearer = wearer;
    }

    public CollaredPlayerMenu(int id, Inventory inv, int wearerEntityId) {
        this(id, inv, inv.player.level().getEntity(wearerEntityId) instanceof Player p ? p : null);
    }

    @Override
    public ItemStack quickMoveStack(Player viewer, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player viewer) {
        if (this.wearer == null || this.wearer.isRemoved() || !this.wearer.isAlive()) {
            return false;
        }
        return this.wearer != viewer && !TamingCollarHandler.getWornCollar(this.wearer).isEmpty()
                && viewer.distanceToSqr(this.wearer) < 64.0D;
    }

    @Override
    public int getId() {
        return containerId;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void update(CompoundTag payload, LogicalSide receiver, @Nullable ServerPlayer origin) {
        if (receiver != LogicalSide.SERVER || origin == null || !(this.wearer instanceof ServerPlayer serverWearer)) {
            return;
        }
        ItemStack collar = TamingCollarHandler.getWornCollar(serverWearer);
        if (collar.isEmpty()) {
            return;
        }
        switch (payload.getString("command")) {
            case "cycle_follow" -> TamingCollarHandler.claimOrToggle(origin, serverWearer, collar);
            case "cycle_work" -> TamingCollarHandler.cycleWorkMode(origin, serverWearer, collar);
            case "view_inventory" -> WearerInventoryMenu.open(origin, serverWearer);
            case "remove_collar" -> {
                if (origin != serverWearer) {
                    TamingCollarHandler.removeCollar(origin, serverWearer, collar);
                }
            }
        }
    }

    /** 服务端打开该径向界面。 */
    public static void open(ServerPlayer viewer, ServerPlayer wearer) {
        NetworkHooks.openScreen(viewer, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, p) -> new CollaredPlayerMenu(id, inv, wearer),
                Component.translatable("gui.changed_mythos.collared_player.title")
        ), buf -> buf.writeVarInt(wearer.getId()));
    }
}
