package mcr.changed_mythos.ability;

import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.Collections;

/**
 * 狛犬「自动石化」开关能力（INSTANT 切换）：
 * 开启时狛犬静止 5 秒自动进入石像状态（原版 MurmolMod 行为，默认开启）；
 * 关闭后不再自动石化，但仍可右键磐座手动进入磐座石像。
 */
public class KomainuAutoStatueAbility extends AbstractAbility<KomainuAutoStatueAbilityInstance> {
    private static final Collection<Component> DESCRIPTION =
            Collections.singleton(Component.translatable("ability.changed_mythos.komainu_auto_statue.desc"));

    public KomainuAutoStatueAbility() {
        super(KomainuAutoStatueAbilityInstance::new);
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
        return Component.translatable(KomainuAutoStatueAbilityInstance.isEnabled(entity.getEntity())
                ? "ability.changed_mythos.komainu_auto_statue.enabled"
                : "ability.changed_mythos.komainu_auto_statue.disabled");
    }
}
