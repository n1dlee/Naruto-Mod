package com.sekwah.narutomod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;

public final class BossKuramaPressure {
    private static final float CAPACITY = 180;
    private static final float RECOVERY_THRESHOLD = 85;
    private static final int TARGET_GRACE_TICKS = 80;
    private static final int RISE_TICKS = 22;
    private static final int FALL_TICKS = 34;

    private float reserve = CAPACITY;
    private boolean empty;
    private int targetGrace;
    private int transition;

    public int tick(int phase, int current, boolean targetAlive, BooleanSupplier roomForAvatar) {
        targetGrace = targetAlive ? TARGET_GRACE_TICKS : Math.max(0, targetGrace - 1);
        boolean engaged = targetAlive || targetGrace > 0;
        updateReserve(current, engaged);
        if (transition > 0 && --transition > 0) return current;

        int desired = engaged && !empty ? Mth.clamp(phase, 0, 4) : 0;
        if (current == desired) return current;
        if (current > desired) {
            transition = FALL_TICKS;
            return current - 1;
        }

        int next = current + 1;
        if (next == 4 && !roomForAvatar.getAsBoolean()) return current;
        float entry = 6 + next * 4;
        if (reserve <= entry) {
            empty = true;
            return current;
        }
        reserve -= entry;
        transition = RISE_TICKS;
        return next;
    }

    private void updateReserve(int current, boolean engaged) {
        if (engaged && !empty && current > 0) {
            reserve = Math.max(0, reserve - (.07f + current * .0525f));
            empty = reserve <= 0;
        } else if (!engaged || empty) {
            reserve = Math.min(CAPACITY, reserve + (engaged ? .18f : .48f));
            if (reserve >= RECOVERY_THRESHOLD) empty = false;
        }
    }

    public void save(CompoundTag tag) {
        tag.putFloat("KuramaReserve", reserve);
        tag.putBoolean("KuramaReserveEmpty", empty);
        tag.putInt("KuramaTargetGrace", targetGrace);
        tag.putInt("KuramaTransition", transition);
    }

    public void load(CompoundTag tag) {
        float saved = tag.contains("KuramaReserve") ? tag.getFloat("KuramaReserve") : CAPACITY;
        reserve = Float.isFinite(saved) ? Mth.clamp(saved, 0, CAPACITY) : CAPACITY;
        empty = reserve <= 0 || tag.getBoolean("KuramaReserveEmpty") && reserve < RECOVERY_THRESHOLD;
        targetGrace = tag.contains("KuramaTargetGrace") ? Mth.clamp(tag.getInt("KuramaTargetGrace"), 0, TARGET_GRACE_TICKS)
                : tag.getByte("SusanooStage") > 0 ? TARGET_GRACE_TICKS : 0;
        transition = Mth.clamp(tag.getInt("KuramaTransition"), 0, FALL_TICKS);
    }
}
