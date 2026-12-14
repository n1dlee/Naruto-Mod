package com.sekwah.narutomod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sekwah.narutomod.client.model.entity.EightTailsModel;
import com.sekwah.narutomod.client.model.entity.FiveTailsModel;
import com.sekwah.narutomod.client.model.entity.FourTailsModel;
import com.sekwah.narutomod.client.model.entity.KuramaFoxModel;
import com.sekwah.narutomod.client.model.entity.OneTailModel;
import com.sekwah.narutomod.client.model.entity.SevenTailsModel;
import com.sekwah.narutomod.client.model.entity.SixTailsModel;
import com.sekwah.narutomod.client.model.entity.ThreeTailsModel;
import com.sekwah.narutomod.client.model.entity.TwoTailsModel;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.client.renderer.entity.BijuRigParts;
import com.sekwah.narutomod.util.BijuRigGeometry;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BijuModelBoundsTest {
    @Test
    void headBoundsEncloseEveryRigAtRestAndDuringATurn() {
        for (var variant : TailedBeastVariant.values()) {
            checkHead(new BijuRigGeometry.Frame(variant, 0, 0, 0, new BijuRigGeometry.Stance(0, 0, false)));
            checkHead(new BijuRigGeometry.Frame(variant, 37, -42, .26f, new BijuRigGeometry.Stance(-.21f, -13, false)));
            checkHead(new BijuRigGeometry.Frame(variant, -70, 18, -.21f, new BijuRigGeometry.Stance(0, 62, true)));
        }
    }

    @Test
    void protrudingHeadCanBeHitWithoutInflatingThePhysicalBody() {
        var variant = TailedBeastVariant.KOKUO;
        var geometry = new BijuRigGeometry.Frame(variant, 0, 0, 0, new BijuRigGeometry.Stance(0, 0, false));
        double halfWidth = variant.getWidth() / 2;
        var torso = new AABB(-halfWidth, 0, -halfWidth, halfWidth, variant.getHeight(), halfWidth);
        Vec3 from = new Vec3(0, 7, 8);
        Vec3 to = from.add(0, 0, -4);
        assertTrue(torso.clip(from, to).isEmpty());
        assertTrue(geometry.headBounds(Vec3.ZERO).clip(from, to).isPresent());
    }

    @Test
    void legacyEyeOverlaysTurnWithTheHeadAndMatatabiDrawsOnlyOneBody() {
        for (var variant : TailedBeastVariant.values()) {
            var root = rig(variant);
            var parts = BijuRigParts.bind(variant, root);
            if (variant == TailedBeastVariant.MATATABI) assertFalse(root.getChild("bodyFlamed").visible);
            if (parts.eyes() == null) {
                assertEquals(TailedBeastVariant.SAIKEN, variant);
                continue;
            }
            parts.head().xRot = .22f;
            parts.head().yRot = -.54f;
            parts.followHead();
            assertEquals(parts.head().xRot, parts.eyes().xRot);
            assertEquals(parts.head().yRot, parts.eyes().yRot);
            parts.reset();
            assertEquals(0, parts.eyes().yRot, 1e-5);
        }
    }

    private static void checkHead(BijuRigGeometry.Frame frame) {
        var variant = frame.variant();
        var root = rig(variant);
        boolean alternate = variant == TailedBeastVariant.MATATABI || variant == TailedBeastVariant.KOKUO;
        ModelPart head = variant == TailedBeastVariant.KURAMA ? root.getChild("body").getChild("biped_head")
                : root.getChild(alternate ? "field_78148_b" : "field_78115_e")
                .getChild(alternate ? "field_78150_a" : "field_78116_c");
        head.yRot += frame.headYaw() * Mth.DEG_TO_RAD;
        head.xRot += frame.headPitch();
        var bounds = frame.headBounds(Vec3.ZERO).inflate(.001);
        assertTrue(bounds.contains(frame.mouth()), variant + " mouth");
        var poses = poseStack(frame);
        int[] sampled = {0};
        root.visit(poses, (pose, path, index, box) -> {
            if (path.contains("/field_78116_c") || path.contains("/field_78150_a") || path.contains("/biped_head")) {
                sample(pose, box, bounds, variant);
                sampled[0]++;
            }
        });
        assertTrue(sampled[0] > 0, variant.getName());
    }

    private static PoseStack poseStack(BijuRigGeometry.Frame frame) {
        var poses = new PoseStack();
        var variant = frame.variant();
        float scale = variant.getRenderScale();
        double height = variant.getFeetOffset() * scale;
        double pivot = frame.stance().pivot(variant) - height;
        poses.translate(0, height, 0);
        poses.mulPose(Axis.YP.rotationDegrees(180 - (float) frame.bodyYaw()));
        poses.translate(0, pivot + frame.stance().lift(), 0);
        poses.mulPose(Axis.XP.rotationDegrees(frame.stance().pitchDegrees()));
        poses.translate(0, -pivot, 0);
        poses.scale(-scale, -scale, scale);
        return poses;
    }

    private static void sample(PoseStack.Pose pose, ModelPart.Cube box, AABB bounds, TailedBeastVariant variant) {
        for (float x : new float[]{box.minX, box.maxX}) {
            for (float y : new float[]{box.minY, box.maxY}) {
                for (float z : new float[]{box.minZ, box.maxZ}) {
                    var vertex = pose.pose().transformPosition(new Vector3f(x / 16, y / 16, z / 16));
                    assertTrue(bounds.contains(vertex.x, vertex.y, vertex.z), () -> variant + " misses " + vertex + " in " + bounds);
                }
            }
        }
    }

    private static ModelPart rig(TailedBeastVariant variant) {
        return (switch (variant) {
            case SHUKAKU -> OneTailModel.createBodyLayer();
            case MATATABI -> TwoTailsModel.createBodyLayer();
            case ISOBU -> ThreeTailsModel.createBodyLayer();
            case SON_GOKU -> FourTailsModel.createBodyLayer();
            case KOKUO -> FiveTailsModel.createBodyLayer();
            case SAIKEN -> SixTailsModel.createBodyLayer();
            case CHOMEI -> SevenTailsModel.createBodyLayer();
            case GYUKI -> EightTailsModel.createBodyLayer();
            case KURAMA -> KuramaFoxModel.createBodyLayer();
        }).bakeRoot();
    }

}
