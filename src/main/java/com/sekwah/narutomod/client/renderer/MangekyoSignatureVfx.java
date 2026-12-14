package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Plane;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import net.minecraft.world.phys.Vec3;

final class MangekyoSignatureVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Tone DARK = new Tone(0x130916, 218);

    private MangekyoSignatureVfx() {}

    static void shadow(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        float size = packet.shape().size();
        if (packet.phase() == FinalChakraPacket.Phase.KAGUTSUCHI_LANCE) {
            mesh.stroke(at, at.add(packet.shape().axis().scale(size)), .105, DARK);
        } else {
            pyreTongues(mesh, at, size, new Timing(t, low), DARK, true);
        }
    }

    static void draw(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        var aim = packet.shape().axis();
        float size = packet.shape().size();
        int tint = packet.shape().tint();
        int alpha = (int) (235 * (1 - t));
        Tone color = new Tone(tint, alpha);
        Tone core = new Tone(0xFFF6F1, alpha);
        var plane = FinalChakraRenderer.basis(aim);
        var timing = new Timing(t, low);
        switch (packet.phase()) {
            case SIGNATURE_PREPARE -> charge(mesh, at, plane, t, tint, low);
            case TOTSUKA -> totsuka(mesh, at, aim, size, color, core);
            case TOTSUKA_SEAL -> seal(mesh, at, plane, size, timing, color);
            case KAGUTSUCHI_LANCE -> lance(mesh, at, aim, size, color);
            case KAGUTSUCHI_PYRE -> pyre(mesh, at, size, t, tint, low);
            case EMERALD_RUSH -> rush(mesh, at, aim, size, color, core);
            case REVERSAL_OPEN -> vortex(mesh, at, plane, size, timing, new Tone(tint, (int) (205 * Math.min(1, (1 - t) * 7))));
            case REVERSAL_CAPTURE -> vortex(mesh, at, plane, size * (.9 - .65 * t), timing, color);
            case REVERSAL_RELEASE -> vortex(mesh, at, plane, size * (.28 + .94 * t), new Timing(1 - t, low), color);
            case HORIZON_CLEAVE -> horizon(mesh, at, packet.shape(), timing, new BladePalette(color, core));
            default -> throw new IllegalArgumentException("Not a Mangekyo phase: " + packet.phase());
        }
    }

    private static void charge(Mesh mesh, Vec3 at, Plane plane, double t, int tint, boolean low) {
        double size = .18 + .76 * (1 - t);
        mesh.ring(new Ring(at, plane, size, .032), new Tone(tint, 130 + (int) (90 * t)), low);
        for (int mark = 0; mark < 3; mark++) {
            Vec3 radial = plane.heading(mark * Math.PI * 2 / 3 + t * 2);
            mesh.stroke(at.add(radial.scale(size * .6)), at.add(radial.scale(size * 1.13)), .022, new Tone(0xFFF2E5, 190));
        }
    }

    private static void totsuka(Mesh mesh, Vec3 at, Vec3 aim, float length, Tone rim, Tone core) {
        Vec3 vessel = at.add(0, -.65, 0);
        Vec3 grip = at.add(aim.scale(Math.min(length * .2, 1)));
        mesh.orb(vessel, .29, rim);
        mesh.stroke(vessel, grip, .17, rim);
        Vec3 tip = at.add(aim.scale(length));
        mesh.stroke(grip, tip, .135, rim);
        mesh.stroke(grip, tip, .037, core);
    }

    private static void seal(Mesh mesh, Vec3 at, Plane plane, float size, Timing timing, Tone ink) {
        double t = timing.progress;
        double radius = size * (1.2 - .75 * t);
        mesh.ring(new Ring(at, plane, radius, .07), ink, timing.low);
        for (int edge = 0; edge < 5; edge++) {
            Vec3 a = plane.heading(edge * Math.PI * .8 + t * 2).scale(radius * .87);
            Vec3 b = plane.heading((edge + 1) * Math.PI * .8 + t * 2).scale(radius * .87);
            mesh.stroke(at.add(a), at.add(b), .025, ink);
        }
    }

    private static void lance(Mesh mesh, Vec3 at, Vec3 aim, float size, Tone color) {
        Vec3 tip = at.add(aim.scale(size));
        mesh.stroke(at.add(0, .07, 0), tip.add(0, .07, 0), .118, color);
        mesh.stroke(at.add(0, -.095, 0), tip, .038, color);
    }

    private static void pyre(Mesh mesh, Vec3 at, float radius, double t, int tint, boolean low) {
        var plane = FinalChakraRenderer.basis(UP);
        var edge = new Tone(tint, (int) (185 * Math.min(1, (1 - t) * 4)));
        mesh.ring(new Ring(at, plane, radius, .05), edge, low);
        pyreTongues(mesh, at, radius, new Timing(t, low), edge, false);
    }

    private static void pyreTongues(Mesh mesh, Vec3 at, float radius, Timing timing, Tone color, boolean body) {
        var plane = FinalChakraRenderer.basis(UP);
        int count = timing.low ? 9 : 19;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count;
            Vec3 base = at.add(plane.heading(angle).scale(radius * (.69 + .28 * ((i % 3) / 2.0))));
            Vec3 tip = base.add(plane.heading(angle + .6).scale(.16))
                    .add(0, .28 + .23 * (1 + Math.sin(i + timing.progress * 34)), 0);
            if (body) mesh.stroke(base, tip, .125, color);
            else mesh.stroke(base.add(0, .05, .07), tip, .045, color);
        }
    }

    private static void rush(Mesh mesh, Vec3 at, Vec3 aim, float size, Tone color, Tone core) {
        Vec3 side = aim.cross(UP).normalize().scale(.27);
        Vec3 end = at.add(aim.scale(size));
        mesh.stroke(at, end, .072, core);
        mesh.stroke(at.add(side), end.subtract(side).add(0, .33, 0), .15, color);
        mesh.stroke(at.subtract(side), end.add(side).add(0, -.25, 0), .10, color);
    }

    private static void vortex(Mesh mesh, Vec3 at, Plane plane, double radius, Timing timing, Tone color) {
        int steps = timing.low ? 12 : 23;
        for (int arm = 0; arm < 3; arm++) {
            double startAngle = arm * Math.PI * 2 / 3 - timing.progress * 9;
            Vec3 prev = at;
            for (int step = 1; step <= steps; step++) {
                double u = step / (double) steps;
                Vec3 next = at.add(plane.heading(startAngle + u * 4.25).scale(radius * u));
                mesh.stroke(prev, next, .03 + u * .045, color);
                prev = next;
            }
        }
        mesh.ring(new Ring(at, plane, radius, .035), color, timing.low);
    }

    private static void horizon(Mesh mesh, Vec3 at, FinalChakraPacket.Shape span, Timing timing, BladePalette palette) {
        Vec3 aim = span.axis();
        Vec3 side = aim.cross(UP);
        double radius = span.size() * Math.min(1, .5 + timing.progress * 3.8);
        int steps = timing.low ? 9 : 20;
        Vec3 previous = arcPoint(at, aim, side, -1.08, radius);
        for (int step = 1; step <= steps; step++) {
            Vec3 next = arcPoint(at, aim, side, -1.08 + 2.16 * step / steps, radius);
            mesh.stroke(previous, next, .16, palette.color);
            mesh.stroke(previous.add(0, .068, 0), next.add(0, .068, 0), .051, palette.core);
            previous = next;
        }
        Vec3 elbow = at.add(aim.scale(1.35)).add(0, 1.2, 0);
        Vec3 wrist = at.lerp(previous, .37);
        mesh.stroke(at.add(side.scale(.5)), elbow, .38, palette.color);
        mesh.stroke(elbow, wrist, .28, palette.color);
        mesh.stroke(wrist, previous, .11, palette.color);
    }

    private static Vec3 arcPoint(Vec3 at, Vec3 aim, Vec3 side, double angle, double radius) {
        return at.add(aim.scale(Math.cos(angle) * radius)).add(side.scale(Math.sin(angle) * radius));
    }

    private record Timing(double progress, boolean low) {}
    private record BladePalette(Tone color, Tone core) {}
}
