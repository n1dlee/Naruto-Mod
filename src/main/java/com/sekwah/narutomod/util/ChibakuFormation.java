package com.sekwah.narutomod.util;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class ChibakuFormation {
    public static final int SETTLE = 16;
    public static final int MAX_SOURCES = 56;
    public static final double PLAYER_HEIGHT = 80;
    public static final double ORIGIN_LIFT = 2.5;
    public static final int LEASE_TICKS = 420;
    public static final Profile PLAYER = new Profile(new Rise(80, PLAYER_HEIGHT), 152, 64, 8.5, 11, 15, 13);
    public static final Profile NPC = new Profile(new Rise(76, 48), 190, 96, 24, 48, 45, 16);
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

    private ChibakuFormation() {
    }

    public static Vec3 radial(int slot, int count, double spin) {
        double y = 1 - 2.0 * (slot + 0.5) / count;
        double across = Math.sqrt(1 - y * y);
        double theta = GOLDEN * slot + spin;
        return new Vec3(Math.cos(theta) * across, y, Math.sin(theta) * across);
    }

    public static double riseY(double from, double target, double elapsed, int ticks) {
        return Mth.lerp(smooth(elapsed / ticks), from, target);
    }

    public static double grow(double age, Profile profile) {
        double t = smooth((age - 18) / (profile.rise().ticks() + 21.0));
        return 0.24 + (profile.shellRadius() - 0.24) * t;
    }

    public static double fieldRadius(Profile profile, double age) {
        return profile.pullRange() * (.22 + .78 * smooth(age / 46));
    }

    public static double flight(double age, int startTick, int slot) {
        return smooth((age - startTick) / (49 + (slot % 5) * 5.0));
    }

    public static boolean inColumn(Vec3 origin, Vec3 center, Vec3 target, double reach, double shell) {
        double dx = target.x - origin.x;
        double dz = target.z - origin.z;
        return dx * dx + dz * dz <= reach * reach && target.y >= origin.y - 4 && target.y <= center.y + shell + 2;
    }

    public static Vec3 pull(Vec3 center, Vec3 target, Vec3 velocity, double radius, boolean player) {
        Vec3 delta = center.subtract(target);
        double horizontal = Math.min(player ? .76 : 1.05, 0.10 * delta.horizontalDistance());
        Vec3 toward = new Vec3(delta.x, 0, delta.z).normalize().scale(horizontal);
        double lift = Mth.clamp((delta.y + Math.min(1.1, radius * .22)) * .115, -.43, player ? 1.05 : 1.32);
        return new Vec3(velocity.x * .2 + toward.x * .8, lift, velocity.z * .2 + toward.z * .8);
    }

    private static double smooth(double value) {
        double t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static Vec3 drift(Vec3 from, Vec3 to, double amount, int slot) {
        if (amount <= 0) {
            return from;
        }
        if (amount >= 1) {
            return to;
        }
        double angle = slot * GOLDEN + amount * Math.PI * 1.35;
        double swing = Math.sin(Math.PI * amount) * (0.74 + slot % 5 * 0.13);
        return from.lerp(to, amount).add(Math.cos(angle) * swing, swing * 1.4, Math.sin(angle) * swing);
    }

    public static double strength(double distance, double radius) {
        return Mth.clamp(1 - distance / radius, 0, 1);
    }

    public record Source(BlockPos origin, int tint, int blockState, int liftTick, boolean displaced) {
    }

    public record Rise(int ticks, double height) {
    }

    public record Profile(Rise rise, int gatherTicks, double pullRange, double impactRange, double shockRange,
                          float impactDamage, double shellRadius) {
    }

    public enum Phase { RISE, GATHER, FALL, IMPACT, DISSOLVE, LEGACY }
}
