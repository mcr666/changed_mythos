package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.init.ChangedMythicEntities;
import mcr.changed_mythos.init.ChangedMythicItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * 本模组 6 个形态的胶兽生物死亡掉落：被玩家击杀（recentlyHit）时随机掉落
 * 1~3 个「迷失的残魂」（与夺灵者附魔的掉落链衔接——迷失残魂可合成妖兽残魂）。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RemnantSoulDrops {
    private static volatile Set<EntityType<?>> TYPES;

    private RemnantSoulDrops() {
    }

    private static Set<EntityType<?>> types() {
        Set<EntityType<?>> local = TYPES;
        if (local == null) {
            local = Set.of(
                    ChangedMythicEntities.CHEN_HUANG.get(),
                    ChangedMythicEntities.LUOHONG.get(),
                    ChangedMythicEntities.MOSS_BEAST.get(),
                    ChangedMythicEntities.KOMAINU.get(),
                    ChangedMythicEntities.FEROCIOUS.get(),
                    ChangedMythicEntities.DARK_FURY.get());
            TYPES = local;
        }
        return local;
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (!types().contains(event.getEntity().getType()) || !event.isRecentlyHit()) {
            return;
        }
        int count = event.getEntity().getRandom().nextInt(3) + 1;
        ItemStack stack = new ItemStack(ChangedMythicItems.LOST_REMNANT_SOUL.get(), count);
        event.getDrops().add(new ItemEntity(event.getEntity().level(),
                event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), stack));
    }
}
