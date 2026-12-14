package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.BijuChakraReserve;
import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.entity.goal.TailedBeastSignature.Move;
import com.sekwah.narutomod.entity.jutsuprojectile.TailedBeastBombEntity;
import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.sounds.NarutoSounds;
import com.sekwah.narutomod.util.BijudamaProfile;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.NarutoParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;

/**
 * How a tailed beast fights.
 *
 * Same two-menu shape as {@link BossJutsuGoal}, for the same hard-won reason: these run
 * MeleeAttackGoal as well, so any rotation written as a chain of "distance >" guards would
 * collapse onto its last branch the moment the beast closed. Each species gets one complete
 * close menu and one complete ranged menu.
 *
 * A committed signature or Bijudama holds the movement goal until it resolves.
 */
public class TailedBeastJutsuGoal extends Goal {

    private static final double MAX_RANGE = 40.0;
    private static final double CLOSE_RANGE = 10.0;

    /** Ticks the sphere gathers before it is thrown. */
    private static final int BIJUDAMA_CHARGE = BijudamaProfile.WINDUP;
    /** Rough one-in-N chance the beast opens with a Bijudama rather than its species kit. */
    private static final int BIJUDAMA_ODDS = 4;
    private static final int KIT_COST = 400;

    private static final DustParticleOptions SAND_TAN =
            new DustParticleOptions(new Vector3f(0.80F, 0.72F, 0.45F), 1.3F);

    private final TailedBeastEntity beast;
    private final TailedBeastSignature signature;
    private int cooldown = 40;

    private boolean charging;
    private int chargeTicks;
    /** Snapshot of the beast's hurt clock, so a hit landing mid-charge is detectable. */
    private int hurtStampAtChargeStart;

