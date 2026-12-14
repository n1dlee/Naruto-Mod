package com.sekwah.narutomod.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyDirtBlock;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChibakuTerrainLeaseTest {
    @Test
    void terrainMarkerPersistsTheExactBlockStateOwnerAndIndependentExpiry() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var cast = new UUID(0, 10);
        var expected = Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, true);
        var lease = ChibakuTerrainLease.capture(cast, expected, 400);
        var saved = new CompoundTag();
        lease.write(saved);
        var restored = ChibakuTerrainLease.read(saved);
        assertNotNull(restored);
        assertEquals(cast, restored.cast());
        assertSame(expected, restored.state(BuiltInRegistries.BLOCK.asLookup()));
        assertFalse(restored.due(399));
        assertTrue(restored.due(400));
    }

    @Test
    void onlyTheOwningCastMayReleaseTerrainEarly() {
        var owner = new UUID(0, 10);
        var it = new ChibakuTerrainLease(owner, new CompoundTag(), 400);
        assertSame(it, it.release(new UUID(0, 11), 80));
        assertTrue(it.release(owner, 80).due(80));
        assertFalse(it.due(80));
        assertNull(ChibakuTerrainLease.read(new CompoundTag()));
    }
}
