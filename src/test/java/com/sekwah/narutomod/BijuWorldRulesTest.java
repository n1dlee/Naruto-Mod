package com.sekwah.narutomod;

import com.google.gson.JsonParser;
import com.sekwah.narutomod.entity.BossEncounterLedger;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.world.BijuHabitats;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BijuWorldRulesTest {
    @Test
    void deathAndConfirmedRemovalDoNotResetWorldUniqueness() {
        var live = new BossEncounterLedger();
        UUID id = new UUID(0, 10);
        assertTrue(live.rememberBiju(TailedBeastVariant.SHUKAKU, id));
        live.record(id, BlockPos.ZERO, 1);
        live.releaseMissing((ignored, pos) -> true);
        var restored = BossEncounterLedger.read(live.save(new CompoundTag()));
        assertTrue(restored.available(BlockPos.ZERO, BlockPos.ZERO, ignored -> null));
        assertTrue(restored.hasAppeared(TailedBeastVariant.SHUKAKU));
        assertTrue(restored.admitsBiju(TailedBeastVariant.SHUKAKU, id));
        assertFalse(restored.rememberBiju(TailedBeastVariant.SHUKAKU, new UUID(0, 11)));
        assertFalse(restored.hasAppeared(TailedBeastVariant.MATATABI));
    }

    @Test
    void olderWorldKeepsOneStableOriginalAndTheFoxTrialHasItsOwnSlot() {
        var old = new BossEncounterLedger();
        UUID original = new UUID(0, 1);
        UUID duplicate = new UUID(0, 2);
        old.record(duplicate, new BlockPos(1100, 50, -300), 8);
        old.record(original, new BlockPos(35, 64, 80), 8);
        var legacyTag = old.save(new CompoundTag());
        legacyTag.remove("BijuAppearances");
        var migrated = BossEncounterLedger.read(legacyTag);
        assertTrue(migrated.admitsBiju(TailedBeastVariant.GYUKI, original));
        assertFalse(migrated.admitsBiju(TailedBeastVariant.GYUKI, duplicate));
        var duplicatePos = new BlockPos(1100, 50, -300);
        assertTrue(migrated.available(duplicatePos, duplicatePos, ignored -> null));
        assertFalse(migrated.hasAppeared(TailedBeastVariant.KURAMA));
        assertTrue(migrated.rememberBiju(TailedBeastVariant.KURAMA, duplicate));
        assertFalse(BossEncounterLedger.read(migrated.save(new CompoundTag())).admitsBiju(TailedBeastVariant.KURAMA, original));
    }

    @Test
    void defaultDatapackHasDistinctBiomesForAllEightWildBeastsAndTheTrial() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Set<String> biomes = new HashSet<>();
        for (var variant : TailedBeastVariant.values()) {
            String id = BijuHabitats.tag(variant).location().getPath();
            assertEquals("biju/" + variant.getName(), id);
            var resource = getClass().getResourceAsStream("/data/narutomod/tags/worldgen/biome/" + id + ".json");
            assertNotNull(resource, id);
            try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
                var values = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("values");
                assertFalse(values.isEmpty(), id);
                if (variant == TailedBeastVariant.SHUKAKU) assertEquals("minecraft:desert", values.get(0).getAsString());
                for (var element : values) assertTrue(biomes.add(element.getAsString()), element.getAsString());
            }
        }
    }
}
