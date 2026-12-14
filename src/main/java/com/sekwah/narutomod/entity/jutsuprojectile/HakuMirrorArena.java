package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.entity.MangekyoBossVariant;
import com.sekwah.narutomod.entity.projectile.SenbonEntity;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.MirrorRing;
import com.sekwah.narutomod.util.NarutoParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HakuMirrorArena {
    private static final int RISE = MirrorRing.RISE_TICKS + MirrorRing.STAGGER_TICKS;
    private static final int DURATION = 14 * 20;
    private static final float COST = 50;
    private static final Map<ServerLevel, Map<UUID, Session>> ARENAS = new HashMap<>();

    private HakuMirrorArena() {}

    public static boolean active(MangekyoBossEntity haku) {
        var sessions = ARENAS.get(haku.level());
        return sessions != null && sessions.containsKey(haku.getUUID());
    }

    public static boolean open(MangekyoBossEntity haku, LivingEntity target) {
        if (haku.getVariant() != MangekyoBossVariant.HAKU || !(haku.level() instanceof ServerLevel level)
                || active(haku) || !eligible(haku, target) || !haku.hasLineOfSight(target) || !haku.canUseChakra(COST)
                || haku.distanceToSqr(target) > 12 * 12) {
            return false;
        }
        var floor = IceMirrorEntity.safeFloor(level, haku, target.position(), MirrorRing.HEIGHT);
        if (floor == null) return false;
        var mirrors = IceMirrorEntity.spawnRing(haku, floor);
        if (mirrors.isEmpty()) return false;
        if (!haku.useChakra(COST)) {
            mirrors.forEach(IceMirrorEntity::discard);
            return false;
        }
        ARENAS.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(haku.getUUID(), new Session(haku, floor, level.getGameTime(), mirrors));
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var sessions = ARENAS.get(level);
        if (sessions == null) return;
        sessions.values().removeIf(session -> {
            if (session.tick(level, sessions)) return false;
            session.mirrors.forEach(IceMirrorEntity::shatter);
            return true;
        });
        if (sessions.isEmpty()) ARENAS.remove(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ARENAS.remove(level);
    }

    @SubscribeEvent
    public static void teleport(EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof LivingEntity actor) || !(actor.level() instanceof ServerLevel level)) return;
        var sessions = ARENAS.get(level);
        if (sessions == null) return;
        for (var session : sessions.values()) {
            if (!session.captured.containsKey(actor.getUUID())) continue;
            if (event instanceof EntityTeleportEvent.TeleportCommand) {
                session.captured.remove(actor.getUUID());
            } else if (!MirrorRing.fits(session.floor, new Vec3(event.getTargetX(), event.getTargetY(), event.getTargetZ()),
                    actor.getBbWidth(), actor.getBbHeight())) {
                event.setCanceled(true);
            }
        }
    }

    private static boolean eligible(MangekyoBossEntity haku, LivingEntity entity) {
        return entity != haku && FinalChakraGeometry.enemy(haku, entity)
                && (!(entity instanceof Player player) || !player.isCreative());
    }

    private static final class Session {
        private final MangekyoBossEntity haku;
        private final Vec3 floor;
        private final long start;
        private final List<IceMirrorEntity> mirrors;
        private final Map<UUID, Vec3> captured = new HashMap<>();
        private IceMirrorEntity selected;
        private long nextStep;
        private long shotAt;

        private Session(MangekyoBossEntity haku, Vec3 floor, long start, List<IceMirrorEntity> mirrors) {
            this.haku = haku;
            this.floor = floor;
            this.start = start;
            this.mirrors = mirrors;
        }

        private boolean tick(ServerLevel level, Map<UUID, Session> neighboring) {
            long now = level.getGameTime();
            long age = now - start;
            if (!haku.isAlive() || haku.isRemoved() || haku.level() != level || age >= RISE + DURATION
                    || mirrors.stream().anyMatch(pane -> !level.hasChunkAt(pane.blockPosition()))
                    || mirrors.stream().filter(pane -> pane.isRemoved() || pane.shatterTicks() > 0).count() >= 3) {
                return false;
            }
            if (age < RISE) return true;
            if (age == RISE) capture(level, neighboring);
            captured.entrySet().removeIf(entry -> !(level.getEntity(entry.getKey()) instanceof LivingEntity actor)
                    || !eligible(haku, actor) || !contain(level, actor, entry));
            if (captured.isEmpty()) return false;
            pressure(level, now);
            return true;
        }

        private void capture(ServerLevel level, Map<UUID, Session> neighboring) {
            var box = new AABB(floor, floor.add(0, MirrorRing.HEIGHT, 0)).inflate(MirrorRing.RADIUS, 0, MirrorRing.RADIUS);
            for (LivingEntity actor : level.getEntitiesOfClass(LivingEntity.class, box, entity -> eligible(haku, entity))) {
                if (MirrorRing.fits(floor, actor.position(), actor.getBbWidth(), actor.getBbHeight())
                        && neighboring.values().stream().noneMatch(other -> other.captured.containsKey(actor.getUUID()))) {
                    captured.put(actor.getUUID(), actor.position());
                }
            }
        }

        private boolean contain(ServerLevel level, LivingEntity actor, Map.Entry<UUID, Vec3> entry) {
            Vec3 before = actor.position();
            Vec3 inside = MirrorRing.contain(floor, before, actor.getBbWidth(), actor.getBbHeight());
            if (before.distanceToSqr(inside) < 1e-6) {
                entry.setValue(before);
                return true;
            }
            Vec3 point = safe(level, actor, inside) ? inside : entry.getValue();
            if (!safe(level, actor, point)) return false;
            if (actor.isPassenger()) actor.stopRiding();
            IceMirrorEntity.move(actor, point);
            Vec3 normal = before.subtract(inside).normalize();
            Vec3 velocity = actor.getDeltaMovement();
            actor.setDeltaMovement(velocity.subtract(normal.scale(Math.max(0, velocity.dot(normal)))));
            actor.hurtMarked = true;
            if (before.y > inside.y) {
                NarutoParticles.spawnRing(level, new Vec3(before.x, floor.y + MirrorRing.HEIGHT, before.z),
                        .64, 10, NarutoParticles.ICE_PALE);
            }
            return true;
        }

        private boolean safe(ServerLevel level, LivingEntity actor, Vec3 point) {
            return MirrorRing.fits(floor, point, actor.getBbWidth(), actor.getBbHeight())
                    && FinalChakraGeometry.loaded(level, point, point)
                    && level.noCollision(actor, actor.getBoundingBox().move(point.subtract(actor.position())));
        }

        private void pressure(ServerLevel level, long now) {
            var target = haku.getTarget();
            if (target == null || !captured.containsKey(target.getUUID())) {
                return;
            }
            if (selected != null && shotAt > 0 && now >= shotAt) {
                shotAt = 0;
                if (selected.available() && haku.position().distanceToSqr(selected.position()) < 4 && haku.useChakra(5)) {
                    shoot(level, target);
                }
            }
            if (now < nextStep) return;
            nextStep = now + 24;
            var route = MirrorTransit.choose(haku, mirrors, selected, target);
            if (route == null || !safe(level, haku, route.exit()) || !haku.useChakra(3)) return;
            haku.getNavigation().stop();
            IceMirrorEntity.move(haku, route.exit());
            selected = route.pane();
            selected.flash();
            haku.playSound(SoundEvents.GLASS_HIT, .85f, 1.36f);
            shotAt = now + 8;
        }

        private void shoot(ServerLevel level, LivingEntity target) {
            Vec3 muzzle = selected.position().add(selected.inward().scale(.62)).add(0, 1.25, 0);
            Vec3 impact = target.getEyePosition().add(0, -.2, 0);
            if (!FinalChakraGeometry.clear(level, haku, muzzle, impact)) return;
            selected.flash();
            for (int side : new int[] {-1, 1}) {
                var needle = new SenbonEntity(level, haku);
                Vec3 aim = impact.subtract(muzzle).yRot(side * .036f);
                needle.setPos(muzzle.x, muzzle.y, muzzle.z);
                needle.pickup = AbstractArrow.Pickup.DISALLOWED;
                needle.setBaseDamage(3);
                needle.shoot(aim.x, aim.y, aim.z, 2.4f, 0);
                level.addFreshEntity(needle);
            }
        }
    }
}
