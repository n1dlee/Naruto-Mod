package com.sekwah.narutomod;

import com.sekwah.narutomod.entity.BossCastRhythm;
import com.sekwah.narutomod.entity.BossKuramaPressure;
import com.sekwah.narutomod.entity.BossPhaseRules;
import com.sekwah.narutomod.entity.MangekyoBossVariant;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossCombatOverhaulTest {
    @Test
    void everyRosterVariantStopsAtItsOwnLastHealthBar() {
        assertEquals(28, MangekyoBossVariant.values().length);
        for (var boss : MangekyoBossVariant.values()) {
            for (int bar = 0; bar < boss.phaseCount(); bar++) {
                assertEquals(bar + 1 < boss.phaseCount(), BossPhaseRules.advances(bar, boss.phaseCount(), 200, 414, true), boss.name());
                assertFalse(BossPhaseRules.advances(bar, boss.phaseCount(), 200, 159.6f, true), boss.name());
                assertFalse(BossPhaseRules.advances(bar, boss.phaseCount(), 200, 414, false), boss.name());
            }
        }
    }

    @Test
    void shatterCannotRefillTheSamePhaseButDoesNotDisableSubsequentArmor() {
        assertFalse(BossPhaseRules.shellCanRise(1, 1, 0));
        assertFalse(BossPhaseRules.shellCanRise(2, 1, 1));
        assertTrue(BossPhaseRules.shellCanRise(2, 1, 0));
        assertTrue(BossPhaseRules.shellCanRise(0, -1, 0));
    }

    @Test
    void kuramaNeedsRoomForTheAvatarAndToleratesBriefLossOfTarget() {
        var pressure = new BossKuramaPressure();
        assertEquals(3, pressure.tick(4, 3, true, () -> false));
        int stage = pressure.tick(4, 3, true, () -> true);
        assertEquals(4, stage);
        for (int i = 1; i < 80; i++) {
            assertEquals(4, pressure.tick(4, stage, false, () -> true));
        }
        assertEquals(3, pressure.tick(4, stage, false, () -> true));
    }

    @Test
    void kuramaDepletesOneStageAtATimeAndPersistsItsTiming() {
        var saved = new CompoundTag();
        saved.putFloat("KuramaReserve", .01f);
        var first = new BossKuramaPressure();
        first.load(saved);
        assertEquals(3, first.tick(4, 4, true, () -> true));
        first.save(saved);
        var loaded = new BossKuramaPressure();
        loaded.load(saved);
        for (int i = 1; i < 34; i++) {
            assertEquals(3, loaded.tick(4, 3, true, () -> true));
        }
        assertEquals(2, loaded.tick(4, 3, true, () -> true));
    }

    @Test
    void loadingALegacyActiveCloakWaitsForTheTargetRatherThanDroppingAForm() {
        var data = new CompoundTag();
        data.putByte("SusanooStage", (byte) 3);
        var pressure = new BossKuramaPressure();
        pressure.load(data);
        assertEquals(3, pressure.tick(3, 3, false, () -> true));
    }

    @Test
    void rotationSkipsBothThePreviousMoveAndUnavailableMoves() {
        var moves = List.of(Move.SWORD, Move.YASAKA, Move.FIRE);
        var attempted = new ArrayList<Move>();
        var turn = BossCastRhythm.next(moves, Move.SWORD, move -> {
            attempted.add(move);
            return move == Move.FIRE ? 52 : 0;
        });
        assertEquals(List.of(Move.YASAKA, Move.FIRE), attempted);
        assertEquals(Move.FIRE, turn.move());
        assertEquals(104, BossCastRhythm.recoveryAfter(turn.delay()));
        assertEquals(40, BossCastRhythm.recoveryAfter(0));
        var wait = BossCastRhythm.next(List.of(Move.FIRE), Move.FIRE, ignored -> 52);
        assertEquals(40, BossCastRhythm.recoveryAfter(wait.delay()));
    }

    private enum Move { SWORD, YASAKA, FIRE }
}
