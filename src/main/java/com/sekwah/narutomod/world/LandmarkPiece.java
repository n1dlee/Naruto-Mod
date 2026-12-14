package com.sekwah.narutomod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

final class LandmarkPiece extends TemplateStructurePiece {
    LandmarkPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos origin) {
        super(LandmarkStructures.LANDMARK_PIECE.get(), 0, manager, template, template.toString(), settings(), origin);
    }

    LandmarkPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(LandmarkStructures.LANDMARK_PIECE.get(), tag, manager, template -> settings());
    }

    private static StructurePlaceSettings settings() {
        return new StructurePlaceSettings().setIgnoreEntities(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    @Override
    protected void handleDataMarker(String marker, BlockPos worldPos, ServerLevelAccessor level, RandomSource random, BoundingBox chunk) {
    }
}
