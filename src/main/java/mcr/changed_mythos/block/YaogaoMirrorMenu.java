package mcr.changed_mythos.block;

import mcr.changed_mythos.init.ChangedMythicBlocks;
import mcr.changed_mythos.init.ChangedMythicForms;
import mcr.changed_mythos.init.ChangedMythicItems;
import mcr.changed_mythos.init.ChangedMythicMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 照妖镜界面：仿发射器布局的 5 个格子（4 角祭物 + 中心妖兽残魂）+ 玩家背包。
 * 方块自身无储存：物品仅存在于本次打开的菜单容器中。
 *  - 5 格全部放满后自动结算并关闭界面：
 *      配方正确（4 个祭物无序匹配 + 中心为妖兽残魂类）→ 在方块处掉落对应形态信物；
 *      配方错误 → 5 格物品变成掉落物向四周炸开散落。
 *  - 提前关闭界面 → 5 格物品直接返还玩家背包（背包满则掉落在脚下）。
 */
public class YaogaoMirrorMenu extends AbstractContainerMenu {
    /** 4 个祭物槽位（左上、右上、左下、右下） */
    public static final int[] SACRIFICE_SLOTS = {0, 1, 3, 4};
    /** 中心槽位：只能放妖兽残魂类物品 */
    public static final int FUEL_SLOT = 2;
    public static final int MIRROR_SLOTS = 5;
    public static final int PLAYER_INV_START = 5;
    public static final int PLAYER_INV_END = 41;

    private final SimpleContainer container = new SimpleContainer(MIRROR_SLOTS);
    private final BlockPos pos;
    private final Level level;
    private final Player owner;
    private boolean pendingResolve = false;
    private boolean resolved = false;

    public YaogaoMirrorMenu(int id, Inventory inventory, BlockPos pos) {
        super(ChangedMythicMenus.YAOGAO_MIRROR.get(), id);
        this.pos = pos;
        this.level = inventory.player.level();
        this.owner = inventory.player;

        // 5 个格子：位置与发射器 3×3 网格对应（四角 + 中心），中心为中心槽
        int[] xs = {62, 98, 80, 62, 98};
        int[] ys = {17, 17, 35, 53, 53};
        for (int i = 0; i < MIRROR_SLOTS; i++) {
            final int slotIndex = i;
            this.addSlot(new MirrorSlot(container, i, xs[i], ys[i]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return slotIndex != FUEL_SLOT || isBeastSoul(stack);
                }
            });
        }

        // 玩家背包（3×9 + 快捷栏 9）
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
    }

    /** 燃料槽仅接受妖兽残魂类物品。 */
    public static boolean isBeastSoul(ItemStack stack) {
        return stack.is(ChangedMythicItems.BEAST_SOUL.get())
                || stack.is(ChangedMythicItems.LOST_REMNANT_SOUL.get());
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (level.isClientSide || resolved || pendingResolve || !allFilled()) {
            return;
        }
        // 延后到下一 tick 结算，避免在槽位点击处理中途关闭界面
        pendingResolve = true;
        if (level.getServer() != null) {
            level.getServer().execute(() -> {
                pendingResolve = false;
                if (!resolved && owner.containerMenu == this && allFilled()) {
                    resolve();
                }
            });
        }
    }

    private boolean allFilled() {
        for (int i = 0; i < MIRROR_SLOTS; i++) {
            if (container.getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** 5 格放满后的结算：正确则掉落信物，错误则物品炸开散落，随后关闭界面。 */
    private void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < MIRROR_SLOTS; i++) {
            stacks.add(container.getItem(i).copy());
        }
        for (int i = 0; i < MIRROR_SLOTS; i++) {
            container.setItem(i, ItemStack.EMPTY);
        }

        ItemStack fuel = stacks.get(FUEL_SLOT);
        List<Item> sacrifices = new ArrayList<>();
        for (int slot : SACRIFICE_SLOTS) {
            sacrifices.add(stacks.get(slot).getItem());
        }
        ChangedMythicForms.FormDef def = isBeastSoul(fuel)
                ? ChangedMythicForms.matchSacrifices(sacrifices)
                : null;

        if (def != null) {
            Item token = ChangedMythicItems.tokenFor(def.id());
            if (token != null) {
                Block.popResource(level, pos, new ItemStack(token));
            }
        } else {
            scatter(stacks);
        }

        if (owner instanceof ServerPlayer serverPlayer) {
            serverPlayer.closeContainer();
        }
    }

    /** 配方错误：物品像炸开一样从方块中心向四周散落。 */
    private void scatter(List<ItemStack> stacks) {
        RandomSource random = level.random;
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            ItemEntity entity = new ItemEntity(level, cx, cy, cz, stack);
            entity.setDefaultPickUpDelay();
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double speed = 0.22D + random.nextDouble() * 0.18D;
            entity.setDeltaMovement(Math.cos(angle) * speed, 0.22D + random.nextDouble() * 0.18D, Math.sin(angle) * speed);
            level.addFreshEntity(entity);
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!level.isClientSide && !resolved) {
            resolved = true;
            for (int i = 0; i < MIRROR_SLOTS; i++) {
                ItemStack stack = container.removeItemNoUpdate(i);
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStack remaining = ItemHandlerHelper.insertItemStacked(new InvWrapper(player.getInventory()), stack, false);
                if (!remaining.isEmpty()) {
                    player.drop(remaining, false);
                }
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return level.getBlockState(pos).is(ChangedMythicBlocks.YAOGAO_MIRROR.get())
                && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < MIRROR_SLOTS) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            if (isBeastSoul(stack)) {
                moved = this.moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false);
            }
            if (!moved) {
                moved = this.moveItemStackTo(stack, 0, MIRROR_SLOTS, false);
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** 槽位变更时通知菜单（触发 5 格放满检测）。 */
    private class MirrorSlot extends Slot {
        MirrorSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            YaogaoMirrorMenu.this.slotsChanged(this.container);
        }
    }
}
