package com.sekwah.narutomod.client.model.item.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class LegacyOutfitModel extends HumanoidModel<LivingEntity> {
    private final ModelPart leftHem;
    private final ModelPart rightHem;

    public LegacyOutfitModel(ModelPart root, boolean mantle) {
        super(root);
        leftHem = mantle ? body.getChild("bone") : null;
        rightHem = mantle ? body.getChild("bone8") : null;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertices, int light, int overlay,
                               float red, float green, float blue, float alpha) {
        if (leftHem != null && rightHem != null) {
            leftHem.resetPose();
            rightHem.resetPose();
            float stride = Mth.clamp((leftLeg.xRot - rightLeg.xRot) * .09f, -.23f, .23f);
            float lean = crouching ? .28f : .02f;
            leftHem.xRot += lean + stride;
            rightHem.xRot += lean - stride;
        }
        super.renderToBuffer(poseStack, vertices, light, overlay, red, green, blue, alpha);
    }
}
