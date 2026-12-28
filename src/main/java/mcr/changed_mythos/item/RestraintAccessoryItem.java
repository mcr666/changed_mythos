package mcr.changed_mythos.item;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.TamingCollarHandler;
import net.ltxprogrammer.changed.data.AccessorySlotContext;
import net.ltxprogrammer.changed.data.AccessorySlotType;
import net.ltxprogrammer.changed.init.ChangedAccessorySlots;
import net.ltxprogrammer.changed.item.AccessoryItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 束缚类饰品（自 SSC-Extras 移植，仅使用 Changed 饰品栏系统，不再占用原版装备槽）：
 * <ul>
 *   <li>驯服项圈 → changed:neck 槽；</li>
 *   <li>铁制龙爪靴 → changed:hands 槽；</li>
 *   <li>致盲缰绳 → changed:head 槽。</li>
 * </ul>
 * 具体限制逻辑见 {@code handler.RestraintAccessories}，驯服项圈的主从控制见 {@code handler.TamingCollarHandler}。
 */
public class RestraintAccessoryItem extends Item implements AccessoryItem {
    public enum Kind {
        TAMING_COLLAR("taming_collar"),
        BLINDING_REIN("blinding_rein"),
        /** 爪尖：戴在手上长出爪子（对齐 ssc-extras DrakeEquipment.CLAW_TIPS），无行为限制 */
        CLAW_TIPS("netherite_claw_tips");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    private final Kind kind;

    public RestraintAccessoryItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    /** 该饰品在 Changed 饰品系统中对应的栏位。 */
    public AccessorySlotType changedSlot() {
        return switch (kind) {
            case TAMING_COLLAR -> ChangedAccessorySlots.NECK.get();
            case CLAW_TIPS -> ChangedAccessorySlots.HANDS.get();
            case BLINDING_REIN -> ChangedAccessorySlots.HEAD.get();
        };
    }

    @Override
    public boolean allowedInSlot(ItemStack itemStack, LivingEntity wearer, AccessorySlotType slot) {
        return slot == changedSlot();
    }

    /** 是否自带绑定诅咒（驯服项圈、致盲缰绳与爪尖）。 */
    private boolean wantsBindingCurse() {
        return kind == Kind.TAMING_COLLAR || kind == Kind.BLINDING_REIN || kind == Kind.CLAW_TIPS;
    }

    @Override
    public void accessoryEquipped(AccessorySlotContext<?> slotContext) {
        if (wantsBindingCurse() && !slotContext.wearer().level().isClientSide) {
            TamingCollarHandler.ensureBindingCurse(slotContext.stack());
        }
    }

    @Override
    public void accessoryTick(AccessorySlotContext<?> slotContext) {
        // 饰品栏中的物品不会触发 inventoryTick，这里同样兜底补上绑定诅咒
        if (wantsBindingCurse() && !slotContext.wearer().level().isClientSide
                && !EnchantmentHelper.hasBindingCurse(slotContext.stack())) {
            TamingCollarHandler.ensureBindingCurse(slotContext.stack());
        }
    }

    /** 驯服项圈 / 致盲缰绳的任何实例都自带绑定诅咒（创造栏图标、配方产物等）。 */
    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        if (wantsBindingCurse()) {
            TamingCollarHandler.ensureBindingCurse(stack);
        }
        return stack;
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        if (wantsBindingCurse()) {
            TamingCollarHandler.ensureBindingCurse(stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        // 兜底：任何途径获得的驯服项圈 / 致盲缰绳都补上绑定诅咒
        if (wantsBindingCurse() && !level.isClientSide && !EnchantmentHelper.hasBindingCurse(stack)) {
            TamingCollarHandler.ensureBindingCurse(stack);
        }
    }

    /** 手持驯服项圈右键其他玩家：为对方戴上并成为主人（通过饰品系统放置）。 */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (kind != Kind.TAMING_COLLAR || !(target instanceof Player victim) || victim == player) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }
        if (player instanceof ServerPlayer serverPlayer && victim instanceof ServerPlayer serverVictim) {
            return TamingCollarHandler.putOnTarget(serverPlayer, serverVictim, hand, stack);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.changed_mythos." + kind.id()).withStyle(ChatFormatting.GRAY));
    }
}
