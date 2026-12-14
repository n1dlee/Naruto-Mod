package com.sekwah.narutomod.client.model.item.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sekwah.narutomod.item.armor.NarutoOutfitItems.Family;
import com.sekwah.narutomod.item.armor.NarutoOutfitItems.Style;
import com.sekwah.sekclib.util.ModelUtils;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.item.ArmorItem;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class LegacyOutfitMeshes {
    private static final Map<Family, JsonObject> SOURCES = new ConcurrentHashMap<>();
    private static final List<String> LEGS = List.of("right_leg", "left_leg");

    private LegacyOutfitMeshes() {}

    public static LayerDefinition bake(Family family, ArmorItem.Type type, boolean slim) {
        var mesh = ModelUtils.createBlankHumanoidMesh();
        var root = mesh.getRoot();
        if (type == ArmorItem.Type.BOOTS) {
            for (String leg : LEGS) {
                addFootwear(root, leg, family);
            }
            return LayerDefinition.create(mesh, 64, 64);
        }
        var source = SOURCES.computeIfAbsent(family, LegacyOutfitMeshes::readMesh);
        var parts = source.getAsJsonObject("parts");
        var roots = switch (type) {
            case CHESTPLATE -> List.of("body", "right_arm", "left_arm");
            case LEGGINGS -> LEGS;
            case HELMET -> List.of("head");
            case BOOTS -> throw new IllegalStateException("Boots are built in a separate layer");
        };
        for (String name : roots) {
            String key = "biped_" + name;
            var spec = parts.getAsJsonObject(key);
            if (spec != null) {
                var width = slim && name.endsWith("_arm") ? .78f : 1f;
                append(root, parts, name, key, spec, width, true);
            }
        }
        var dimensions = source.getAsJsonArray("texture");
        return LayerDefinition.create(mesh, dimensions.get(0).getAsInt(), dimensions.get(1).getAsInt());
    }

    private static JsonObject readMesh(Family family) {
        String path = "/assets/narutomod/outfits/" + (family.mantle() ? "kage_mantle" : family.id()) + ".json";
        try (var source = Objects.requireNonNull(LegacyOutfitMeshes.class.getResourceAsStream(path), path);
             var reader = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load armor mesh " + path, error);
        }
    }

    private static void append(PartDefinition parent, JsonObject parts, String name, String key, JsonObject spec,
                               float width, boolean root) {
        var pos = spec.getAsJsonArray("pos");
        var rot = spec.getAsJsonArray("rot");
        var cubes = CubeListBuilder.create();
        for (var value : spec.getAsJsonArray("boxes")) {
            addBox(cubes, value.getAsJsonArray(), width);
        }
        var part = parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(
                num(pos, 0) * (root ? 1 : width), num(pos, 1), num(pos, 2),
                num(rot, 0), num(rot, 1), num(rot, 2)));
        for (var entry : parts.entrySet()) {
            var child = entry.getValue().getAsJsonObject();
            var link = child.get("parent");
            if (!link.isJsonNull() && key.equals(link.getAsString())) {
                append(part, parts, entry.getKey(), entry.getKey(), child, width, false);
            }
        }
    }

    private static void addBox(CubeListBuilder mesh, JsonArray b, float width) {
        mesh.mirror(b.get(9).getAsBoolean()).texOffs(b.get(0).getAsInt(), b.get(1).getAsInt())
                .addBox(num(b, 2) * width, num(b, 3), num(b, 4), num(b, 5) * width, num(b, 6), num(b, 7),
                        new CubeDeformation(num(b, 8)));
    }

    private static void addFootwear(PartDefinition root, String leg, Family family) {
        boolean right = "right_leg".equals(leg);
        var style = family.shoeStyle();
        var shoe = CubeListBuilder.create().mirror(!right);
        boolean plate = style == Style.PLATE;
        boolean open = style == Style.SANDALS;
        shoe.texOffs(0, 24).addBox(-2f, 10.7f, -2.1f, 4, 1.4f, 4.2f, new CubeDeformation(.48f))
                .texOffs(0, 23).addBox(-2f, open ? 9.8f : 7.9f, -1.8f, 4, open ? 1.6f : 3.7f, 3.8f,
                        new CubeDeformation(plate ? .56f : .39f));
        var detail = CubeListBuilder.create().mirror(!right).texOffs(0, 25);
        switch (style) {
            case SANDALS -> detail.addBox(-1.76f, 9.6f, -2.23f, 3.52f, .94f, 1.48f, new CubeDeformation(.17f));
            case BOOT -> detail.addBox(-1.75f, 8.22f, -2.34f, 3.5f, .76f, .82f, new CubeDeformation(.19f));
            case WRAP -> {
                for (int band = 0; band < 3; band++) {
                    detail.addBox(-2, 8.2f + .76f * band, -1.8f, 4, .28f, 3.8f, new CubeDeformation(.52f));
                }
            }
            case PLATE -> detail.addBox(-1.75f, 8.22f, -2.34f, 3.5f, 2.85f, .82f, new CubeDeformation(.29f));
        }
        root.addOrReplaceChild(leg, shoe, PartPose.offset(right ? -1.9f : 1.9f, 12, 0))
                .addOrReplaceChild("instep", detail, PartPose.ZERO);
    }

    private static float num(JsonArray values, int index) {
        return values.get(index).getAsFloat();
    }
}
