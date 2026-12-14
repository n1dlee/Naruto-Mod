package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.NarutoParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class BijuSignatureProjectile extends FinalChakraProjectile {
    private static final EntityDataAccessor<Byte> STYLE =
            SynchedEntityData.defineId(BijuSignatureProjectile.class, EntityDataSerializers.BYTE);
    private float damage;

    public enum Style {
        WIND(1.05, .82, 2.1, 0, 0xE6C587),
        BLUE_FIRE(.84, .72, 2.5, 0, 0x47A8FF),
        MOLTEN(.95, .87, 2.8, .058, 0xFF6127),
        CORROSIVE(.95, .75, 1.9, .045, 0xA6E15D);

        private final double speed;
        private final double contact;
        private final double blast;
        private final double gravity;
        private final int tint;

        Style(double speed, double contact, double blast, double gravity, int tint) {
            this.speed = speed;
            this.contact = contact;
            this.blast = blast;
            this.gravity = gravity;
            this.tint = tint;
        }

        public int tint() {
            return tint;
        }

        public double gravity() {
            return gravity;
        }
    }

    public BijuSignatureProjectile(EntityType<BijuSignatureProjectile> type, Level level) {
        super(type, level);
    }

    public BijuSignatureProjectile(TailedBeastEntity beast, Vec3 from, Vec3 axis, Style style, float damage) {
        this(NarutoEntities.BIJU_SIGNATURE_BOLT.get(), beast.level());
        this.entityData.set(STYLE, (byte) style.ordinal());
        this.damage = damage;
        fireFrom(beast, from, axis, style.gravity > 0 ? axis.length() : style.speed);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STYLE, (byte) 0);
    }

    public Style style() {
        return switch (this.entityData.get(STYLE)) {
            case 1 -> Style.BLUE_FIRE;
            case 2 -> Style.MOLTEN;
            case 3 -> Style.CORROSIVE;
            default -> Style.WIND;
        };
    }

    @Override
    protected double contactRadius() {
        return style().contact;
    }

    @Override
    protected int maxLifetime() {
        return 44;
    }

    @Override
    protected void afterTravel() {
        double gravity = style().gravity;
        if (gravity > 0) {
            this.setDeltaMovement(this.getDeltaMovement().subtract(0, gravity, 0));
        }
    }

    @Override
    protected boolean canCollideWith(LivingEntity target) {
        return this.getOwner() instanceof TailedBeastEntity owner && owner.canHitWithSignature(target);
    }

    @Override
    protected void explode(ServerLevel level, Vec3 point) {
        Style style = style();
        if (this.getOwner() instanceof TailedBeastEntity owner) {
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(point, point).inflate(style.blast), this::canCollideWith)) {
                Vec3 nearest = FinalChakraGeometry.nearest(victim.getBoundingBox(), point);
                if (nearest.distanceTo(point) <= style.blast && FinalChakraGeometry.clear(level, this, point, nearest)
                        && victim.hurt(damageSources().mobProjectile(this, owner), damage)) {
                    react(victim, point, style);
                }
            }
            BijuSurfaceHazardEntity.ignite(level, owner, style, point);
        }
        int tint = style.tint;
        var dust = new DustParticleOptions(
                new Vector3f(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f), 1.4f);
        NarutoParticles.spawnRing(level, point, style.blast, 24, dust);
        level.sendParticles(switch (style) {
                    case WIND -> ParticleTypes.CLOUD;
                    case BLUE_FIRE -> ParticleTypes.SOUL_FIRE_FLAME;
                    case MOLTEN -> ParticleTypes.FLAME;
                    case CORROSIVE -> ParticleTypes.SPORE_BLOSSOM_AIR;
                },
                point.x, point.y, point.z, 22, .7, .45, .7, .08);
        this.playSound(style == Style.WIND ? SoundEvents.ENDER_DRAGON_FLAP : SoundEvents.BLAZE_HURT, 2f, .9f);
    }

    private static void react(LivingEntity victim, Vec3 point, Style style) {
        if (style == Style.BLUE_FIRE || style == Style.MOLTEN) {
            victim.setSecondsOnFire(4);
        } else if (style == Style.WIND) {
            Vec3 away = victim.position().subtract(point);
            victim.knockback(1.1, -away.x, -away.z);
            victim.hurtMarked = true;
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("SignatureStyle", this.entityData.get(STYLE));
        tag.putFloat("SignatureDamage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(STYLE, tag.getByte("SignatureStyle"));
        float saved = tag.getFloat("SignatureDamage");
        damage = Float.isFinite(saved) ? Math.max(0, Math.min(100, saved)) : 0;
    }
}
