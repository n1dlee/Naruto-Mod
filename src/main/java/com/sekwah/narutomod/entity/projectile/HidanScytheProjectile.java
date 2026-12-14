package com.sekwah.narutomod.entity.projectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.item.weapons.HidanScytheItem;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.network.NetworkHooks;

import java.util.function.Consumer;

public final class HidanScytheProjectile extends Projectile {
    public static final int MAX_TICKS = 43;
    private static final int OUTBOUND_TICKS = 14;
    private static final EntityDataAccessor<Integer> OWNER_RENDER_ID =
            SynchedEntityData.defineId(HidanScytheProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OFF_HAND =
            SynchedEntityData.defineId(HidanScytheProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RETURNING =
            SynchedEntityData.defineId(HidanScytheProjectile.class, EntityDataSerializers.BOOLEAN);
    private long expires;
    private Consumer<LivingEntity> onCut;

    public HidanScytheProjectile(EntityType<HidanScytheProjectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public HidanScytheProjectile(LivingEntity owner, InteractionHand hand, Vec3 position, Vec3 direction) {
        this(NarutoEntities.HIDAN_SCYTHE_FLIGHT.get(), owner.level());
        this.setOwner(owner);
        this.setPos(position.x, position.y, position.z);
        this.setDeltaMovement(direction.normalize().scale(1.47));
        this.entityData.set(OWNER_RENDER_ID, owner.getId());
        this.entityData.set(OFF_HAND, hand == InteractionHand.OFF_HAND);
        this.expires = owner.level().getGameTime() + MAX_TICKS;
    }

    public void onCut(Consumer<LivingEntity> listener) {
        this.onCut = listener;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(OWNER_RENDER_ID, 0);
        this.entityData.define(OFF_HAND, false);
        this.entityData.define(RETURNING, false);
    }

    public LivingEntity renderingOwner() {
        return this.level().getEntity(this.entityData.get(OWNER_RENDER_ID)) instanceof LivingEntity owner ? owner : null;
    }

    public Vec3 tetherAnchor(LivingEntity owner, float partial) {
        Vec3 forward = owner.getViewVector(partial);
        Vec3 sideways = new Vec3(forward.z, 0, -forward.x).normalize();
        boolean right = (owner.getMainArm() == HumanoidArm.RIGHT) != this.entityData.get(OFF_HAND);
        return owner.getEyePosition(partial).add(sideways.scale(right ? .32 : -.32)).add(forward.scale(.24)).add(0, -.29, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            Vec3 next = this.position().add(this.getDeltaMovement());
            this.setPos(next.x, next.y, next.z);
            return;
        }
        if (!(this.getOwner() instanceof LivingEntity owner) || !owner.isAlive()) {
            this.discard();
            return;
        }
        if (level.getGameTime() >= expires) {
            end(owner);
            return;
        }
        this.entityData.set(OWNER_RENDER_ID, owner.getId());
        long age = level.getGameTime() + MAX_TICKS - expires;
        if (age >= OUTBOUND_TICKS || this.distanceToSqr(owner) > 22 * 22) {
            this.entityData.set(RETURNING, true);
        }
        if (this.entityData.get(RETURNING)) {
            retract(level, owner);
        } else {
            advance(level, owner);
        }
    }

    private void advance(ServerLevel level, LivingEntity owner) {
        Vec3 from = position();
        Vec3 destination = from.add(getDeltaMovement());
        if (!FinalChakraGeometry.loaded(level, from, destination)) {
            end(owner);
            return;
        }
        var block = level.clip(new ClipContext(from, destination, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 limit = block.getLocation();
        var target = ProjectileUtil.getEntityHitResult(level, this, from, limit, new AABB(from, limit).inflate(.7),
                candidate -> candidate instanceof LivingEntity living && FinalChakraGeometry.enemy(owner, living), .35f);
        if (target != null && !FinalChakraGeometry.clear(level, this, target.getLocation(),
                FinalChakraGeometry.nearest(target.getEntity().getBoundingBox(), target.getLocation()))) {
            target = null;
        }
        HitResult impact = target != null && (block.getType() == HitResult.Type.MISS
                || from.distanceToSqr(target.getLocation()) < from.distanceToSqr(limit)) ? target : block;
        if (impact.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, impact)) {
            if (this.isRemoved()) {
                return;
            }
            if (impact instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity victim
                    && victim.hurt(damageSources().mobProjectile(this, owner), owner instanceof Player ? 8 : 12)) {
                if (this.onCut != null) {
                    this.onCut.accept(victim);
                }
            }
            Vec3 stop = impact.getLocation().subtract(getDeltaMovement().normalize().scale(.06));
            this.setPos(stop.x, stop.y, stop.z);
            this.entityData.set(RETURNING, true);
            this.playSound(SoundEvents.CHAIN_HIT, 1.25f, .73f);
        } else if (!this.isRemoved()) {
            this.setPos(destination.x, destination.y, destination.z);
        }
    }

    private void retract(ServerLevel level, LivingEntity owner) {
        Vec3 delta = tetherAnchor(owner, 1).subtract(this.position());
        if (delta.lengthSqr() < 3.2 || delta.lengthSqr() > 34 * 34) {
            end(owner);
            return;
        }
        Vec3 motion = delta.normalize().scale(1.85);
        Vec3 next = this.position().add(motion);
        if (!FinalChakraGeometry.clear(level, this, this.position(), next)) {
            end(owner);
            return;
        }
        this.setDeltaMovement(motion);
        this.hasImpulse = true;
        this.setPos(next.x, next.y, next.z);
    }

    private void end(LivingEntity owner) {
        if (owner instanceof Player player) {
            player.getInventory().items.forEach(stack -> HidanScytheItem.clear(stack, getUUID()));
        } else {
            HidanScytheItem.clear(owner.getMainHandItem(), getUUID());
        }
        HidanScytheItem.clear(owner.getOffhandItem(), getUUID());
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("Expires", expires);
        tag.putBoolean("Returning", this.entityData.get(RETURNING));
        tag.putBoolean("OffHand", this.entityData.get(OFF_HAND));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.expires = tag.getLong("Expires");
        this.entityData.set(RETURNING, tag.getBoolean("Returning"));
        this.entityData.set(OFF_HAND, tag.getBoolean("OffHand"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
