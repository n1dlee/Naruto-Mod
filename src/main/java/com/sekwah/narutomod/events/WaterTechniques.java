package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.entity.jutsuprojectile.FireballJutsuEntity;
import com.sekwah.narutomod.entity.jutsuprojectile.GreatFireballEntity;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class WaterTechniques {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int AQUA = 0x57CEFF;
    private static final Map<ServerPlayer, Prison> PRISONS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Wall> WALLS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Wave> WAVES = new WeakHashMap<>();

    private WaterTechniques() {}

    static boolean prison(ServerPlayer actor) {
        Vec3 from = actor.getEyePosition();
        Vec3 to = CombatRay.clip(actor.serverLevel(), actor, from, from.add(actor.getLookAngle().scale(3))).end();
        var contact = CombatRay.first(actor.serverLevel(), actor, from, to, .36);
        if (contact == null) return false;
        var target = contact.entity();
        Vec3 center = CombatRay.center(target);
        int limit = target instanceof MangekyoBossEntity ? 18 : target instanceof ServerPlayer ? 30 : 60;
        PRISONS.put(actor, new Prison(target, target.position(), actor.level().getGameTime(), limit));
        ElementalTechniqueCombat.cue(actor, Phase.WATER_PRISON, center, UP, (float) prisonSize(target), AQUA);
        MangekyoSignatureCombat.sound(actor, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, .85f, .77f);
        return true;
    }

    public static boolean release(ServerPlayer actor) {
        var prison = PRISONS.remove(actor);
        if (prison == null) return false;
        ElementalTechniqueCombat.cue(actor, Phase.WATER_PRISON_BREAK, CombatRay.center(prison.target),
                UP, (float) prisonSize(prison.target), AQUA);
        return true;
    }

    public static boolean holding(ServerPlayer actor) {
        return PRISONS.containsKey(actor);
    }

    static boolean wall(ServerPlayer actor) {
        Vec3 aim = CombatRay.flat(actor.getLookAngle());
        Vec3 at = actor.position().add(aim.scale(2.05));
        if (!FinalChakraGeometry.clear(actor.serverLevel(), actor, actor.getEyePosition(), at.add(0, 1.3, 0))) return false;
        WALLS.put(actor, new Wall(at, aim, actor.level().getGameTime() + 50, 5));
        ElementalTechniqueCombat.cue(actor, Phase.WATER_WALL, at, aim, 2.05f, AQUA);
        MangekyoSignatureCombat.sound(actor, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .82f, .86f);
        return true;
    }

    static void waterfall(ServerPlayer actor) {
        Vec3 aim = CombatRay.flat(actor.getLookAngle());
        Vec3 side = aim.cross(UP);
        List<Lane> lanes = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            Vec3 probe = actor.position().add(side.scale(.73 * i)).add(aim.scale(.58));
            Vec3 floor = ground(actor, probe);
            if (floor != null && FinalChakraGeometry.clear(actor.serverLevel(), actor,
                    actor.position().add(0, .32, 0), floor.add(0, .32, 0))) lanes.add(new Lane(floor, i));
        }
        if (!lanes.isEmpty()) {
            WAVES.put(actor, new Wave(aim, lanes, 0, new HashSet<>()));
            MangekyoSignatureCombat.sound(actor, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.25f, .62f);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        if (!actor.isAlive() || actor.isSpectator()) {
            clear(actor);
            return;
        }
        if (PRISONS.containsKey(actor)) tickPrison(actor);
        if (WALLS.containsKey(actor)) tickWall(actor);
        if (WAVES.containsKey(actor)) tickWave(actor);
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (!event.isCanceled() && event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer actor) release(actor);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor) clear(actor);
    }

    private static void clear(ServerPlayer actor) {
        release(actor);
        collapse(actor);
        WAVES.remove(actor);
    }

    private static void tickPrison(ServerPlayer actor) {
        var prison = PRISONS.get(actor);
        var target = prison.target;
        var level = actor.serverLevel();
        long age = level.getGameTime() - prison.start;
        if (age >= prison.limit || target.level() != level || !FinalChakraGeometry.enemy(actor, target)
                || MangekyoSignatureCombat.locked(actor) || MangekyoSignatureCombat.silenced(actor)
                || actor.isShiftKeyDown() || actor.distanceToSqr(target) > 3.5 * 3.5
                || !FinalChakraGeometry.clear(level, actor, actor.getEyePosition(), CombatRay.center(target))
                || !actor.getCapability(NinjaCapabilityHandler.NINJA_DATA).map(INinjaData::isNinjaModeEnabled).orElse(false)
                || age > 0 && age % 20 == 0 && !prisonUpkeep(actor)) {
            release(actor);
            return;
        }
        if (age % 4 == 0) ElementalTechniqueCombat.cue(actor, Phase.WATER_PRISON, CombatRay.center(target),
                UP, (float) prisonSize(target), AQUA);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5,
                target instanceof MangekyoBossEntity ? 1 : 5, false, false, false), actor);
        if (!(target instanceof MangekyoBossEntity)) contain(target, prison.anchor, level);
    }

    private static boolean prisonUpkeep(ServerPlayer actor) {
        return actor.getCapability(NinjaCapabilityHandler.NINJA_DATA).map(data -> {
            if (!data.isNinjaModeEnabled() || data.getChakra() < 2) return false;
            data.useChakra(2, 25);
            return true;
        }).orElse(false);
    }

    private static void contain(LivingEntity target, Vec3 anchor, ServerLevel level) {
        target.setDeltaMovement(target.getDeltaMovement().scale(.1));
        target.hurtMarked = true;
        Vec3 offset = anchor.subtract(target.position());
        if (offset.lengthSqr() < .30 || offset.lengthSqr() > 2.25
                || !level.noCollision(target, target.getBoundingBox().move(offset))) return;
        if (target instanceof ServerPlayer player) {
            player.connection.teleport(anchor.x, anchor.y, anchor.z, player.getYRot(), player.getXRot());
        } else {
            target.setPos(anchor);
        }
    }

    private static double prisonSize(LivingEntity target) {
        return Math.max(.8, Math.min(2.4, target.getBbHeight() * .64));
    }

    private static void tickWall(ServerPlayer actor) {
        var state = WALLS.get(actor);
        if (actor.level().getGameTime() >= state.expires
                || !FinalChakraGeometry.loaded(actor.serverLevel(), state.at, state.at)) {
            collapse(actor);
            return;
        }
        int spent = intercept(actor, state);
        if (spent >= state.budget) collapse(actor);
        else if (spent > 0) WALLS.put(actor, new Wall(state.at, state.aim, state.expires, state.budget - spent));
    }

    private static int intercept(ServerPlayer actor, Wall state) {
        var level = actor.serverLevel();
        int spent = 0;
        for (var projectile : level.getEntitiesOfClass(Projectile.class, new AABB(state.at, state.at).inflate(7),
                shot -> shot.isAlive() && shot.getOwner() instanceof LivingEntity attacker
                        && attacker != actor && FinalChakraGeometry.enemy(actor, attacker))) {
            int price = projectile instanceof GreatFireballEntity ? 3
                    : projectile instanceof FireballJutsuEntity ? 2 : projectile instanceof AbstractArrow ? 1 : 0;
            if (price == 0 || price > state.budget - spent) continue;
            Vec3 contact = wallContact(state, projectile);
            if (contact == null || !FinalChakraGeometry.clear(level, projectile, projectile.position(), contact)) continue;
            projectile.discard();
            spent += price;
            ElementalTechniqueCombat.cue(actor, Phase.WATER_WALL_ABSORB, contact, state.aim, .65f, AQUA);
            if (spent == state.budget) break;
        }
        return spent;
    }

    private static Vec3 wallContact(Wall state, Projectile projectile) {
        Vec3 hit = CombatRay.inboundPlane(state.at, state.aim, projectile.position(), projectile.getDeltaMovement());
        if (hit == null) return null;
        Vec3 delta = hit.subtract(state.at);
        return delta.y >= 0 && delta.y <= 2.65 && Math.abs(delta.dot(state.aim.cross(UP))) <= 2.05 ? hit : null;
    }

    private static void collapse(ServerPlayer actor) {
        var wall = WALLS.remove(actor);
        if (wall != null) ElementalTechniqueCombat.cue(actor, Phase.WATER_WALL_BREAK, wall.at, wall.aim, 2.05f, AQUA);
    }

    private static void tickWave(ServerPlayer actor) {
        var wave = WAVES.get(actor);
        int next = wave.step + 1;
        var open = new ArrayList<Lane>();
        for (var lane : wave.lanes) {
            Vec3 start = lane.floor.add(0, .32, 0);
            Vec3 floor = ground(actor, lane.floor.add(wave.aim.scale(.82)));
            if (floor == null || !FinalChakraGeometry.clear(actor.serverLevel(), actor, start, floor.add(0, .32, 0))) continue;
            open.add(new Lane(floor, lane.offset));
            applyFront(actor, wave, lane, start, floor);
        }
        if (next >= 15 || open.isEmpty()) WAVES.remove(actor);
        else WAVES.put(actor, new Wave(wave.aim, open, next, wave.struck));
    }

    private static void applyFront(ServerPlayer actor, Wave wave, Lane lane, Vec3 start, Vec3 floor) {
        ElementalTechniqueCombat.cue(actor, Phase.WATERFALL_FRONT, floor, wave.aim, .54f, AQUA);
        Vec3 end = floor.add(0, .32, 0);
        for (var hit : CombatRay.living(actor.serverLevel(), actor, start, end, .38, target -> true)) {
            if (!wave.struck.add(hit.entity().getUUID())) continue;
            var source = NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.WATER_BULLET, actor, actor, start);
            if (hit.entity().hurt(source, 9)) {
                Vec3 push = wave.aim.add(wave.aim.cross(UP).scale(lane.offset * .18));
                hit.entity().knockback(.95, -push.x, -push.z);
            }
        }
    }

    static Vec3 ground(ServerPlayer actor, Vec3 at) {
        Vec3 top = at.add(0, .64, 0);
        Vec3 bottom = at.add(0, -.85, 0);
        var ray = CombatRay.clip(actor.serverLevel(), actor, top, bottom);
        return ray.stopped() && !ray.end().equals(top) ? ray.end().add(0, .026, 0) : null;
    }

    private record Prison(LivingEntity target, Vec3 anchor, long start, int limit) {}
    private record Wall(Vec3 at, Vec3 aim, long expires, int budget) {}
    private record Lane(Vec3 floor, int offset) {}
    private record Wave(Vec3 aim, List<Lane> lanes, int step, Set<UUID> struck) {}
}
