package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.client.renderer.BijuWeaponVfx;
import com.sekwah.narutomod.entity.projectile.HidanScytheProjectile;
import com.sekwah.narutomod.item.NarutoItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class HidanScytheFlightRenderer extends EntityRenderer<HidanScytheProjectile> {
    public static final ResourceLocation FLIGHT_MODEL = new ResourceLocation(NarutoMod.MOD_ID, "item/scythe_hidan_flight");
    private final ItemRenderer items;
    private final ItemStack stack = new ItemStack(NarutoItems.HIDAN_SCYTHE.get());

    public HidanScytheFlightRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(HidanScytheProjectile blade, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        float age = blade.tickCount + partial;
        var flight = blade.getDeltaMovement();
        var owner = blade.renderingOwner();
        if (owner != null) {
            var grip = blade.tetherAnchor(owner, partial).subtract(blade.getPosition(partial));
            BijuWeaponVfx.scytheCable(poses.last().pose(), buffers, grip, age);
        }
        poses.pushPose();
        poses.mulPose(Axis.YP.rotation((float) Mth.atan2(flight.x, flight.z)));
        poses.mulPose(Axis.XP.rotation((float) -Mth.atan2(flight.y, flight.horizontalDistance())));
        poses.mulPose(Axis.ZP.rotationDegrees(age * 52));
        items.render(stack, ItemDisplayContext.FIXED, false, poses, buffers, light, OverlayTexture.NO_OVERLAY,
                Minecraft.getInstance().getModelManager().getModel(FLIGHT_MODEL));
        poses.popPose();
        super.render(blade, yaw, partial, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(HidanScytheProjectile blade) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
