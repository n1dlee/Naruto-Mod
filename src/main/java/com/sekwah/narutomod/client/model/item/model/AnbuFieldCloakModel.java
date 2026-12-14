package com.sekwah.narutomod.client.model.item.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sekwah.narutomod.NarutoMod;
import com.sekwah.sekclib.util.ModelUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class AnbuFieldCloakModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(NarutoMod.MOD_ID, "anbu_field_cloak"), "main");
    public static final ModelLayerLocation SENJU_LAYER =
            new ModelLayerLocation(new ResourceLocation(NarutoMod.MOD_ID, "senju_cloak"), "main");
    private final ModelPart leftHem;
    private final ModelPart rightHem;

    public AnbuFieldCloakModel(ModelPart root) {
        super(root);
        leftHem = this.body.getChild("left_hem");
        rightHem = this.body.getChild("right_hem");
    }

    public static LayerDefinition createLayer() {
        return createLayer(false);
    }

    public static LayerDefinition createSenjuLayer() {
        return createLayer(true);
    }

    private static LayerDefinition createLayer(boolean senju) {
        var mesh = ModelUtils.createBlankHumanoidMesh();
        var torso = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, senju ? 0 : 35).addBox(-4.2f, .15f, -2.3f, 8.4f, 11.5f, 4.6f, new CubeDeformation(.18f))
                .texOffs(senju ? 29 : 0, senju ? 0 : 36).addBox(-4.8f, -.65f, -2.4f, 9.6f, 2.3f, 5.0f), PartPose.ZERO);
        torso.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(senju ? 0 : 46, senju ? 20 : 4).addBox(-3.8f, -2.2f, 1.2f, 7.6f, 2.7f, 1.55f)
                .texOffs(senju ? 24 : 40, senju ? 20 : 36).addBox(-1.3f, .6f, -2.75f, 2.6f, 2.8f, .58f), PartPose.ZERO);
        torso.addOrReplaceChild("left_hem", CubeListBuilder.create()
                .texOffs(senju ? 0 : 19, senju ? 29 : 38).addBox(-.15f, 0, -.38f, 4.9f, 12.5f, .95f),
                PartPose.offsetAndRotation(0, 10.7f, 2.55f, .18f, -.16f, -.09f));
        torso.addOrReplaceChild("right_hem", CubeListBuilder.create()
                .texOffs(senju ? 14 : 13, senju ? 29 : 38).addBox(-4.75f, 0, -.38f, 4.9f, 12.5f, .95f),
                PartPose.offsetAndRotation(0, 10.7f, 2.55f, .18f, .16f, .09f));
        mesh.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(senju ? 29 : 2, senju ? 29 : 37).addBox(-1.0f, -2.35f, -2.35f, 4.7f, 4.1f, 4.7f, new CubeDeformation(.22f)),
                PartPose.offset(5, 2, 0));
        mesh.getRoot().addOrReplaceChild("right_arm", CubeListBuilder.create().mirror()
                .texOffs(senju ? 29 : 2, senju ? 29 : 37).addBox(-3.7f, -2.35f, -2.35f, 4.7f, 4.1f, 4.7f, new CubeDeformation(.22f)),
                PartPose.offset(-5, 2, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                               float red, float green, float blue, float alpha) {
        leftHem.resetPose();
        rightHem.resetPose();
        float stride = Mth.clamp((leftLeg.xRot - rightLeg.xRot) * .15f, -.31f, .31f);
        float lift = crouching ? .22f : 0;
        leftHem.xRot += lift + stride;
        rightHem.xRot += lift - stride;
        super.renderToBuffer(poses, vertices, light, overlay, red, green, blue, alpha);
        leftHem.resetPose();
        rightHem.resetPose();
    }
}
