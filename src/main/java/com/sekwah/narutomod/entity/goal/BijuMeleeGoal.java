package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.util.BijuChargePath;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public final class BijuMeleeGoal extends MeleeAttackGoal {
    private final TailedBeastEntity beast;

    public BijuMeleeGoal(TailedBeastEntity beast) {
        super(beast, 1.0, true);
        this.beast = beast;
    }

    @Override
    protected double getAttackReachSqr(LivingEntity target) {
        return BijuChargePath.meleeReachSqr(beast.getBbWidth(), target.getBbWidth());
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target, double distanceSquared) {
        if (beast.canHitWithSignature(target) && beast.getSensing().hasLineOfSight(target)) {
            super.checkAndPerformAttack(target, distanceSquared);
        }
    }
}
