package com.sekwah.narutomod;

import com.sekwah.narutomod.network.s2c.KonanPaperPacket;
import com.sekwah.narutomod.util.PaperTheatre;
import com.sekwah.narutomod.util.PaperTheatre.Beat;
import com.sekwah.narutomod.util.PaperTheatre.Lane;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KonanPaperTheatreTest {
    @Test
    void serverStepAndClientInterpolationUseTheSameClippedFlight() {
        Lane lane = new Lane(new Vec3(4, 2, 9), new Vec3(4, 2, 16), 4);
        assertEquals(lane.start(), lane.at(Beat.RAIN, 4));
        assertEquals(Beat.RAIN.speed(), lane.start().distanceTo(lane.at(Beat.RAIN, 5)), 1.e-8);
        assertEquals(0, lane.at(Beat.RAIN, 5).lerp(lane.at(Beat.RAIN, 6), .4).distanceTo(lane.at(Beat.RAIN, 5.4)), 1.e-8);
        assertEquals(lane.end(), lane.at(Beat.RAIN, 20));
    }

    @Test
    void paperSeaUsesFourConsecutiveSectorsWithOneScheduleForDamageAndLight() {
        Vec3 center = Vec3.ZERO;
        Vec3 forward = new Vec3(0, 0, 1);
        double[] samples = {-5, -1.5, 1.5, 5};
        for (int i = 0; i < samples.length; i++) {
            assertEquals(i, PaperTheatre.seaBeat(center, new Vec3(1, 0, samples[i]), forward, 5.5));
            assertEquals(7 + i * 5, PaperTheatre.seaIgnition(i));
        }
        assertTrue(PaperTheatre.seaIgnition(3) < Beat.SEA.duration());
        assertEquals(PaperTheatre.WRAP_TICKS, Beat.WRAP.duration());
    }

    @Test
    void packetKeepsFlightDelayAndGroundTileHeightInDistantChunks() {
        Vec3 at = new Vec3(23_000_012.5, 95.5, -21_000_123.25);
        var packet = new KonanPaperPacket(new ResourceLocation("minecraft", "overworld"), 19, 10_321L, Beat.RAIN,
                new KonanPaperPacket.Stage(33, at, new Vec3(0, 0, 1), 5.5f),
                List.of(new Lane(at, at.add(0, 0, 15), 8)), List.of(at.add(.92, -.25, -.92)));
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            KonanPaperPacket.encode(packet, bytes);
            var copy = KonanPaperPacket.decode(bytes);
            assertEquals(packet.stage(), copy.stage());
            assertEquals(packet.lanes(), copy.lanes());
            assertEquals(packet.tick(), copy.tick());
            assertEquals(0, copy.tiles().get(0).distanceTo(packet.tiles().get(0)), 1.e-6);
            assertEquals(0, bytes.readableBytes());
        } finally {
            bytes.release();
        }
    }

    @Test
    void sceneHasABoundedGeometryBudget() {
        var at = Vec3.ZERO;
        var stage = new KonanPaperPacket.Stage(1, at, new Vec3(1, 0, 0), 5.5f);
        var world = new ResourceLocation("minecraft", "overworld");
        assertThrows(IllegalArgumentException.class, () -> new KonanPaperPacket(world, 2, 4, Beat.SEA,
                stage, List.of(), Collections.nCopies(PaperTheatre.MAX_TILES + 1, at)));
    }
}
