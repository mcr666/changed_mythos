package mcr.changed_mythos.client;

import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 兽化体型判定：取 ChangedEntity 自身（人形胶兽）或兽化玩家镜像实体的
 * BasicPlayerInfo 体型值；未兽化返回 1。供爪尖 / 肉垫渲染层跳过巨型形态（如鳄鱼、双头御风）。
 */
public final class ChangedBeastSize {
    private ChangedBeastSize() {
    }

    /** 是否为体型大于 1 的兽化形态（巨型人形胶兽）。 */
    public static boolean isOversized(LivingEntity entity) {
        return beastSize(entity) > 1.0F;
    }

    /** 兽化体型值：人形胶兽取自身 BPI，兽化玩家取镜像实体 BPI，未兽化返回 1。 */
    public static float beastSize(LivingEntity entity) {
        if (entity instanceof ChangedEntity beast) {
            return beast.getBasicPlayerInfo().getSize(beast);
        }
        if (entity instanceof Player player) {
            TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(player);
            ChangedEntity mirror = instance == null ? null : instance.getChangedEntity();
            return mirror == null ? 1.0F : mirror.getBasicPlayerInfo().getSize(mirror);
        }
        return 1.0F;
    }
}
