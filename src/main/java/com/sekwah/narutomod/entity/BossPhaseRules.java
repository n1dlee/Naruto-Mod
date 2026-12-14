package com.sekwah.narutomod.entity;

public final class BossPhaseRules {
    public static final int TRANSITION_TICKS = 24;
    public static final int SHELL_BREAK_TICKS = 70;

    private BossPhaseRules() {
    }

    public static boolean advances(int phase, int phaseCount, float remainingHealth, float finalDamage, boolean combatSource) {
        return combatSource && phase >= 0 && phase < phaseCount - 1 && remainingHealth > 0
                && Float.isFinite(finalDamage) && finalDamage >= remainingHealth;
    }

    public static boolean shellCanRise(int phase, int brokenPhase, int recoveryTicks) {
        return recoveryTicks <= 0 && phase > brokenPhase;
    }
}
