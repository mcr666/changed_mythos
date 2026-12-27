package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.entity.murmol.ChenhuangEntity;
import mcr.changed_mythos.entity.pup.InksugerEntity;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.common.ForgeSpawnEggItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 形态实体注册。移植新形态时在这里登记 EntityType。
 *
 * 用法示例（狛犬）：
 * <pre>
 * public static final RegistryObject<EntityType<KomainuEntity>> KOMAINU =
 *         registerUnSpawning("komainu",
 *                 EntityType.Builder.<KomainuEntity>of(KomainuEntity::new, MobCategory.MONSTER)
 *                         .setShouldReceiveVelocityUpdates(true)
 *                         .setTrackingRange(64)
 *                         .setUpdateInterval(3)
 *                         .sized(0.6f, 1.95f),
 *                 KomainuEntity::createKomainuAttributes);
 * </pre>
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Bus.MOD)
public class ChangedMythicEntities {
    public static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ChangedMythic.MODID);
    /** 刷怪蛋等实体附属物品走同一注册器。 */
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ChangedMythic.MODID);

    /** 待注册的属性构建器（registerAttributes 事件时统一放入）。 */
    private static final List<Pair<Supplier<EntityType<? extends LivingEntity>>, Supplier<AttributeSupplier.Builder>>> ATTR_REGISTRY =
            new ArrayList<>();
    /** 延迟到 FMLCommonSetupEvent 执行的初始化函数（如 SpawnPlacements）。 */
    private static final List<Consumer<Void>> INIT_REGISTRY = new ArrayList<>();
    /** 已注册的刷怪蛋物品（供创造模式物品栏引用）。 */
    public static final List<RegistryObject<Item>> SPAWN_EGGS = new ArrayList<>();

    // ==== 已移植形态 ====

    /** 墨糖（Ink Suger Pup）：自 Changed_Creatures 移植的测试形态。 */
    public static final RegistryObject<EntityType<InksugerEntity>> INK_SUGER_PUP =
            registerSpawning("ink_suger_pup", 0x000000, 0x333333,
                    EntityType.Builder.<InksugerEntity>of(InksugerEntity::new, MobCategory.MONSTER)
                            .setShouldReceiveVelocityUpdates(true)
                            .setTrackingRange(64)
                            .setUpdateInterval(3)
                            .sized(0.6f, 0.6f),
                    InksugerEntity::createLatexAttributes);

    /** 乘黄（Chenhuang）：自 MurmolMod 移植，生命+4/击退+0.5/护甲+2。 */
    public static final RegistryObject<EntityType<ChenhuangEntity>> CHEN_HUANG =
            registerSpawning("chen_huang", 0xE8C34A, 0xFFF3B0,
                    EntityType.Builder.<ChenhuangEntity>of(ChenhuangEntity::new, MobCategory.MONSTER)
                            .setShouldReceiveVelocityUpdates(true)
                            .setTrackingRange(64)
                            .setUpdateInterval(3)
                            .sized(0.7f, 1.95f),
                    ChenhuangEntity::createLatexAttributes);

    /**
     * 注册不自然生成的形态实体（Murmol 形态通过唤灵台/物品变身，无需野外生成）。
     * 需要野外生成或刷怪蛋时，参照 Changed_Creatures 的 registerSpawning 扩展。
     */
    public static <T extends ChangedEntity> RegistryObject<EntityType<T>> registerUnSpawning(
            String name,
            EntityType.Builder<T> builder,
            Supplier<AttributeSupplier.Builder> attributes) {

        String regName = ChangedMythic.CMRL(name).toString();
        RegistryObject<EntityType<T>> entityType = REGISTRY.register(name, () -> builder.build(regName));
        ATTR_REGISTRY.add(new Pair<>(entityType::get, attributes));
        return entityType;
    }

    /** 注册可生成实体（带刷怪蛋 + 地表生成规则）。 */
    public static <T extends ChangedEntity> RegistryObject<EntityType<T>> registerSpawning(
            String name,
            int eggBack,
            int eggHighlight,
            EntityType.Builder<T> builder,
            Supplier<AttributeSupplier.Builder> attributes) {

        String regName = ChangedMythic.CMRL(name).toString();
        RegistryObject<EntityType<T>> entityType = REGISTRY.register(name, () -> builder.build(regName));
        ATTR_REGISTRY.add(new Pair<>(entityType::get, attributes));

        RegistryObject<Item> spawnEgg = ITEMS.register(name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(entityType, eggBack, eggHighlight, new Item.Properties()));
        SPAWN_EGGS.add(spawnEgg);

        INIT_REGISTRY.add(v -> SpawnPlacements.register(entityType.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, spawnType, pos, random) -> spawnType != MobSpawnType.NATURAL));

        return entityType;
    }

    @SubscribeEvent
    public static void init(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> INIT_REGISTRY.forEach(task -> task.accept(null)));
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        ATTR_REGISTRY.forEach(pair -> event.put(pair.first().get(), pair.second().get().build()));
    }

    /** 简单二元组。 */
    public record Pair<F, S>(F first, S second) {
    }
}
