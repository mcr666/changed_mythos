package mcr.changed_mythos.ability;

import mcr.changed_mythos.init.ChangedMythicAbilities;
import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.AbstractAbilityInstance;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 狛犬石像状态（自 MurmolMod FeralFormManager 的狛犬石像逻辑移植）：
 * 静止 5 秒（100 tick）进入石像状态——抗性提升 II、2 格以外怪物无法将其选为目标、贴图切换为石头、
 * 冻结动画与朝向、隐藏手持物品；移动 / 使用物品 / 挥动手臂即退出。进出瞬间播放石头破坏粒子与音效。
 * 右键磐座可立即进入「磐座石像」：苔石贴图、物理定身、缓慢回血、仅潜行解除。
 * <p>
 * 客户端与服务端各自通过 tickIdle 跟踪静止状态（与 Murmol 一致）；磐座激活与状态切换由服务端
 * 通过 ability.setDirty 同步给客户端。
 */
public class KomainuStatueAbilityInstance extends AbstractAbilityInstance {
    /** 石像触发所需静止时长（tick） */
    private static final int STATUE_IDLE_TICKS = 100;
    /** 判定为“移动”的位移阈值（格，平方距离） */
    private static final double STATUE_MOVE_THRESHOLD_SQR = 1.0E-4D;

    private double lastX;
    private double lastY;
    private double lastZ;
    private boolean initialized;
    private int idleTicks;
    /** 磐座石像模式标记（右键磐座激活的石像，区别于自然静止触发的普通石像） */
    private boolean statueBanza;
    /** 服务端是否已完成首次状态同步（登录/实例创建后补发一次石像与自动石化开关状态） */
    private boolean initialSyncSent;

    public KomainuStatueAbilityInstance(AbstractAbility<?> ability, IAbstractChangedEntity entity) {
        super(ability, entity);
    }

    /** 当前是否处于石像状态（狛犬） */
    public boolean isStatue() {
        return idleTicks >= STATUE_IDLE_TICKS;
    }

    /** 当前是否处于磐座石像模式（苔石贴图 / 物理定身 / 缓慢回血 / 仅潜行解除） */
    public boolean isBanzaStatue() {
        return isStatue() && statueBanza;
    }

    /** 获取实体身上的狛犬石像能力实例（玩家与狛犬实体均适用），非狛犬形态返回 null。 */
    public static KomainuStatueAbilityInstance get(LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        AbstractAbilityInstance instance = AbstractAbility.getAbilityInstance(entity, ChangedMythicAbilities.KOMAINU_STATUE.get());
        return instance instanceof KomainuStatueAbilityInstance statue ? statue : null;
    }

    /** 实体是否为具备石像能力的狛犬形态。 */
    public static boolean hasStatueAbility(LivingEntity entity) {
        return get(entity) != null;
    }

    /** 该实体（狛犬形态）当前是否处于石像状态。 */
    public static boolean isInStatue(LivingEntity entity) {
        KomainuStatueAbilityInstance instance = get(entity);
        return instance != null && instance.isStatue();
    }

    /** 该实体是否处于磐座石像模式。 */
    public static boolean isInBanzaStatue(LivingEntity entity) {
        KomainuStatueAbilityInstance instance = get(entity);
        return instance != null && instance.isBanzaStatue();
    }

    /** 磐座右键激活：狛犬玩家立即进入磐座石像状态。 */
    public static boolean tryActivateBanza(Player player) {
        KomainuStatueAbilityInstance instance = get(player);
        if (instance == null) {
            return false;
        }
        instance.activateBanza();
        return true;
    }

    /** 磐座激活（服务端调用）：立即进入石像并开启磐座模式，同步给客户端。 */
    private void activateBanza() {
        LivingEntity living = entity.getEntity();
        initialized = true;
        idleTicks = STATUE_IDLE_TICKS;
        statueBanza = true;
        // 同步记录当前位置，否则下一 tick 判定为“已移动”导致石像状态立即被清除
        lastX = living.getX();
        lastY = living.getY();
        lastZ = living.getZ();
        spawnStatueParticles(living);
        if (!living.level().isClientSide()) {
            playStatueSound(living);
            ability.setDirty(entity);
        }
    }

