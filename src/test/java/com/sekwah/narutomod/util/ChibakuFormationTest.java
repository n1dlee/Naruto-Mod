package com.sekwah.narutomod.util;

import com.sekwah.narutomod.events.ChibakuLanding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChibakuFormationTest {
    @Test
    void shellPointsAreSeparatedAndStayAtUnitRadiusAsItTurns() {
        int count = ChibakuFormation.MAX_SOURCES;
        for (int i = 0; i < count; i++) {
            Vec3 point = ChibakuFormation.radial(i, count, 1.13);
            assertEquals(1, point.length(), 1.0e-9);
            for (int j = i + 1; j < count; j++) {
                assertTrue(point.distanceTo(ChibakuFormation.radial(j, count, 1.13)) > 0.35);
            }
        }
    }

    @Test
    void debrisBeginsAtTheObservedSurfaceAndSettlesOnTheShell() {
        var from = new Vec3(11, 60, 44);
        var to = new Vec3(10, 71, 46);
        assertEquals(from, ChibakuFormation.drift(from, to, -1, 5));
        assertEquals(to, ChibakuFormation.drift(from, to, 1, 5));
        assertTrue(ChibakuFormation.drift(from, to, 0.5, 5).y > from.lerp(to, 0.5).y);
        assertEquals(0, ChibakuFormation.flight(7, 8, 0));
        assertTrue(ChibakuFormation.flight(22, 8, 0) > ChibakuFormation.flight(22, 20, 6));
        assertEquals(1, ChibakuFormation.flight(200, 56, 14));
    }

    @Test
    void pullAndImpactHaveBoundedProfiles() {
        var player = ChibakuFormation.PLAYER;
        assertEquals(0, ChibakuFormation.strength(player.shockRange() + 1, player.shockRange()));
        assertEquals(1, ChibakuFormation.strength(0, player.pullRange()));
        assertTrue(player.impactRange() < player.shockRange());
        assertTrue(ChibakuFormation.grow(20, player) < ChibakuFormation.grow(35, player));
        assertEquals(13, ChibakuFormation.grow(900, player), 1.0e-8);
        assertEquals(64, ChibakuFormation.fieldRadius(player, 46), 1.0e-8);
        assertEquals(96, ChibakuFormation.fieldRadius(ChibakuFormation.NPC, 46), 1.0e-8);
        assertTrue(ChibakuFormation.fieldRadius(player, 0) < ChibakuFormation.fieldRadius(player, 25));
    }

    @Test
    void playerCoreClimbsToExactlyEightyBlocksOverItsOriginalFeet() {
        var rise = ChibakuFormation.PLAYER.rise();
        for (double feet : new double[] {-42.625, 65.0, 196.8}) {
            double from = feet + ChibakuFormation.ORIGIN_LIFT;
            double end = feet + rise.height();
            assertEquals(from, ChibakuFormation.riseY(from, end, 0, rise.ticks()), 1.0e-8);
            assertEquals(80, ChibakuFormation.riseY(from, end, rise.ticks(), rise.ticks()) - feet, 1.0e-8);
            double last = from;
            for (int tick = 1; tick <= rise.ticks(); tick++) {
                double y = ChibakuFormation.riseY(from, end, tick, rise.ticks());
                assertTrue(y >= last && y <= end && y - last < 1.5);
                last = y;
            }
        }
    }

    @Test
    void elevatedCoreStillPullsAtGroundLevelButNotBeyondTheColumnsEdge() {
        var player = ChibakuFormation.PLAYER;
        Vec3 origin = new Vec3(-12, 64, 5);
        Vec3 sky = origin.add(0, 80, 0);
        Vec3 victim = origin.add(63, 1, 0);
        assertTrue(ChibakuFormation.inColumn(origin, sky, victim, player.pullRange(), player.shellRadius()));
        assertFalse(ChibakuFormation.inColumn(origin, sky, victim.add(2, 0, 0), player.pullRange(), player.shellRadius()));
        assertFalse(ChibakuFormation.inColumn(origin, sky, victim.subtract(0, 8, 0), player.pullRange(), player.shellRadius()));
        var pull = ChibakuFormation.pull(sky, victim, Vec3.ZERO, player.shellRadius(), true);
        assertTrue(pull.x < 0 && pull.y > 0 && pull.y <= 1.05);
        assertEquals(0, ChibakuLanding.remainingDistance(54, 64, 118));
        assertEquals(4, ChibakuLanding.remainingDistance(58, 64, 118));
    }

    @Test
    void fragmentSyncKeepsBlockAndReleaseTimeAndLimitsTheVisualBudget() {
        var sources = IntStream.range(0, 90).mapToObj(i ->
                new ChibakuFormation.Source(new BlockPos(i - 40, 64, -5), 0x908878, 117 + i, i / 4 + 8, i % 2 == 0)).toList();
        assertEquals(sources.subList(0, ChibakuFormation.MAX_SOURCES),
                ChibakuDebrisCodec.read(ChibakuDebrisCodec.write(sources)));
    }
}
