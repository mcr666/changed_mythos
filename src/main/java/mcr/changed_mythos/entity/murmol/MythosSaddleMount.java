package mcr.changed_mythos.entity.murmol;

import mcr.changed_mythos.ChangedMythic;
import net.ltxprogrammer.changed.Changed;
import net.ltxprogrammer.changed.data.AccessorySlots;
import net.ltxprogrammer.changed.init.ChangedAccessorySlots;
import net.ltxprogrammer.changed.network.packet.MountTransfurPacket;
import net.ltxprogrammer.changed.util.ItemUtil;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 鞍座能力（对齐 Changed 原生 LatexTaur 的鞍座机制）：
 * <ul>
 *   <li>拥有 Changed 的 {@code changed:lower_body} 鞍槽位（槽位由
 *       {@code data/changed_mythos/accessories/entities/saddle_forms.json} 声明，
 *       原版鞍在 Changed 中已注册进 {@code changed:lower_body} 物品标签，可直接装入）；</li>
 *   <li>手持鞍右键装鞍（优先装入鞍槽位，槽位不可用时退回 Changed LatexTaur 式持久数据），
 *       潜行空手右键取鞍（掉落原鞍），装鞍后空手右键骑乘；</li>
 *   <li>变身为本形态的玩家同样可被装鞍与骑乘：Changed 的 EntityMixin 会把对兽化玩家的
 *       右键交互重定向到形态覆盖实体的 {@code mobInteract}，骑乘时服务端骑在底层玩家实体上，
 *       客户端经 Changed 原生 {@link MountTransfurPacket} 同步骑乘视觉。</li>
 * </ul>
 * 骑乘点定位（高度与后移）由 {@code mixin.MountPassengerOffsetMixin} 统一应用：
 * 高度 0.8 × 体型缩放，沿朝向后移 0.3 格。
 */
public interface MythosSaddleMount {
    /** 鞍的持久数据键（对齐 Changed LatexTaur.SADDLE_LOCATION，命名空间为本 mod）。 */
    String SADDLE_LOCATION = ChangedMythic.CMRL("saddle").toString();
    /** 骑乘点高度（格），乘以体型缩放。 */
    double RIDE_HEIGHT = 0.8D;
    /** 骑乘点沿实体朝向向后偏移（格）。 */
    double RIDE_BACK_OFFSET = 0.3D;

    /** 骑乘点高度：0.8 × 实际体型（与碰撞箱同源：BPI 体形 × 形态体型，如狰 1.2、黯忿 1.28）。 */
    default double mythosRidingOffset() {
        MurmolFormEntity self = (MurmolFormEntity) this;
        return RIDE_HEIGHT * self.getBasicPlayerInfo().getSize(self) * self.mythosScale();
    }

    /** 是否已装鞍：鞍槽位（或护甲饰品栏）中装有鞍，或存在 LatexTaur 式持久数据。 */
    default boolean mythosIsSaddled() {
        MurmolFormEntity self = (MurmolFormEntity) this;
        return ItemUtil.isWearingItem(self, Items.SADDLE).isPresent()
                || self.getPersistentData().contains(SADDLE_LOCATION);
    }

    /** 装鞍：优先装入 changed:lower_body 鞍槽位（对兽化玩家会落入其底层玩家的饰品栏），否则写入持久数据；鞍消耗 1 个。 */
    default boolean mythosEquipSaddle(ItemStack saddleStack) {
        MurmolFormEntity self = (MurmolFormEntity) this;
        if (ItemUtil.tryEquipAccessory(self, saddleStack, ChangedAccessorySlots.LOWER_BODY.get())) {
            return true;
        }
        self.getPersistentData().put(SADDLE_LOCATION, (new ItemStack(Items.SADDLE)).serializeNBT());
        saddleStack.shrink(1);
        return true;
    }

    /** 取鞍：从鞍槽位卸下并掉落原鞍，同时清除持久数据；对齐 SaddleItem 的卸鞍行为让乘客下鞍。 */
    default void mythosRemoveSaddle() {
        MurmolFormEntity self = (MurmolFormEntity) this;
        Player underlying = self.getUnderlyingPlayer();
        Entity wearer = underlying != null ? underlying : self;
        AccessorySlots.getForEntity(self).ifPresent(slots -> {
            ItemStack saddle = slots.getItem(ChangedAccessorySlots.LOWER_BODY.get()).orElse(ItemStack.EMPTY);
            if (!saddle.isEmpty()) {
                slots.setItem(ChangedAccessorySlots.LOWER_BODY.get(), ItemStack.EMPTY);
                wearer.getPassengers().forEach(Entity::stopRiding);
                wearer.spawnAtLocation(saddle);
            }
        });
        self.getPersistentData().remove(SADDLE_LOCATION);
    }

    /** 骑乘：对齐 Changed LatexTaur.doPlayerRide，兽化形态玩家由服务端骑在底层玩家实体上并广播同步包。 */
    default void mythosPlayerRide(Player player) {
        MurmolFormEntity self = (MurmolFormEntity) this;
        if (!self.level().isClientSide && player.getFirstPassenger() == null) {
            player.setYRot(self.getYRot());
            player.setXRot(self.getXRot());
            Player underlying = self.getUnderlyingPlayer();
            if (underlying == null) {
                player.startRiding(self);
            } else {
                player.startRiding(underlying);
                Changed.PACKET_HANDLER.send(PacketDistributor.ALL.noArg(),
                        new MountTransfurPacket(player.getId(), underlying.getId()));
            }
        }
    }

    /**
     * 鞍座交互入口（实体的 mobInteract 委托此方法）：
     * 潜行空手右键已装鞍目标 → 取鞍；手持鞍右键未装鞍目标 → 装鞍；
     * 未潜行右键已装鞍目标 → 骑乘；其余返回 PASS 交回原逻辑。
     */
    default InteractionResult mythosMountInteract(Player player, InteractionHand hand) {
        MurmolFormEntity self = (MurmolFormEntity) this;
        ItemStack stack = player.getItemInHand(hand);
        boolean saddled = this.mythosIsSaddled();

        if (player.isShiftKeyDown() && stack.isEmpty() && saddled) {
            if (!self.level().isClientSide) {
                this.mythosRemoveSaddle();
                self.level().playSound(null, self, SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 0.5F, 1.0F);
            }
            return InteractionResult.sidedSuccess(self.level().isClientSide);
        }

        if (!saddled && stack.is(Items.SADDLE)) {
            if (!self.level().isClientSide && this.mythosEquipSaddle(stack)) {
                self.level().playSound(null, self, SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 0.5F, 1.0F);
                self.level().gameEvent(player, GameEvent.EQUIP, self.position());
            }
            return InteractionResult.sidedSuccess(self.level().isClientSide);
        }

        if (saddled && !player.isShiftKeyDown()) {
            this.mythosPlayerRide(player);
            return InteractionResult.sidedSuccess(self.level().isClientSide);
        }

        return InteractionResult.PASS;
    }
}
