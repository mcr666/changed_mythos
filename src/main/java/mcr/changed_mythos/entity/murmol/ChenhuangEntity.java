package mcr.changed_mythos.entity.murmol;

import mcr.changed_mythos.init.ChangedMythicEntities;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.Gender;
import net.ltxprogrammer.changed.entity.HairStyle;
import net.ltxprogrammer.changed.entity.TransfurCause;
import net.ltxprogrammer.changed.entity.TransfurMode;
import net.ltxprogrammer.changed.util.Color3;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PlayMessages;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * 乘黄（Chenhuang）—— 自 MurmolMod 移植的神话形态。
 * Murmol 属性修饰：生命 +4、击退 +0.5、护甲 +2（此处换算为基础值）。
 * 祭品（唤灵台，留作后续）：金苹果、芒果、糖、蜂蜜瓶。
 */
public class ChenhuangEntity extends MurmolFormEntity {
    @Override
    protected void setAttributes(AttributeMap attributes) {
        super.setAttributes(attributes);
        Objects.requireNonNull(attributes.getInstance(Attributes.MAX_HEALTH)).setBaseValue(30.0);
        Objects.requireNonNull(attributes.getInstance(Attributes.ATTACK_KNOCKBACK)).setBaseValue(0.5);
        Objects.requireNonNull(attributes.getInstance(Attributes.ARMOR)).setBaseValue(3.0);
    }

    public ChenhuangEntity(EntityType<? extends ChenhuangEntity> type, Level level) {
        super(type, level);
    }

    public Gender getGender() {
        return Gender.MALE;
    }

    @Override
    public TransfurMode getTransfurMode() {
        return TransfurMode.NONE;
    }

    @Override
    public HairStyle getDefaultHairStyle() {
        return HairStyle.BALD.get();
    }

    public @Nullable List<HairStyle> getValidHairStyles() {
        return HairStyle.Collection.getAll();
    }

    public Color3 getTransfurColor(TransfurCause cause) {
        return Color3.getColor("#e8c34a");
    }

    @Override
    public Color3 getHairColor(int layer) {
        return Color3.WHITE;
    }

    public ChenhuangEntity(PlayMessages.SpawnEntity packet, Level world) {
        this(ChangedMythicEntities.CHEN_HUANG.get(), world);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
