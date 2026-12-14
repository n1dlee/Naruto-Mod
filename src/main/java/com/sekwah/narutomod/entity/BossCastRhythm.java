package com.sekwah.narutomod.entity;

import java.util.List;
import java.util.function.ToIntFunction;

public final class BossCastRhythm {
    public static final int MIN_RECOVERY_TICKS = 40;

    private BossCastRhythm() {
    }

    public static int recoveryAfter(int declaredDelay) {
        return Math.max(MIN_RECOVERY_TICKS, declaredDelay * 2);
    }

    public static <T extends Enum<T>> Turn<T> next(List<T> rotation, T previous, ToIntFunction<T> attempt) {
        int last = previous == null ? -1 : rotation.indexOf(previous);
        for (int i = 1; i <= rotation.size(); i++) {
            T candidate = rotation.get((last + i) % rotation.size());
            if (candidate == previous) continue;
            int delay = attempt.applyAsInt(candidate);
            if (delay > 0) return new Turn<>(candidate, delay);
        }
        return new Turn<>(previous, MIN_RECOVERY_TICKS / 2);
    }

    public static <T extends Enum<T>> Turn<T> nextOrRepeat(List<T> rotation, T previous, ToIntFunction<T> attempt) {
        Turn<T> turn = next(rotation, previous, attempt);
        if (previous != null && turn.move() == previous && rotation.contains(previous)) {
            return new Turn<>(previous, Math.max(turn.delay(), attempt.applyAsInt(previous)));
        }
        return turn;
    }

    public record Turn<T>(T move, int delay) {
    }
}