    @Override
    public void tickIdle() {
        LivingEntity living = entity.getEntity();
        boolean statueBefore = isStatue();
        boolean banzaBefore = statueBanza;
        boolean moved = !initialized
                || living.position().distanceToSqr(lastX, lastY, lastZ) > STATUE_MOVE_THRESHOLD_SQR;

        // 自动石化开关：关闭后不再自然进入石像（磐座右键手动石化不受影响）
        boolean autoStatueEnabled = KomainuAutoStatueAbilityInstance.isEnabled(living);

        if (statueBefore) {
            if (statueBanza) {
                // 磐座石像仅按 shift 解除：使用物品、挥动手臂等动作不打断石像状态
                if (living.isShiftKeyDown()) {
                    idleTicks = 0;
                    statueBanza = false;
                }
            } else if (!autoStatueEnabled || living.isUsingItem() || living.swinging) {
                // 普通石像维持：关闭自动石化 / 使用物品 / 挥动手臂会立即解除石像
                idleTicks = 0;
            } else if (moved) {
                idleTicks = 0;
            }
        } else {
            // 进入条件：自动石化开启、静止且不潜行（潜行静止不会进入石像状态）；自然进入为普通石像
            if (statueBanza) {
                statueBanza = false;
            }
            if (!autoStatueEnabled || living.isShiftKeyDown() || moved) {
                idleTicks = 0;
            } else if (idleTicks < STATUE_IDLE_TICKS) {
                idleTicks++;
            }
        }
        lastX = living.getX();
        lastY = living.getY();
        lastZ = living.getZ();
        initialized = true;

        boolean statueNow = isStatue();
        boolean banzaNow = isBanzaStatue();
        // 效果与物理定身仅在服务端执行
        if (statueNow && !living.level().isClientSide()) {
            // 抗性提升 II，短时长每 tick 续期，退出即失效
            living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1, true, false));
            if (banzaNow) {
                // 磐座石像物理定身：清零速度（含击退），防止被推离磐座导致状态被移动解除
                living.setDeltaMovement(Vec3.ZERO);
                living.hurtMarked = true;
                // 磐座石像缓慢回血：每 2 秒回复半颗心
                if (living.tickCount % 40 == 0 && living.getHealth() < living.getMaxHealth()) {
                    living.heal(1.0F);
                }
            }
        }
        if (statueNow != statueBefore) {
            // 状态切换：石头破坏粒子 + 破坏音效
            spawnStatueParticles(living);
            if (!living.level().isClientSide()) {
                playStatueSound(living);
            }
        }
        // 服务端状态切换后同步给客户端（玩家形态走 Changed 能力数据包）；
        // 石像期间每秒补发一次，覆盖重登后客户端尚未得知石像 / 磐座模式的情况
        if (!living.level().isClientSide() && living instanceof Player) {
            if (!initialSyncSent) {
                // 实例创建后的首次同步：同时补发石像状态与自动石化开关状态（覆盖重登场景）
                initialSyncSent = true;
                ability.setDirty(entity);
                ChangedMythicAbilities.KOMAINU_AUTO_STATUE.get().setDirty(entity);
            } else if (statueNow != statueBefore || banzaNow != banzaBefore
                    || (statueNow && living.tickCount % 20 == 0)) {
                ability.setDirty(entity);
            }
        }
    }

    @Override
    public void saveData(CompoundTag tag) {
        super.saveData(tag);
        tag.putInt("IdleTicks", idleTicks);
        tag.putBoolean("Banza", statueBanza);
        tag.putBoolean("Initialized", initialized);
    }

    @Override
    public void readData(CompoundTag tag) {
        super.readData(tag);
        idleTicks = tag.getInt("IdleTicks");
        statueBanza = tag.getBoolean("Banza");
        initialized = tag.getBoolean("Initialized");
        if (initialized) {
            // 读取端以当前实际位置作为静止基准，避免两端坐标微小差异被判定为“已移动”
            LivingEntity living = entity.getEntity();
            lastX = living.getX();
            lastY = living.getY();
            lastZ = living.getZ();
        }
    }

    @Override
    public boolean canUse() {
        return false;
    }

    @Override
    public boolean canKeepUsing() {
        return false;
    }

    @Override
    public void startUsing() {
    }

    @Override
    public void tick() {
    }

    @Override
    public void stopUsing() {
    }

    /** 石头破坏音效：进出石像均播放，服务端广播给附近玩家 */
    private static void playStatueSound(LivingEntity entity) {
        entity.level().playSound(null, entity.getX(), entity.getY() + 0.5D, entity.getZ(),
                SoundEvents.STONE_BREAK, SoundSource.PLAYERS,
                1.0F, 0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }

    /** 石头破坏粒子：服务端广播给附近玩家，客户端额外本地补一层（保证发起者自己一定能看到） */
    private static void spawnStatueParticles(LivingEntity entity) {
        BlockParticleOption option = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
        if (entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(option, entity.getX(), entity.getY() + 1.0, entity.getZ(),
                    60, 0.5, 0.9, 0.5, 0.15);
        } else {
            var random = entity.level().random;
            for (int i = 0; i < 40; i++) {
                double x = entity.getX() + (random.nextDouble() - 0.5) * 1.0;
                double y = entity.getY() + 0.4 + random.nextDouble() * 1.6;
                double z = entity.getZ() + (random.nextDouble() - 0.5) * 1.0;
                entity.level().addParticle(option, x, y, z, 0, 0, 0);
            }
        }
    }
}
