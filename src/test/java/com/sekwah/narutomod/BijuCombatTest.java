package com.sekwah.narutomod;

import com.sekwah.narutomod.entity.BijuChakraReserve;
import com.sekwah.narutomod.entity.BossEncounterLedger;
import com.sekwah.narutomod.entity.BossSpawnProgression;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.util.BijuArc;
import com.sekwah.narutomod.util.BijuMapReading;
import net.minecraft.core.BlockPos;
import com.sekwah.narutomod.util.BijuChargePath;
import com.sekwah.narutomod.util.BijudamaProfile;
import com.sekwah.narutomod.util.BijuSignaturePose;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BijuCombatTest {
    @Test
    void eachTailDoublesTheReserveAndRawDamageButRadiusDoesNotChangeThePeak() {
        assertEquals(75_000, BijuChakraReserve.capacityFor(1));
        assertEquals(19_200_000, BijuChakraReserve.capacityFor(9));
        assertThrows(IllegalArgumentException.class, () -> BijuChakraReserve.capacityFor(10));
        assertEquals(0.5f, BijudamaProfile.damage(1, 5, 0));
        assertEquals(64f, BijudamaProfile.damage(8, 7, 0));
        assertEquals(128f, BijudamaProfile.damage(9, 13, 0));
        for (int tails = 2; tails <= 9; tails++) {
            assertEquals(BijuChakraReserve.capacityFor(tails - 1) * 2, BijuChakraReserve.capacityFor(tails));
            assertEquals(BijudamaProfile.damage(tails - 1, 4, 2) * 2, BijudamaProfile.damage(tails, 12, 6));
            assertEquals(BijudamaProfile.damage(tails, 4, 0), BijudamaProfile.damage(tails, 12, 0));
        }
        assertEquals(0, BijudamaProfile.damage(9, 5, 5.01));
        assertEquals(0, BijudamaProfile.damage(9, 0, 0));
    }

    @Test
    void reserveCommitsOnceAndAnInterruptedWindupKeepsOnlyOneQuarterOfTheCost() {
        var pool = new BijuChakraReserve(8);
        assertTrue(pool.reserve(BijuChakraReserve.BOMB_COST));
        assertEquals(8_448_000, pool.remaining());
        assertFalse(pool.reserve(400));
        for (int i = 0; i < 250; i++) {
            pool.tick(false);
        }
        assertEquals(8_448_000, pool.remaining());
        assertTrue(pool.finish(false));
        assertEquals(9_312_000, pool.remaining());
        assertFalse(pool.finish(false));
        assertTrue(pool.reserve(BijuChakraReserve.BOMB_COST));
        assertTrue(pool.finish(true));
        assertFalse(pool.finish(true));
        assertEquals(8_160_000, pool.remaining());
    }

    @Test
    void exhaustedBeastNeedsARealRestAndOldSavesKeepTheirFillFraction() {
        var pool = new BijuChakraReserve(8);
        var old = new CompoundTag();
        old.putFloat("BossChakra", 225);
        pool.load(old, 8);
        assertEquals(4_800_000, pool.remaining());
        for (int i = 0; i < 4; i++) {
            assertTrue(pool.reserve(BijuChakraReserve.BOMB_COST));
            pool.finish(true);
        }
        assertTrue(pool.exhausted());
        assertFalse(pool.reserve(400));
        for (int i = 0; i < 100; i++) {
            pool.tick(true);
        }
        assertEquals(192_000, pool.remaining());
        for (int i = 0; i < 700; i++) {
            pool.tick(true);
        }
        assertFalse(pool.exhausted());
    }

    @Test
    void restartingDuringWindupCannotDuplicateAChargeOrLoseItsRefund() {
        var beast = new BijuChakraReserve(1);
        assertTrue(beast.reserve(BijuChakraReserve.BOMB_COST));
        var tag = new CompoundTag();
        beast.save(tag);
        beast.load(tag, 1);
        assertEquals(72_750, beast.remaining());
        assertFalse(beast.finish(false));
        beast.save(tag);
        beast.load(tag, 1);
        assertEquals(72_750, beast.remaining());
    }

    @Test
    void chargeHitsOnlyAlongItsActualStepAndShellRecoversWithoutAnAngleSnap() {
        Vec3 start = Vec3.ZERO;
        Vec3 stopped = new Vec3(0, 0, .85);
        assertTrue(BijuChargePath.contacts(start, stopped, new AABB(.4, 0, .8, .5, 1, .9), 1, 3));
        assertFalse(BijuChargePath.contacts(start, stopped, new AABB(.4, 0, 1.5, .5, 1, 1.6), .5, 3));
        assertFalse(BijuChargePath.contacts(start, stopped, new AABB(2, 0, 0, 3, 1, 1), 1, 3));
        assertFalse(BijuChargePath.contacts(start, stopped, new AABB(0, 4, 0, 1, 5, 1), 1, 3));
        assertTrue(BijuChargePath.speed(4, 21, .9) > BijuChargePath.speed(0, 21, .9));
        assertTrue(BijuChargePath.meleeReachSqr(11.7, .6) < 8 * 8);
        float release = BijuSignaturePose.shellRotation(BijuSignaturePose.SHELL_ROLL, 10, 0, 1);
        assertEquals(Mth.wrapDegrees(release),
                BijuSignaturePose.shellRotation(BijuSignaturePose.SHELL_SETTLE, 0, 11, 0));
        assertEquals(0f, BijuSignaturePose.shellRotation(BijuSignaturePose.SHELL_SETTLE, 8, 11, 0));
    }

    @Test
    void formerNumericVariantsStayStableAndKuramaNeverRollsAsARoamingBeast() {
        assertEquals(TailedBeastVariant.SHUKAKU, TailedBeastVariant.byId(0));
        assertEquals(TailedBeastVariant.GYUKI, TailedBeastVariant.byKey("", 7));
        assertEquals(TailedBeastVariant.KURAMA, TailedBeastVariant.byKey("kurama", 0));
        assertEquals(13, BossSpawnProgression.minimumRank(TailedBeastVariant.KURAMA));
        assertFalse(TailedBeastVariant.roaming().contains(TailedBeastVariant.KURAMA));
        var random = RandomSource.create(9006);
        for (int i = 0; i < 1_000; i++) {
            assertTrue(BossSpawnProgression.rollBeast(random, 13).orElseThrow().getTails() <= 8);
        }
    }

    @Test
    void boulderArcHitsItsFrozenTargetAndRoarCannotHitBehindTheFox() {
        Vec3 from = new Vec3(0, 10, 0);
        Vec3 impact = new Vec3(12, 0, 16);
        double gravity = .058;
        Vec3 velocity = BijuArc.velocity(from, impact, gravity);
        assertTrue(velocity.y > 0);
        int ticks = (int) Math.round((impact.x - from.x) / velocity.x);
        for (int i = 0; i < ticks; i++) {
            from = from.add(velocity);
            velocity = velocity.subtract(0, gravity, 0);
        }
        assertEquals(0, from.distanceTo(impact), 1.0e-8);
        assertTrue(BijuChargePath.inFront(new Vec3(0, 0, 1), new Vec3(4, 2, 12), .58));
        assertFalse(BijuChargePath.inFront(new Vec3(0, 0, 1), new Vec3(4, 0, -12), .58));
    }

    @Test
    void surveyScrollDoesNotRevealKuramaOrAboveRankBeastsAndOnlyShowsAHeading() {
        var ledger = new BossEncounterLedger();
        ledger.record(UUID.randomUUID(), new BlockPos(20, 80, 0), 9);
        ledger.record(UUID.randomUUID(), new BlockPos(30, 80, 0), 8);
        ledger.record(UUID.randomUUID(), new BlockPos(2, 80, 0));
        ledger.record(UUID.randomUUID(), new BlockPos(-130, 80, -120), 1);
        BossEncounterLedger restored = BossEncounterLedger.read(ledger.save(new CompoundTag()));
        var shukaku = restored.closestRoamingBiju(BlockPos.ZERO, 10, 768).orElseThrow();
        assertEquals(TailedBeastVariant.SHUKAKU, shukaku.variant());
        assertEquals(new BijuMapReading("nw", "medium"), BijuMapReading.from(BlockPos.ZERO, shukaku.position()));
        assertEquals(TailedBeastVariant.GYUKI,
                restored.closestRoamingBiju(BlockPos.ZERO, 13, 768).orElseThrow().variant());
        assertTrue(restored.closestRoamingBiju(BlockPos.ZERO, 13, 25).isEmpty());
    }
}
