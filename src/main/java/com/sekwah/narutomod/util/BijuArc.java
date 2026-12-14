package com.sekwah.narutomod.util;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class BijuArc {
    private BijuArc() {}

    public static Vec3 velocity(Vec3 from, Vec3 destination, double gravity) {
        Vec3 displacement = destination.subtract(from);
        int ticks = Mth.clamp((int) Math.ceil(displacement.horizontalDistance() / .95), 10, 34);
        return displacement.scale(1.0 / ticks).add(0, gravity * (ticks - 1) / 2, 0);
    }
}
