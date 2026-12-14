package com.sekwah.narutomod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sekwah.narutomod.abilities.JutsuScrolls;
import com.sekwah.narutomod.abilities.jutsus.ElementalTechniqueAbility;
import com.sekwah.narutomod.abilities.utility.ElementalTechnique;
import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.NinjaData;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.KamuiStep;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PremiumTechniqueTest {
    @Test
    void everyTechniqueHasAUniqueFourSealSequenceAndAnOrdinarySource() throws Exception {
        assertEquals(15, ElementalTechnique.values().length);
        Set<Long> seals = new HashSet<>();
        for (var choice : MangekyoSignature.values()) assertTrue(seals.add(choice.combo));
        String assets = "/assets/narutomod/";
        var english = json(assets + "lang/en_us.json");
        var russian = json(assets + "lang/ru_ru.json");
        for (var technique : ElementalTechnique.values()) {
            assertTrue(seals.add(technique.combo), technique.id);
            assertTrue(Long.toString(technique.combo).matches("[123]{4}"), technique.id);
            assertTrue(JutsuScrolls.requiresScroll(technique.id), technique.id);
            String scroll = "scroll_" + technique.id;
            assertTrue(english.has("narutomod:" + technique.id) && russian.has("narutomod:" + technique.id), technique.id);
            assertTrue(english.has("item.narutomod." + scroll) && russian.has("item.narutomod." + scroll), scroll);
            assertTrue(json(assets + "models/item/" + scroll + ".json").has("parent"), scroll);
            String recipe = "/data/narutomod/recipes/" + scroll + ".json";
            if (technique == ElementalTechnique.BLACK_PANTHER) {
                assertNull(PremiumTechniqueTest.class.getResource(recipe), "Black Lightning is contract-only");
                assertFalse(new ElementalTechniqueAbility(technique).sharinganCopyable());
            } else {
                assertEquals("narutomod:" + scroll, json(recipe).getAsJsonObject("result").get("item").getAsString());
                assertTrue(new ElementalTechniqueAbility(technique).sharinganCopyable());
            }
        }
        for (String nature : Set.of("fire", "water", "wind", "earth", "lightning")) {
            assertEquals(3, Arrays.stream(ElementalTechnique.values()).filter(t -> t.element.equals(nature)).count(), nature);
        }
    }

    @Test
    void migratingAMangekyoPreservesItsSignatureWithoutRequiringEms() {
        var old = new NinjaData(false);
        old.setClanId("uchiha");
        old.setMangekyoAwakened(true);
        assertTrue(old.needsStartingMangekyo());
        assertTrue(old.chooseStartingMangekyo("obito"));
        assertTrue(old.hasSignatureForm("obito"));
        assertFalse(old.isEternalMangekyoAwakened());
        assertFalse(old.chooseStartingMangekyo("sasuke"));
        var restored = new NinjaData(false);
        restored.deserializeNBT(old.serializeNBT());
        assertFalse(restored.needsStartingMangekyo());
        assertTrue(restored.hasSignatureForm("obito"));
        assertFalse(restored.hasSignatureForm("sasuke"));
    }

    @Test
    void aimFanRemainsSymmetricAndKeepsItsAxisEvenLookingStraightUp() {
        for (var aim : Set.of(new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0, .35, .93).normalize(), KamuiStep.facing(0))) {
            double angle = .18;
            var left = CombatRay.fan(aim, 0, -angle);
            var center = CombatRay.fan(aim, 0, 0);
            var right = CombatRay.fan(aim, 0, angle);
            assertEquals(0, aim.distanceTo(center), 1e-6);
            assertEquals(Math.cos(angle), left.dot(center), 1e-6);
            assertEquals(Math.cos(angle), right.dot(center), 1e-6);
            assertEquals(0, left.add(right).normalize().distanceTo(center), 1e-6);
            assertTrue(left.distanceTo(right) > .35);
        }
    }

    @Test
    void barrierOnlyIntersectsInboundSegmentsNearTheirActualCrossing() {
        Vec3 origin = Vec3.ZERO;
        Vec3 forward = new Vec3(0, 0, 1);
        assertEquals(new Vec3(.8, .6, 0), CombatRay.inboundPlane(origin, forward, new Vec3(.8, .6, .4), new Vec3(0, 0, -1)));
        assertNull(CombatRay.inboundPlane(origin, forward, new Vec3(.8, .6, .4), new Vec3(0, 0, 1)));
        assertNull(CombatRay.inboundPlane(origin, forward, new Vec3(.8, .6, .4), new Vec3(1, 0, 0)));
        assertNull(CombatRay.inboundPlane(origin, forward, new Vec3(.8, .6, 6), new Vec3(0, 0, -1)));
    }

    private static JsonObject json(String path) throws Exception {
        var resource = PremiumTechniqueTest.class.getResourceAsStream(path);
        if (resource == null) throw new IllegalArgumentException("Missing resource " + path);
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
