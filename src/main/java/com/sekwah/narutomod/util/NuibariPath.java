package com.sekwah.narutomod.util;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class NuibariPath {
    public static final double WIDTH = .32;
    public static final double RANGE = 12;

    private NuibariPath() {}

    public static Optional<Vec3> contact(Vec3 start, Vec3 clippedEnd, AABB bounds) {
        return HeroWeaponReach.thrust(start, clippedEnd, bounds, WIDTH);
    }
}
