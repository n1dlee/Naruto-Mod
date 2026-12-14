package com.sekwah.narutomod.entity.projectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.sounds.NarutoSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

public class KunaiEntity extends NoArrowAbstractArrow {
    private static final EntityDataAccessor<Boolean> THREE_PRONG =
            SynchedEntityData.defineId(KunaiEntity.class, EntityDataSerializers.BOOLEAN);

    public KunaiEntity(EntityType<? extends KunaiEntity> type, Level worldIn) {
        super(type, worldIn);
    }

    public KunaiEntity(Level worldIn, LivingEntity shooter) {
        super(NarutoEntities.KUNAI.get(), shooter, worldIn);
    }

    public boolean anchorsFlameWire(LivingEntity owner) {
        return this.isAlive() && this.inGround && this.getOwner() == owner && this.getType() == NarutoEntities.KUNAI.get();
    }

    public KunaiEntity(EntityType<? extends KunaiEntity> kunaiEntityEntityType, LivingEntity shooter, Level worldIn) {
        super(kunaiEntityEntityType, shooter, worldIn);
    }

    public KunaiEntity(Level level, double x, double y, double z) {
        super(NarutoEntities.KUNAI.get(), x, y, z, level);
    }

    public KunaiEntity(EntityType<ExplosiveKunaiEntity> type, double x, double y, double z, Level level) {
        super(type, x, y, z, level);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return NarutoSounds.KUNAI_THUD.get();
    }

    @Override
    public void setSoundEvent(SoundEvent pSound) {
        super.setSoundEvent(this.getDefaultHitGroundSoundEvent());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(THREE_PRONG, false);
    }

    public boolean isThreeProng() {
        return this.entityData.get(THREE_PRONG);
    }

    public void setThreeProng(boolean threeProng) {
        this.entityData.set(THREE_PRONG, threeProng);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isThreeProng()) {
            tag.putBoolean("ThreeProng", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setThreeProng(tag.getBoolean("ThreeProng"));
    }

    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(isThreeProng() ? NarutoItems.THREE_PRONG_KUNAI.get() : NarutoItems.KUNAI.get());
    }
}
