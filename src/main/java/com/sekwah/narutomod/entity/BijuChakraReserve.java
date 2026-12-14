package com.sekwah.narutomod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

public final class BijuChakraReserve {
    public static final int BOMB_COST = 1_200;
    private static final int BASIS_POINTS = 10_000;
    private static final int RECOVERY_PAUSE = 100;
    private static final int RECOVERY_THRESHOLD = 3_000;

    private long capacity;
    private long available;
    private long reserved;
    private int recoveryDelay;
    private boolean exhausted;

    public BijuChakraReserve(int tails) {
        reset(tails);
    }

    public static long capacityFor(int tails) {
        if (tails < 1 || tails > 9) {
            throw new IllegalArgumentException("Unsupported biju tail count: " + tails);
        }
        return 75_000L << (tails - 1);
    }

    public void reset(int tails) {
        capacity = capacityFor(tails);
        available = capacity;
        reserved = 0;
        recoveryDelay = 0;
        exhausted = false;
    }

    public long remaining() {
        return available;
    }

    public boolean exhausted() {
        return exhausted;
    }

    public boolean canSpend(int basisPoints) {
        return reserved == 0 && !exhausted && basisPoints > 0 && basisPoints <= BASIS_POINTS
                && available >= fraction(basisPoints);
    }

    public boolean reserve(int basisPoints) {
        if (!canSpend(basisPoints)) {
            return false;
        }
        reserved = fraction(basisPoints);
        available -= reserved;
        return true;
    }

    public boolean finish(boolean released) {
        if (reserved == 0) {
            return false;
        }
        if (!released) {
            available += reserved * 3 / 4;
        }
        reserved = 0;
        recoveryDelay = RECOVERY_PAUSE;
        exhausted = available < fraction(BOMB_COST);
        return true;
    }

    public void tick(boolean fighting) {
        if (reserved > 0) {
            return;
        }
        if (recoveryDelay > 0) {
            recoveryDelay--;
            return;
        }
        if (!fighting || exhausted) {
            long recovered = fraction(fighting ? 4 : 5);
            available = Math.min(capacity, available + recovered);
            if (available >= fraction(RECOVERY_THRESHOLD)) {
                exhausted = false;
            }
        }
    }

    public void save(CompoundTag tag) {
        tag.putLong("BijuChakra", available);
        tag.putLong("BijuChakraReserved", reserved);
        tag.putBoolean("BijuChakraExhausted", exhausted);
        tag.putInt("BijuChakraRecovery", recoveryDelay);
    }

    public void load(CompoundTag tag, int tails) {
        reset(tails);
        if (tag.contains("BijuChakra", Tag.TAG_ANY_NUMERIC)) {
            available = Math.max(0L, Math.min(capacity, tag.getLong("BijuChakra")));
            reserved = Math.max(0L, Math.min(capacity - available, tag.getLong("BijuChakraReserved")));
            recoveryDelay = Mth.clamp(tag.getInt("BijuChakraRecovery"), 0, RECOVERY_PAUSE);
            exhausted = tag.getBoolean("BijuChakraExhausted") || available < fraction(BOMB_COST);
            finish(false);
            return;
        }
        if (tag.contains("BossChakra", Tag.TAG_ANY_NUMERIC)) {
            double ratio = tag.getDouble("BossChakra") / (210 + 30.0 * tails);
            available = Double.isFinite(ratio) ? Math.round(Mth.clamp(ratio, 0, 1) * capacity) : capacity;
            exhausted = tag.getBoolean("BossChakraExhausted") || available < fraction(BOMB_COST);
            recoveryDelay = tag.contains("BossChakraRecovery", Tag.TAG_ANY_NUMERIC)
                    ? Mth.clamp(tag.getInt("BossChakraRecovery"), 0, RECOVERY_PAUSE) : exhausted ? RECOVERY_PAUSE : 0;
        }
    }

    private long fraction(int basisPoints) {
        return Math.max(1L, capacity * basisPoints / BASIS_POINTS);
    }
}
