package com.sekwah.narutomod.world;

import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.OptionalInt;

public final class LandmarkTerrain {
    private LandmarkTerrain() {}

    public enum Setting implements StringRepresentable {
        PLAIN("plain", 5, 0),
        MARSH("marsh", 7, 2);

        private final String id;
        private final int relief;
        private final int requiredWet;

        Setting(String id, int relief, int requiredWet) {
            this.id = id;
            this.relief = relief;
            this.requiredWet = requiredWet;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    public static OptionalInt platform(Setting setting, List<Sample> samples, int foundationDepth) {
        if (samples.isEmpty()) return OptionalInt.empty();
        int lowestSolid = Integer.MAX_VALUE;
        int lowestSurface = Integer.MAX_VALUE;
        int highestSurface = Integer.MIN_VALUE;
        int wet = 0;
        for (var probe : samples) {
            if (probe.solid > probe.surface) return OptionalInt.empty();
            lowestSolid = Math.min(lowestSolid, probe.solid);
            lowestSurface = Math.min(lowestSurface, probe.surface);
            highestSurface = Math.max(highestSurface, probe.surface);
            if (probe.surface > probe.solid) wet++;
        }
        if (wet < setting.requiredWet || setting == Setting.PLAIN && wet > 0
                || highestSurface - lowestSurface > setting.relief) return OptionalInt.empty();
        int deck = setting == Setting.MARSH ? highestSurface : highestSurface - 1;
        return deck - foundationDepth <= lowestSolid - 1 ? OptionalInt.of(deck) : OptionalInt.empty();
    }

    public record Sample(int surface, int solid) {}
}
