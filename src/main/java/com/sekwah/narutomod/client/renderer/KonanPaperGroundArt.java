package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.network.s2c.KonanPaperPacket;
import com.sekwah.narutomod.util.PaperTheatre;
import com.sekwah.narutomod.util.PaperTheatre.Beat;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.FOLD;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.GREY;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.INK;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.IVORY;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.SEAL;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.UP;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.WHITE;

final class KonanPaperGroundArt {
    private KonanPaperGroundArt() {}

    static void sea(KonanPaperMesh mesh, KonanPaperPacket packet, Vec3 camera, double age, boolean low) {
        var stage = packet.stage();
        boolean warning = packet.beat() == Beat.SEA_WARN;
        Vec3 forward = stage.axis();
        Vec3 side = UP.cross(forward);
        double reveal = warning ? Math.min(1, age / 23) : 1;
        double open = warning ? 0 : ease(age / 7);
        for (int i = 0; i < packet.tiles().size(); i++) {
            Vec3 world = packet.tiles().get(i);
            Vec3 relative = world.subtract(stage.center());
            if (relative.horizontalDistance() > stage.radius() * reveal + .5) continue;
            Vec3 tile = world.subtract(camera).add(0, .026 + (i % 3) * .005, 0);
            int beat = PaperTheatre.seaBeat(stage.center(), world, forward, stage.radius());
            double wave = warning ? -1 : age - PaperTheatre.seaIgnition(beat);
            drawBed(mesh, new BedTile(tile, side, relative.dot(side), open, wave, i), low);
        }
    }

    private static void drawBed(KonanPaperMesh mesh, BedTile bed, boolean low) {
        Vec3 along = bed.side.cross(UP).scale(.456);
        Vec3 side = bed.side.scale(.438);
        boolean seam = Math.abs(bed.cross) < .50;
        Vec3 center = bed.center;
        if (seam && bed.open > 0) center = center.add(bed.side.scale(Math.copySign(.31 * bed.open, bed.cross)));
        int shade = bed.wave >= 0 && bed.wave < 3.1 ? 0xFFE4AE : bed.seed % 3 == 0 ? FOLD : IVORY;
        if (bed.wave > 5) shade = bed.seed % 2 == 0 ? 0x8D5964 : 0xB39593;
        int alpha = bed.wave > 5 ? Math.max(0, (int) (195 - 11 * (bed.wave - 5))) : 218;
        if (alpha <= 0) return;
        if (seam && bed.open > 0 && bed.wave < 5) {
            Vec3 shadow = bed.center.add(0, -.002, 0);
            mesh.ribbon(shadow.subtract(along), shadow.add(along), side.scale(.73 * bed.open), 0x361F34, 214);
        }
        mesh.ribbon(center.subtract(along), center.add(along), side, shade, alpha);
        Vec3 crease = center.add(0, .008, 0);
        mesh.ribbon(crease.subtract(along), crease.add(along), side.scale(.036), GREY, alpha);
        if (bed.wave < 3 && (!low || bed.seed % 2 == 0)) seal(mesh, crease.add(0, .008, 0), along, side, alpha);
        if (seam && bed.open > 0 && bed.wave < 5) wall(mesh, bed, center, along, side, alpha);
        if (bed.wave >= 0 && bed.wave < 6 && (!low || bed.seed % 2 == 0)) fragments(mesh, bed, center, alpha);
    }

    private static void seal(KonanPaperMesh mesh, Vec3 p, Vec3 along, Vec3 side, int alpha) {
        mesh.ribbon(p.subtract(along.scale(.41)), p.add(along.scale(.41)), side.scale(.26), SEAL, alpha);
        mesh.ribbon(p.subtract(along.scale(.23)).add(0, .005, 0), p.add(along.scale(.23)).add(0, .005, 0),
                side.scale(.068), WHITE, alpha);
        mesh.ribbon(p.subtract(side.scale(.18)).add(0, .009, 0), p.add(side.scale(.18)).add(0, .009, 0),
                along.scale(.035), WHITE, alpha);
    }

    private static void wall(KonanPaperMesh mesh, BedTile bed, Vec3 center, Vec3 along, Vec3 side, int alpha) {
        double direction = Math.copySign(1, bed.cross);
        Vec3 foot = center.subtract(side.scale(.89 * direction));
        for (int i = 0; i < 3; i++) {
            double bottom = i * .46 * bed.open;
            Vec3 low = foot.add(0, bottom, 0);
            Vec3 top = low.add(side.scale(direction * (.14 + i * .25) * bed.open))
                    .add(0, (.53 + .10 * Math.sin(bed.seed + i)) * bed.open, 0);
            mesh.ribbon(low, top, along.scale(.94), i % 2 == 0 ? IVORY : FOLD, alpha);
            mesh.ribbon(low.lerp(top, .75), top, along.scale(.16), SEAL, alpha);
        }
    }

    private static void fragments(KonanPaperMesh mesh, BedTile bed, Vec3 center, int alpha) {
        double spread = bed.wave / 6;
        double rise = Math.sin(Math.PI * spread) * (1.0 + (bed.seed % 5) * .19);
        int opacity = (int) (alpha * (1 - spread));
        Vec3 at = center.add(bed.side.scale((bed.seed % 2 == 0 ? .9 : -.9) * spread)).add(0, rise, 0);
        mesh.leaf(at, bed.side.cross(UP).scale(.29).add(0, .10, 0), bed.side.scale(.14), opacity);
        if (bed.seed % 3 == 0) {
            Vec3 flash = center.add(0, rise * .68, 0);
            mesh.tri(flash.add(0, .80 * (1 - spread), 0), flash.add(bed.side.scale(.24)), flash.subtract(bed.side.scale(.24)),
                    0xFFAE67, opacity);
        }
    }

    static void bind(KonanPaperMesh mesh, KonanPaperPacket packet, Vec3 camera, double age, boolean low) {
        boolean warning = packet.beat() == Beat.BIND_WARN;
        Vec3 center = packet.stage().center();
        Vec3 axis = packet.stage().axis();
        Vec3 side = UP.cross(axis);
        int opacity = warning ? 165 : (int) (218 * Math.max(0, 1 - age / Beat.BIND.duration()));
        for (int i = 0; i < packet.tiles().size(); i++) {
            if (low && (i & 1) == 1) continue;
            Vec3 world = packet.tiles().get(i);
            double range = world.subtract(center).horizontalDistance();
            if (warning && range > .5 + packet.stage().radius() * ease(age / 14)) continue;
            double rise = warning ? .04 : Math.sin(Math.PI * Mth.clamp(age / 13, 0, 1)) * .72;
            Vec3 from = world.subtract(camera).add(0, .035, 0);
            Vec3 toward = PaperTheatre.flat(center.subtract(world));
            Vec3 head = from.add(toward.scale(.46)).add(0, rise + .05, 0);
            Vec3 tail = from.subtract(toward.scale(.33));
            mesh.ribbon(tail, from, side.scale(.105), FOLD, opacity);
            mesh.ribbon(from, head, side.scale(.085), IVORY, opacity);
            mesh.ribbon(from.lerp(head, .7), head, side.scale(.025), INK, opacity);
        }
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private record BedTile(Vec3 center, Vec3 side, double cross, double open, double wave, int seed) {}
}
