package com.sekwah.narutomod.util;

import net.minecraft.util.Mth;

public final class RasenganCharge {
    public static final float BASE_DIAMETER = .45f;
    public static final float START_COST = 15;
    public static final float GROWTH_COST = .75f;
    public static final float HOLD_COST = .25f;
    public static final int HOLD_TICKS = 160;

    private int maximumTicks;
    private int paidTicks;
    private float maximumDiameter;
    private long heldUntil;
    private Phase phase = Phase.EMPTY;

    public boolean begin(int ticks, float diameter) {
        if (phase != Phase.EMPTY) return false;
        maximumTicks = Math.max(1, ticks);
        maximumDiameter = Math.max(BASE_DIAMETER, diameter);
        paidTicks = 0;
        phase = Phase.CHARGING;
        return true;
    }

    public void grow(long now) {
        if (phase == Phase.CHARGING && ++paidTicks >= maximumTicks) {
            release(now);
        }
    }

    public boolean release(long now) {
        if (phase != Phase.CHARGING) return false;
        phase = Phase.HELD;
        heldUntil = now + HOLD_TICKS;
        return true;
    }

    public boolean expired(long now) {
        return phase == Phase.HELD && now >= heldUntil;
    }

    public boolean consume() {
        if (phase != Phase.HELD) return false;
        clear();
        return true;
    }

    public void clear() {
        phase = Phase.EMPTY;
        paidTicks = 0;
        heldUntil = 0;
    }

    public Phase phase() {
        return phase;
    }

    public float strength() {
        return maximumTicks == 0 ? 0 : (float) paidTicks / maximumTicks;
    }

    public float diameter() {
        return phase == Phase.EMPTY ? 0 : Mth.lerp(strength(), BASE_DIAMETER, maximumDiameter);
    }

    public static float damage(float strength) {
        if (strength <= 0) return 10;
        if (strength >= 1) return 750;
        return (float) (10 * Math.pow(75, strength));
    }

    public enum Phase { EMPTY, CHARGING, HELD }
}
