package com.sekwah.narutomod.util;

import net.minecraft.util.Mth;

public enum BijuSignaturePose {
    IDLE, WIND_GATHER, SHELL_TUCK, SHELL_ROLL, RECOVER, FLAME_GATHER, STEAM_GATHER, HORN_CHARGE, SHELL_SETTLE,
    LAVA_GATHER, ACID_GATHER, SCALES_GATHER, WING_DIVE, TENTACLE_GATHER, TENTACLE_WAVE, FOX_GATHER, FOX_ROAR;

    private static final BijuSignaturePose[] POSES = values();
    private static final float SHELL_ROTATION = 32f;

    public int pack(int tick, int carry) {
        return ordinal() << 16 | Mth.clamp(carry, 0, 255) << 8 | Mth.clamp(tick, 0, 255);
    }

    public static BijuSignaturePose byPacked(int packed) {
        int index = packed >>> 16;
        return index < POSES.length ? POSES[index] : IDLE;
    }

    public static float shellRotation(BijuSignaturePose pose, int tick, int carry, float partial) {
        return switch (pose) {
            case SHELL_ROLL -> (tick + partial) * SHELL_ROTATION;
            case SHELL_SETTLE -> tick >= 8 ? 0f : Mth.wrapDegrees(carry * SHELL_ROTATION)
                    * (1 - (float) Mth.smoothstep(Mth.clamp((tick + partial) / 8f, 0, 1)));
            default -> 0f;
        };
    }
}
