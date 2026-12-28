package mcr.changed_mythos.menu;

import mcr.changed_mythos.init.ChangedMythicMenus;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/**
 * 佩戴者背包只读查看菜单（对齐 Exp2 胶兽的查看背包）：
 * 上方 4 行（主背包 27 + 快捷栏 9）为佩戴者背包且全部锁定（不可放入 / 取出 / 移动），
 * 下方为查看者自己的背包（标准箱式布局）。
 */
public class WearerInventoryMenu extends AbstractContainerMenu {
    public final Player player;
    @Nullable
    public final Player wearer;

    public WearerInventoryMenu(int id, Inventory inventory, @Nullable Player wearer) {
        super(ChangedMythicMenus.COLLARED_PLAYER_INVENTORY.get(), id);
        this.player = inventory.player;
        this.wearer = wearer;
        if (wearer != null) {
            // 佩戴者主背包 27 格（容器索引 9~35），再快捷栏 9 格（0~8），全部锁定
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    this.addSlot(new LockedSlot(wearer.getInventory(), 9 + row * 9 + col, 8 + col * 18, 18 + row * 18));
                }
            }
            for (int col = 0; col < 9; col++) {
                this.addSlot(new LockedSlot(wearer.getInventory(), col, 8 + col * 18, 76));
            }
        }
        // 查看者自己的背包（3 行主背包 + 快捷栏，标准箱式位置）
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
    }

    public WearerInventoryMenu(int id, Inventory inv, int wearerEntityId) {
        this(id, inv, inv.player.level().getEntity(wearerEntityId) instanceof Player p ? p : null);
    }

    @Override
    public ItemStack quickMoveStack(Player viewer, int slotIndex) {
        // 禁用 shift 快速移动（佩戴者侧锁定；查看者侧仅可手动整理自己的物品）
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player viewer) {
        if (this.wearer == null || this.wearer.isRemoved() || !this.wearer.isAlive()) {
            return false;
        }
        return this.wearer != viewer && viewer.distanceToSqr(this.wearer) < 64.0D;
    }

    /** 服务端打开只读背包界面。 */
    public static void open(ServerPlayer viewer, ServerPlayer wearer) {
        NetworkHooks.openScreen(viewer, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, p) -> new WearerInventoryMenu(id, inv, wearer),
                Component.translatable("gui.changed_mythos.collared_player.inventory_title", wearer.getDisplayName())
        ), buf -> buf.writeVarInt(wearer.getId()));
    }

    /** 只读槽位：禁止放入、取出与移动。 */
    private static class LockedSlot extends Slot {
        public LockedSlot(net.minecraft.world.Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
