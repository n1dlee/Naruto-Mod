package com.sekwah.narutomod.util;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class HeroWeaponReach {
    private HeroWeaponReach() {}

    public static Optional<Vec3> thrust(Vec3 origin, Vec3 end, AABB target, double width) {
        if (origin.distanceToSqr(end) < .01) {
            return Optional.empty();
        }
        var expanded = target.inflate(width);
        return expanded.contains(origin) ? Optional.of(origin) : expanded.clip(origin, end);
    }

    public static boolean arc(Vec3 origin, Vec3 aim, Vec3 contact, double reach, double halfAngleCosine) {
        Vec3 delta = contact.subtract(origin);
        if (delta.lengthSqr() > reach * reach || Math.abs(delta.y) > 2.6) {
            return false;
        }
        Vec3 flat = new Vec3(delta.x, 0, delta.z);
        Vec3 facing = new Vec3(aim.x, 0, aim.z).normalize();
        return flat.lengthSqr() < .025 || facing.dot(flat.normalize()) >= halfAngleCosine;
    }
}
