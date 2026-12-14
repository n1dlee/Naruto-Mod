package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.entity.EarthPlatformEntity;
import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class EarthTechniques {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int LOAM = 0xB17B48;
    private static final double RADIUS = 3;
    private static final Map<ServerPlayer, Pool> POOLS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> LIGHTENED = new WeakHashMap<>();

    private EarthTechniques() {}

    static Vec3 targetFloor(ServerPlayer actor, double reach) {
        Vec3 at = actor.getEyePosition();
        Vec3 to = at.add(actor.getLookAngle().scale(reach));
        var level = actor.serverLevel();
        if (!FinalChakraGeometry.loaded(level, at, to)) return null;
        var ground = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor));
        return ground.getType() == HitResult.Type.BLOCK && ground.getDirection() == Direction.UP
                ? ground.getLocation().add(0, .045, 0) : null;
    }

    static void swamp(ServerPlayer actor, Vec3 at) {
        POOLS.put(actor, new Pool(at, actor.level().getGameTime() + 100, new HashSet<>(), new HashMap<>()));
        ElementalTechniqueCombat.cue(actor, Phase.SWAMP_POOL, at, UP, (float) RADIUS, LOAM);
        FinalChakraEffects.sound(actor, new Shape(at, UP, (float) RADIUS, LOAM), SoundEvents.MUD_PLACE, .87f, .59f);
    }

    static boolean platform(ServerPlayer actor) {
        Vec3 selected = targetFloor(actor, 5);
        if (selected == null && actor.onGround()) selected = actor.position().add(0, .02, 0);
        if (selected == null) return false;
        var level = actor.serverLevel();
        var platform = new EarthPlatformEntity(NarutoEntities.EARTH_PLATFORM.get(), level);
        if (!platform.prepare(actor, selected) || !level.addFreshEntity(platform)) return false;
        ElementalTechniqueCombat.cue(actor, Phase.EARTH_LIFT, selected, UP, 1, LOAM);
        MangekyoSignatureCombat.sound(actor, SoundEvents.DEEPSLATE_PLACE, 1.15f, .63f);
        return true;
    }

    static boolean lighten(ServerPlayer actor) {
        var target = ally(actor);
        var active = target.getEffect(MobEffects.SLOW_FALLING);
        if (active != null && active.getDuration() >= 80) return false;
        if (LIGHTENED.containsKey(target)) return false;
        target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true), actor);
        LIGHTENED.put(target, actor.level().getGameTime() + 80);
        FinalChakraEffects.emit(target, Phase.WEIGHTLESS_DUST, new Shape(target.position(), UP, .82f, 0xEED9AC));
        MangekyoSignatureCombat.sound(actor, SoundEvents.SAND_STEP, .62f, 1.61f);
        return true;
    }

    private static LivingEntity ally(ServerPlayer actor) {
        Vec3 from = actor.getEyePosition();
        Vec3 to = from.add(actor.getLookAngle().scale(3));
        for (var candidate : actor.serverLevel().getEntitiesOfClass(ServerPlayer.class, new AABB(from, to).inflate(.65),
                player -> player != actor && player.isAlive() && !player.isSpectator()
                        && player.isShiftKeyDown() && actor.isAlliedTo(player))) {
            if (candidate.distanceToSqr(actor) <= 9 && FinalChakraGeometry.clear(actor.serverLevel(), actor, from,
                    CombatRay.center(candidate))) return candidate;
        }
        return actor;
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        var actor = event.getEntity();
        if (actor.level().isClientSide()) return;
        var until = LIGHTENED.remove(actor);
        if (until == null || until <= actor.level().getGameTime() || !actor.hasEffect(MobEffects.SLOW_FALLING)) return;
        actor.setDeltaMovement(actor.getDeltaMovement().add(0, .115, 0));
        actor.hurtMarked = true;
        FinalChakraEffects.emit(actor, Phase.WEIGHTLESS_DUST, new Shape(actor.position(), UP, .82f, 0xEED9AC));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        long now = actor.level().getGameTime();
        LIGHTENED.computeIfPresent(actor, (ignored, end) -> end > now ? end : null);
        var pool = POOLS.get(actor);
        if (pool == null) return;
        if (!actor.isAlive() || now >= pool.expiry || !FinalChakraGeometry.loaded(actor.serverLevel(), pool.at, pool.at)) {
            POOLS.remove(actor);
            return;
        }
        if (now % 3 == 0) linger(actor, pool, now);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity actor) {
            POOLS.remove(actor);
            LIGHTENED.remove(actor);
        }
    }

    private static void linger(ServerPlayer actor, Pool pool, long now) {
        Set<UUID> present = new HashSet<>();
        for (var target : CombatRay.area(actor.serverLevel(), actor, pool.at.add(0, .2, 0), RADIUS)) {
            if (target.getY() < pool.at.y - .34 || target.getY() > pool.at.y + .85) continue;
            var id = target.getUUID();
            present.add(id);
            if (pool.immune.getOrDefault(id, 0L) > now) continue;
            var motion = target.getDeltaMovement();
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 7, 2, false, false, false), actor);
            target.setDeltaMovement(motion.x * .83, Math.min(.30, motion.y), motion.z * .83);
            target.hurtMarked = true;
        }
        for (var old : pool.previous) if (!present.contains(old)) pool.immune.put(old, now + 25);
        pool.previous.clear();
        pool.previous.addAll(present);
        pool.immune.values().removeIf(time -> time <= now);
    }

    private record Pool(Vec3 at, long expiry, Set<UUID> previous, Map<UUID, Long> immune) {}
}
