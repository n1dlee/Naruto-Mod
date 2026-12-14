package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import net.minecraft.world.phys.Vec3;

final class WaterTechniqueVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private WaterTechniqueVfx() {}

    static void prison(Mesh mesh, Vec3 at, float radius, double t, boolean breaking, boolean low) {
        double r = radius * (breaking ? 1 + t * .65 : 1.0);
        int alpha = breaking ? (int) (155 * (1 - t)) : 133;
        Tone water = new Tone(0x58CCFF, alpha);
        var horizontal = FinalChakraRenderer.basis(UP);
        if (!breaking) mesh.orb(at, r, new Tone(0x2B8FDE, 30));
        for (int band = -2; band <= 2; band++) {
            double ring = Math.sqrt(1 - band * band * .11) * r;
            mesh.ring(new Ring(at.add(0, band * .33 * r, 0), horizontal, ring, .023 + .02 * r), water, low);
        }
        int count = low ? 6 : 10;
        for (int i = 0; i < count; i++) {
            Vec3 outer = at.add(horizontal.heading(i * Math.PI * 2 / count + t).scale(.92 * r));
            mesh.stroke(outer.add(0, -.25 * r, 0), outer.add(0, .22 * r, 0), .02, new Tone(0xE9FCFF, alpha));
        }
    }

    static void wall(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        boolean breaking = packet.phase() == FinalChakraPacket.Phase.WATER_WALL_BREAK;
        float halfWidth = packet.shape().size();
        Vec3 side = packet.shape().axis().cross(UP);
        double height = breaking ? 2.65 * (1 - t) : 2.65 * Math.min(1, .24 + t * 15);
        int segments = low ? 7 : 14;
        int alpha = breaking ? (int) (164 * (1 - t)) : 140;
        for (int i = 0; i < segments; i++) {
            double left = (i * 2.0 / segments - 1) * halfWidth;
            double right = ((i + 1) * 2.0 / segments - 1) * halfWidth;
            Vec3 bottom = at.add(side.scale(left)).add(0, .06, 0);
            Vec3 next = at.add(side.scale(right)).add(0, .06, 0);
            Vec3 top = bottom.add(0, height + .11 * Math.sin(t * 27 + i), 0);
            Vec3 nextTop = next.add(0, height + .11 * Math.sin(t * 27 + i + 1), 0);
            mesh.quad(bottom, next, nextTop, top, new Tone(i % 2 == 0 ? 0x2476BB : 0x39B5E7, alpha / 3));
            mesh.stroke(top, nextTop, .046, new Tone(0xD8F9FF, alpha));
            mesh.stroke(bottom.lerp(top, .36), top, .023, new Tone(0x4CDFFF, alpha));
        }
    }

    static void waterfall(Mesh mesh, Vec3 at, Vec3 aim, float size, double t, boolean low) {
        Vec3 side = aim.cross(UP).scale(size);
        Vec3 face = at.add(aim.scale(.2));
        Vec3 crown = face.add(0, .72 - t * .42, 0);
        Vec3 trail = at.subtract(aim.scale(.63));
        int alpha = (int) (175 * (1 - t));
        mesh.quad(trail.subtract(side), trail.add(side), crown.add(side), crown.subtract(side),
                new Tone(0x2793DC, alpha / 2));
        mesh.stroke(crown.subtract(side), crown.add(side), .055, new Tone(0xD5FBFF, alpha));
        mesh.stroke(face.subtract(side), face.add(side), .038, new Tone(0x50D9FF, alpha));
        if (!low) mesh.stroke(crown.add(side.scale(.48)), crown.add(side.scale(.61)).add(0, .24 * t, 0),
                .024, new Tone(0xF0FFFF, alpha));
    }
}
