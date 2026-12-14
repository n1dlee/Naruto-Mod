package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile.Style;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

public final class BijuSurfaceHazardEntity extends Entity {
    private static final EntityDataAccessor<Byte> KIND =
            SynchedEntityData.defineId(BijuSurfaceHazardEntity.class, EntityDataSerializers.BYTE);
    private static final int ARM_TIME = 8;
    private UUID ownerId;
    private long endsAt;

    public BijuSurfaceHazardEntity(EntityType<BijuSurfaceHazardEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void ignite(ServerLevel level, TailedBeastEntity owner, Style style, Vec3 point) {
        if (style == Style.WIND) {
            return;
        }
        var hit = level.clip(new ClipContext(point.add(0, .25, 0), point.subtract(0, 3.0, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP) {
            return;
        }
        var hazard = NarutoEntities.BIJU_SURFACE_HAZARD.get().create(level);
        if (hazard == null) {
            return;
        }
        Vec3 location = hit.getLocation().add(0, .035, 0);
        hazard.setPos(location.x, location.y, location.z);
        hazard.ownerId = owner.getUUID();
        hazard.entityData.set(KIND, (byte) style.ordinal());
        hazard.endsAt = level.getGameTime() + hazard.lifetime();
        level.addFreshEntity(hazard);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(KIND, (byte) 2);
    }

    public Style style() {
        return switch (this.entityData.get(KIND)) {
            case 1 -> Style.BLUE_FIRE;
            case 3 -> Style.CORROSIVE;
            default -> Style.MOLTEN;
        };
    }

    public float radius() {
        return switch (style()) {
            case BLUE_FIRE -> 1.8f;
            case CORROSIVE -> 3.1f;
            default -> 2.5f;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (now >= endsAt) {
            this.discard();
            return;
        }
        if (tickCount % 6 == 0) {
            var motes = style() == Style.CORROSIVE ? ParticleTypes.SPORE_BLOSSOM_AIR
                    : style() == Style.BLUE_FIRE ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMOKE;
            level.sendParticles(motes, getX(), getY() + .2, getZ(), 7, radius() / 2, .15, radius() / 2, .025);
        }
        if (now >= endsAt - lifetime() + ARM_TIME && now % 10 == getId() % 10 && ownerId != null
                && level.getEntity(ownerId) instanceof TailedBeastEntity owner) {
            applyExposure(level, owner);
        }
    }

    private void applyExposure(ServerLevel level, TailedBeastEntity owner) {
        Vec3 origin = position().add(0, .22, 0);
        float radius = radius();
        AABB scope = new AABB(origin, origin).inflate(radius, 1.4, radius);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, scope, owner::canHitWithSignature)) {
            Vec3 contact = FinalChakraGeometry.nearest(victim.getBoundingBox(), origin);
            if (contact.distanceToSqr(origin) <= radius * radius && FinalChakraGeometry.clear(level, this, origin, contact)) {
                if (style() == Style.CORROSIVE) {
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 55), owner);
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 35), owner);
                } else {
                    victim.setSecondsOnFire(2);
                }
            }
        }
    }

    private int lifetime() {
        return style() == Style.CORROSIVE ? 72 : 54;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(KIND, tag.getByte("Kind"));
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        endsAt = tag.getLong("EndsAt");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putByte("Kind", this.entityData.get(KIND));
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }
        tag.putLong("EndsAt", endsAt);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
