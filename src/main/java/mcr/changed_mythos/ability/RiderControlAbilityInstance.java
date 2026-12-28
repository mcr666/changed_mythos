package mcr.changed_mythos.ability;

import mcr.changed_mythos.init.ChangedMythicAbilities;
import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.AbstractAbilityInstance;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 骑乘接管开关的能力实例：保存开关状态并同步给客户端。
 * 服务端为权威端——按键后在服务端翻转并通过 ability.setDirty 广播；客户端只接收同步结果。
 * 默认开启（允许骑乘者在装鞍后完全接管控制权），关闭则骑乘者仅能乘坐、无法操控。
 */
public class RiderControlAbilityInstance extends AbstractAbilityInstance {
    /** 是否允许骑乘者完全接管控制权（默认允许） */
    private boolean enabled = true;

    public RiderControlAbilityInstance(AbstractAbility<?> ability, IAbstractChangedEntity entity) {
        super(ability, entity);
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** 获取实体身上的骑乘接管开关能力实例，非鞍座形态返回 null。 */
    public static RiderControlAbilityInstance get(LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        AbstractAbilityInstance instance = AbstractAbility.getAbilityInstance(entity, ChangedMythicAbilities.RIDER_CONTROL.get());
        return instance instanceof RiderControlAbilityInstance toggle ? toggle : null;
    }

    /** 骑乘接管是否开启；无能力实例（野生实体 / 旧存档）时默认开启。 */
    public static boolean isEnabled(LivingEntity entity) {
        RiderControlAbilityInstance instance = get(entity);
        return instance == null || instance.enabled;
    }

    @Override
    public void startUsing() {
        // 服务端权威：翻转开关并同步客户端（客户端本地按键队列也会触发一次 startUsing，这里直接忽略）
        if (entity.getLevel().isClientSide) {
            return;
        }
        enabled = !enabled;
        ability.setDirty(entity);
        if (entity.getEntity() instanceof Player player) {
            player.displayClientMessage(Component.translatable(enabled
                    ? "ability.changed_mythos.rider_control.enable"
                    : "ability.changed_mythos.rider_control.disable"), true);
        }
    }

    @Override
    public void saveData(CompoundTag tag) {
        super.saveData(tag);
        tag.putBoolean("Enabled", enabled);
    }

    @Override
    public void readData(CompoundTag tag) {
        super.readData(tag);
        // 旧数据无 Enabled 字段时默认开启
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean canKeepUsing() {
        return false;
    }

    @Override
    public void tick() {
    }

    @Override
    public void stopUsing() {
    }
}
