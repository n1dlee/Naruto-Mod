package com.sekwah.narutomod;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.sekwah.narutomod.client.model.item.model.LegacyOutfitMeshes;
import com.sekwah.narutomod.client.model.item.model.LegacyOutfitModel;
import com.sekwah.narutomod.item.armor.NarutoOutfitItems.Family;
import com.sekwah.narutomod.util.GustFront;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static net.minecraft.world.item.ArmorItem.Type.BOOTS;
import static net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
import static net.minecraft.world.item.ArmorItem.Type.HELMET;
import static net.minecraft.world.item.ArmorItem.Type.LEGGINGS;
import static org.junit.jupiter.api.Assertions.*;

class FieldGearAssetsTest {
    private static final List<String> BOOTS_PARTS = List.of("left_leg", "right_leg");
    private static final List<String> CHEST_PARTS = List.of("body", "left_arm", "right_arm");
    private static final List<String> ALL_PARTS = List.of("head", "hat", "body", "left_arm", "right_arm", "left_leg", "right_leg");
    private static final List<String> WEAPONS = List.of("sound_gauntlet", "spear_retractable", "claw",
            "kunai_blade", "cleaver", "kunai_3prong", "folding_fan");

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void eachOutfitPieceHasAUniqueRecipeAVolumeAndBothTranslations() throws IOException {
        var recipes = new HashSet<List<?>>();
        var atlas = json("/assets/minecraft/atlases/blocks.json").getAsJsonArray("sources").asList().stream()
                .map(JsonElement::getAsJsonObject)
                .filter(source -> source.has("resource"))
                .map(source -> source.get("resource").getAsString())
                .toList();
        for (Family family : Family.values()) {
            checkTexture(family.texture());
            assertTrue(atlas.contains("narutomod:" + family.texture()), family.name());
            for (var slot : slots(family).keySet()) {
                String id = family.id() + "_" + slots(family).get(slot);
                var recipe = checkItem(id);
                assertTrue(recipes.add(List.of(recipe.get("pattern"), recipe.get("key"))), id);
                var item = model("item/" + id);
                assertEquals("narutomod:" + family.texture(), item.getAsJsonObject("textures").get("fabric").getAsString());
                assertModelVolume(item);
            }
        }
        assertEquals(33, recipes.size());
    }

    @Test
    void armorGeometryBakesIntoTheIntendedSlotsAndMantleHemsExist() {
        for (Family family : Family.values()) {
            for (ArmorItem.Type slot : slots(family).keySet()) {
                var root = LegacyOutfitMeshes.bake(family, slot, false).bakeRoot();
                var expected = switch (slot) {
                    case CHESTPLATE -> CHEST_PARTS;
                    case HELMET -> List.of("head");
                    case LEGGINGS, BOOTS -> BOOTS_PARTS;
                };
                assertTrue(expected.stream().map(root::getChild).anyMatch(FieldGearAssetsTest::hasCubes), family + "/" + slot);
                for (String part : ALL_PARTS) {
                    if (!expected.contains(part)) {
                        assertFalse(hasCubes(root.getChild(part)), family + "/" + slot + "/" + part);
                    }
                }
            }
            var classic = LegacyOutfitMeshes.bake(family, CHESTPLATE, false).bakeRoot();
            var slim = LegacyOutfitMeshes.bake(family, CHESTPLATE, true).bakeRoot();
            assertDoesNotThrow(() -> new LegacyOutfitModel(classic, family.mantle()), family.name());
            assertDoesNotThrow(() -> new LegacyOutfitModel(slim, family.mantle()), family.name());
        }
    }

