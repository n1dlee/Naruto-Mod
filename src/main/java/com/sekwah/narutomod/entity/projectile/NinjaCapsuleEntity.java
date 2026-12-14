package com.sekwah.narutomod.entity.projectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class NinjaCapsuleEntity extends ThrowableItemProjectile {
    private static final int FLIGHT_TIMEOUT = 48;
    private long expiresAt;

    public NinjaCapsuleEntity(EntityType<? extends NinjaCapsuleEntity> type, Level level) {
        super(type, level);
    }

    public NinjaCapsuleEntity(Level level, LivingEntity owner) {
        super(NarutoEntities.NINJA_CAPSULE.get(), owner, level);
        this.expiresAt = level.getGameTime() + FLIGHT_TIMEOUT;
    }

    @Override
    protected Item getDefaultItem() {
        return NarutoItems.SMOKE_BOMB.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isRemoved() && this.level() instanceof ServerLevel level) {
            if (this.expiresAt == 0) {
                this.expiresAt = level.getGameTime() + FLIGHT_TIMEOUT;
            } else if (level.getGameTime() >= expiresAt) {
                erupt(level, this.position());
            }
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            Vec3 point = hit.getLocation();
            if (hit instanceof BlockHitResult block) {
                point = point.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(.085));
            }
            erupt(level, point);
        }
    }

    private void erupt(ServerLevel level, Vec3 point) {
        boolean poison = getItem().is(NarutoItems.POISON_BOMB.get());
        double radius = poison ? 3.4 : 4.0;
        var area = new AABB(point, point).inflate(radius);
        Entity owner = this.getOwner();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, target -> target.isAlive()
                && !target.isSpectator() && (!poison || owner != null && FinalChakraGeometry.enemy(owner, target)))) {
            Vec3 contact = FinalChakraGeometry.nearest(victim.getBoundingBox(), point);
            if (contact.distanceToSqr(point) <= radius * radius && FinalChakraGeometry.clear(level, this, point, contact)) {
                if (poison) {
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 83), owner);
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 43), owner);
                } else {
                    victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 52), owner);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 32), owner);
                }
            }
        }
        showBurst(level, point, radius, poison);
        this.discard();
    }

    private void showBurst(ServerLevel level, Vec3 point, double radius, boolean poison) {
        level.sendParticles(poison ? ParticleTypes.SPORE_BLOSSOM_AIR : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                point.x, point.y + .35, point.z, poison ? 36 : 27, radius * .45, .65, radius * .45, .04);
        level.sendParticles(poison ? ParticleTypes.FALLING_SPORE_BLOSSOM : ParticleTypes.POOF,
                point.x, point.y + .2, point.z, 16, radius * .39, .38, radius * .39, .065);
        this.playSound(poison ? SoundEvents.SLIME_SQUISH : SoundEvents.FIRE_EXTINGUISH, 1.05f, .81f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("CapsuleExpiresAt", expiresAt);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        expiresAt = tag.getLong("CapsuleExpiresAt");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
