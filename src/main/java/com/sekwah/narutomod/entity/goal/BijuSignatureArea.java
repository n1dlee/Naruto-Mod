package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.util.BijuChargePath;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.NarutoParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;
import java.util.Set;

final class BijuSignatureArea {
    private static final DustParticleOptions INK = new DustParticleOptions(new Vector3f(.44f, .32f, .58f), 1.9f);
    private static final DustParticleOptions MOLTEN = new DustParticleOptions(new Vector3f(1f, .27f, .08f), 1.35f);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(.9f, .83f, .41f), 1.15f);
    private static final DustParticleOptions FOX = new DustParticleOptions(new Vector3f(1f, .39f, .20f), 1.7f);
    private static final float MAX_WAVE = 18f;

    private BijuSignatureArea() {}

    static List<Vec3> boulderMarks(Vec3 focus, Vec3 axis) {
        Vec3 sideways = new Vec3(-axis.z, 0, axis.x);
        return List.of(focus.subtract(axis.scale(.6)), focus.add(axis.scale(2)).add(sideways.scale(3.5)),
                focus.add(axis.scale(2)).subtract(sideways.scale(3.5)));
    }

    static void warnBoulders(ServerLevel level, Vec3 focus, Vec3 axis) {
        for (Vec3 point : boulderMarks(focus, axis)) {
            NarutoParticles.spawnRing(level, point.add(0, .08, 0), 1.85, 14, MOLTEN);
        }
    }

    static void warnDive(ServerLevel level, Vec3 focus) {
        NarutoParticles.spawnRing(level, focus.add(0, .1, 0), 2.65, 18, GOLD);
        level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, focus.x, focus.y + 1.6, focus.z,
                9, 2, 1, 2, 0);
    }

    static void wave(ServerLevel level, TailedBeastEntity owner, Set<Integer> struck, int tick, int duration,
                     float damage, Vec3 axis) {
        Vec3 origin = owner.position().add(0, .25, 0);
        boolean directional = axis.lengthSqr() > .5;
        double radius = (directional ? 27 : MAX_WAVE) * (tick + 1) / duration;
        double back = Math.max(0, radius - 2.3);
        if (tick % 2 == 0) {
            if (directional) {
                roarArc(level, owner, origin, axis, radius, 16 + tick);
            } else {
                NarutoParticles.spawnRing(level, origin, radius, 16 + tick, INK);
            }
            level.sendParticles(ParticleTypes.CLOUD, origin.x, origin.y, origin.z,
                    6, radius * .4, .2, radius * .4, .055);
        }
        var scope = new AABB(origin, origin).inflate(radius + 1, 3.7, radius + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, scope, owner::canHitWithSignature)) {
            Vec3 contact = FinalChakraGeometry.nearest(victim.getBoundingBox(), origin);
            double distance = contact.subtract(origin).horizontalDistance();
            if (distance < back || distance > radius || struck.contains(victim.getId())
                    || (directional && !BijuChargePath.inFront(axis, contact.subtract(origin), .58))
                    || !FinalChakraGeometry.clear(level, owner, origin, contact)) {
                continue;
            }
            if (struck.add(victim.getId()) && victim.hurt(owner.damageSources().mobAttack(owner), damage)) {
                Vec3 away = victim.position().subtract(origin);
                victim.knockback(1.45, -away.x, -away.z);
                victim.hurtMarked = true;
            }
        }
    }

    static void roarArc(ServerLevel level, TailedBeastEntity owner, Vec3 origin, Vec3 axis, double radius, int segments) {
        double halfAngle = Math.acos(.58);
        Vec3 normal = new Vec3(-axis.z, 0, axis.x);
        for (int i = 0; i <= segments; i++) {
            double angle = -halfAngle + 2 * halfAngle * i / segments;
            Vec3 point = origin.add(axis.scale(radius * Math.cos(angle)))
                    .add(normal.scale(radius * Math.sin(angle)));
            if (FinalChakraGeometry.clear(level, owner, origin, point)) {
                level.sendParticles(FOX, point.x, point.y, point.z, 1, .17, .06, .17, .025);
            }
        }
    }
}
