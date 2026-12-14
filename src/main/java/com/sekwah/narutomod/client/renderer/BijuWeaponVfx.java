package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Plane;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile.Style;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static com.sekwah.narutomod.client.renderer.FinalChakraRenderer.basis;
import static com.sekwah.narutomod.client.renderer.FinalChakraRenderer.lowDetail;
import static com.sekwah.narutomod.client.renderer.FinalChakraRenderer.sphere;

public final class BijuWeaponVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private BijuWeaponVfx() {}

    public static void bijuSignatureBolt(Matrix4f matrix, MultiBufferSource buffers, Vec3 at,
                                         Vec3 direction, double age,
                                         Style style,
                                         float swell) {
        Vec3 axis = direction.normalize();
        Plane plane = basis(axis);
        boolean low = lowDetail();
        var glow = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.CHAKRA_GLOW));
        var tint = style.tint();
        boolean wind = style == Style.WIND;
        int core = switch (style) {
            case WIND -> 0xFFF1D3;
            case BLUE_FIRE -> 0xC7EEFF;
            case MOLTEN -> 0xFFC36D;
            case CORROSIVE -> 0xEAFF8D;
        };
        if (style == Style.MOLTEN) {
            var shell = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.WATER_SURFACE));
            shell.orb(at, swell * .64, new Tone(0x6C3426, 235));
            sphere(glow, at, swell * .66, new Tone(tint, 221), low);
        }
        glow.orb(at, swell * (wind ? .38 : .52), new Tone(core, 218));
        int fins = low ? 3 : 5;
        for (int i = 0; i < fins; i++) {
            double trailing = (i * (wind ? .38 : .48) + .15) * swell;
            double radius = (.49 + i * .12) * swell;
            Vec3 centre = at.subtract(axis.scale(trailing));
            if (wind) {
                glow.ring(new Ring(centre, plane, radius, .055 * swell), new Tone(tint, 166 - i * 23), low);
            }
            for (int strand = 0; strand < 3; strand++) {
                double angle = strand * (2 * Math.PI / 3) + age * (wind ? .43 : .27) - i * .76;
                Vec3 start = centre.add(plane.heading(angle).scale(radius));
                Vec3 end = start.subtract(axis.scale(swell * (wind ? .52 : .84)))
                        .add(plane.heading(angle - .75).scale(swell * .32));
                glow.stroke(start, end, swell * (wind ? .07 : .14), new Tone(tint, 200 - i * 23));
            }
        }
    }

    public static void bijuHazard(Matrix4f matrix, MultiBufferSource buffers, float radius, float age, int tint,
                                  boolean acid) {
        var mesh = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.CHAKRA_GLOW));
        var flat = basis(UP);
        boolean low = lowDetail();
        float growth = Mth.clamp(age / 7f, .1f, 1f);
        double edge = radius * growth;
        mesh.ring(new Ring(Vec3.ZERO, flat, edge, .08 + .022 * growth), new Tone(tint, 175), low);
        int count = low ? 5 : 10;
        for (int i = 0; i < count; i++) {
            double theta = i * (Math.PI * 2 / count);
            Vec3 offset = flat.heading(theta).scale(edge * (.53 + .21 * Math.cos(i * 2.4)));
            float beat = .5f + .5f * Mth.sin(age * .27f + i * 2.1f);
            if (acid) {
                mesh.ring(new Ring(offset.add(0, .06 + .22 * beat, 0), flat, .13 + .24 * beat, .032),
                        new Tone(0xDDF78B, 95 + (int) (80 * beat)), low);
            } else {
                Vec3 hot = flat.heading(theta + .14).scale(edge * .94);
                mesh.stroke(offset, hot, .08 + .065 * beat, new Tone(tint, 138 + (int) (70 * beat)));
            }
        }
    }

    public static void scytheCable(Matrix4f matrix, MultiBufferSource buffers, Vec3 grip, float age) {
        if (grip.lengthSqr() < .1 || grip.lengthSqr() > 36 * 36) {
            return;
        }
        var steel = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.WATER_SURFACE));
        var light = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.CHAKRA_GLOW));
        int links = Math.max(4, Math.min(28, (int) (grip.length() * 2)));
        Vec3 previous = Vec3.ZERO;
        for (int i = 1; i <= links; i++) {
            double t = (double) i / links;
            Vec3 next = grip.scale(t).add(0, -Math.sin(Math.PI * t) * (.3 + grip.length() * .024), 0);
            steel.stroke(previous, next, .058, new Tone(0x221D24, 248));
            int glint = (int) (95 + 65 * (.5 + .5 * Math.sin(age * -.7 + i * 1.85)));
            light.stroke(previous.lerp(next, .15), previous.lerp(next, .63), .027, new Tone(0xB9B5BE, glint));
            previous = next;
        }
    }

    static void heroStrike(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        Vec3 axis = packet.shape().axis().normalize();
        double reach = packet.shape().size();
        var tint = new Tone(packet.shape().tint(), (int) (215 * (1 - t)));
        if (packet.phase() == Phase.WEAPON_THRUST) {
            Vec3 cap = at.add(axis.scale(reach * Math.min(1, .52 + 3 * t)));
            mesh.stroke(at, cap, .055 + .12 * (1 - t), tint);
            var plane = basis(axis);
            mesh.ring(new Ring(cap, plane, .16 + .46 * t, .032), tint, low);
            return;
        }
        double distance = reach * Math.min(1, .7 + 1.6 * t);
        double halfAngle = Math.acos(packet.phase() == Phase.WEAPON_HOOK ? .42 : .67);
        switch (packet.phase()) {
            case WEAPON_SOUND_CONE -> soundCone(mesh, at, packet.shape(), tint, t, low);
            case WEAPON_CLAW -> {
                for (int prong = -1; prong <= 1; prong++) {
                    drawWeaponArc(mesh, at.add(0, prong * .19, 0), axis, tint,
                            distance * (1 - Math.abs(prong) * .07), halfAngle, false, low);
                }
            }
            default -> drawWeaponArc(mesh, at, axis, tint, distance, halfAngle, packet.phase() == Phase.WEAPON_WATER_ARC, low);
        }
    }

    private static void soundCone(Mesh mesh, Vec3 at, FinalChakraPacket.Shape shape, Tone tint, double t, boolean low) {
        Vec3 axis = shape.axis().normalize();
        var plane = basis(axis);
        int fronts = low ? 2 : 4;
        for (int i = 0; i < fronts; i++) {
            double travel = Math.max(.06, t - i * .13);
            double depth = shape.size() * .67 * travel;
            double radius = shape.size() * Math.sqrt(1 - .67 * .67) * travel;
            mesh.ring(new Ring(at.add(axis.scale(depth)), plane, radius, .035 + .075 * (1 - travel)),
                    new Tone(tint.tint(), tint.alpha() * (fronts - i) / fronts), low);
        }
    }

    public static void poisonNeedle(Matrix4f matrix, MultiBufferSource buffers, Vec3 flight) {
        if (flight.lengthSqr() < .012) {
            return;
        }
        var mesh = new Mesh(matrix, buffers.getBuffer(NarutoRenderTypes.CHAKRA_GLOW));
        Vec3 facing = flight.normalize();
        mesh.stroke(facing.scale(-.58), facing.scale(.22), .044, new Tone(0x9EE345, 184));
        mesh.orb(facing.scale(.23), .085, new Tone(0xD8FF70, 209));
    }

    private static void drawWeaponArc(Mesh mesh, Vec3 at, Vec3 axis, Tone tint, double reach, double halfAngle,
                                      boolean water, boolean low) {
        Vec3 cross = new Vec3(-axis.z, 0, axis.x).normalize();
        int count = low ? 8 : 16;
        Vec3 prev = null;
        for (int i = 0; i <= count; i++) {
            double s = (double) i / count;
            double phi = (2 * s - 1) * halfAngle;
            Vec3 radial = axis.scale(Math.cos(phi)).add(cross.scale(Math.sin(phi)));
            Vec3 point = at.add(radial.scale(reach)).add(0, water ? -.48 + .37 * Math.sin(s * Math.PI) : -.24, 0);
            if (prev != null) {
                mesh.stroke(prev, point, water ? .18 : .07 + .12 * Math.sin(s * Math.PI), tint);
                if (water) {
                    mesh.stroke(prev.subtract(0, .21, 0), point.subtract(0, .21, 0), .058, new Tone(0xD7FAFF, tint.alpha()));
                }
            }
            prev = point;
        }
    }
}
