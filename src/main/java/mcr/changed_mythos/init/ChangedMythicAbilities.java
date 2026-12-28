package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.ability.KomainuAutoStatueAbility;
import mcr.changed_mythos.ability.KomainuStatueAbility;
import mcr.changed_mythos.ability.RiderControlAbility;
import mcr.changed_mythos.ability.SporeScatterAbility;
import net.ltxprogrammer.changed.ability.AbstractAbility;
import net.ltxprogrammer.changed.init.ChangedRegistry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 本 mod 自定义能力注册表（Changed 的 ability 注册表）。
 */
public class ChangedMythicAbilities {
    public static final DeferredRegister<AbstractAbility<?>> REGISTRY =
            ChangedRegistry.ABILITY.createDeferred(ChangedMythic.MODID);

    /** 狛犬石像：静止 5 秒自动进入石像状态（自 MurmolMod 移植）。 */
    public static final RegistryObject<AbstractAbility<?>> KOMAINU_STATUE =
            REGISTRY.register("komainu_statue", KomainuStatueAbility::new);

    /** 狛犬自动石化开关：按键切换是否允许静止 5 秒自动石化（默认开启）。 */
    public static final RegistryObject<AbstractAbility<?>> KOMAINU_AUTO_STATUE =
            REGISTRY.register("komainu_auto_statue", KomainuAutoStatueAbility::new);

    /** 苔叶兽散落孢子：在自身周围一圈随机洒落孢子花粒子。 */
    public static final RegistryObject<AbstractAbility<?>> SPORE_SCATTER =
            REGISTRY.register("spore_scatter", SporeScatterAbility::new);

    /** 骑乘接管开关：按键切换骑乘者能否完全接管本形态的控制权（默认允许；图标为原版鞍）。 */
    public static final RegistryObject<AbstractAbility<?>> RIDER_CONTROL =
            REGISTRY.register("rider_control", RiderControlAbility::new);

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }
}
