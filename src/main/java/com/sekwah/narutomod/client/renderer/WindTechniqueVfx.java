package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import net.minecraft.world.phys.Vec3;

final class WindTechniqueVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private WindTechniqueVfx() {}

    static void draw(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        Phase phase = packet.phase();
        Vec3 aim = packet.shape().axis();
        float size = packet.shape().size();
        var plane = FinalChakraRenderer.basis(aim);
        int alpha = (int) (200 * (1 - t));
        var pale = new Tone(0xF4FFFC, alpha);
        var jade = new Tone(0xA5D1C3, alpha);
        switch (phase) {
            case VACUUM_PULSE -> {
                Vec3 tip = at.add(aim.scale(size));
                mesh.stroke(at, tip, .024, pale);
                mesh.ring(new Ring(at.lerp(tip, .72), plane, .165, .026), jade, low);
            }
            case VACUUM_BLADE, VACUUM_CUT -> {
                Vec3 tip = at.add(aim.scale(size));
                Vec3 side = plane.first().scale(phase == Phase.VACUUM_CUT ? .25 : .11);
                Vec3 point = at.lerp(tip, .29);
                mesh.quad(at, point.add(side), tip, point.subtract(side), jade);
                mesh.stroke(point.add(side), tip, .022, pale);
            }
            case PRESSURE_CHARGE, PRESSURE_FLIGHT -> {
                Vec3 center = at.add(aim.scale(phase == Phase.PRESSURE_CHARGE ? .7 : size * .7));
                double radius = phase == Phase.PRESSURE_CHARGE ? size * (1.08 - t * .67) : .44;
                for (int loop = -1; loop <= 1; loop++) {
                    mesh.ring(new Ring(center.add(aim.scale(loop * .27)), plane, radius * (1 - .19 * Math.abs(loop)),
                            .025 + .012 * (loop + 1)), loop == 0 ? jade : pale, low);
                }
                if (!low) mesh.orb(center, radius * .68, new Tone(0xC4EEEA, alpha / 6));
            }
            case PRESSURE_IMPACT -> impact(mesh, at, size, t, alpha, low);
            default -> throw new IllegalArgumentException("Not a Wind Release phase: " + phase);
        }
    }

    private static void impact(Mesh mesh, Vec3 at, double size, double t, int alpha, boolean low) {
        var plane = FinalChakraRenderer.basis(UP);
        double radius = size * Math.min(1, .16 + t * 2.6);
        var pale = new Tone(0xF4FFFC, alpha);
        var jade = new Tone(0xA5D1C3, alpha);
        mesh.ring(new Ring(at, plane, radius, .075), pale, low);
        mesh.ring(new Ring(at.add(0, .23, 0), plane, radius * .8, .038), jade, low);
        int count = low ? 9 : 17;
        for (int i = 0; i < count; i++) {
            Vec3 direction = plane.heading(i * Math.PI * 2 / count + t * .86);
            Vec3 foot = at.add(direction.scale(radius));
            mesh.stroke(foot, foot.add(direction.scale(.27)).add(0, (.2 + .3 * (i % 3)) * (1 - t), 0), .022, jade);
        }
    }
}
