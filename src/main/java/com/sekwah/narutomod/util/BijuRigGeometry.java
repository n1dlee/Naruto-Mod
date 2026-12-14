package com.sekwah.narutomod.util;

import com.sekwah.narutomod.entity.TailedBeastVariant;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

public final class BijuRigGeometry {
    private static final Head[] HEADS = Arrays.stream(TailedBeastVariant.values()).map(BijuRigGeometry::profile).toArray(Head[]::new);

    private BijuRigGeometry() {}

    public static Head head(TailedBeastVariant variant) {
        return HEADS[variant.ordinal()];
    }

    private static Head profile(TailedBeastVariant variant) {
        // Neutral head subtrees in block units, after the legacy rig's scale and feet offset.
        return switch (variant) {
            case SHUKAKU -> new Head(11.4, -4, 1.12, 3.57, 5.76, .88, 3.07, 4.04, 3.05);
            case MATATABI -> new Head(3, -6, 1.27, 4.15, 7.04, .65, 3.34, 4.96, 3.31);
            case ISOBU -> new Head(16, -2, 1.92, .82, 4.47, .28, 3.33, 1.92, 3.30);
            case SON_GOKU -> new Head(11, -2.2, 2.85, 5.86, 13.57, .21, 3.98, 8.65, 3.76);
            case KOKUO -> new Head(13.75, -3, 2.18, 5.33, 9.41, .94, 6.93, 6.65, 6.51);
            case SAIKEN -> new Head(14, 1, 2.55, 6.59, 12.60, -2.10, 2.62, 7.90, 2.59);
            case CHOMEI -> new Head(5, -.50, .65, 7.98, 10.36, -.16, 1.32, 8.63, 1.29);
            case GYUKI -> new Head(4, -5, 2.53, 5.73, 10.27, .15, 4.48, 6.89, 4.43);
            case KURAMA -> new Head(-1.5, -5, 3.59, 14.75, 19.40, -1.28, 5.92, 15.2, 5.88);
        };
    }

    public static float headYaw(float body, float head) {
        return Mth.clamp(Mth.wrapDegrees(head - body), -50, 50);
    }

    public static float pitch(BijuSignaturePose pose, float age, float recoil, float charge) {
        return recoil * recoil * .35f - charge * charge * .16f + switch (pose) {
            case WIND_GATHER -> -.20f * fraction(age, 24);
            case FLAME_GATHER -> -.31f * fraction(age, 20);
            case SHELL_TUCK -> .45f * fraction(age, 24);
            case SHELL_ROLL -> .42f;
            case STEAM_GATHER, HORN_CHARGE, WING_DIVE -> .16f;
            case LAVA_GATHER, ACID_GATHER -> -.23f * fraction(age, 21);
            case TENTACLE_GATHER, SCALES_GATHER -> -.10f * fraction(age, 25);
            case FOX_GATHER -> -.29f * fraction(age, 30);
            case FOX_ROAR -> .19f * (1 - fraction(age, 20));
            default -> 0;
        };
    }

    public static Stance stance(BijuSignaturePose pose, int tick, int carry, float partial) {
        float age = tick + partial;
        return switch (pose) {
            case SHELL_ROLL, SHELL_SETTLE ->
                    new Stance(0, -BijuSignaturePose.shellRotation(pose, tick, carry, partial), true);
            case SHELL_TUCK -> new Stance(-.5f * fraction(age, 24), -8 * fraction(age, 24), false);
            case HORN_CHARGE -> new Stance(0, -8, false);
            case STEAM_GATHER -> new Stance(0, -8 * fraction(age, 22), false);
            case WING_DIVE -> new Stance(0, 14 * Mth.sin(fraction(age, 8) * Mth.HALF_PI), false);
            case TENTACLE_WAVE -> new Stance(0, -5 * Mth.sin(age * .26f), false);
            default -> new Stance(0, 0, false);
        };
    }

    private static float fraction(float age, float duration) {
        return Mth.clamp(age / duration, 0, 1);
    }

    public record Stance(float lift, float pitchDegrees, boolean rolling) {
        public double pivot(TailedBeastVariant variant) {
            return this.rolling ? variant.getHeight() * .4 : variant.getFeetOffset() * variant.getRenderScale();
        }
    }

    public record Head(double pivotPixelsY, double pivotPixelsZ, double halfWidth, double minY, double maxY,
                       double back, double front, double mouthHeight, double mouthDepth) {
        public AABB neutralBounds() {
            return new AABB(-this.halfWidth, this.minY, this.back, this.halfWidth, this.maxY, this.front);
        }
    }

    public record Frame(TailedBeastVariant variant, double bodyYaw, float headYaw, float headPitch, Stance stance) {
        public Vec3 apply(Vec3 local) {
            var head = BijuRigGeometry.head(this.variant);
            double scale = this.variant.getRenderScale();
            var pivot = new Vec3(0, (this.variant.getFeetOffset() - head.pivotPixelsY / 16) * scale,
                    -head.pivotPixelsZ * scale / 16);
            var angled = local.subtract(pivot).xRot(-this.headPitch).yRot(-this.headYaw * Mth.DEG_TO_RAD).add(pivot);
            var bodyPivot = new Vec3(0, this.stance.pivot(this.variant), 0);
            return angled.subtract(bodyPivot).xRot(this.stance.pitchDegrees * Mth.DEG_TO_RAD).add(bodyPivot)
                    .add(0, this.stance.lift, 0).yRot((float) -this.bodyYaw * Mth.DEG_TO_RAD);
        }

        public Vec3 mouth() {
            var head = BijuRigGeometry.head(this.variant);
            return this.apply(new Vec3(0, head.mouthHeight, head.mouthDepth));
        }

        public AABB headBounds(Vec3 feet) {
            var head = BijuRigGeometry.head(this.variant);
            Vec3 start = this.apply(new Vec3(-head.halfWidth, head.minY, head.back));
            AABB box = new AABB(start, start);
            for (double x : new double[] {-head.halfWidth, head.halfWidth}) {
                for (double y : new double[] {head.minY, head.maxY}) {
                    for (double z : new double[] {head.back, head.front}) {
                        var corner = this.apply(new Vec3(x, y, z));
                        box = box.minmax(new AABB(corner, corner));
                    }
                }
            }
            return box.move(feet);
        }
    }
}
