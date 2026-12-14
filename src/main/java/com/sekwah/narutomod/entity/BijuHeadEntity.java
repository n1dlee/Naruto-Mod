package com.sekwah.narutomod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

public final class BijuHeadEntity extends PartEntity<TailedBeastEntity> {
    BijuHeadEntity(TailedBeastEntity parent) {
        super(parent);
    }

    void place(AABB bounds) {
        var center = bounds.getCenter();
        this.setPos(center.x, bounds.minY, center.z);
        this.setBoundingBox(bounds);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || this.getParent() == entity;
    }

    @Override
    public boolean isPickable() {
        return this.getParent().isAlive();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return this.isPickable() && !this.isInvulnerableTo(source) && this.getParent().hurt(source, amount);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
