package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sekwah.narutomod.client.renderer.BijuWeaponVfx;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile.Style;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSurfaceHazardEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public final class BijuHazardRenderer extends EntityRenderer<BijuSurfaceHazardEntity> {
    public BijuHazardRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BijuSurfaceHazardEntity hazard, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        BijuWeaponVfx.bijuHazard(poses.last().pose(), buffers, hazard.radius(), hazard.tickCount + partial,
                hazard.style().tint(), hazard.style() == Style.CORROSIVE);
        super.render(hazard, yaw, partial, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BijuSurfaceHazardEntity hazard) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
