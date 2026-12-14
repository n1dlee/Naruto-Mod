package com.sekwah.narutomod.datagen;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.item.armor.NarutoOutfitItems.Family;
import net.minecraft.client.renderer.texture.atlas.sources.DirectoryLister;
import net.minecraft.client.renderer.texture.atlas.sources.SingleFile;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.common.data.SpriteSourceProvider;

import java.util.List;
import java.util.Optional;

public class NarutoSpriteSourceGen extends SpriteSourceProvider {
    public NarutoSpriteSourceGen(PackOutput output, ExistingFileHelper fileHelper, String modid) {
        super(output, fileHelper, modid);
    }

    @Override
    protected void addSources() {
        // Since 1.19.3 only directories declared here end up on the block atlas; anything
        // else a model references renders as the missing-texture magenta. "blocks" itself
        // was never listed, which is why the imported 3D weapon/scroll models came out
        // purple until it was added.
        var blocks = this.atlas(BLOCKS_ATLAS)
                .addSource(addFolder("blocks"))
                .addSource(addFolder("blocks/weapons"))
                .addSource(addFolder("blocks/deco"))
                .addSource(addFolder("items"));
        for (Family family : Family.values()) {
            blocks.addSource(single(family.texture()));
        }
        for (String texture : List.of("robe_mizukage", "robe_raikage", "robe_tsuchikage", "mask_obito3", "robe_hood")) {
            blocks.addSource(single(texture));
        }
    }

    private static SingleFile single(String texture) {
        return new SingleFile(new ResourceLocation(NarutoMod.MOD_ID, texture), Optional.empty());
    }

    private DirectoryLister addFolder(String folderName) {
        return new DirectoryLister(folderName, folderName + "/");
    }
}
