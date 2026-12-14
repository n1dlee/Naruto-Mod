package com.sekwah.narutomod.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class LandmarkStructure extends Structure {
    public static final Codec<LandmarkStructure> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter(structure -> structure.template),
            Codec.intRange(2, 32).fieldOf("deck").forGetter(structure -> structure.deck),
            StringRepresentable.fromEnum(LandmarkTerrain.Setting::values).fieldOf("site").forGetter(structure -> structure.site)
    ).apply(instance, LandmarkStructure::new));

    private final ResourceLocation template;
    private final int deck;
    private final LandmarkTerrain.Setting site;

    private LandmarkStructure(StructureSettings settings, ResourceLocation template, int deck, LandmarkTerrain.Setting site) {
        super(settings);
        this.template = template;
        this.deck = deck;
        this.site = site;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var templateAsset = context.structureTemplateManager().get(this.template);
        if (templateAsset.isEmpty()) return Optional.empty();
        var size = templateAsset.get().getSize();
        if (size.getX() < 1 || size.getZ() < 1 || size.getX() > 192 || size.getZ() > 192 || size.getY() <= this.deck) {
            return Optional.empty();
        }
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        int x = centerX - size.getX() / 2;
        int z = centerZ - size.getZ() / 2;
        var platform = LandmarkTerrain.platform(this.site, sample(context, x, z, size.getX(), size.getZ()), this.deck);
        if (platform.isEmpty()) return Optional.empty();
        int y = platform.getAsInt() - this.deck;
        if (y < context.heightAccessor().getMinBuildHeight()
                || y + size.getY() > context.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        var start = new BlockPos(x, y, z);
        return Optional.of(new GenerationStub(new BlockPos(centerX, platform.getAsInt(), centerZ),
                pieces -> pieces.addPiece(new LandmarkPiece(context.structureTemplateManager(), this.template, start))));
    }

    private static List<LandmarkTerrain.Sample> sample(GenerationContext context, int x, int z, int width, int depth) {
        var terrain = new ArrayList<LandmarkTerrain.Sample>(9);
        var generator = context.chunkGenerator();
        var height = context.heightAccessor();
        var state = context.randomState();
        for (int ix : new int[] {width / 7, width / 2, width - 1 - width / 7}) {
            for (int iz : new int[] {depth / 7, depth / 2, depth - 1 - depth / 7}) {
                terrain.add(new LandmarkTerrain.Sample(
                        generator.getBaseHeight(x + ix, z + iz, Heightmap.Types.WORLD_SURFACE_WG, height, state),
                        generator.getBaseHeight(x + ix, z + iz, Heightmap.Types.OCEAN_FLOOR_WG, height, state)));
            }
        }
        return terrain;
    }

    @Override
    public StructureType<?> type() {
        return LandmarkStructures.LANDMARK.get();
    }
}
