package com.sekwah.narutomod.util;

import com.sekwah.narutomod.entity.BijuHeadEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

public final class CombatRay {
    private CombatRay() {}

    public static Segment clip(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to) {
        if (!FinalChakraGeometry.loaded(level, from, to) || !level.getWorldBorder().isWithinBounds(to.x, to.z)) {
            return new Segment(from, true);
        }
        var block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        boolean stopped = block.getType() != HitResult.Type.MISS;
        return new Segment(stopped ? block.getLocation() : to, stopped);
    }

    public static List<Contact> living(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to,
                                       double width, Predicate<LivingEntity> eligible) {
        var hits = shapes(level, owner, new AABB(from, to).inflate(width), eligible)
                .flatMap(target -> HeroWeaponReach.thrust(from, to, target.bounds, width)
                        .filter(point -> FinalChakraGeometry.clear(level, owner, from, point))
                        .map(point -> new Contact(target.entity, point)).stream())
                .sorted(Comparator.comparingDouble(contact -> from.distanceToSqr(contact.point())));
        var unique = new LinkedHashMap<LivingEntity, Contact>();
        hits.forEach(contact -> unique.putIfAbsent(contact.entity, contact));
        return List.copyOf(unique.values());
    }

    public static Contact first(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to, double width) {
        return living(level, owner, from, to, width, target -> true).stream().findFirst().orElse(null);
    }

    public static List<LivingEntity> area(ServerLevel level, LivingEntity owner, Vec3 point, double radius) {
        return shapes(level, owner, new AABB(point, point).inflate(radius), target -> true)
                .filter(target -> FinalChakraGeometry.sphericalDistance(point, target.bounds) <= radius
                        && FinalChakraGeometry.clear(level, owner, point, target.bounds.getCenter()))
                .sorted(Comparator.comparingDouble(target -> point.distanceToSqr(target.bounds.getCenter())))
                .map(TargetShape::entity).distinct().toList();
    }

    private static Stream<TargetShape> shapes(ServerLevel level, LivingEntity owner, AABB area, Predicate<LivingEntity> eligible) {
        Predicate<LivingEntity> valid = target -> target != owner && FinalChakraGeometry.enemy(owner, target) && eligible.test(target);
        var bodies = level.getEntitiesOfClass(LivingEntity.class, area, valid).stream()
                .map(target -> new TargetShape(target, target.getBoundingBox()));
        var heads = level.getPartEntities().stream().filter(BijuHeadEntity.class::isInstance).map(BijuHeadEntity.class::cast)
                .filter(part -> area.intersects(part.getBoundingBox()))
                .map(part -> new TargetShape(part.getParent(), part.getBoundingBox()))
                .filter(part -> valid.test(part.entity));
        return Stream.concat(bodies, heads);
    }

    public static Vec3 center(LivingEntity target) {
        return target.getBoundingBox().getCenter();
    }

    public static Vec3 flat(Vec3 aim) {
        var flat = new Vec3(aim.x, 0, aim.z);
        return flat.lengthSqr() < .0001 ? new Vec3(0, 0, 1) : flat.normalize();
    }

    public static Vec3 fan(Vec3 aim, float yaw, double angle) {
        Vec3 forward = KamuiStep.facing(yaw);
        Vec3 lateral = new Vec3(forward.z, 0, -forward.x);
        return aim.normalize().scale(Math.cos(angle)).add(lateral.scale(Math.sin(angle))).normalize();
    }

    public record Segment(Vec3 end, boolean stopped) {}
    public record Contact(LivingEntity entity, Vec3 point) {}
    private record TargetShape(LivingEntity entity, AABB bounds) {}

    public static Vec3 inboundPlane(Vec3 center, Vec3 outwardNormal, Vec3 current, Vec3 motion) {
        Vec3 start = current.subtract(motion);
        double outward = start.subtract(center).dot(outwardNormal);
        double travel = -motion.dot(outwardNormal);
        if (travel < .04 || outward <= 0 || outward > travel * 2) return null;
        return start.add(motion.scale(outward / travel));
    }
}
