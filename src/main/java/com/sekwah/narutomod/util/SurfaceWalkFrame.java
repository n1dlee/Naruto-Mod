package com.sekwah.narutomod.util;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SurfaceWalkFrame {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private SurfaceWalkFrame() {
    }

    public static Quaternionf orientation(Direction surface, float bodyYaw, Vec3 preferredForward) {
        Vec3 out = SurfaceStride.normal(surface.getOpposite());
        Vec3 tangent = SurfaceStride.project(preferredForward, out).normalize();
        Quaternionf frame = surface == Direction.UP ? new Quaternionf().rotateX(Mth.PI)
                : new Quaternionf().rotationTo(0, 1, 0, (float) out.x, (float) out.y, (float) out.z);
        if (tangent.lengthSqr() < 1.0e-6) {
            return frame;
        }
        Vec3 vanilla = Vec3.directionFromRotation(0.0f, bodyYaw);
        Vector3f rotated = frame.transform((float) vanilla.x, 0, (float) vanilla.z, new Vector3f());
        Vec3 facing = new Vec3(rotated.x, rotated.y, rotated.z);
        float turn = (float) Math.atan2(out.dot(facing.cross(tangent)), facing.dot(tangent));
        return frame.premul(new Quaternionf().rotationAxis(turn, (float) out.x, (float) out.y, (float) out.z));
    }

    public static float cameraRoll(Direction surface, float yaw, float strength) {
        if (surface.getAxis().isVertical()) return 0;
        Vec3 right = Vec3.directionFromRotation(0.0f, yaw + 90.0f);
        return (float) SurfaceStride.normal(surface).dot(right) * 18.0f * strength;
    }

    public static Vec3 forward(Direction face, float yaw, Vec3 look) {
        Vec3 flat = Vec3.directionFromRotation(0, yaw);
        if (face.getAxis().isVertical()) return flat;
        Vec3 tangent = SurfaceStride.project(look, SurfaceStride.normal(face));
        if (tangent.lengthSqr() < .0225) {
            tangent = SurfaceStride.project(flat, SurfaceStride.normal(face)).add(0, .18, 0);
        }
        return tangent.normalize();
    }

    public static Vec3 movement(Direction face, float yaw, Vec3 look, float drive, float strafe) {
        Vec3 forward = forward(face, yaw, look);
        Vec3 localUp = face.getAxis().isVertical() ? UP : SurfaceStride.normal(face.getOpposite());
        Vec3 left = localUp.cross(forward).normalize();
        Vec3 delta = forward.scale(drive).add(left.scale(strafe));
        return delta.scale(1 / Math.max(1, delta.length()));
    }

    public static Look relativeLook(Quaternionf rotatedBody, float yaw, Vec3 aim) {
        var local = new Quaternionf(rotatedBody).conjugate().transform((float) aim.x, (float) aim.y, (float) aim.z, new Vector3f());
        float pitch = (float) -Math.asin(Mth.clamp(local.y, -1, 1));
        float headYaw = local.x * local.x + local.z * local.z < .0001f ? 0
                : Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-local.x, local.z)) - yaw) * Mth.DEG_TO_RAD;
        return new Look(Mth.clamp(headYaw, -.79f, .79f), Mth.clamp(pitch, -.64f, .64f));
    }

    public static Vec3 detach(Direction face, Vec3 velocity) {
        var normal = SurfaceStride.normal(face);
        return SurfaceStride.project(velocity, normal).scale(.5)
                .add(normal.scale(-.30)).add(0, face == Direction.UP ? 0 : .27, 0);
    }

    public record Look(float yaw, float pitch) {}
}
