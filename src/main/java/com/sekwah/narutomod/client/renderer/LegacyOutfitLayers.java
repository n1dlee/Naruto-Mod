package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.client.model.item.model.LegacyOutfitMeshes;
import com.sekwah.narutomod.client.model.item.model.LegacyOutfitModel;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.item.armor.NarutoOutfitItems.Entry;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.client.event.EntityRenderersEvent;

final class LegacyOutfitLayers {
    private LegacyOutfitLayers() {}

    static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Entry entry : NarutoItems.OUTFITS) {
            event.registerLayerDefinition(layer(entry, false), () -> LegacyOutfitMeshes.bake(entry.family(), entry.type(), false));
            if (entry.type() == ArmorItem.Type.CHESTPLATE) {
                event.registerLayerDefinition(layer(entry, true), () -> LegacyOutfitMeshes.bake(entry.family(), entry.type(), true));
            }
        }
    }

    static void bind(EntityModelSet models) {
        for (Entry entry : NarutoItems.OUTFITS) {
            boolean mantle = entry.family().mantle();
            var classic = new LegacyOutfitModel(models.bakeLayer(layer(entry, false)), mantle);
            var slim = entry.type() == ArmorItem.Type.CHESTPLATE
                    ? new LegacyOutfitModel(models.bakeLayer(layer(entry, true)), mantle) : null;
            entry.item().get().bind(classic, slim, "textures/" + entry.family().texture() + ".png");
        }
    }

    private static ModelLayerLocation layer(Entry entry, boolean slim) {
        return new ModelLayerLocation(new ResourceLocation(NarutoMod.MOD_ID, "outfit/" + entry.item().getId().getPath()),
                slim ? "slim" : "main");
    }
}
