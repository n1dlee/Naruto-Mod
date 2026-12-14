package com.sekwah.narutomod.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sekwah.narutomod.util.PaperTheatre;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

record KonanPaperMesh(Matrix4f pose, VertexConsumer out, boolean solid) {
    static final int IVORY = 0xF5EDD9;
    static final int WHITE = 0xFFFAEF;
    static final int GREY = 0xB3A9BD;
    static final int FOLD = 0xCFC3C5;
    static final int INK = 0x7E3046;
    static final int SEAL = 0xAA4357;
    static final Vec3 UP = new Vec3(0, 1, 0);

    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, int opacity) {
        if (opacity <= 0 || this.solid != (opacity == 255)) return;
        this.vertex(out, a, rgb, opacity);
        this.vertex(out, b, rgb, opacity);
        this.vertex(out, c, rgb, opacity);
        this.vertex(out, d, rgb, opacity);
    }

    private void vertex(VertexConsumer out, Vec3 p, int rgb, int opacity) {
        out.vertex(this.pose, (float) p.x, (float) p.y, (float) p.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, opacity).endVertex();
    }

    void tri(Vec3 a, Vec3 b, Vec3 c, int rgb, int opacity) {
        this.face(a, b, c, c, rgb, opacity);
    }

    void ribbon(Vec3 from, Vec3 to, Vec3 wide, int rgb, int opacity) {
        this.face(from.subtract(wide), from.add(wide), to.add(wide), to.subtract(wide), rgb, opacity);
    }

    void leaf(Vec3 center, Vec3 longAxis, Vec3 width, int alpha) {
        Vec3 base = center.subtract(longAxis);
        Vec3 top = center.add(longAxis);
        Vec3 peak = center.add(longAxis.cross(width).normalize().scale(width.length() * .3));
        this.face(base, base.add(width.scale(.62)), top.add(width), peak, IVORY, alpha);
        this.face(base, peak, top.subtract(width.scale(.52)), base.subtract(width), FOLD, alpha);
        this.tri(peak, top.add(width), top.subtract(width.scale(.52)), WHITE, alpha);
    }

    void star(Vec3 center, Vec3 axis, double angle, double size) {
        Vec3 right = PaperTheatre.side(axis);
        Vec3 up = axis.cross(right);
        Vec3 ridge = center.add(axis.scale(size * .19));
        Vec3 back = center.subtract(axis.scale(size * .075));
        for (int i = 0; i < 4; i++) {
            double phase = angle + i * Math.PI * .5;
            Vec3 heading = right.scale(Math.cos(phase)).add(up.scale(Math.sin(phase)));
            Vec3 edge = axis.cross(heading);
            Vec3 tip = center.add(heading.scale(size)).add(edge.scale(size * .12));
            Vec3 root = center.add(heading.scale(size * .22));
            Vec3 a = root.add(edge.scale(size * .23));
            Vec3 b = root.subtract(edge.scale(size * .23));
            this.tri(ridge, a, tip, WHITE, 255);
            this.tri(ridge, tip, b, FOLD, 255);
            this.tri(back, tip, a, IVORY, 255);
            this.tri(back, b, tip, GREY, 255);
        }
    }

    void spear(Vec3 tip, Vec3 axis, double size) {
        Vec3 side = PaperTheatre.side(axis);
        Vec3 up = axis.cross(side);
        Vec3 shoulder = tip.subtract(axis.scale(.37 * size));
        Vec3 tail = tip.subtract(axis.scale(1.16 * size));
        Vec3 ridge = shoulder.add(up.scale(.12 * size));
        Vec3 left = shoulder.add(side.scale(.115 * size));
        Vec3 right = shoulder.subtract(side.scale(.115 * size));
        this.tri(tip, left, ridge, WHITE, 255);
        this.tri(tip, ridge, right, FOLD, 255);
        this.tri(tip, right, left, GREY, 255);
        this.ribbon(tail, shoulder, side.scale(.047 * size), IVORY, 255);
        this.ribbon(tail, shoulder, up.scale(.047 * size), FOLD, 255);
        for (int i = 0; i < 4; i++) {
            Vec3 at = tail.lerp(shoulder, .17 + i * .19);
            Vec3 fold = side.scale((i % 2 == 0 ? .086 : -.086) * size);
            this.tri(at.add(fold), at.add(axis.scale(.14 * size)), at.subtract(fold.scale(.36)), WHITE, 255);
        }
    }
}
