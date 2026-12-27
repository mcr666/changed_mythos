package mcr.changed_mythos.item;

import mcr.changed_mythos.ChangedMythic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 束缚类饰品（自 SSC-Extras 移植，原为 Curios/Trinkets 饰品，改为穿在原版装备槽位）：
 * <ul>
 *   <li>驯服项圈 → 胸甲槽；</li>
 *   <li>铁制龙爪靴 → 靴子槽；</li>
 *   <li>致盲缰绳 → 头盔槽。</li>
 * </ul>
 * 具体限制逻辑见 {@code handler.RestraintAccessories}。
 */
public class RestraintAccessoryItem extends ArmorItem {
    public enum Kind {
        TAMING_COLLAR("taming_collar", EquipmentSlot.CHEST),
        DRAKE_SHOES("drake_shoes", EquipmentSlot.FEET),
        BLINDING_REIN("blinding_rein", EquipmentSlot.HEAD);

        private final String id;
        private final EquipmentSlot slot;

        Kind(String id, EquipmentSlot slot) {
            this.id = id;
            this.slot = slot;
        }

        public String id() {
            return id;
        }

        public EquipmentSlot slot() {
            return slot;
        }
    }

    /** 无护甲值、无耐久（纯束缚饰品）的通用护甲材质。 */
    public static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            return 0;
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return 0;
        }

        @Override
        public int getEnchantmentValue() {
            return 9;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_IRON;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.IRON_INGOT);
        }

        @Override
        public String getName() {
            return ChangedMythic.MODID;
        }

        @Override
        public float getToughness() {
            return 0.0F;
        }

        @Override
        public float getKnockbackResistance() {
            return 0.0F;
        }
    };

    private final Kind kind;

    public RestraintAccessoryItem(ArmorItem.Type type, Kind kind, Properties properties) {
        super(MATERIAL, type, properties);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    /** 不渲染穿戴护甲模型（无护甲贴图层）。 */
    @Nullable
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, @Nullable String type) {
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.changed_mythos." + kind.id()).withStyle(ChatFormatting.GRAY));
    }
}
