package com.sekwah.narutomod.client.model.item.model;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.sekclib.util.ModelUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class KageHatModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(NarutoMod.MOD_ID, "kage_hat"), "main");

    public KageHatModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        var mesh = ModelUtils.createBlankHumanoidMesh();
        var head = mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        var hat = head.addOrReplaceChild("hat_shell", CubeListBuilder.create(), PartPose.offset(0, -.075f, 0));
        for (int i = 0; i < 2; i++) {
            var facet = hat.addOrReplaceChild("facet_" + i, CubeListBuilder.create(),
                    PartPose.offsetAndRotation(0, -8.75f, 0, 0, Mth.PI / 4 + i * Mth.HALF_PI, 0));
            panel(facet, "facing", .866f, -.25f, -4.0354f, Mth.PI, .866f, 3.392f);
            panel(facet, "opposite", .866f, -.25f, 11.6146f, 0, -.866f, -4.2037f);
        }
        var seal = hat.addOrReplaceChild("crest", CubeListBuilder.create(),
                PartPose.offsetAndRotation(.15f, -9.05f, -.10f, 0, Mth.PI / 4, 0));
        emblem(seal, "left_crest", 39, .866f, 0, -4.1104f, Mth.PI, .866f, 2.5f, 3.392f);
        emblem(seal, "right_crest", 23, 0, -.5514f, -3.6204f, Mth.HALF_PI, -3.5459f, 3.0514f, 7.4279f);
        crestTubes(hat, "upper_pin", 3.121f, -9.8946f);
        crestTubes(hat, "lower_pin", 4.771f, -8.9446f);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void panel(PartDefinition parent, String name, float x, float y, float z, float yaw,
                              float faceX, float faceZ) {
        var frame = parent.addOrReplaceChild(name, CubeListBuilder.create(),
                PartPose.offsetAndRotation(x, y, z, 0, yaw, 0));
        frame.addOrReplaceChild("fabric", CubeListBuilder.create().texOffs(-10, 0)
                        .addBox(-7.5f, -.0361f, -9.9375f, 15, 0, 10),
                PartPose.offsetAndRotation(faceX, 2.5f, faceZ, -.6589f, 0, 0));
    }

    private static void emblem(PartDefinition parent, String name, int u, float x, float y, float z, float yaw,
                               float faceX, float faceY, float faceZ) {
        var frame = parent.addOrReplaceChild(name, CubeListBuilder.create(),
                PartPose.offsetAndRotation(x, y, z, 0, yaw, 0));
        frame.addOrReplaceChild("ink", CubeListBuilder.create().texOffs(u, 16)
                        .addBox(u == 23 ? -.5f : -7.5f, -.0361f, -8.9375f, 8, 0, 9),
                PartPose.offsetAndRotation(faceX, faceY, faceZ, -.6589f, 0, 0));
    }

    private static void crestTubes(PartDefinition hat, String name, float x, float y) {
        var knots = hat.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, 0));
        knots.addOrReplaceChild("near", CubeListBuilder.create().texOffs(30, 0).addBox(-2, 0, -1, 4, 0, 2),
                PartPose.offsetAndRotation(0, 0, -1.7125f, -Mth.HALF_PI, 1.0472f, 2.138f));
        knots.addOrReplaceChild("far", CubeListBuilder.create().texOffs(30, 0).addBox(-2, .575f, -.275f, 4, 0, 2),
                PartPose.offsetAndRotation(.879f, -.0304f, 2, -Mth.HALF_PI, -1.0472f, 2.138f));
    }
}
