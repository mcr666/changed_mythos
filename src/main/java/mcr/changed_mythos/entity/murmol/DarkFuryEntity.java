package mcr.changed_mythos.entity.murmol;

import mcr.changed_mythos.init.ChangedMythicEntities;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.Gender;
import net.ltxprogrammer.changed.entity.HairStyle;
import net.ltxprogrammer.changed.entity.TransfurCause;
import net.ltxprogrammer.changed.entity.TransfurMode;
import net.ltxprogrammer.changed.init.ChangedAttributes;
import net.ltxprogrammer.changed.util.Color3;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PlayMessages;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * 黯忿（Dark Fury）—— 自 MurmolMod 移植。
 * Murmol 属性修饰：生命 +10、护甲 +4、体型 +0.6、攻击 +1.5、击退 +0.5、移速 +0.01。
 */
public class DarkFuryEntity extends MurmolFormEntity {
    /** 飞行耐力上限（秒），与 Changed 背翼飞行胶兽的创造飞行节点加成一致。 */
    public static AttributeSupplier.Builder createDarkFuryAttributes() {
        return ChangedEntity.createLatexAttributes()
                .add(ChangedAttributes.MAX_FLIGHT_STAMINA.get(), 8.0D);
    }

    @Override
    protected void setAttributes(AttributeMap attributes) {
        super.setAttributes(attributes);
        Objects.requireNonNull(attributes.getInstance(Attributes.MAX_HEALTH)).setBaseValue(34.0);
        Objects.requireNonNull(attributes.getInstance(Attributes.ARMOR)).setBaseValue(8.0);
        Objects.requireNonNull(attributes.getInstance(ChangedAttributes.SCALE.get())).setBaseValue(1.6);
        Objects.requireNonNull(attributes.getInstance(Attributes.ATTACK_DAMAGE)).setBaseValue(4.5);
        Objects.requireNonNull(attributes.getInstance(Attributes.ATTACK_KNOCKBACK)).setBaseValue(0.5);
        Objects.requireNonNull(attributes.getInstance(Attributes.MOVEMENT_SPEED)).setBaseValue(1.1);
        Objects.requireNonNull(attributes.getInstance(ChangedAttributes.MAX_FLIGHT_STAMINA.get())).setBaseValue(8.0);
    }

    public DarkFuryEntity(EntityType<? extends DarkFuryEntity> type, Level level) {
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
        return Color3.getColor("#3b1f52");
    }

    @Override
    public Color3 getHairColor(int layer) {
        return Color3.WHITE;
    }

    public DarkFuryEntity(PlayMessages.SpawnEntity packet, Level world) {
        this(ChangedMythicEntities.DARK_FURY.get(), world);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