    @Test
    void weaponMeshesAndAllOverrideTexturesExistWithMatchingCoordinates() throws IOException {
        for (String id : WEAPONS) {
            checkItem(id);
            checkWeaponModel(model("item/" + id));
        }
        var spear = model("item/spear_retractable");
        var overrides = spear.getAsJsonArray("overrides");
        assertEquals(7, overrides.size());
        var socket = parent(spear).getAsJsonArray("elements").get(0).getAsJsonObject();
        for (int i = 0; i < overrides.size(); i++) {
            var override = overrides.get(i).getAsJsonObject();
            assertEquals((i + 1) / 7.0f, override.getAsJsonObject("predicate").get("narutomod:spear_extension").getAsFloat());
            var stage = model(path(override.get("model").getAsString()));
            checkWeaponModel(stage);
            assertEquals(spear.get("display"), stage.get("display"));
            var stageSocket = parent(stage).getAsJsonArray("elements").get(0).getAsJsonObject();
            assertEquals(socket.get("from"), stageSocket.get("from"));
            assertEquals(socket.get("to"), stageSocket.get("to"));
        }
        assertTrue(parent(model("item/spear_retractable_stage_7")).getAsJsonArray("elements").size() > 4);

        var closed = model("item/folding_fan");
        var open = model(path(closed.getAsJsonArray("overrides").get(0).getAsJsonObject().get("model").getAsString()));
        checkWeaponModel(open);
        assertEquals(closed.get("display"), open.get("display"));
        assertTrue(parent(open).getAsJsonArray("elements").size() > parent(closed).getAsJsonArray("elements").size() * 2);
    }

    @Test
    void temariHasADistinctWiderWindFrontWithNoBackwardHits() {
        var frame = GustFront.frame(new Vec3(0, 0, 1));
        var edge = new Vec3(3, 0, 4);
        assertEquals(-1, GustFront.lane(frame, edge, GustFront.Shape.WIND));
        assertTrue(GustFront.lane(frame, edge, GustFront.Shape.TEMARI) >= 0);
        assertEquals(-1, GustFront.lane(frame, new Vec3(0, 0, -3), GustFront.Shape.TEMARI));
        assertTrue(GustFront.Shape.TEMARI.prepare() < GustFront.Shape.WIND.prepare());
    }

    private static Map<ArmorItem.Type, String> slots(Family family) {
        if (family.mantle()) {
            return Map.of(CHESTPLATE, "mantle");
        }
        if (family == Family.SAMURAI) {
            return Map.of(HELMET, "helmet", CHESTPLATE, "jacket", LEGGINGS, "leggings", BOOTS, "boots");
        }
        return Map.of(CHESTPLATE, "jacket", LEGGINGS, "leggings", BOOTS, "boots");
    }

    private static boolean hasCubes(ModelPart part) {
        return part.getAllParts().anyMatch(child -> !child.isEmpty());
    }

    private static void assertModelVolume(JsonObject mesh) {
        assertTrue(mesh.getAsJsonArray("elements").asList().stream().anyMatch(element -> {
            var box = element.getAsJsonObject();
            var a = box.getAsJsonArray("from");
            var b = box.getAsJsonArray("to");
            return a.get(0).getAsDouble() < b.get(0).getAsDouble()
                    && a.get(1).getAsDouble() < b.get(1).getAsDouble()
                    && a.get(2).getAsDouble() < b.get(2).getAsDouble();
        }));
    }

    private void checkWeaponModel(JsonObject item) throws IOException {
        var geometry = parent(item);
        var textures = item.getAsJsonObject("textures");
        assertModelVolume(geometry);
        for (var layer : textures.entrySet()) {
            checkTexture(path(layer.getValue().getAsString()));
        }
        for (var box : geometry.getAsJsonArray("elements")) {
            for (var face : box.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                String key = face.getValue().getAsJsonObject().get("texture").getAsString();
                assertTrue(textures.has(key.substring(1)), key);
            }
        }
    }

    private JsonObject checkItem(String id) throws IOException {
        var recipe = json("/data/narutomod/recipes/" + id + ".json");
        assertEquals("narutomod:" + id, recipe.getAsJsonObject("result").get("item").getAsString());
        for (String lang : Set.of("en_us", "ru_ru")) {
            assertTrue(json("/assets/narutomod/lang/" + lang + ".json").has("item.narutomod." + id), lang + "/" + id);
        }
        return recipe;
    }

    private void checkTexture(String path) throws IOException {
        try (var image = getClass().getResourceAsStream("/assets/narutomod/textures/" + path + ".png")) {
            assertNotNull(ImageIO.read(Objects.requireNonNull(image, path)), path);
        }
    }

    private JsonObject parent(JsonObject item) throws IOException {
        return model(path(item.get("parent").getAsString()));
    }

    private static String path(String location) {
        return location.substring(location.indexOf(':') + 1);
    }

    private JsonObject model(String model) throws IOException {
        return json("/assets/narutomod/models/" + model + ".json");
    }

    private JsonObject json(String path) throws IOException {
        try (var reader = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
