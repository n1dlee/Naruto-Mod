package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import net.minecraft.world.phys.Vec3;

final class LightningTechniqueVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Tone INK = new Tone(0x170D27, 234);
    private static final Tone INDIGO = new Tone(0x4B2780, 201);
    private static final Tone IRIS = new Tone(0xFFF1FF, 246);

    private LightningTechniqueVfx() {}

    static void draw(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        Vec3 aim = packet.shape().axis();
        double size = packet.shape().size();
        int tint = packet.shape().tint();
        int alpha = (int) (235 * (1 - t));
        var rim = new Tone(tint, alpha);
        var core = new Tone(0xF8FFFF, alpha);
        switch (packet.phase()) {
            case CHIDORI_SPEAR -> {
                Vec3 tip = at.add(aim.scale(size));
                mesh.stroke(at, tip, .096 * (1 - t), rim);
                mesh.stroke(at, tip, .027, core);
                crackle(mesh, at, tip, t, rim, low);
            }
            case PANTHER_RUN -> pantherGlow(mesh, panther(packet, at, t), low);
            case PANTHER_IMPACT, RAIDEN_BREAK -> impact(mesh, at, size, t, rim, low);
            case RAIDEN_LINK -> {
                Vec3 tip = at.add(aim.scale(size));
                mesh.stroke(at, tip, .047, core);
                mesh.stroke(at, tip, .098, rim);
                crackle(mesh, at, tip, t, rim, low);
                mesh.orb(at, .13, core);
                mesh.orb(tip, .13, core);
            }
            default -> throw new IllegalArgumentException("Not a Lightning Release phase: " + packet.phase());
        }
    }

    private static void crackle(Mesh mesh, Vec3 at, Vec3 tip, double t, Tone color, boolean low) {
        var plane = FinalChakraRenderer.basis(tip.subtract(at));
        Vec3 last = at;
        int n = low ? 7 : 13;
        for (int step = 1; step <= n; step++) {
            double progress = step / (double) n;
            Vec3 off = plane.heading(step * 2.44 + t * 8).scale(Math.sin(Math.PI * progress) * .23 * (1 - t));
            Vec3 next = at.lerp(tip, progress).add(off);
            mesh.stroke(last, next, .033, color);
            last = next;
        }
    }

    private static void impact(Mesh mesh, Vec3 at, double size, double t, Tone rim, boolean low) {
        var plane = FinalChakraRenderer.basis(UP);
        double radius = size * (.32 + .68 * Math.min(1, t * 2.6));
        mesh.ring(new Ring(at, plane, radius, .048), rim, low);
        int count = low ? 6 : 12;
        for (int i = 0; i < count; i++) {
            Vec3 unit = plane.heading(i * Math.PI * 2 / count);
            Vec3 arm = at.add(unit.scale(radius * .57)).add(0, .37 * (1 - t), 0);
            mesh.stroke(at, arm, .034, rim);
            mesh.stroke(arm, at.add(unit.scale(radius)).add(0, .06 + .25 * (i % 3), 0), .026, rim);
        }
    }

    static void pantherBody(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        var pose = panther(packet, at, t);
        ellipse(mesh, pose, pose.center, .65, .24, .25, INK, low);
        ellipse(mesh, pose, pose.local(.42, 0, .08), .30, .23, .28, INDIGO, low);
        ellipse(mesh, pose, pose.local(.72, 0, .11), .27, .24, .22, INK, low);
        ellipse(mesh, pose, pose.local(.96, 0, -.015), .16, .146, .12, INK, low);
        for (int side : new int[] {-1, 1}) {
            Vec3 ear = pose.local(.67, side * .174, .25);
            mesh.quad(ear, pose.local(.49, side * .21, .43), pose.local(.85, side * .212, .26), ear, INK);
            for (int front : new int[] {-1, 1}) legs(mesh, pose, side, front, low);
        }
        Vec3 tail = pose.local(-.59, 0, .07);
        Vec3 joint = pose.local(-.88, Math.sin(pose.gait) * .12, .21);
        Vec3 tip = pose.local(-1.23, Math.sin(pose.gait - .8) * .23, .32);
        mesh.stroke(tail, joint, .069, INK);
        mesh.stroke(joint, tip, .046, INK);
    }

    private static void pantherGlow(Mesh mesh, Panther pose, boolean low) {
        var rim = new Tone(0x9E67FF, 181);
        for (int side : new int[] {-1, 1}) {
            Vec3 eye = pose.local(.87, side * .19, .121);
            mesh.stroke(eye, pose.local(.93, side * .16, .109), .039, IRIS);
            mesh.stroke(pose.local(.6, side * .16, .29), pose.local(.49, side * .21, .43), .023, rim);
            mesh.stroke(pose.local(.43, side * .23, .15), pose.local(-.41, side * .22, .19), .026, rim);
        }
        if (!low) crackle(mesh, pose.local(-.47, 0, .22), pose.local(-1.31, 0, .22), .19, rim, false);
    }

    private static void legs(Mesh mesh, Panther pose, int side, int front, boolean low) {
        double stride = Math.sin(pose.gait + (side * front > 0 ? Math.PI : 0.0));
        Vec3 hip = pose.local(front * .4, side * .18, -.09);
        Vec3 knee = pose.local(front * .42 + stride * .25, side * .23, -.31);
        Vec3 paw = pose.local(front * .43 + stride * .36, side * .23, -.46 + Math.max(0, stride) * .21);
        mesh.stroke(hip, knee, .094, INK);
        mesh.stroke(knee, paw, .063, INK);
        ellipse(mesh, pose, paw, .114, .084, .047, INK, low);
    }

    private static void ellipse(Mesh mesh, Panther pose, Vec3 at, double length, double width, double height,
                                Tone tone, boolean low) {
        mesh.ellipsoid(at, pose.forward.scale(length), pose.side.scale(width), UP.scale(height), tone, low);
    }

    private static Panther panther(FinalChakraPacket packet, Vec3 at, double age) {
        Vec3 axis = packet.shape().axis();
        Vec3 flat = new Vec3(axis.x, 0, axis.z).normalize();
        double offset = packet.shape().size() * Math.min(1, age * 4);
        double gait = (Math.floorMod(packet.started(), 16) + age * 4) * Math.PI * .5;
        return new Panther(at.add(axis.scale(offset)), flat, flat.cross(UP), gait);
    }

    private record Panther(Vec3 center, Vec3 forward, Vec3 side, double gait) {
        private Vec3 local(double length, double width, double height) {
            return this.center.add(this.forward.scale(length)).add(this.side.scale(width)).add(0, height, 0);
        }
    }
}
