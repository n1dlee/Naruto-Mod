package com.sekwah.narutomod;

import com.sekwah.narutomod.entity.MangekyoBossVariant;
import com.sekwah.narutomod.entity.BossCastRhythm;
import com.sekwah.narutomod.entity.goal.KonanPaperCombat;
import com.sekwah.narutomod.entity.goal.KonanPaperCombat.Move;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KonanPaperCombatTest {
    @Test
    void spearHasOneAxisAndShurikenFanRemainsReadableAtVerticalAim() {
        Vec3 up = new Vec3(0, 1, 0);
        assertEquals(up, KonanPaperCombat.lane(up, Move.SPEAR, 0));
        assertEquals(up, KonanPaperCombat.lane(up, Move.SHURIKEN, 3));
        var a = KonanPaperCombat.lane(up, Move.SHURIKEN, 0);
        var b = KonanPaperCombat.lane(up, Move.SHURIKEN, 6);
        assertEquals(-a.z, b.z, 1.e-7);
        assertEquals(a.y, b.y, 1.e-7);
        assertTrue(a.dot(up) > .95);
    }

    @Test
    void paperSeaIsLateAndCannotActivateTwiceOrOutsideReach() {
        assertFalse(Move.SEA.available(9, false, false));
        assertFalse(Move.SEA.available(9, true, true));
        assertFalse(Move.SEA.available(15, true, false));
        assertTrue(Move.SEA.available(9, true, false));
        assertFalse(Move.DRIZZLE.available(2, true, false));
        assertTrue(Move.SHURIKEN.available(2, true, false));
    }

    @Test
    void groundSealDoesNotHitThroughAnotherStoreyOrOutsideTheCircle() {
        Vec3 mark = Vec3.ZERO;
        assertTrue(KonanPaperCombat.inside(mark, new Vec3(4.9, .15, 0), 5));
        assertFalse(KonanPaperCombat.inside(mark, new Vec3(4, .15, 4), 5));
        assertFalse(KonanPaperCombat.inside(mark, new Vec3(0, 2, 0), 5));
    }

    @Test
    void rotationCanReuseTheOnlyMoveInRangeWithoutSkippingAnAlternative() {
        var moves = List.of(Move.SHURIKEN, Move.SPEAR);
        var repeated = BossCastRhythm.nextOrRepeat(moves, Move.SHURIKEN, m -> m == Move.SHURIKEN ? 32 : 0);
        assertEquals(Move.SHURIKEN, repeated.move());
        assertEquals(32, repeated.delay());
        var rotated = BossCastRhythm.nextOrRepeat(moves, Move.SHURIKEN, m -> 33);
        assertEquals(Move.SPEAR, rotated.move());
    }

    @Test
    void newSkinsResolveAndKonanIsAppendedWithoutRenumberingPain() throws IOException {
        assertEquals(11, MangekyoBossVariant.NAGATO.ordinal());
        assertEquals(27, MangekyoBossVariant.KONAN.ordinal());
        assertSkin(MangekyoBossVariant.NAGATO, 64);
        assertSkin(MangekyoBossVariant.KONAN, 128);
    }

    private static void assertSkin(MangekyoBossVariant variant, int size) throws IOException {
        try (var input = KonanPaperCombatTest.class.getResourceAsStream("/assets/narutomod/" + variant.texture().getPath())) {
            var png = ImageIO.read(input);
            assertEquals(size, png.getWidth());
            assertEquals(size, png.getHeight());
        }
    }
}
