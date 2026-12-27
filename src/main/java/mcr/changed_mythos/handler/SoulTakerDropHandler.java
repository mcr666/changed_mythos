package mcr.changed_mythos.handler;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.init.ChangedMythicEnchantments;
import mcr.changed_mythos.init.ChangedMythicItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 夺灵者附魔掉落处理（服务端，Forge 事件总线）：
 * 使用带「夺灵者」附魔的武器击杀敌对生物（Monster）时，
 * 按附魔等级概率（每级 5%，最高 25%）在死亡处掉落一颗「迷失的残魂」。
 * 掉落逻辑复刻 MurmolMod LootmurmolsoulProcedure（拾取延迟 10 tick）。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID)
public final class SoulTakerDropHandler {

    private SoulTakerDropHandler() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(victim instanceof Enemy)) {
            return; // 仅服务端 + 敌对生物（Enemy 覆盖 Monster 以及史莱姆、恶魂、幻翼等）
        }
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity attacker)) {
            return;
        }
        int level = attacker.getMainHandItem()
                .getEnchantmentLevel(ChangedMythicEnchantments.SOUL_TAKER.get());
        if (level <= 0) {
            return;
        }
        if (victim.getRandom().nextFloat() >= level * 0.05F) {
            return; // 概率判定：5% × 等级
        }
        if (victim.level() instanceof ServerLevel server) {
            ItemEntity drop = new ItemEntity(server, victim.getX(), victim.getY(), victim.getZ(),
                    new ItemStack(ChangedMythicItems.LOST_REMNANT_SOUL.get()));
            drop.setPickUpDelay(10);
            server.addFreshEntity(drop);
        }
    }
}
