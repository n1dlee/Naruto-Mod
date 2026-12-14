package com.sekwah.narutomod.client.renderer;

import com.sekwah.narutomod.network.s2c.KonanPaperPacket;
import com.sekwah.narutomod.util.PaperTheatre;
import com.sekwah.narutomod.util.PaperTheatre.Beat;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.FOLD;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.GREY;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.INK;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.IVORY;
import static com.sekwah.narutomod.client.renderer.KonanPaperMesh.UP;

public final class KonanPaperRenderer {
    private static final int MAX_SCENES = 22;
    private static final int MAX_ACCENTS = 80;
    private static final Map<Integer, Scene> SCENES = new LinkedHashMap<>();
    private static final List<KonanPaperPacket> ACCENTS = new ArrayList<>();
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);

    private KonanPaperRenderer() {}

    public static void receive(KonanPaperPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        use(level);
        if (level == null || !level.dimension().location().equals(packet.dimension())) return;
        switch (packet.beat()) {
            case CANCEL -> SCENES.remove(packet.cast());
            case BURST, WRAP -> accent(packet);
            default -> {
                if (SCENES.size() == MAX_SCENES && !SCENES.containsKey(packet.cast())) {
                    SCENES.remove(SCENES.keySet().iterator().next());
                }
                SCENES.put(packet.cast(), new Scene(packet, new BitSet(PaperTheatre.MAX_LANES)));
            }
        }
    }

    private static void accent(KonanPaperPacket packet) {
        var scene = SCENES.get(packet.cast());
        int lane = packet.stage().subject();
        if (packet.beat() == Beat.BURST && scene != null && scene.packet.beat().flies() && lane >= 0 && lane < scene.packet.lanes().size()) {
            scene.stops.set(lane);
        }
        if (ACCENTS.size() == MAX_ACCENTS) ACCENTS.remove(0);
        ACCENTS.add(packet);
    }

    static void draw(ClientLevel level, Matrix4f matrix, MultiBufferSource.BufferSource buffers, Vec3 camera, float partial) {
        use(level);
        double tick = level.getGameTime() + partial;
        SCENES.values().removeIf(scene -> expired(scene.packet, tick));
        ACCENTS.removeIf(packet -> expired(packet, tick));
        if (SCENES.isEmpty() && ACCENTS.isEmpty()) return;
        boolean fast = Minecraft.getInstance().options.graphicsMode().get() == GraphicsStatus.FAST;
        var frame = new Frame(level, camera, tick, partial, fast);
        drawPass(new KonanPaperMesh(matrix, buffers.getBuffer(NarutoRenderTypes.BOULDER_BODY), true), frame);
        buffers.endBatch(NarutoRenderTypes.BOULDER_BODY);
        drawPass(new KonanPaperMesh(matrix, buffers.getBuffer(NarutoRenderTypes.WATER_SURFACE), false), frame);
        buffers.endBatch(NarutoRenderTypes.WATER_SURFACE);
    }

    private static void drawPass(KonanPaperMesh mesh, Frame frame) {
        for (var scene : SCENES.values()) drawScene(mesh, scene, frame);
        for (var packet : ACCENTS) drawAccent(mesh, packet, frame);
    }

    private static boolean expired(KonanPaperPacket packet, double tick) {
        return tick - packet.tick() >= packet.beat().duration();
    }

    private static void drawScene(KonanPaperMesh mesh, Scene scene, Frame frame) {
        var p = scene.packet;
        if (!frame.visible(p)) return;
        double age = Math.max(0, frame.tick - p.tick());
        boolean low = frame.low(p);
        switch (p.beat()) {
            case FOLD, SPEAR_FOLD, RAIN_FOLD -> folds(mesh, p, frame, age);
            case STAR, LANCE, RAIN -> projectiles(mesh, scene, frame.camera, age, low);
            case BIND_WARN, BIND -> KonanPaperGroundArt.bind(mesh, p, frame.camera, age, low);
            case SEA_WARN, SEA -> KonanPaperGroundArt.sea(mesh, p, frame.camera, age, low);
            default -> {}
        }
    }

    private static void folds(KonanPaperMesh mesh, KonanPaperPacket p, Frame frame, double age) {
        Entity owner = frame.level.getEntity(p.stage().subject());
        Vec3 at = owner == null ? p.stage().center() : owner.getEyePosition(frame.partial);
        Vec3 forward = p.stage().axis();
        Vec3 side = PaperTheatre.side(forward);
        Vec3 palm = at.subtract(frame.camera).add(forward.scale(.48)).add(0, -.39, 0);
        double t = Math.min(1, age / (p.beat().duration() * .72));
        if (p.beat() == Beat.RAIN_FOLD) {
            foldWingTips(mesh, palm, forward, side, age, t);
            if (t < .75) disperse(mesh, new FoldAxis(palm.subtract(forward.scale(.25)), forward, side), age, t, frame.low(p));
        } else if (p.beat() == Beat.SPEAR_FOLD && t >= .45) {
            mesh.spear(palm.add(forward.scale(.6 * t)), forward, .28 + .71 * t);
        } else if (t > .58) {
            for (int i = -1; i <= 1; i++) mesh.star(palm.add(side.scale(i * .23)), forward, age * .54 + i,
                    .09 + .15 * t);
        }
        int count = frame.low(p) ? 5 : 11;
        for (int i = 0; i < count && t < .96; i++) {
            double theta = age * .47 + i * Math.PI * 2 / count;
            double spread = (1 - t) * .68 + .06;
            Vec3 leaf = palm.add(side.scale(Math.cos(theta) * spread)).add(0, Math.sin(theta) * spread * .73, 0);
            mesh.leaf(leaf, side.scale(.14).add(0, .05, 0), forward.scale(.062), 210);
        }
    }

    private static void disperse(KonanPaperMesh mesh, FoldAxis fold, double age, double progress, boolean low) {
        int count = low ? 8 : 21;
        for (int i = 0; i < count; i++) {
            double t = i / (double) count;
            double theta = i * 2.39996 + age * .27;
            double fan = (.19 + progress * 1.18) * (.45 + t * .55);
            Vec3 flake = fold.center.add(fold.side.scale(fan * Math.sin(theta)))
                    .subtract(fold.forward.scale(.48 * fan * Math.cos(theta)))
                    .add(0, -.96 + t * 1.20, 0);
            Vec3 turn = fold.side.scale(.12 * Math.cos(theta)).add(0, .095, 0);
            mesh.leaf(flake, turn, fold.forward.scale(.064), (int) (224 * (1 - progress)));
        }
    }

    private static void foldWingTips(KonanPaperMesh mesh, Vec3 palm, Vec3 forward, Vec3 side, double age, double t) {
        for (int sign : new int[] {-1, 1}) for (int i = 0; i < 4; i++) {
            Vec3 tip = palm.add(side.scale(sign * (.51 + .26 * i) * t))
                    .subtract(forward.scale(.46 - .07 * i)).add(0, .11 * i + Math.sin(age * .37 + i) * .083, 0);
            mesh.leaf(tip, side.scale(sign * .16).add(0, .1, 0), forward.scale(.092), 238);
        }
    }

    private static void projectiles(KonanPaperMesh mesh, Scene scene, Vec3 camera, double age, boolean low) {
        var p = scene.packet;
        for (int i = 0; i < p.lanes().size(); i++) {
            var lane = p.lanes().get(i);
            if (scene.stops.get(i) || age < lane.delay() || lane.progress(p.beat(), age) >= 1) continue;
            Vec3 axis = lane.end().subtract(lane.start()).normalize();
            Vec3 head = lane.at(p.beat(), age).subtract(camera);
            Vec3 tail = lane.at(p.beat(), Math.max(lane.delay(), age - 1.6)).subtract(camera);
            Vec3 blade = PaperTheatre.side(axis);
            mesh.ribbon(tail, head, blade.scale(p.beat() == Beat.LANCE ? .053 : .027), IVORY, 126);
            if (!low) mesh.ribbon(tail.lerp(head, .28), head, axis.cross(blade).scale(.021), FOLD, 103);
            switch (p.beat()) {
                case STAR -> mesh.star(head, axis, age * 1.86 + i, .255);
                case LANCE -> mesh.spear(head, axis, 1.22);
                case RAIN -> mesh.leaf(head, axis.scale(.31), blade.scale(.104), 255);
                default -> {}
            }
        }
    }

    private static void drawAccent(KonanPaperMesh mesh, KonanPaperPacket packet, Frame frame) {
        if (!frame.visible(packet)) return;
        double age = Math.max(0, frame.tick - packet.tick());
        if (packet.beat() == Beat.WRAP) {
            Entity target = frame.level.getEntity(packet.stage().subject());
            if (target != null && target.isAlive()) wrap(mesh, target, frame, age);
            return;
        }
        Vec3 at = packet.stage().center().subtract(frame.camera);
        int count = frame.low(packet) ? 4 : 8;
        double t = age / Beat.BURST.duration();
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count + packet.cast() * .41;
            Vec3 heading = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 leaf = at.add(heading.scale(.12 + .66 * t)).add(0, Math.sin(t * Math.PI) * (.24 + i % 3 * .13), 0);
            mesh.leaf(leaf, heading.scale(.12).add(0, .09 * Math.sin(angle + age), 0),
                    UP.cross(heading).scale(.055), (int) (255 * (1 - t)));
        }
    }

    private static void wrap(KonanPaperMesh mesh, Entity target, Frame frame, double age) {
        Vec3 from = target.getPosition(frame.partial).subtract(frame.camera);
        int rings = frame.fast ? 4 : 6;
        int faces = frame.fast ? 8 : 12;
        double unwind = Mth.clamp((age - (PaperTheatre.WRAP_TICKS - 7)) / 7, 0, 1);
        double size = target.getBbWidth() * .60 + .035 + unwind * .22;
        for (int i = 0; i < rings; i++) {
            double coverage = Mth.clamp((age - i * .66) / 5, 0, 1) * (1 - unwind);
            if (coverage <= 0) continue;
            double fraction = (.14 + i * .70 / rings);
            Vec3 belt = from.add(0, target.getBbHeight() * fraction, 0);
            drawBelt(mesh, new Belt(belt, size, age * .043 + i * .98, coverage, faces));
        }
    }

    private static void drawBelt(KonanPaperMesh mesh, Belt belt) {
        for (int i = 0; i < belt.faces; i++) {
            if ((double) i / belt.faces > belt.coverage) break;
            Vec3 a = around(belt, i);
            Vec3 b = around(belt, i + 1);
            double dip = .029 * Math.sin(i * 1.33 + belt.phase);
            Vec3 strip = new Vec3(0, .066 + dip, 0);
            int opacity = (int) (225 * Math.min(1, belt.coverage * 2 + .1));
            mesh.ribbon(a, b, strip, i % 3 == 0 ? FOLD : IVORY, opacity);
            mesh.ribbon(a.add(0, .055, 0), b.add(0, .055, 0), strip.scale(.072), GREY, opacity);
            if (i == 2) mesh.ribbon(a.lerp(b, .32), a.lerp(b, .68), strip.scale(.45), INK, opacity);
        }
    }

    private static Vec3 around(Belt belt, int i) {
        double theta = belt.phase + Math.PI * 2 * i / belt.faces;
        return belt.center.add(Math.cos(theta) * belt.size, .07 * i / belt.faces, Math.sin(theta) * belt.size);
    }

    private static void use(ClientLevel level) {
        if (world.get() == level) return;
        SCENES.clear();
        ACCENTS.clear();
        world = new WeakReference<>(level);
    }

    private record Scene(KonanPaperPacket packet, BitSet stops) {}
    private record FoldAxis(Vec3 center, Vec3 forward, Vec3 side) {}
    private record Belt(Vec3 center, double size, double phase, double coverage, int faces) {}
    private record Frame(ClientLevel level, Vec3 camera, double tick, float partial, boolean fast) {
        boolean visible(KonanPaperPacket p) { return p.stage().center().distanceToSqr(this.camera) < 68 * 68; }
        boolean low(KonanPaperPacket p) { return this.fast || p.stage().center().distanceToSqr(this.camera) > 32 * 32; }
    }
}
