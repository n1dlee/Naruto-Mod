package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sekwah.narutomod.entity.EarthPlatformEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public final class EarthPlatformRenderer extends EntityRenderer<EarthPlatformEntity> {
    public EarthPlatformRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(EarthPlatformEntity entity, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                stack.pushPose();
                stack.translate(x - .98, 0, z - .98);
                stack.scale(.98f, .28f, .98f);
                var state = (x == z ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState();
                blocks.renderSingleBlock(state, stack, buffers, light, OverlayTexture.NO_OVERLAY);
                stack.popPose();
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(EarthPlatformEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
