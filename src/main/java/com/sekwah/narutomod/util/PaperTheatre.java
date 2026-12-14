package com.sekwah.narutomod.util;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class PaperTheatre {
    public static final int MAX_LANES = 9;
    public static final int MAX_TILES = 128;
    public static final int WRAP_TICKS = 36;
    public static final int SEA_TICKS = 28;
    public static final int SEA_FIRST = 7;
    public static final int SEA_INTERVAL = 5;
    public static final double TILE = .92;

    private PaperTheatre() {}

    public enum Beat {
        FOLD(0, 18), RAIN_FOLD(0, 30), SPEAR_FOLD(0, 21),
        STAR(1.64, 23), LANCE(2.25, 20), RAIN(1.94, 27),
        BIND_WARN(0, 28), SEA_WARN(0, 44), BIND(0, 17), SEA(0, SEA_TICKS),
        WRAP(0, WRAP_TICKS), BURST(0, 11), CANCEL(0, 1);

        private final double speed;
        private final int duration;

        Beat(double speed, int duration) {
            this.speed = speed;
            this.duration = duration;
        }

        public double speed() { return this.speed; }
        public int duration() { return this.duration; }
        public boolean flies() { return this.speed > 0; }
    }

    public record Lane(Vec3 start, Vec3 end, int delay) {
        public Vec3 at(Beat beat, double age) { return this.start.lerp(this.end, this.progress(beat, age)); }

        public double progress(Beat beat, double age) {
            double span = this.start.distanceTo(this.end);
            return span < .001 ? 1 : Mth.clamp((age - this.delay) * beat.speed() / span, 0, 1);
        }
    }

    public static Vec3 side(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > .96 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
    }

    public static Vec3 flat(Vec3 axis) {
        var flat = new Vec3(axis.x, 0, axis.z).normalize();
        return flat.lengthSqr() > .01 ? flat : new Vec3(0, 0, 1);
    }

    public static int seaBeat(Vec3 center, Vec3 at, Vec3 axis, double radius) {
        Vec3 relative = at.subtract(center);
        double section = relative.dot(axis);
        return Mth.clamp((int) ((section + radius) * 4 / (2 * radius)), 0, 3);
    }

    public static int seaIgnition(int beat) {
        return SEA_FIRST + SEA_INTERVAL * beat;
    }
}
