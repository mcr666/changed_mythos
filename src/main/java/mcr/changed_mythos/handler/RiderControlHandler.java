package mcr.changed_mythos.handler;

import mcr.changed_mythos.ability.RiderControlAbilityInstance;
import mcr.changed_mythos.entity.murmol.MythosSaddleMount;
import mcr.changed_mythos.mixin.LivingEntityJumpAccessor;
import mcr.changed_mythos.network.RiderControlNetwork;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.ltxprogrammer.changed.util.ItemUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 骑乘接管核心逻辑（对齐 ssc-extras 的 DrakeRiding，仅处理「兽化玩家载具」场景；
 * 野生形态实体载具由 {@code MurmolFormEntity} 的原生 travelRidden 覆写处理）：
 * <ol>
 *   <li>骑手客户端每 tick 采集移动输入并经 {@code RiderControlNetwork} 发送 C2S 输入包；</li>
 *   <li>服务端校验（骑手为首个乘客、载具为已装鞍的狰/黯忿形态玩家、接管能力开启）后按载具存储输入，
 *       并把输入转发给被接管玩家本人的客户端做移动预测；</li>
 *   <li>服务端与被接管玩家客户端双侧在 {@code Player#travel}（PlayerTravelMixin）中按骑手输入行驶：
 *       朝向跟随骑手视角、地面跳跃，行驶方向向量对齐 ssc-extras（横移 ×0.5、倒退 ×0.25），
 *       双侧计算一致因此不会产生位置回弹；</li>
 *   <li>输入 20 tick 内无更新则自动过期，控制权交还被接管玩家。</li>
 * </ol>
 */
public final class RiderControlHandler {
    /** 骑手输入快照（yaw 为骑手视角水平朝向） */
    public record Input(float sideways, float forward, boolean jump, float yaw, long tick, int riderId) {
        public boolean moving() {
            return Math.abs(sideways) > 1.0E-3F || Math.abs(forward) > 1.0E-3F || jump;
        }
    }

    /** 输入有效期（tick）：超时自动交还控制权（对齐 ssc-extras 的 20 tick 容忍） */
    private static final long VALID_TICKS = 20;

    /** 服务端：按被骑乘的形态玩家存储骑手输入 */
    private static final Map<Player, Input> SERVER_INPUTS = new WeakHashMap<>();
    /** 被接管玩家本人的客户端：存储服务端转发的骑手输入（预测用） */
    private static volatile Input clientInput;

    private RiderControlHandler() {
    }

    // ===== 客户端预测输入（由 S2C 转发包写入） =====

    public static void setClientInput(Input input) {
        clientInput = input;
    }

    // ===== 接管判定 =====

    /** 玩家是否变身为本 mod 的鞍座形态（狰 / 黯忿） */
    public static boolean isMountFormPlayer(Player player) {
        TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariantSafe(player).orElse(null);
        return instance != null && instance.getChangedEntity() instanceof MythosSaddleMount;
    }

    /** 形态玩家是否已装鞍（changed:lower_body 鞍槽位饰品或 LatexTaur 式持久数据） */
    public static boolean isMountSaddled(Player player) {
        return ItemUtil.isWearingItem(player, Items.SADDLE).isPresent()
                || player.getPersistentData().contains(MythosSaddleMount.SADDLE_LOCATION);
    }

    /** 骑乘者能否完全接管该形态玩家：目标存活、骑手为存活非旁观玩家、已装鞍、接管能力开启 */
    public static boolean canControl(Player mountPlayer, LivingEntity rider) {
        return mountPlayer.isAlive()
                && rider instanceof Player player && player.isAlive() && !player.isSpectator()
                && isMountFormPlayer(mountPlayer)
                && isMountSaddled(mountPlayer)
                && RiderControlAbilityInstance.isEnabled(mountPlayer);
    }

    /**
     * 服务端收到骑手输入（RiderInputPacket，主线程调用）：校验后按载具存储，
     * 并转发给被接管玩家本人的客户端做移动预测。
     */
    public static void acceptRiderInput(Player rider, float sideways, float forward, boolean jump, float yaw) {
        if (!Float.isFinite(sideways) || !Float.isFinite(forward) || !Float.isFinite(yaw)) {
            return;
        }
        Entity vehicle = rider.getVehicle();
        if (!(vehicle instanceof Player mountPlayer) || mountPlayer.getFirstPassenger() != rider) {
            return;
        }
        if (!canControl(mountPlayer, rider)) {
            return;
        }
        Input input = new Input(Mth.clamp(sideways, -1.0F, 1.0F), Mth.clamp(forward, -1.0F, 1.0F),
                jump, Mth.wrapDegrees(yaw), mountPlayer.level().getGameTime(), rider.getId());
        SERVER_INPUTS.put(mountPlayer, input);
        if (mountPlayer instanceof ServerPlayer serverMount) {
            RiderControlNetwork.sendMountInput(serverMount, input);
        }
    }

    /**
     * 在 Player#travel 中应用骑手输入（PlayerTravelMixin 调用；服务端与被接管玩家本人客户端双侧生效）：
     * 朝向跟随骑手视角、地面跳跃，返回替代原移动向量的骑手输入向量。
     * 无新鲜输入 / 未通过校验时原样返回，控制权保留给被接管玩家。
     */
    public static Vec3 playerTravel(Player self, Vec3 own) {
        boolean client = self.level().isClientSide;
        // 客户端仅本地玩家（即被接管者本人）应用预测，其余远程玩家靠位置同步
        if (client && !self.isLocalPlayer()) {
            return own;
        }
        Input input = client ? clientInput : SERVER_INPUTS.get(self);
        if (input == null) {
            return own;
        }
        if (self.level().getGameTime() - input.tick() > VALID_TICKS) {
            if (!client) {
                SERVER_INPUTS.remove(self);
            }
            return own;
        }
        if (!client) {
            Entity rider = self.getFirstPassenger();
            if (!(rider instanceof Player player) || rider.getId() != input.riderId()
                    || !canControl(self, player)) {
                return own;
            }
        }
        self.setYRot(input.yaw());
        self.setYHeadRot(input.yaw());
        self.yBodyRot = input.yaw();
        if (input.jump() && self.onGround()) {
            ((LivingEntityJumpAccessor) self).changedMythos$invokeJumpFromGround();
        }
        return new Vec3(input.sideways() * 0.5F, own.y,
                input.forward() < 0 ? input.forward() * 0.25F : input.forward());
    }
}
