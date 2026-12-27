package mcr.changed_mythos.ability;

import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.ltxprogrammer.changed.ability.active.SimpleAbility;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collection;
import java.util.Collections;

/**
 * 苔叶兽「散落孢子」能力：INSTANT 触发，在自身周围一圈随机位置洒落孢子花粒子。
 */
public class SporeScatterAbility extends SimpleAbility {
    private static final Collection<Component> DESCRIPTION =
            Collections.singleton(Component.translatable("ability.changed_mythos.spore_scatter.desc"));
    /** 每次触发的粒子数量 */
    private static final int PARTICLE_COUNT = 32;
    /** 粒子环半径范围（格） */
    private static final double RING_MIN_RADIUS = 1.5D;
    private static final double RING_MAX_RADIUS = 3.0D;

    @Override
    public boolean canUse(IAbstractChangedEntity entity) {
        return true;
    }

    @Override
    public int getCoolDown(IAbstractChangedEntity entity) {
        return 40;
    }

    @Override
    public Collection<Component> getAbilityDescription(IAbstractChangedEntity entity) {
        return DESCRIPTION;
    }

    @Override
    public void startUsing(IAbstractChangedEntity entity) {
        LivingEntity self = entity.getEntity();
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.getRandom();
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = RING_MIN_RADIUS + random.nextDouble() * (RING_MAX_RADIUS - RING_MIN_RADIUS);
            double x = self.getX() + Math.cos(angle) * radius;
            double z = self.getZ() + Math.sin(angle) * radius;
            double y = self.getY() + 0.2D + random.nextDouble() * 2.0D;
            serverLevel.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }
}
