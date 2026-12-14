package com.sekwah.narutomod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sekwah.narutomod.world.LandmarkTerrain;
import com.sekwah.narutomod.world.LandmarkTerrain.Sample;
import com.sekwah.narutomod.world.LandmarkTerrain.Setting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class NinjaLandmarksTest {
    private static final String DATA = "/data/narutomod/";

    @BeforeAll
    static void initMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theTerrainFitRejectsIncompatibleSitesAndUnsupportedDecks() {
        assertEquals(70, LandmarkTerrain.platform(Setting.PLAIN,
                List.of(new Sample(71, 71), new Sample(69, 69)), 7).orElseThrow());
        assertTrue(LandmarkTerrain.platform(Setting.PLAIN, List.of(new Sample(70, 67)), 7).isEmpty());
        assertEquals(64, LandmarkTerrain.platform(Setting.MARSH,
                List.of(new Sample(64, 62), new Sample(63, 60), new Sample(64, 64)), 8).orElseThrow());
        assertTrue(LandmarkTerrain.platform(Setting.MARSH,
                List.of(new Sample(64, 64), new Sample(64, 64)), 8).isEmpty());
        assertTrue(LandmarkTerrain.platform(Setting.MARSH,
                List.of(new Sample(64, 51), new Sample(64, 52)), 8).isEmpty());
        assertTrue(LandmarkTerrain.platform(Setting.PLAIN,
                List.of(new Sample(71, 71), new Sample(64, 64)), 10).isEmpty());
    }

    @Test
    void bothLandmarksLoadAsVanillaTemplatesWithKnownBlocksAndNoExecutablePayloads() throws IOException {
        for (String name : List.of("hidden_rain", "hidden_leaf_market")) {
            var worldgen = json("worldgen/structure/" + name + ".json");
            var descriptor = json("landmarks/" + name + ".json");
            assertEquals("narutomod:landmark", worldgen.get("type").getAsString());
            assertEquals(descriptor.get("template"), worldgen.get("template"));
            var placement = json("worldgen/structure_set/" + name + ".json");
            assertEquals("narutomod:" + name, placement.getAsJsonArray("structures").get(0)
                    .getAsJsonObject().get("structure").getAsString());
            assertFalse(json("tags/worldgen/biome/has_structure/" + name + ".json").getAsJsonArray("values").isEmpty());

            var tag = nbt(name);
            assertEquals(3465, tag.getInt("DataVersion"));
            assertTrue(tag.getList("entities", Tag.TAG_COMPOUND).isEmpty());
            var template = new StructureTemplate();
            template.load(BuiltInRegistries.BLOCK.asLookup(), tag);
            assertEquals(descriptor.getAsJsonArray("size").get(0).getAsInt(), template.getSize().getX());
            assertEquals(descriptor.getAsJsonArray("size").get(1).getAsInt(), template.getSize().getY());
            assertEquals(descriptor.getAsJsonArray("size").get(2).getAsInt(), template.getSize().getZ());

            var palette = tag.getList("palette", Tag.TAG_COMPOUND);
            assertTrue(palette.size() >= 16, name);
            for (int i = 0; i < palette.size(); i++) {
                var state = palette.getCompound(i);
                String block = state.getString("Name");
                var known = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(block)).orElseThrow();
                var properties = state.getCompound("Properties");
                for (String key : properties.getAllKeys()) {
                    var property = known.getStateDefinition().getProperty(key);
                    assertNotNull(property, block + ":" + key);
                    assertTrue(property.getValue(properties.getString(key)).isPresent(), block + ":" + key);
                }
                assertFalse(block.contains("command_block") || block.contains("spawner"), block);
            }
            for (var voxel : tag.getList("blocks", Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) voxel;
                if (block.contains("nbt")) {
                    var data = block.getCompound("nbt");
                    assertTrue(List.of("minecraft:sign", "minecraft:hanging_sign").contains(data.getString("id")));
                    assertFalse(data.toString().contains("clickEvent"));
                }
            }
            assertTrue(tag.getList("blocks", Tag.TAG_COMPOUND).size() > 25_000);
        }
    }

    @Test
    void rainContainsASealedCanalAndTheDuelAnchorsHaveHeadroom() throws IOException {
        var cells = cells(nbt("hidden_rain"));
        var anchors = json("landmarks/hidden_rain.json").getAsJsonObject("anchors");
        for (String key : List.of("entrance", "encounter", "konan", "deva", "relay_room")) {
            var sample = anchors.getAsJsonArray(key);
            var spot = new BlockPos(sample.get(0).getAsInt(), sample.get(1).getAsInt(), sample.get(2).getAsInt());
            assertEquals("minecraft:air", cells.getOrDefault(spot, "minecraft:air"), key);
            assertEquals("minecraft:air", cells.getOrDefault(spot.above(), "minecraft:air"), key);
            assertNotNull(cells.get(spot.below()), key);
            assertNotEquals("minecraft:air", cells.get(spot.below()), key);
        }
        for (BlockPos water : List.of(new BlockPos(7, 4, 27), new BlockPos(34, 6, 28), new BlockPos(60, 4, 31))) {
            assertEquals("minecraft:water", cells.get(water));
            assertEquals("minecraft:deepslate_bricks", cells.get(new BlockPos(water.getX(), 2, water.getZ())));
        }
    }

    @Test
    void marketKeepsBothNamedShopSignsAsRelativeAnchors() throws IOException {
        var nbt = nbt("hidden_leaf_market");
        var labels = json("landmarks/hidden_leaf_market.json").getAsJsonObject("anchors");
        var signs = new HashMap<BlockPos, String>();
        for (var item : nbt.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) item;
            if (block.contains("nbt")) signs.put(pos(block), block.getCompound("nbt").toString());
        }
        for (var definition : Map.of("weapon_shop_sign", "Weapon Shop", "jutsu_shop_sign", "Jutsu Shop").entrySet()) {
            var target = labels.getAsJsonArray(definition.getKey());
            var spot = new BlockPos(target.get(0).getAsInt(), target.get(1).getAsInt(), target.get(2).getAsInt());
            assertTrue(signs.getOrDefault(spot, "").contains(definition.getValue()), definition.getKey());
        }
    }

    private static Map<BlockPos, String> cells(CompoundTag nbt) {
        var palette = nbt.getList("palette", Tag.TAG_COMPOUND);
        var found = new HashMap<BlockPos, String>();
        for (var item : nbt.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) item;
            assertNull(found.put(pos(block), palette.getCompound(block.getInt("state")).getString("Name")));
        }
        return found;
    }

    private static BlockPos pos(CompoundTag voxel) {
        var p = voxel.getList("pos", Tag.TAG_INT);
        return new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
    }

    private static CompoundTag nbt(String file) throws IOException {
        try (InputStream stream = open("structures/landmarks/" + file + ".nbt")) { return NbtIo.readCompressed(stream); }
    }

    private static JsonObject json(String file) throws IOException {
        try (var stream = new InputStreamReader(open(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(stream).getAsJsonObject();
        }
    }

    private static InputStream open(String name) {
        var stream = NinjaLandmarksTest.class.getResourceAsStream(DATA + name);
        assertNotNull(stream, name);
        return stream;
    }
}
