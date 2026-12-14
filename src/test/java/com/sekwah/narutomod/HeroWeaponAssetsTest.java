package com.sekwah.narutomod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sekwah.narutomod.util.NuibariPath;
import com.sekwah.narutomod.util.HeroWeaponReach;
import com.sekwah.narutomod.client.model.item.model.KageHatModel;
import com.sekwah.narutomod.client.model.item.model.ObitoWarMaskModel;
import com.sekwah.narutomod.client.model.item.model.AnbuFieldCloakModel;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeroWeaponAssetsTest {
    @Test
    void needleUsesAClippedSegmentNotAnInfiniteLineOrARadiusAttack() {
        var from = new Vec3(0, 1.7, 0);
        var wall = new Vec3(5, 1.7, 0);
        var first = new AABB(1, 0, -.3, 1.6, 1.8, .3);
        var second = new AABB(3, 0, -.3, 3.6, 1.8, .3);
        var behindWall = new AABB(5.6, 0, -.3, 6.2, 1.8, .3);
        var nextToTheLine = new AABB(2, 0, .8, 3, 2, 1.4);
        assertTrue(NuibariPath.contact(from, wall, first).orElseThrow().x
                < NuibariPath.contact(from, wall, second).orElseThrow().x);
        assertTrue(NuibariPath.contact(from, wall, behindWall).isEmpty());
        assertTrue(NuibariPath.contact(from, wall, nextToTheLine).isEmpty());
        assertTrue(NuibariPath.contact(from, from, first).isEmpty());
    }

    @Test
    void heldThrownAndRetractingScytheModelsResolveIndependently() throws Exception {
        var held = model("item/scythe_hidan");
        var flight = model("item/scythe_hidan_flight");
        assertEquals("narutomod:custom/scythe3blade", held.get("parent").getAsString());
        assertEquals("narutomod:custom/scythe3blade_thrown", flight.get("parent").getAsString());
        assertTrue(model("custom/scythe3blade").getAsJsonArray("elements").size() > 20);
        assertTrue(model("custom/scythe3blade_thrown").getAsJsonArray("elements").size() > 10);
        assertEquals("narutomod:item/scythe_hidan_grip",
                held.getAsJsonArray("overrides").get(0).getAsJsonObject().get("model").getAsString());
        assertTrue(model("item/scythe_hidan_grip").getAsJsonArray("elements").size() >= 2);
        try (var texture = getClass().getResourceAsStream("/assets/narutomod/textures/blocks/scythe_3blade_red.png")) {
            assertTrue(Objects.requireNonNull(texture).readNBytes(8).length == 8);
        }
    }

    @Test
    void anbuCloakHasItsOwnVolumetricItemAndRecipeWithoutReplacingTheMask() throws Exception {
        var cloak = model("item/anbu_field_cloak");
        assertTrue(model("custom/anbu_field_cloak").getAsJsonArray("elements").size() >= 6);
        assertFalse(cloak.get("parent").getAsString().endsWith("generated"));
        var recipe = json("/data/narutomod/recipes/anbu_field_cloak.json");
        assertEquals("narutomod:anbu_field_cloak", recipe.getAsJsonObject("result").get("item").getAsString());
    }

    @Test
    void senjuUsesTheSameVolumetricParentAndItsOwnWhiteEmblemAtlas() throws Exception {
        var anbu = model("item/anbu_field_cloak");
        var senju = model("item/senju_cloak");
        assertEquals(anbu.get("parent"), senju.get("parent"));
        assertFalse(anbu.get("textures").equals(senju.get("textures")));
        for (var key : new String[]{"left_hem", "right_hem", "collar"}) {
            assertTrue(AnbuFieldCloakModel.createSenjuLayer().bakeRoot().getChild("body").hasChild(key));
        }
        for (String variant : new String[]{"cloth", "preview"}) {
            try (var input = getClass().getResourceAsStream("/assets/narutomod/textures/blocks/gear/senju_field_" + variant + ".png")) {
                var image = ImageIO.read(Objects.requireNonNull(input));
                assertEquals(64, image.getWidth());
                int marked = variant.equals("cloth") ? image.getRGB(7, 10) : image.getRGB(11, 42);
                assertTrue((marked & 0xff) >= 235);
            }
        }
        var atlas = json("/assets/minecraft/atlases/blocks.json");
        assertTrue(atlas.toString().contains("narutomod:robe_hood"));
    }

    @Test
    void wideWeaponsDoNotReachOppositeSideOrThroughExcessiveHeight() {
        var forward = new Vec3(0, 0, 1);
        assertTrue(HeroWeaponReach.arc(Vec3.ZERO, forward, new Vec3(2.5, 0, 3), 6, .42));
        assertFalse(HeroWeaponReach.arc(Vec3.ZERO, forward, new Vec3(4.5, 0, 1), 6, .67));
        assertFalse(HeroWeaponReach.arc(Vec3.ZERO, forward, new Vec3(0, 0, -2), 6, .42));
        assertFalse(HeroWeaponReach.arc(Vec3.ZERO, forward, new Vec3(0, 3, 1), 6, .42));
        assertFalse(HeroWeaponReach.arc(Vec3.ZERO, forward, new Vec3(0, 0, 6.1), 6, .42));
    }

    @Test
    void secondWeaponWaveResolvesEveryModelAndKeepsSasukesBladeSeparate() throws Exception {
        for (String name : new String[]{"anbu_sword", "scythe_madara", "black_receiver",
                "yagura_staff", "adamantine_nyoi", "adamantine_nyoi_extended", "chokuto"}) {
            var item = model("item/" + name);
            var parent = item.get("parent").getAsString().split(":")[1];
            assertTrue(model(parent).getAsJsonArray("elements").size() >= 1);
            for (var texture : item.getAsJsonObject("textures").entrySet()) {
                var resource = texture.getValue().getAsString().split(":")[1];
                try (var input = getClass().getResourceAsStream("/assets/narutomod/textures/" + resource + ".png")) {
                    assertEquals(8, Objects.requireNonNull(input, resource).readNBytes(8).length);
                }
            }
        }
        assertFalse(model("item/chokuto").get("parent").equals(model("item/kusanagi").get("parent")));
    }

    @Test
    void allFiveKageHatsKeepTheirOwnTextureAndTheWornLayersBake() throws Exception {
        var master = model("custom/kage_hat_display");
        assertTrue(master.getAsJsonArray("elements").size() >= 7);
        for (String village : new String[]{"hokage", "kazekage", "mizukage", "raikage", "tsuchikage"}) {
            String id = village + "_hat";
            var held = model("item/" + id);
            assertEquals("narutomod:robe_" + village, held.getAsJsonObject("textures").get("panel").getAsString());
            assertEquals("narutomod:" + id, json("/data/narutomod/recipes/" + id + ".json")
                    .getAsJsonObject("result").get("item").getAsString());
            try (var texture = getClass().getResourceAsStream("/assets/narutomod/textures/robe_" + village + ".png")) {
                assertEquals(8, Objects.requireNonNull(texture).readNBytes(8).length);
            }
        }
        assertTrue(KageHatModel.createLayer().bakeRoot().getChild("head").hasChild("hat_shell"));
        assertTrue(ObitoWarMaskModel.createLayer().bakeRoot().getChild("head").hasChild("porcelain_shell"));
        assertTrue(model("item/obito_war_mask").getAsJsonArray("elements").size() >= 4);
    }

    @Test
    void consumableToolsKeepTheirOwnThreeDimensionalModelsAndRecipes() throws Exception {
        for (String id : new String[]{"poison_senbon", "poison_bomb", "medical_scroll", "biju_map"}) {
            var item = model("item/" + id);
            var parent = item.get("parent").getAsString().split(":")[1];
            assertTrue(model(parent).getAsJsonArray("elements").size() >= 1, id);
            assertEquals("narutomod:" + id, json("/data/narutomod/recipes/" + id + ".json")
                    .getAsJsonObject("result").get("item").getAsString());
        }
    }

    private JsonObject model(String name) throws Exception {
        return json("/assets/narutomod/models/" + name + ".json");
    }

    private JsonObject json(String path) throws Exception {
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream(path));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
