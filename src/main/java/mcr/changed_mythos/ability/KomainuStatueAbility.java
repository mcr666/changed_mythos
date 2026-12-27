package mcr.changed_mythos.ability;

import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.Collections;

/**
 * 狛犬石像能力（自 MurmolMod 的 KomainuForm 石像状态移植）：
 * 无按键交互，被动生效；静止 5 秒自动进入石像状态，行为见 {@link KomainuStatueAbilityInstance}。
 */
public class KomainuStatueAbility extends AbstractAbility<KomainuStatueAbilityInstance> {
    private static final Collection<Component> DESCRIPTION =
            Collections.singleton(Component.translatable("ability.changed_mythos.komainu_statue.desc"));

    public KomainuStatueAbility() {
        super(KomainuStatueAbilityInstance::new);
    }

    @Override
    public boolean canUse(IAbstractChangedEntity entity) {
        return false;
    }

    @Override
    public Collection<Component> getAbilityDescription(IAbstractChangedEntity entity) {
        return DESCRIPTION;
    }
}
