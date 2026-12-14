package com.sekwah.narutomod.events;

import com.sekwah.narutomod.capabilities.NinjaData;
import com.sekwah.narutomod.network.s2c.RasenganImpactPacket;
import com.sekwah.narutomod.util.RasenganCharge;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RasenganImpactTest {
    @Test
    void heldSphereCanOnlyBeConsumedOnce() {
        var data = new NinjaData(false);
        assertFalse(data.consumeHeldRasengan());

        data.rasenganCharge().begin(80, 1.45f);
        data.rasenganCharge().release(0);
        data.syncRasengan();
        assertTrue(data.consumeHeldRasengan());
        assertFalse(data.isRasenganHeld());
        assertFalse(data.isRasenganReady());
        assertEquals(0, data.getRasenganDiameter());
        assertFalse(data.consumeHeldRasengan());
    }

    @Test
    void releaseFreezesBothDamageAndSizeWithoutConsumingTheSphere() {
        var charge = new RasenganCharge();
        assertTrue(charge.begin(80, 1.45f));
        assertFalse(charge.begin(1, 3));
        assertFalse(charge.consume());
        for (int tick = 0; tick < 40; tick++) charge.grow(tick);
        assertTrue(charge.release(40));
        assertFalse(charge.release(41));
        charge.grow(42);
        assertEquals(.5f, charge.strength());
        assertEquals(.95f, charge.diameter(), 1e-6);
        assertEquals(86.60254f, RasenganCharge.damage(charge.strength()), 1e-4);
        assertFalse(charge.expired(199));
        assertTrue(charge.expired(200));
    }

    @Test
    void fullChargeLatchesInHandAndDamageHasExactEndpoints() {
        var charge = new RasenganCharge();
        assertTrue(charge.begin(2, 1.45f));
        assertEquals(10f, RasenganCharge.damage(charge.strength()));
        charge.grow(1);
        charge.grow(2);
        assertEquals(RasenganCharge.Phase.HELD, charge.phase());
        assertEquals(750f, RasenganCharge.damage(charge.strength()));
        assertEquals(1.45f, charge.diameter());
    }

    @Test
    void contactUsesTheNearFaceAtAimHeight() {
        var target = new AABB(-0.35, 0, 2, 0.35, 1.8, 2.7);
        var eye = new Vec3(0, 1.62, 0);
        Vec3 result = RasenganImpactEvents.contactOnTarget(target, eye, new Vec3(0, 0, 1), 3.0);
        assertEquals(new Vec3(0, 1.62, 2), result);
    }

    @Test
    void entityPacketRoundTripsWithoutBlockDebris() {
        var packet = new RasenganImpactPacket(new ResourceLocation("minecraft", "overworld"),
                new Vec3(-122.125, 65.5, 100.375), new Vec3(0, 0, -1), 0.75F, -1, 42);
        assertEquals(packet, roundTrip(packet));
        assertFalse(packet.hitsBlock());
    }

    @Test
    void blockPacketCarriesOriginalMaterialAndFace() {
        var packet = new RasenganImpactPacket(new ResourceLocation("minecraft", "the_nether"),
                new Vec3(2.75, 90, -3.125), new Vec3(0, 1, 0), 0.45F, 1024, -18);
        RasenganImpactPacket received = roundTrip(packet);
        assertEquals(packet, received);
        assertTrue(received.hitsBlock());
    }

    private static RasenganImpactPacket roundTrip(RasenganImpactPacket packet) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RasenganImpactPacket.encode(packet, buffer);
            RasenganImpactPacket decoded = RasenganImpactPacket.decode(buffer);
            assertFalse(buffer.isReadable());
            return decoded;
        } finally {
            buffer.release();
        }
    }
}
