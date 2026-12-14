package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

final class MirrorTransit {
    private MirrorTransit() {}

    @Nullable
    static Route choose(LivingEntity caster, List<IceMirrorEntity> mirrors, IceMirrorEntity current, LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel level)) return null;
        Route best = null;
        double score = Double.NEGATIVE_INFINITY;
        for (var pane : mirrors) {
            if (pane == current || !pane.available()) continue;
            Vec3 entry = pane.position().add(pane.inward().scale(.66));
            Vec3 exit = IceMirrorEntity.safeFloor(level, caster, entry, caster.getBbHeight() + .07);
            if (exit == null || !FinalChakraGeometry.clear(level, caster, exit.add(0, 1.25, 0), target.getEyePosition())) {
                continue;
            }
            double rating = Math.min(4, exit.distanceTo(caster.position())) - .5 * exit.distanceTo(target.position());
            if (rating > score) {
                score = rating;
                best = new Route(pane, exit);
            }
        }
        return best;
    }

    record Route(IceMirrorEntity pane, Vec3 exit) {}
}
