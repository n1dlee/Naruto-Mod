package com.sekwah.narutomod.util;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BijuChargePath {
    private BijuChargePath() {}

    public static double speed(int tick, int duration, double peak) {
        return peak * Math.min(1, Math.min((tick + 1) / 4.0, (duration - tick) / 3.0));
    }

    public static boolean contacts(Vec3 from, Vec3 to, AABB victim, double halfWidth, double height) {
        AABB expanded = new AABB(victim.minX - halfWidth, victim.minY - height, victim.minZ - halfWidth,
                victim.maxX + halfWidth, victim.maxY, victim.maxZ + halfWidth);
        return expanded.contains(from) || expanded.contains(to) || expanded.clip(from, to).isPresent();
    }

    public static boolean inFront(Vec3 axis, Vec3 offset, double minimumCosine) {
        Vec3 flat = new Vec3(offset.x, 0, offset.z);
        return flat.lengthSqr() < .01 || axis.dot(flat.normalize()) >= minimumCosine;
    }

    public static double meleeReachSqr(double beastWidth, double targetWidth) {
        double reach = (beastWidth + targetWidth) / 2 + 1.7;
        return reach * reach;
    }
}
