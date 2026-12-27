package mcr.changed_mythos.init;

import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 形态定义表：集中维护形态 id、对应 TransfurVariant 与 4 个祭物材料，
 * 供胶液灌注仪配方匹配、信物 / 注射器物品创建与创造模式物品栏使用。
 */
public final class ChangedMythicForms {
    public record FormDef(String id, Supplier<? extends TransfurVariant<?>> variant, List<Item> sacrifices) {
        public TransfurVariant<?> getVariant() {
            return variant.get();
        }
    }

    public static final List<FormDef> ALL = List.of(
            new FormDef("chen_huang", ChangedMythicTransfurVariants.CHEN_HUANG,
                    List.of(Items.GOLDEN_APPLE, Items.SWEET_BERRIES, Items.SUGAR, Items.HONEY_BOTTLE)),
            new FormDef("luohong", ChangedMythicTransfurVariants.LUOHONG,
                    List.of(Items.PINK_PETALS, Items.SWEET_BERRIES, Items.GLISTERING_MELON_SLICE, Items.APPLE)),
            new FormDef("moss_beast", ChangedMythicTransfurVariants.MOSS_BEAST,
                    List.of(Items.BIG_DRIPLEAF, Items.MOSS_BLOCK, Items.VINE, Items.SPORE_BLOSSOM)),
            new FormDef("komainu", ChangedMythicTransfurVariants.KOMAINU,
                    List.of(Items.STONE, Items.CHERRY_SAPLING, Items.BONE, Items.DIAMOND)),
            new FormDef("ferocious", ChangedMythicTransfurVariants.FEROCIOUS,
                    List.of(Items.PHANTOM_MEMBRANE, Items.BLAZE_POWDER, Items.NETHER_WART, Items.RABBIT_HIDE)),
            new FormDef("dark_fury", ChangedMythicTransfurVariants.DARK_FURY,
                    List.of(Items.PHANTOM_MEMBRANE, Items.OBSIDIAN, Items.DRAGON_BREATH, Items.ENDER_EYE))
    );

    private ChangedMythicForms() {
    }

    public static FormDef byId(String id) {
        if (id == null) {
            return null;
        }
        for (FormDef def : ALL) {
            if (def.id().equals(id)) {
                return def;
            }
        }
        return null;
    }

    /** 按无序多重集匹配 4 个祭物材料，返回对应形态；不匹配返回 null。 */
    public static FormDef matchSacrifices(List<Item> items) {
        if (items == null || items.size() != 4) {
            return null;
        }
        for (FormDef def : ALL) {
            List<Item> remaining = new ArrayList<>(def.sacrifices());
            boolean matched = true;
            for (Item item : items) {
                if (!remaining.remove(item)) {
                    matched = false;
                    break;
                }
            }
            if (matched && remaining.isEmpty()) {
                return def;
            }
        }
        return null;
    }
}
