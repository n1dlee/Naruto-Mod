package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.abilities.jutsus.MangekyoSignatureAbility;
import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.HeroWeaponReach;
import com.sekwah.narutomod.util.KamuiStep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MangekyoSignatureCombat {
    private static final Map<ServerPlayer, Pending> PENDING = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> SILENCED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Lance> LANCES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Pyre> PYRES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Rush> RUSHES = new WeakHashMap<>();
    private static final double LANCE_SPEED = 2.25;

    private MangekyoSignatureCombat() {}

    public static boolean silenced(LivingEntity actor) {
        return SILENCED.getOrDefault(actor, 0L) > actor.level().getGameTime();
    }

    public static boolean preparing(ServerPlayer actor) {
        return PENDING.containsKey(actor);
    }

    public static boolean releaseCaptured(ServerPlayer actor) {
        return KamuiReversal.release(actor);
    }

    public static void begin(ServerPlayer actor, INinjaData data, MangekyoSignatureAbility ability,
                             MangekyoSignature signature, BiConsumer<ServerPlayer, INinjaData> verified) {
        if (!actor.isAlive() || silenced(actor) || preparing(actor)) return;
        if (signature == MangekyoSignature.OBITO) {
            if (KamuiReversal.open(actor)) commit(actor, data, signature, verified);
            return;
        }
        long finish = actor.level().getGameTime() + signature.windup;
        PENDING.put(actor, new Pending(ability, signature, finish, actor.position(), verified));
        cue(actor, Phase.SIGNATURE_PREPARE, actor.getEyePosition(), actor.getLookAngle(), signature.windup, signature);
        sound(actor, SoundEvents.BEACON_POWER_SELECT, .65f, 1.03f);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        if (!actor.isAlive() || actor.isSpectator()) {
            clear(actor);
            return;
        }
        long now = actor.level().getGameTime();
        if (PENDING.containsKey(actor)) tickPreparation(actor, now);
        if (LANCES.containsKey(actor)) tickLance(actor);
        if (PYRES.containsKey(actor)) tickPyre(actor, now);
        if (RUSHES.containsKey(actor)) tickRush(actor, now);
        KamuiReversal.tick(actor, now);
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (!event.isCanceled() && event.getAmount() >= 2 && event.getEntity() instanceof ServerPlayer actor) {
            if (PENDING.remove(actor) != null) sound(actor, SoundEvents.FIRE_EXTINGUISH, .65f, 1.1f);
            RUSHES.remove(actor);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor) clear(actor);
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living) SILENCED.remove(living);
    }

    private static void clear(ServerPlayer actor) {
        PENDING.remove(actor);
        LANCES.remove(actor);
        PYRES.remove(actor);
        RUSHES.remove(actor);
        KamuiReversal.clear(actor);
    }

    private static void tickPreparation(ServerPlayer actor, long now) {
        var pending = PENDING.get(actor);
        if (actor.position().distanceToSqr(pending.origin) > 2.25 || silenced(actor) || locked(actor)) {
            PENDING.remove(actor);
            sound(actor, SoundEvents.FIRE_EXTINGUISH, .65f, 1.1f);
            return;
        }
        if (now < pending.finish) return;
        PENDING.remove(actor);
        actor.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> {
            if (!data.isNinjaModeEnabled() || !pending.ability.hasEyeAccess(data)
                    || !pending.ability.handleCost(actor, data, 0) || !pending.ability.checkFreeHands(actor, data)) return;
            commit(actor, data, pending.signature, pending.verified);
            finish(actor, pending.signature, now);
        });
    }

    private static void commit(ServerPlayer actor, INinjaData data, MangekyoSignature signature,
                               BiConsumer<ServerPlayer, INinjaData> verified) {
        data.useChakra(signature.cost, 60);
        verified.accept(actor, data);
    }

    static boolean locked(ServerPlayer actor) {
        return AdamantineChainEvents.sealed(actor) || KamuiPhaseEvents.actionLocked(actor)
                || SpiritProjectionEvents.actionLocked(actor) || GatsugaEvents.actionLocked(actor)
                || BoulderRollEvents.actionLocked(actor) || actor.isPassenger();
    }

    private static void finish(ServerPlayer actor, MangekyoSignature signature, long now) {
        Vec3 eye = actor.getEyePosition();
        Vec3 look = actor.getLookAngle().normalize();
        switch (signature) {
            case ITACHI -> totsuka(actor, eye, look, now);
            case SASUKE -> {
                LANCES.put(actor, new Lance(eye, look, 17));
                sound(actor, SoundEvents.BLAZE_SHOOT, .9f, .65f);
            }
            case SHISUI -> emerald(actor, eye, look, now);
            case MADARA -> horizon(actor, look);
            case OBITO -> throw new IllegalStateException("Reversal has no deferred release");
        }
    }

    private static void totsuka(ServerPlayer actor, Vec3 eye, Vec3 look, long now) {
        Vec3 end = CombatRay.clip(actor.serverLevel(), actor, eye, eye.add(look.scale(7))).end();
        var hit = CombatRay.first(actor.serverLevel(), actor, eye, end, .28);
        Vec3 tip = hit == null ? end : hit.point();
        cue(actor, Phase.TOTSUKA, eye, look, (float) eye.distanceTo(tip), MangekyoSignature.ITACHI);
        sound(actor, SoundEvents.TRIDENT_THROW, .9f, .77f);
        if (hit == null || !cut(actor, hit.entity(), 24)) return;
        var victim = hit.entity();
        int silence = victim instanceof ServerPlayer ? 15 : 40;
        if (victim instanceof MangekyoBossEntity boss) {
            boss.interruptTelegraph(silence);
        } else {
            SILENCED.put(victim, now + silence);
        }
        if (victim instanceof ServerPlayer player) {
            PENDING.remove(player);
            player.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> {
                data.setCurrentlyChanneledAbility(player, null);
                data.setCrossSealPose(false);
            });
        }
        cue(actor, Phase.TOTSUKA_SEAL, CombatRay.center(victim), look, .8f, MangekyoSignature.ITACHI);
    }

    private static void tickLance(ServerPlayer actor) {
        var lance = LANCES.get(actor);
        var level = actor.serverLevel();
        double speed = Math.min(lance.distance, LANCE_SPEED);
        var ray = CombatRay.clip(level, actor, lance.point, lance.point.add(lance.aim.scale(speed)));
        var hit = CombatRay.first(level, actor, lance.point, ray.end(), .31);
        Vec3 end = hit == null ? ray.end() : hit.point();
        float traveled = (float) end.distanceTo(lance.point);
        cue(actor, Phase.KAGUTSUCHI_LANCE, lance.point, lance.aim, traveled, MangekyoSignature.SASUKE);
        if (hit != null || ray.stopped() || lance.distance <= speed) {
            LANCES.remove(actor);
            if (traveled > .01 || hit != null) ignitePyre(actor, end.subtract(lance.aim.scale(.05)), hit);
        } else {
            LANCES.put(actor, new Lance(end, lance.aim, lance.distance - speed));
        }
    }

    private static void ignitePyre(ServerPlayer actor, Vec3 at, CombatRay.Contact direct) {
        Vec3 floor = CombatRay.clip(actor.serverLevel(), actor, at, at.add(0, -2.75, 0)).end().add(0, .08, 0);
        if (direct != null) fire(actor, direct.entity(), 20, at);
        for (var target : CombatRay.area(actor.serverLevel(), actor, at, 2.8)) {
            if (direct == null || target != direct.entity()) {
                fire(actor, target, (float) (12 - 2.4 * FinalChakraGeometry.sphericalDistance(at, target.getBoundingBox())), at);
            }
        }
        PYRES.put(actor, new Pyre(floor, actor.level().getGameTime(), new HashSet<>()));
        cue(actor, Phase.KAGUTSUCHI_PYRE, floor, new Vec3(0, 1, 0), 2.8f, MangekyoSignature.SASUKE);
        sound(actor, SoundEvents.FIRECHARGE_USE, .85f, .63f);
    }

    private static void tickPyre(ServerPlayer actor, long now) {
        var pyre = PYRES.get(actor);
        long age = now - pyre.start;
        if (age >= 60) {
            PYRES.remove(actor);
            return;
        }
        if (age == 0 || age % 10 != 0 || pyre.scorched.size() >= 64) return;
        for (var target : CombatRay.area(actor.serverLevel(), actor, pyre.at, 2.8)) {
            if (pyre.scorched.size() == 64) break;
            if (pyre.scorched.add(target.getUUID()) && !fire(actor, target, 8, pyre.at)) pyre.scorched.remove(target.getUUID());
        }
    }

    private static void emerald(ServerPlayer actor, Vec3 eye, Vec3 look, long now) {
        Vec3 end = CombatRay.clip(actor.serverLevel(), actor, eye, eye.add(look.scale(9))).end();
        var first = CombatRay.first(actor.serverLevel(), actor, eye, end, .55);
        if (first == null || rushStep(actor, first.entity(), 16) != RushResult.HIT) return;
        Set<UUID> struck = new HashSet<>();
        struck.add(first.entity().getUUID());
        RUSHES.put(actor, new Rush(now + 4, struck));
    }

    private static void tickRush(ServerPlayer actor, long now) {
        var rush = RUSHES.get(actor);
        if (now < rush.next) return;
        RUSHES.remove(actor);
        if (locked(actor) || silenced(actor) || !actor.getCapability(NinjaCapabilityHandler.NINJA_DATA)
                .map(INinjaData::isSharinganActive).orElse(false)) return;
        for (var target : CombatRay.area(actor.serverLevel(), actor, actor.getEyePosition(), 5)) {
            if (rush.struck.contains(target.getUUID())) continue;
            var result = rushStep(actor, target, 12);
            if (result == RushResult.BLOCKED) return;
            if (result == RushResult.HIT) {
                rush.struck.add(target.getUUID());
                if (rush.struck.size() < 3) RUSHES.put(actor, new Rush(now + 4, rush.struck));
                return;
            }
        }
    }

    private static RushResult rushStep(ServerPlayer actor, LivingEntity target, float damage) {
        Vec3 start = actor.position();
        Vec3 heading = CombatRay.flat(target.position().subtract(start));
        Vec3 side = new Vec3(-heading.z, 0, heading.x).scale(Math.max(1.05, target.getBbWidth() * .6 + .55));
        for (Vec3 offset : new Vec3[]{side, side.reverse()}) {
            Vec3 destination = target.position().add(offset);
            if (!safeRush(actor, start, destination, target)) continue;
            Vec3 travel = destination.subtract(start);
            actor.stopRiding();
            actor.connection.teleport(destination.x, destination.y, destination.z, actor.getYRot(), actor.getXRot());
            actor.setDeltaMovement(Vec3.ZERO);
            actor.hurtMarked = true;
            cue(actor, Phase.EMERALD_RUSH, start.add(0, .8, 0), travel.normalize(), (float) travel.length(), MangekyoSignature.SHISUI);
            sound(actor, SoundEvents.PLAYER_ATTACK_SWEEP, .9f, 1.34f);
            return cut(actor, target, damage) ? RushResult.HIT : RushResult.BLOCKED;
        }
        return RushResult.NO_PATH;
    }

    private static boolean safeRush(ServerPlayer actor, Vec3 start, Vec3 to, LivingEntity target) {
        var level = actor.serverLevel();
        if (!KamuiStep.safe(level, actor, to) || !FinalChakraGeometry.clear(level, actor,
                to.add(0, actor.getEyeHeight(), 0), CombatRay.center(target))) return false;
        if (level.noCollision(actor, KamuiStep.arrivalBounds(actor, to.add(0, -.2, 0)))) return false;
        int samples = Math.max(1, (int) Math.ceil(start.distanceTo(to) / .28));
        for (int step = 1; step < samples; step++) {
            Vec3 feet = start.lerp(to, step / (double) samples);
            if (!FinalChakraGeometry.loaded(level, start, feet)
                    || !level.noCollision(actor, KamuiStep.arrivalBounds(actor, feet))) return false;
        }
        return true;
    }

    private static void horizon(ServerPlayer actor, Vec3 look) {
        Vec3 at = actor.position().add(0, 1, 0);
        Vec3 heading = CombatRay.flat(look);
        cue(actor, Phase.HORIZON_CLEAVE, at, heading, 10, MangekyoSignature.MADARA);
        sound(actor, SoundEvents.IRON_GOLEM_ATTACK, 1.1f, .62f);
        CombatRay.area(actor.serverLevel(), actor, at, 10).stream()
                .filter(target -> HeroWeaponReach.arc(at, heading, CombatRay.center(target), 10, .47)).limit(5)
                .forEach(target -> {
                    if (cut(actor, target, 26)) target.knockback(1.1, at.x - target.getX(), at.z - target.getZ());
                });
    }

    private static boolean cut(ServerPlayer actor, LivingEntity target, float damage) {
        return target.hurt(NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.SUSANOO_CUT, actor), damage);
    }

    private static boolean fire(ServerPlayer actor, LivingEntity target, float damage, Vec3 source) {
        return target.hurt(NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.AMATERASU, actor, actor, source), damage);
    }

    static void cue(ServerPlayer actor, Phase phase, Vec3 at, Vec3 aim, float size, MangekyoSignature signature) {
        FinalChakraEffects.emit(actor, phase, new Shape(at, aim, size, signature.tint));
    }

    static void sound(ServerPlayer actor, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        actor.level().playSound(null, actor, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private record Pending(MangekyoSignatureAbility ability, MangekyoSignature signature, long finish, Vec3 origin,
                           BiConsumer<ServerPlayer, INinjaData> verified) {}
    private record Lance(Vec3 point, Vec3 aim, double distance) {}
    private record Pyre(Vec3 at, long start, Set<UUID> scorched) {}
    private record Rush(long next, Set<UUID> struck) {}
    private enum RushResult { NO_PATH, BLOCKED, HIT }
}
