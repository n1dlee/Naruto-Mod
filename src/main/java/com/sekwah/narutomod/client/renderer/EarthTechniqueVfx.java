package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Mesh;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Ring;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer.Tone;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import net.minecraft.world.phys.Vec3;

final class EarthTechniqueVfx {
    private static final FinalChakraRenderer.Plane GROUND = FinalChakraRenderer.basis(new Vec3(0, 1, 0));

    private EarthTechniqueVfx() {}

    static void draw(Mesh mesh, Phase phase, Vec3 at, double size, double t, boolean low) {
        switch (phase) {
            case SWAMP_GATHER -> {
                double radius = size * (.17 + .83 * t);
                mesh.ring(new Ring(at, GROUND, radius, .04), new Tone(0xD49C57, 140), low);
            }
            case SWAMP_POOL -> swamp(mesh, at, size, t, low);
            case EARTH_LIFT, WEIGHTLESS_DUST -> chips(mesh, at, size, t, phase == Phase.EARTH_LIFT, low);
            default -> throw new IllegalArgumentException("Not an Earth Release phase: " + phase);
        }
    }

    private static void swamp(Mesh mesh, Vec3 at, double size, double t, boolean low) {
        int segments = low ? 18 : 32;
        int alpha = (int) (150 * Math.min(1, (1 - t) * 8));
        Vec3 previous = at.add(GROUND.heading(0).scale(size));
        for (int i = 1; i <= segments; i++) {
            double angle = i * Math.PI * 2 / segments;
            Vec3 next = at.add(GROUND.heading(angle).scale(size));
            mesh.quad(at, previous, next, at, new Tone(i % 2 == 0 ? 0x533721 : 0x744E2D, alpha / 3));
            mesh.stroke(previous, next, .035, new Tone(0xA97642, alpha));
            previous = next;
        }
        for (int i = 1; i <= 3; i++) {
            double ripple = .35 + (size - .35) * ((i * .29 + t * 3) % 1);
            mesh.ring(new Ring(at.add(0, .028 * i, 0), GROUND, ripple, .035), new Tone(0xA67D4D, alpha / 2), low);
        }
    }

    private static void chips(Mesh mesh, Vec3 at, double size, double t, boolean stone, boolean low) {
        int count = low ? 8 : 16;
        Tone color = new Tone(stone ? 0xB5885B : 0xF3D6A0, (int) (185 * (1 - t)));
        for (int i = 0; i < count; i++) {
            Vec3 radial = GROUND.heading(i * Math.PI * 2 / count + .16 * (i % 3));
            double outward = size * (.5 + .43 * t + (i % 4) * .18);
            double lift = stone ? Math.max(0, 3 * t - 2.7 * t * t) : (.7 + (i % 3) * .22) * t;
            Vec3 chip = at.add(radial.scale(outward)).add(0, lift, 0);
            mesh.stroke(chip, chip.add(radial.scale(.07)).add(0, .05 * (i % 3 + 1), 0), stone ? .047 : .023, color);
        }
    }
}
