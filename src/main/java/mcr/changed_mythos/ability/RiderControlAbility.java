package mcr.changed_mythos.ability;

import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.Collections;

/**
 * 骑乘接管开关能力（INSTANT 切换，图标为原版鞍）：
 * 开启时（默认）骑乘者在装鞍后可完全接管本形态的控制权——移动方向、跳跃与朝向；
 * 关闭后骑乘者仅能乘坐、无法操控。
 * 玩家载具的接管实现对齐 ssc-extras 的 DrakeRiding（骑手客户端发送输入 → 服务端与被接管玩家客户端按输入行驶）；
 * 野生形态实体载具复用 1.20.1 原生 travelRidden 通用骑乘转向机制。
 */
public class RiderControlAbility extends AbstractAbility<RiderControlAbilityInstance> {
    private static final Collection<Component> DESCRIPTION =
            Collections.singleton(Component.translatable("ability.changed_mythos.rider_control.desc"));

    public RiderControlAbility() {
        super(RiderControlAbilityInstance::new);
    }

    @Override
    public boolean canUse(IAbstractChangedEntity entity) {
        return true;
    }

    @Override
    public UseType getUseType(IAbstractChangedEntity entity) {
        return UseType.INSTANT;
    }

    @Override
    public int getCoolDown(IAbstractChangedEntity entity) {
        return 10;
    }

    @Override
    public Collection<Component> getAbilityDescription(IAbstractChangedEntity entity) {
        return DESCRIPTION;
    }

    @Override
    public Component getSelectedDisplayText(IAbstractChangedEntity entity) {
        return Component.translatable(RiderControlAbilityInstance.isEnabled(entity.getEntity())
                ? "ability.changed_mythos.rider_control.enabled"
                : "ability.changed_mythos.rider_control.disabled");
    }
}
