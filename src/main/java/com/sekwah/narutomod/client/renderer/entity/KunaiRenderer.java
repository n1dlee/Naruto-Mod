package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sekwah.narutomod.entity.projectile.KunaiEntity;
import com.sekwah.narutomod.item.NarutoItems;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;


public class KunaiRenderer extends ArrowRenderer<KunaiEntity> {
   public static final ResourceLocation RES_ARROW = new ResourceLocation("narutomod", "textures/entity/projectiles/kunai.png");
   private final ItemRenderer itemRenderer;
   private final ItemStack threeProngModel;

   public KunaiRenderer(EntityRendererProvider.Context manager) {
      super(manager);
      this.itemRenderer = manager.getItemRenderer();
      this.threeProngModel = new ItemStack(NarutoItems.THREE_PRONG_KUNAI.get());
   }

   @Override
   public void render(KunaiEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
      if (!entity.isThreeProng()) {
         super.render(entity, yaw, partialTick, pose, buffer, light);
         return;
      }
      pose.pushPose();
      pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) - 90));
      pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) + 90));
      pose.scale(.76f, .76f, .76f);
      this.itemRenderer.renderStatic(this.threeProngModel, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
              pose, buffer, entity.level(), entity.getId());
      pose.popPose();
   }

   /**
    * Returns the location of an entity's texture.
    */
   @Override
   public ResourceLocation getTextureLocation(KunaiEntity entity) {
      return RES_ARROW;
   }

}
