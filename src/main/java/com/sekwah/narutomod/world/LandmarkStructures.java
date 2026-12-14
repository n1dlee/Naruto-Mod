package com.sekwah.narutomod.world;

import com.sekwah.narutomod.NarutoMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class LandmarkStructures {
    private static final DeferredRegister<StructureType<?>> STRUCTURES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, NarutoMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, NarutoMod.MOD_ID);

    static final RegistryObject<StructureType<LandmarkStructure>> LANDMARK =
            STRUCTURES.register("landmark", () -> () -> LandmarkStructure.CODEC);
    static final RegistryObject<StructurePieceType> LANDMARK_PIECE =
            PIECES.register("landmark_template", () -> (context, tag) -> new LandmarkPiece(context.structureTemplateManager(), tag));

    private LandmarkStructures() {}

    public static void register(IEventBus bus) {
        STRUCTURES.register(bus);
        PIECES.register(bus);
    }
}
