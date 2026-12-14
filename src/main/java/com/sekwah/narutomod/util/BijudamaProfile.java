package com.sekwah.narutomod.util;

import com.sekwah.narutomod.entity.TailedBeastVariant;
import net.minecraft.util.Mth;

public final class BijudamaProfile {
    public static final int WINDUP = 40;
    public static final float KURAMA_PEAK_HP = 128;
    private static final float MAX_RADIUS = 13;

    private BijudamaProfile() {
    }

    public static float radius(TailedBeastVariant variant, int rage) {
        return limitRadius(4 + variant.getTails() * 0.45f + rage * 0.8f);
    }

    public static float limitRadius(float input) {
        return Float.isFinite(input) ? Mth.clamp(input, 2, MAX_RADIUS) : 5;
    }

    public static float damage(int tails, float radius, double distance) {
        if (tails < 1 || tails > 9 || !Float.isFinite(radius) || radius <= 0
                || !Double.isFinite(distance) || distance > radius || distance < 0) {
            return 0;
        }
        return (float) (Math.scalb(KURAMA_PEAK_HP, tails - 9) * (0.26 + 0.74 * (1 - distance / radius)));
    }

    public static float core(float radius, float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return radius * 0.21f * (0.10f + 0.90f * t * t);
    }

}
