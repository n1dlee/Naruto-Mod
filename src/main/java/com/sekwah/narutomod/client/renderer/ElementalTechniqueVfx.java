package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Plane;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket;
import net.minecraft.world.phys.Vec3;

final class ElementalTechniqueVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Plane GROUND = FinalChakraRenderer.basis(UP);

    private ElementalTechniqueVfx() {}

    static void draw(Mesh mesh, FinalChakraPacket packet, Vec3 at, double t, boolean low) {
        float size = packet.shape().size();
        Vec3 axis = packet.shape().axis();
        int tint = packet.shape().tint();
        int fade = (int) (210 * (1 - t));
        Tone warm = new Tone(tint, fade);
        Tone core = new Tone(0xFFF1AC, fade);
        switch (packet.phase()) {
            case FLAME_WIRE_HEAT -> mesh.stroke(at, at.add(axis.scale(size)), .02, new Tone(tint, 95 + (int) (t * 110)));
            case FLAME_WIRE_BURN -> wire(mesh, at, packet.shape(), t, new FirePalette(warm, core), low);
            case ASH_CLOUD -> ash(mesh, at, size, t, low);
            case ASH_FLASH -> flash(mesh, at, size, t, new FirePalette(warm, core), low);
            case SCARLET_TRAIL -> trail(mesh, at, axis, size, warm, core);
            case WATER_PRISON, WATER_PRISON_BREAK -> WaterTechniqueVfx.prison(mesh, at, size, t,
                    packet.phase() == FinalChakraPacket.Phase.WATER_PRISON_BREAK, low);
            case WATER_WALL, WATER_WALL_BREAK -> WaterTechniqueVfx.wall(mesh, packet, at, t, low);
            case WATER_WALL_ABSORB -> mesh.ring(new Ring(at, FinalChakraRenderer.basis(axis), .12 + size * t, .08),
                    new Tone(0xB7F4FF, fade), low);
            case WATERFALL_GATHER -> mesh.ring(new Ring(at, GROUND, size * (1.4 - t), .052), new Tone(0x95DBFF, 180), low);
            case WATERFALL_FRONT -> WaterTechniqueVfx.waterfall(mesh, at, axis, size, t, low);
            case VACUUM_PULSE, VACUUM_BLADE, VACUUM_CUT, PRESSURE_CHARGE, PRESSURE_FLIGHT, PRESSURE_IMPACT ->
                    WindTechniqueVfx.draw(mesh, packet, at, t, low);
            case SWAMP_GATHER, SWAMP_POOL, EARTH_LIFT, WEIGHTLESS_DUST ->
                    EarthTechniqueVfx.draw(mesh, packet.phase(), at, size, t, low);
            case CHIDORI_SPEAR, PANTHER_RUN, PANTHER_IMPACT, RAIDEN_LINK, RAIDEN_BREAK ->
                    LightningTechniqueVfx.draw(mesh, packet, at, t, low);
            default -> throw new IllegalArgumentException("Not an elemental phase: " + packet.phase());
        }
    }

    private static void wire(Mesh mesh, Vec3 at, FinalChakraPacket.Shape line, double t, FirePalette palette, boolean low) {
        Vec3 axis = line.axis();
        float size = line.size();
        double head = size * Math.min(1, .03 + t * 2.8);
        double tail = Math.max(0, head - Math.min(size * .6, 4));
        mesh.stroke(at, at.add(axis.scale(size)), .021, palette.warm);
        mesh.stroke(at.add(axis.scale(tail)), at.add(axis.scale(head)), .048, palette.core);
        int count = low ? 5 : 11;
        for (int i = 0; i < count; i++) {
            double distance = tail + (head - tail) * i / count;
            Vec3 foot = at.add(axis.scale(distance));
            Vec3 top = foot.subtract(axis.scale(.21)).add(0, .12 + .24 * Math.abs(Math.sin(i + t * 22)), 0);
            mesh.stroke(foot, top, .06, palette.warm);
        }
    }

    private static void ash(Mesh mesh, Vec3 at, float size, double t, boolean low) {
        double radius = size * (.24 + .76 * Math.min(1, t * 1.8));
        int count = low ? 5 : 11;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count + t * .65;
            Vec3 swirl = at.add(GROUND.heading(angle).scale(radius * (.35 + (i % 3) * .23)));
            double lift = (i % 4 - 1.5) * radius * .31;
            mesh.orb(swirl.add(0, lift, 0), radius * (.25 + .09 * (i % 3)), new Tone(0x68626A, 32 + (int) (t * 22)));
            if (i % 3 == 0) mesh.stroke(swirl, swirl.add(0, .15 + .19 * t, 0), .038, new Tone(0xF69C4C, 145));
        }
        mesh.ring(new Ring(at.add(0, -.08, 0), GROUND, radius, .03), new Tone(0xE7A15F, 94), low);
    }

    private static void flash(Mesh mesh, Vec3 at, float size, double t, FirePalette palette, boolean low) {
        double reach = size * (.32 + .68 * Math.min(1, t * 2.1));
        mesh.ring(new Ring(at, GROUND, reach, .1), palette.warm, low);
        int count = low ? 10 : 21;
        for (int ray = 0; ray < count; ray++) {
            Vec3 heading = GROUND.heading(ray * Math.PI * 2 / count);
            Vec3 end = at.add(heading.scale(reach)).add(0, Math.sin(ray * 2.1) * reach * .38, 0);
            mesh.stroke(at.lerp(end, .63), end, .065, ray % 3 == 0 ? palette.core : palette.warm);
        }
    }

    private static void trail(Mesh mesh, Vec3 at, Vec3 axis, float size, Tone warm, Tone core) {
        Vec3 tail = at.subtract(axis.scale(size));
        mesh.stroke(at, tail, .047, warm);
        mesh.stroke(at, at.lerp(tail, .36), .024, core);
        mesh.stroke(at.add(0, .054, 0), tail.add(0, .16, 0), .025, warm);
    }

    private record FirePalette(Tone warm, Tone core) {}
}