    public TailedBeastJutsuGoal(TailedBeastEntity beast) {
        this.beast = beast;
        this.signature = new TailedBeastSignature(beast);
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (com.sekwah.narutomod.events.AdamantineChainEvents.sealed(this.beast)) {
            return false;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        LivingEntity target = this.beast.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = this.beast.distanceTo(target);
        if (distance > MAX_RANGE || !this.beast.canUseChakra(KIT_COST)) {
            return false;
        }
        return distance < CLOSE_RANGE || this.beast.getSensing().hasLineOfSight(target);
    }

    /**
     * The wind-up is the counterplay, so it has to be possible to actually take it away.
     *
     * Only checking that the target is alive meant neither advertised window existed: you
     * could break line of sight, run behind a hill, close to point blank or hit the beast in
     * the mouth and the sphere still went off. Three things end a charge now - losing sight
     * of the target, the target getting outside the beast's reach, and the beast being hurt
     * while it gathers. The last one is what makes hitting it during the wind-up mean
     * something rather than being a worse choice than backing off.
     */
    @Override
    public boolean canContinueToUse() {
        if (this.signature.active()) {
            return !com.sekwah.narutomod.events.AdamantineChainEvents.sealed(this.beast);
        }
        if (!this.charging) {
            return false;
        }
        if (com.sekwah.narutomod.events.AdamantineChainEvents.sealed(this.beast)) {
            interrupt();
            return false;
        }
        LivingEntity target = this.beast.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (this.beast.getHurtCount() != this.hurtStampAtChargeStart) {
            interrupt();
            return false;
        }
        if (this.beast.distanceTo(target) > MAX_RANGE) {
            interrupt();
            return false;
        }
        if (!this.beast.getSensing().hasLineOfSight(target)) {
            interrupt();
            return false;
        }
        return true;
    }

    private void interrupt() {
        this.charging = false;
        this.chargeTicks = 0;
        this.cooldown = 40;
        this.beast.finishChakra(false);
        this.beast.setBijudamaCharge(0);
        var shape = this.chargeShape(this.mouthPosition(), this.beast.getLookAngle());
        FinalChakraEffects.emit(this.beast, Phase.BIJU_CHARGE_BREAK, shape);
        FinalChakraEffects.sound(this.beast, shape, NarutoSounds.BIJU_ABORT.get(), 1.5f, 0.95f);
    }

    @Override
    public void start() {
        LivingEntity target = this.beast.getTarget();
        if (target == null) {
            return;
        }
        this.beast.getLookControl().setLookAt(target, 30f, 30f);
        this.charging = false;
        this.chargeTicks = 0;

        double distance = this.beast.distanceTo(target);
        // A wounded beast reaches for the Bijudama more often, and throws a bigger one.
        //
        // Rolled at every range on purpose. Gating it on "distance > CLOSE_RANGE" is the exact
        // mistake that made half the boss kits unreachable: these beasts run MeleeAttackGoal
        // too, so they close and stay closed, and a technique behind a far-range guard is a
        // technique that never happens. Point blank is fine here - the two-second wind-up is
        // the counterplay, not the distance.
        int odds = Math.max(2, BIJUDAMA_ODDS - this.beast.getRage());
        if (this.beast.getRandom().nextInt(odds) == 0 && this.beast.reserveChakra(BijuChakraReserve.BOMB_COST)) {
            this.beginBijudama();
            return;
        }
        Move move = selectSignature(distance);
        if (move != null && this.signature.start(move, target)) {
            this.cooldown = 44;
            return;
        }
        if (distance >= CLOSE_RANGE || !this.beast.getSensing().hasLineOfSight(target)) {
            this.cooldown = 12;
            return;
        }
        if (!this.beast.reserveChakra(KIT_COST)) {
            return;
        }
        this.beast.finishChakra(true);
        this.cooldown = 44;
        if (this.beast.getVariant() == TailedBeastVariant.SHUKAKU) {
            sandSlam();
        } else {
            rake(target);
        }
    }

    private Move selectSignature(double distance) {
        return switch (this.beast.getVariant()) {
            case SHUKAKU -> distance >= 5 || this.beast.getRandom().nextBoolean() ? Move.AIR_BULLET : null;
            case MATATABI -> distance >= 5 || this.beast.getRandom().nextBoolean() ? Move.BLUE_FLAME : null;
            case ISOBU -> distance <= 23 ? Move.SHELL_ROLL : null;
            case KOKUO -> distance <= 24 ? Move.STEAM_RAM : null;
            case SON_GOKU -> distance >= 7 && distance <= 34 ? Move.LAVA_THROW : null;
            case SAIKEN -> distance <= 32 ? Move.ACID_LOB : null;
            case CHOMEI -> distance <= 27 ? Move.SCALE_DIVE : null;
            case GYUKI -> distance <= 19 ? Move.TENTACLE_SWEEP : null;
            case KURAMA -> distance <= 28 ? Move.FOX_ROAR : null;
        };
    }


    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.signature.active()) {
            this.signature.tick();
            return;
        }
        if (!this.charging) {
            return;
        }
        LivingEntity target = this.beast.getTarget();
        if (target == null || !canContinueToUse()) {
            if (this.charging) {
                interrupt();
            }
            return;
        }
        this.beast.getLookControl().setLookAt(target, 30f, 30f);
        this.beast.getNavigation().stop();
        this.chargeTicks++;
        this.beast.setBijudamaCharge((float) this.chargeTicks / BIJUDAMA_CHARGE);
        if (this.chargeTicks >= BIJUDAMA_CHARGE) {
            fireBijudama(target);
        }
    }

    @Override
    public void stop() {
        this.signature.stop();
        if (this.charging) {
            interrupt();
        }
    }

    private void beginBijudama() {
        this.charging = true;
        this.chargeTicks = 0;
        this.beast.setBijudamaCharge(0.01f);
        this.hurtStampAtChargeStart = this.beast.getHurtCount();
        var shape = chargeShape(mouthPosition(), this.beast.getLookAngle());
        FinalChakraEffects.sound(this.beast, shape, NarutoSounds.BIJU_BUILD.get(), 2.2f, 0.94f);
    }

    private void fireBijudama(LivingEntity target) {
        Vec3 mouth = this.mouthPosition();
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(mouth).normalize();
        if (!(this.beast.level() instanceof ServerLevel level) || aim.lengthSqr() < 0.1
                || !FinalChakraGeometry.clear(level, this.beast, this.beast.getEyePosition(), mouth)
                || !FinalChakraGeometry.clear(level, this.beast, mouth, mouth.add(aim.scale(0.8)))) {
            interrupt();
            return;
        }
        var shape = chargeShape(mouth, aim);
        var bomb = new TailedBeastBombEntity(this.beast, mouth, aim, this.beast.getVariant(), shape.size());
        if (!level.addFreshEntity(bomb)) {
            interrupt();
            return;
        }
        this.charging = false;
        this.beast.finishChakra(true);
        this.beast.setBijudamaCharge(0);
        this.beast.kickBijudama();
        FinalChakraEffects.emit(this.beast, Phase.BIJU_FIRE, shape);
        FinalChakraEffects.sound(this.beast, shape, NarutoSounds.BIJU_LAUNCH.get(), 2.6f, 0.91f);
        this.cooldown = 150 - this.beast.getRage() * 20;
    }

    private Shape chargeShape(Vec3 at, Vec3 axis) {
        var variant = this.beast.getVariant();
        var tint = variant.getChakraColour();
        return new Shape(at, axis, BijudamaProfile.radius(variant, this.beast.getRage()),
                FinalChakraEffects.rgb(tint.x(), tint.y(), tint.z()));
    }

    private Vec3 mouthPosition() {
        return this.beast.bijuMouth();
    }

    private void sandSlam() {
        if (!(this.beast.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 centre = this.beast.position();
        double reach = 6 + this.beast.getBbWidth() * .5;
        var scope = new AABB(centre, centre).inflate(reach, 3.0, reach);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, scope, this.beast::canHitWithSignature)) {
            Vec3 contact = FinalChakraGeometry.nearest(victim.getBoundingBox(), centre);
            if (contact.distanceTo(centre) > reach
                    || !FinalChakraGeometry.clear(level, this.beast, centre.add(0, .6, 0), contact.add(0, .1, 0))
                    || !victim.hurt(this.beast.damageSources().mobAttack(this.beast), this.attack())) {
                continue;
            }
            Vec3 away = victim.position().subtract(centre);
            victim.knockback(1.1, -away.x, -away.z);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35), this.beast);
            victim.hurtMarked = true;
        }
        NarutoParticles.spawnRing(level, centre.add(0, .1, 0), reach, 40, SAND_TAN);
        level.sendParticles(ParticleTypes.CLOUD, centre.x, centre.y, centre.z, 15, 3, .3, 3, .09);
        this.beast.playSound(SoundEvents.GENERIC_EXPLODE, 2.4f, .6f);
    }

    private void rake(LivingEntity target) {
        if (this.beast.distanceTo(target) > 3 + this.beast.getBbWidth() * .5
                || !this.beast.canHitWithSignature(target)
                || !target.hurt(this.beast.damageSources().mobAttack(this.beast), this.attack() * 1.3f)) {
            return;
        }
        if (this.beast.level() instanceof ServerLevel level) {
            NarutoParticles.spawnBurst(level, target.getBoundingBox().getCenter(), 18, .7, NarutoParticles.METAL_GRAY);
        }
        this.beast.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0f, .65f);
    }

    private float attack() {
        return (float) this.beast.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }
}
