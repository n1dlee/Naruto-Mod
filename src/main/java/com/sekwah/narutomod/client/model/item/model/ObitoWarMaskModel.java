package com.sekwah.narutomod.client.model.item.model;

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
import net.minecraft.world.entity.LivingEntity;

public final class ObitoWarMaskModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(NarutoMod.MOD_ID, "obito_war_mask"), "main");

    public ObitoWarMaskModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        var mesh = ModelUtils.createBlankHumanoidMesh();
        var head = mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.ZERO);
        head.addOrReplaceChild("porcelain_shell", CubeListBuilder.create().texOffs(2, 2)
                        .addBox(-4, -8.05f, -4.75f, 8, 8, 6, new CubeDeformation(.34f)),
                PartPose.ZERO);
        head.addOrReplaceChild("left_rim", CubeListBuilder.create().texOffs(22, 9)
                        .addBox(-.38f, -3.55f, -.65f, .76f, 7.1f, 1.3f),
                PartPose.offsetAndRotation(4.25f, -4, -4.16f, 0, -.38f, -.045f));
        head.addOrReplaceChild("right_rim", CubeListBuilder.create().mirror()
                        .texOffs(22, 9).addBox(-.38f, -3.55f, -.65f, .76f, 7.1f, 1.3f),
                PartPose.offsetAndRotation(-4.25f, -4, -4.16f, 0, .38f, .045f));
        return LayerDefinition.create(mesh, 32, 32);
    }
}
