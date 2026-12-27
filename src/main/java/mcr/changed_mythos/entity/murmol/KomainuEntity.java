package mcr.changed_mythos.entity.murmol;

import mcr.changed_mythos.ability.KomainuAutoStatueAbilityInstance;
import mcr.changed_mythos.ability.KomainuStatueAbilityInstance;
import mcr.changed_mythos.init.ChangedMythicAbilities;
import mcr.changed_mythos.init.ChangedMythicEntities;
import net.ltxprogrammer.changed.ability.IAbstractChangedEntity;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PlayMessages;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * 狛犬（Komainu）—— 自 MurmolMod 移植。
 * 无属性修饰（基础生命/护甲）。
 */
public class KomainuEntity extends MurmolFormEntity {
    @Override
    protected void setAttributes(AttributeMap attributes) {
        super.setAttributes(attributes);

    }

    public KomainuEntity(EntityType<? extends KomainuEntity> type, Level level) {
        super(type, level);
        // 狛犬石像能力（自 MurmolMod 移植）：玩家形态由 TransfurVariantInstance 默认能力驱动，
        // 野外/召唤生成的狛犬实体在此登记，使 /summon 的狛犬同样具备石像状态
        registerAbility(ability -> true,
                new KomainuStatueAbilityInstance(ChangedMythicAbilities.KOMAINU_STATUE.get(), IAbstractChangedEntity.forEntity(this)));
        registerAbility(ability -> true,
                new KomainuAutoStatueAbilityInstance(ChangedMythicAbilities.KOMAINU_AUTO_STATUE.get(), IAbstractChangedEntity.forEntity(this)));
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
        return Color3.getColor("#d8d2c6");
    }

    @Override
    public Color3 getHairColor(int layer) {
        return Color3.WHITE;
    }

    public KomainuEntity(PlayMessages.SpawnEntity packet, Level world) {
        this(ChangedMythicEntities.KOMAINU.get(), world);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
