package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.client.model.entity.ChibakuCoreModel;
import com.sekwah.narutomod.client.renderer.NarutoRenderTypes;
import com.sekwah.narutomod.entity.jutsuprojectile.ChibakuTenseiEntity;
import com.sekwah.narutomod.util.ChibakuFormation;
import com.sekwah.narutomod.util.ChibakuFormation.Phase;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

public class ChibakuTenseiRenderer extends EntityRenderer<ChibakuTenseiEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NarutoMod.MOD_ID, "textures/entity/jutsu/chibaku_core.png");
    private static final float MODEL_DIAMETER = 5f / 16f;
    private static final double DETAIL_RANGE_SQUARED = 104.0 * 104.0;
    private static final int MAUVE = 0xAA83DB;
    private static final int SILVER = 0xE3CFFA;
    private static final int STONE = 0x78658D;
    private final ChibakuCoreModel model;

    public ChibakuTenseiRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new ChibakuCoreModel(context.bakeLayer(ChibakuCoreModel.LAYER_LOCATION));
    }

    @Override
    public void render(ChibakuTenseiEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Phase phase = entity.phase();
        if (phase == Phase.LEGACY) {
            return;
        }
        var game = Minecraft.getInstance();
        boolean low = game.options.graphicsMode().get() == GraphicsStatus.FAST
                || game.getCameraEntity() != null && game.getCameraEntity().distanceToSqr(entity) > DETAIL_RANGE_SQUARED;
        double age = entity.age() + partial;
        double radius = entity.size(partial);
        if (phase == Phase.RISE || phase == Phase.GATHER || phase == Phase.FALL) {
            core(pose, buffers, (float) Math.min(.87, radius * .63), (entity.tickCount + partial) * 1.62f);
        }
        var view = new View(entity, partial, radius, age, low);
        if (!low) debris(null, view, new Materials(pose, buffers, light));
        var solid = new Mesh(pose.last().pose(), buffers.getBuffer(NarutoRenderTypes.BOULDER_BODY));
        shell(solid, view);
        debris(solid, view, null);
        var haze = new Mesh(pose.last().pose(), buffers.getBuffer(NarutoRenderTypes.WATER_SURFACE));
        atmosphere(haze, view);
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    private void core(PoseStack pose, MultiBufferSource buffers, float size, float angle) {
        float scale = size * 2 / MODEL_DIAMETER;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.mulPose(Axis.XP.rotationDegrees(angle * 0.44f));
        pose.scale(-scale, -scale, scale);
        var output = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        this.model.renderToBuffer(pose, output, 15728880, OverlayTexture.NO_OVERLAY, 0.29f, 0.17f, 0.44f, 1);
        pose.popPose();
    }

    private static void debris(@Nullable Mesh mesh, View view, @Nullable Materials materials) {
        var core = view.entity();
        var sources = core.sources();
        if (sources.isEmpty()) {
            return;
        }
        int count = sources.size();
        double spin = (core.tickCount + view.partial()) * 0.023;
        Vec3 world = core.getPosition(view.partial());
        for (int i = 0; i < count; i++) {
            var source = sources.get(i);
            double flight = ChibakuFormation.flight(view.elapsed(), source.liftTick(), i);
            if (flight >= 1 && (i % 3 != 0) && !ending(core.phase())) continue;
            Vec3 bearing = ChibakuFormation.radial(i, ChibakuFormation.MAX_SOURCES, spin);
            Vec3 orbit = bearing.scale(view.radius() * (0.87 + 0.07 * (i % 3)));
            double size = 0.46 + (i % 4) * 0.107;
            Vec3 at = fragment(view, new Debris(source, orbit, flight, i), world);
            double fade = ending(core.phase()) ? 1 - view.age() / ChibakuFormation.SETTLE : 1;
            size *= Mth.clamp(fade, 0.02, 1);
            boolean textured = !view.low() && flight < .97 && source.blockState() != 0;
            if (textured && materials != null) {
                materials.block(source.blockState(), at, size, (float) (view.elapsed() * 2.6 + i * 29));
            } else if (!textured && mesh != null) {
                mesh.stone(at, size, iron(source.tint(), i));
            }
        }
    }

    private static Vec3 fragment(View view, Debris debris, Vec3 world) {
        Phase phase = view.entity().phase();
        Vec3 base = Vec3.atCenterOf(debris.source.origin()).subtract(world);
        if (phase == Phase.GATHER || phase == Phase.RISE) {
            return ChibakuFormation.drift(base, debris.orbit, debris.flight, debris.index);
        }
        if (ending(phase)) {
            double f = view.age() / ChibakuFormation.SETTLE;
            Vec3 at = phase == Phase.IMPACT ? debris.orbit : ChibakuFormation.drift(base, debris.orbit, debris.flight, debris.index);
            return at.add(debris.orbit.scale(f * (phase == Phase.IMPACT ? 1.8 : .54))).add(0, -f * f * 5.5, 0);
        }
        return debris.orbit;
    }

    private static boolean ending(Phase phase) { return phase == Phase.IMPACT || phase == Phase.DISSOLVE; }

    private static int iron(int tint, int index) {
        if (tint == 0) {
            tint = 0x756C7E;
        }
        double tone = 0.68 + index % 5 * 0.075;
        int r = Math.min(255, (int) (((tint >>> 16) & 255) * tone + 30));
        int g = Math.min(255, (int) (((tint >>> 8) & 255) * tone + 21));
        int b = Math.min(255, (int) ((tint & 255) * tone + 51));
        return r << 16 | g << 8 | b;
    }

    private static void shell(Mesh mesh, View view) {
        Phase phase = view.entity().phase();
        if (phase == Phase.IMPACT || view.radius() < 1.3 || phase == Phase.DISSOLVE && view.age() > 8) return;
        double coverage = Mth.clamp((view.elapsed() - 39) / 54, 0, 1);
        if (phase == Phase.DISSOLVE) coverage *= 1 - view.age() / 9;
        var sources = view.entity().sources();
        int bands = view.low() ? 9 : 15;
        int segments = view.low() ? 19 : 32;
        double spin = (view.entity().tickCount + view.partial()) * .012;
        var grid = new Shell(view.radius(), bands, segments, spin);
        for (int band = 0; band < bands; band++) {
            for (int index = 0; index < segments; index++) {
                int mark = band * 83 + index * 19 + (index % 7) * 31;
                if (coverage < (mark % 101) / 101.0) continue;
                int tint = sources.isEmpty() ? 0x686062 : sources.get(mark % sources.size()).tint();
                grid.face(mesh, band, index, iron(tint, mark), view.entity().integrity());
            }
        }
    }

    private static void atmosphere(Mesh mesh, View view) {
        Phase phase = view.entity().phase();
        if (phase == Phase.IMPACT) {
            double t = Mth.clamp(view.age() / ChibakuFormation.SETTLE, 0, 1);
            double out = view.entity().profile().shockRange() * (0.09 + 0.91 * t);
            double height = -view.radius() + 0.13;
            mesh.ring(out, height, 0.29 + t * 0.32, view.low() ? 26 : 56, SILVER, (int) (169 * (1 - t)));
            if (!view.low()) {
                mesh.ring(out * 0.84, height + 0.13, 0.21, 40, STONE, (int) (91 * (1 - t)));
            }
        } else if (phase != Phase.DISSOLVE) {
            double amount = phase == Phase.RISE ? 0.32 + Math.min(0.64, view.age() * 0.034) : 1;
            int count = view.low() ? 18 : 38;
            double radius = 0.28 + view.radius() * 1.06;
            mesh.ring(radius, 0.02, 0.055 + view.radius() * 0.041, count, MAUVE, (int) (168 * amount));
            if (!view.low()) {
                mesh.ring(radius * 1.19, view.radius() * 0.35, 0.046, count, SILVER, (int) (91 * amount));
                mesh.ring(radius * 0.88, -view.radius() * 0.51, 0.057, count, STONE, (int) (154 * amount));
            }
            if (phase == Phase.GATHER || phase == Phase.RISE) {
                double reach = view.entity().pullRadius(view.partial());
                double ground = view.entity().groundY() - view.entity().getPosition(view.partial()).y;
                mesh.ring(reach, ground + .12, .22, count, MAUVE, (int) (65 * amount));
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ChibakuTenseiEntity entity) { return TEXTURE; }

    private record View(ChibakuTenseiEntity entity, float partial, double radius, double age, boolean low) {
        double elapsed() {
            return entity.elapsed() + (ending(entity.phase()) ? 0 : partial);
        }
    }

    private record Debris(ChibakuFormation.Source source, Vec3 orbit, double flight, int index) {}

    private record Materials(PoseStack pose, MultiBufferSource buffers, int light) {
        void block(int stateId, Vec3 at, double half, float turn) {
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.mulPose(Axis.XP.rotationDegrees(turn * .35f));
            float size = (float) (half * 2);
            pose.scale(size, size, size);
            pose.translate(-.5, -.5, -.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Block.stateById(stateId),
                    pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    private record Shell(double radius, int bands, int segments, double spin) {
        Vec3 point(int band, int index) {
            int column = Math.floorMod(index, segments);
            double latitude = Math.PI * band / bands;
            double around = Math.PI * 2 * column / segments + spin;
            double envelope = Math.sin(latitude);
            double swell = radius * (1 + envelope * .075 * Math.sin(band * 9.1 + column * 5.4));
            return new Vec3(Math.cos(around) * envelope, Math.cos(latitude), Math.sin(around) * envelope).scale(swell);
        }

        void face(Mesh mesh, int band, int index, int tint, float integrity) {
            Vec3 a = point(band, index);
            Vec3 b = point(band, index + 1);
            Vec3 c = point(band + 1, index + 1);
            Vec3 d = point(band + 1, index);
            Vec3 center = a.add(b).add(c).add(d).scale(.25);
            double seam = (index + band * 3) % 5 == 0 ? .058 + (1 - integrity) * .18 : .017;
            double light = .63 + .19 * (center.y / radius) + .13 * ((index * 7 + band * 3) % 5) / 4;
            mesh.quad(a, b, c, d, Mesh.shade(tint, light * .51), 255);
            mesh.quad(a.lerp(center, seam).scale(1.013), b.lerp(center, seam).scale(1.013),
                    c.lerp(center, seam).scale(1.013), d.lerp(center, seam).scale(1.013), Mesh.shade(tint, light), 255);
        }
    }

    private record Mesh(Matrix4f matrix, VertexConsumer buffer) {
        private void stone(Vec3 center, double half, int tint) {
            Vec3 top = center.add(half * 0.19, half, -half * 0.22);
            Vec3 foot = center.subtract(0, half * 0.75, 0);
            Vec3[] belt = {center.add(half, 0.13 * half, 0), center.add(0, -0.13 * half, half),
                    center.add(-half, 0, 0), center.add(0, 0.12 * half, -half)};
            for (int i = 0; i < belt.length; i++) {
                Vec3 a = belt[i];
                Vec3 b = belt[(i + 1) % belt.length];
                quad(top, a, b, top, i % 2 == 0 ? tint : shade(tint, 0.72), 255);
                quad(foot, b, a, foot, shade(tint, 0.62 + 0.06 * i), 255);
            }
        }

        private void ring(double radius, double height, double width, int cuts, int tint, int opacity) {
            double step = Math.PI * 2 / cuts;
            for (int i = 0; i < cuts; i++) {
                Vec3 a = new Vec3(Math.cos(i * step), 0, Math.sin(i * step));
                Vec3 b = new Vec3(Math.cos((i + 1) * step), 0, Math.sin((i + 1) * step));
                quad(a.scale(radius).add(0, height, 0), b.scale(radius).add(0, height, 0),
                        b.scale(Math.max(0, radius - width)).add(0, height + 0.058, 0),
                        a.scale(Math.max(0, radius - width)).add(0, height + 0.058, 0), tint, opacity);
            }
        }

        private static int shade(int tint, double scale) {
            return (int) ((tint >>> 16 & 255) * scale) << 16 | (int) ((tint >>> 8 & 255) * scale) << 8 | (int) ((tint & 255) * scale);
        }

        private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int tint, int alpha) {
            vertex(a, tint, alpha);
            vertex(b, tint, alpha);
            vertex(c, tint, alpha);
            vertex(d, tint, alpha);
        }

        private void vertex(Vec3 at, int tint, int alpha) {
            this.buffer.vertex(this.matrix, (float) at.x, (float) at.y, (float) at.z)
                    .color((tint >>> 16) & 255, (tint >>> 8) & 255, tint & 255, alpha).endVertex();
        }
    }
}
