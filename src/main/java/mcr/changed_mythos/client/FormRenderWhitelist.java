package mcr.changed_mythos.client;

import mcr.changed_mythos.entity.murmol.MurmolFormEntity;
import mcr.changed_mythos.init.ChangedMythicTransfurVariants;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

/**
 * 爪尖 / 肉垫渲染白名单：仅未兽化玩家、本 mod 形态与白名单内的 Changed 系形态渲染，
 * 其余（含巨型人形胶兽如鳄鱼、双头御风）一律不渲染。
 * 白名单形态 ID（已按依赖源码注册名核实）：
 *  - changed:form_latex_leaf（胶液植物龙）/ form_latex_mimic_plant（胶液拟态植物）
 *    / form_latex_pink_deer（粉色鹿）/ form_latex_pink_wyvern（粉色翼龙）
 *  - changed_addon:form_latex_wind_cat/male（御风猫·雄性）/ form_luminara_flower_beast（流明花兽）
 *    / form_dazed_latex（迷幻胶兽）/ form_buff_dazed_latex（壮硕迷幻胶兽）
 *  - changed_creatures:form_latex_fruit_dragon_wolf（火龙果胶液狼）/ form_latex_three_month_wolf（三月狼）
 */
public final class FormRenderWhitelist {
    private static final Set<String> WHITELIST = Set.of(
            "changed:form_latex_leaf",
            "changed:form_latex_mimic_plant",
            "changed:form_latex_pink_deer",
            "changed:form_latex_pink_wyvern",
            "changed_addon:form_latex_wind_cat/male",
            "changed_addon:form_luminara_flower_beast",
            "changed_addon:form_dazed_latex",
            "changed_addon:form_buff_dazed_latex",
            "changed_creatures:form_latex_fruit_dragon_wolf",
            "changed_creatures:form_latex_three_month_wolf");

    private FormRenderWhitelist() {
    }

    /** 该实体是否允许渲染爪尖 / 肉垫。 */
    public static boolean allowed(LivingEntity entity) {
        if (entity instanceof ChangedEntity beast) {
            // 本 mod 形态实体（含其渲染的兽化玩家镜像）始终允许
            if (beast instanceof MurmolFormEntity) {
                return true;
            }
            return matchesFormId(beast.getSelfVariant());
        }
        if (entity instanceof Player player) {
            TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(player);
            if (instance == null) {
                return true; // 未兽化玩家始终允许
            }
            if (ChangedMythicTransfurVariants.isMythosVariant(instance.getParent())) {
                return true;
            }
            return matchesFormId(instance.getParent());
        }
        return false;
    }

    /** 形态 ID 是否在白名单内（null / 未知形态返回 false）。 */
    private static boolean matchesFormId(net.ltxprogrammer.changed.entity.variant.TransfurVariant<?> variant) {
        return variant != null && WHITELIST.contains(variant.getFormId().toString());
    }
}
