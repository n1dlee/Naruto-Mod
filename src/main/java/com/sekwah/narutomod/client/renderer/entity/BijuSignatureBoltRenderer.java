package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sekwah.narutomod.client.renderer.BijuWeaponVfx;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class BijuSignatureBoltRenderer extends EntityRenderer<BijuSignatureProjectile> {
    private static final ResourceLocation FALLBACK_TEXTURE = new ResourceLocation("minecraft", "textures/atlas/blocks.png");

    public BijuSignatureBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BijuSignatureProjectile projectile, float yaw, float partial,
                       PoseStack poses, MultiBufferSource buffers, int light) {
        BijuWeaponVfx.bijuSignatureBolt(poses.last().pose(), buffers, Vec3.ZERO, projectile.getDeltaMovement(),
                projectile.tickCount + partial, projectile.style(), 1);
        super.render(projectile, yaw, partial, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BijuSignatureProjectile projectile) {
        return FALLBACK_TEXTURE;
    }
}
