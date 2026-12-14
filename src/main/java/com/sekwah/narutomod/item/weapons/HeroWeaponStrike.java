package com.sekwah.narutomod.item.weapons;

import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.HeroWeaponReach;
import com.sekwah.narutomod.util.KamuiStep;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

final class HeroWeaponStrike {
    private HeroWeaponStrike() {}

    static Optional<Strike> prepare(ServerLevel level, Player player, HeroWeaponItem.Form form) {
        Vec3 origin = player.getEyePosition().add(0, -.19, 0);
        Vec3 aim = form.wide() ? KamuiStep.facing(player.getYRot()) : player.getLookAngle();
        Vec3 tip = origin.add(aim.scale(form.reach));
        if (!FinalChakraGeometry.loaded(level, origin, tip)) {
            return Optional.empty();
        }
        if (!form.wide()) {
            tip = level.clip(new ClipContext(origin, tip, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
        }
        return tip.distanceToSqr(origin) < .28 ? Optional.empty() : Optional.of(new Strike(origin, aim, tip));
    }

    static void perform(ServerLevel level, Player player, HeroWeaponItem.Form form, Strike strike) {
        for (LivingEntity victim : enemies(level, player, form, strike)) {
            if (victim.hurt(player.damageSources().playerAttack(player), form.damage)) {
                applySpecial(player, victim, form, strike.aim);
            }
        }
        varnish(level, player, form, strike);
    }

    private static List<LivingEntity> enemies(ServerLevel level, Player player, HeroWeaponItem.Form form, Strike strike) {
        var bounds = form.wide() ? new AABB(strike.origin, strike.origin).inflate(form.reach, 2.6, form.reach)
                : new AABB(strike.origin, strike.tip).inflate(form.aperture);
        var candidates = new ArrayList<Contact>();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, bounds,
                entity -> FinalChakraGeometry.enemy(player, entity))) {
            Optional<Vec3> contact = form.wide() ? arcContact(strike, form, victim)
                    : HeroWeaponReach.thrust(strike.origin, strike.tip, victim.getBoundingBox(), form.aperture);
            contact.ifPresent(point -> {
                Vec3 surface = FinalChakraGeometry.nearest(victim.getBoundingBox(), point);
                if (FinalChakraGeometry.clear(level, player, strike.origin, surface)) {
                    candidates.add(new Contact(victim, point.distanceToSqr(strike.origin)));
                }
            });
        }
        return candidates.stream().sorted(Comparator.comparingDouble(Contact::distance))
                .limit(form.maxVictims).map(Contact::victim).toList();
    }

    private static Optional<Vec3> arcContact(Strike strike, HeroWeaponItem.Form form, LivingEntity victim) {
        Vec3 point = FinalChakraGeometry.nearest(victim.getBoundingBox(), strike.origin);
        return HeroWeaponReach.arc(strike.origin, strike.aim, point, form.reach, form.aperture)
                ? Optional.of(point) : Optional.empty();
    }

    private static void applySpecial(Player player, LivingEntity victim, HeroWeaponItem.Form form, Vec3 aim) {
        switch (form) {
            case WAR_SCYTHE -> {
                Vec3 intoHook = player.position().subtract(victim.position()).normalize();
                victim.setDeltaMovement(victim.getDeltaMovement().add(intoHook.scale(.4)));
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 32), player);
                victim.hurtMarked = true;
            }
            case BLACK_RECEIVER -> {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 28, 2), player);
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 44), player);
                victim.getCapability(com.sekwah.narutomod.capabilities.NinjaCapabilityHandler.NINJA_DATA)
                        .filter(pool -> pool.getChakra() > 0).ifPresent(pool ->
                                pool.useChakra(Math.min(18, pool.getChakra()), 20));
            }
            case YAGURA, ENMA -> {
                victim.knockback(form == HeroWeaponItem.Form.ENMA ? 1.25 : .85, -aim.x, -aim.z);
                victim.hurtMarked = true;
            }
            case CHOKUTO -> victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 21), player);
            case SOUND_GAUNTLET -> {
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 45), player);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 18), player);
            }
            case CLEAVER -> {
                victim.knockback(.60, -aim.x, -aim.z);
                victim.hurtMarked = true;
            }
            case ANBU, RETRACTABLE_SPEAR, CLAW, KUNAI_KNIFE, TEMARI -> {}
        }
    }

    private static void varnish(ServerLevel level, Player player, HeroWeaponItem.Form form, Strike strike) {
        var phase = switch (form) {
            case YAGURA -> Phase.WEAPON_WATER_ARC;
            case WAR_SCYTHE -> Phase.WEAPON_HOOK;
            case SOUND_GAUNTLET -> Phase.WEAPON_SOUND_CONE;
            case CLAW -> Phase.WEAPON_CLAW;
            case CLEAVER -> Phase.WEAPON_CLEAVER;
            default -> Phase.WEAPON_THRUST;
        };
        FinalChakraEffects.emit(player, phase, new Shape(strike.origin, strike.aim,
                (float) strike.origin.distanceTo(strike.tip), form.tint));
        var sound = switch (form) {
            case ANBU, WAR_SCYTHE, CLAW, CLEAVER -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case BLACK_RECEIVER, CHOKUTO -> SoundEvents.AMETHYST_BLOCK_HIT;
            case YAGURA -> SoundEvents.GENERIC_SPLASH;
            case ENMA -> SoundEvents.IRON_GOLEM_ATTACK;
            case SOUND_GAUNTLET -> SoundEvents.WARDEN_SONIC_BOOM;
            case RETRACTABLE_SPEAR, KUNAI_KNIFE, TEMARI -> SoundEvents.PLAYER_ATTACK_STRONG;
        };
        level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS,
                form == HeroWeaponItem.Form.SOUND_GAUNTLET ? .65f : 1.3f, .95f);
        if (form == HeroWeaponItem.Form.YAGURA && FinalChakraGeometry.clear(level, player, strike.origin, strike.tip)) {
            level.sendParticles(ParticleTypes.SPLASH, strike.tip.x, strike.tip.y, strike.tip.z, 10, .55, .25, .55, .1);
        }
    }

    record Strike(Vec3 origin, Vec3 aim, Vec3 tip) {}

    private record Contact(LivingEntity victim, double distance) {}
}
