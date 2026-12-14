package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sekwah.narutomod.client.renderer.NarutoRenderTypes;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.entity.MangekyoBossVariant;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class KonanPaperWingsLayer extends RenderLayer<MangekyoBossEntity, HumanoidModel<MangekyoBossEntity>> {
    KonanPaperWingsLayer(RenderLayerParent<MangekyoBossEntity, HumanoidModel<MangekyoBossEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, MangekyoBossEntity boss,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (boss.getVariant() != MangekyoBossVariant.KONAN || boss.isInvisible()) return;
        float spread = boss.paperWingSpread(partial);
        if (spread <= .01f) return;
        poses.pushPose();
        try {
            this.getParentModel().body.translateAndRotate(poses);
            var paper = buffers.getBuffer(NarutoRenderTypes.BOULDER_BODY);
            drawWing(poses, paper, -1, age, spread);
            drawWing(poses, paper, 1, age, spread);
        } finally {
            poses.popPose();
        }
    }

    private static void drawWing(PoseStack poses, VertexConsumer paper, int side, float age, float open) {
        poses.pushPose();
        try {
            poses.translate(side * .21, .30, .20);
            poses.mulPose(Axis.YP.rotationDegrees(side * (54 * (1 - open) + 13 + 13 * Mth.sin(age * .28f))));
            poses.mulPose(Axis.ZP.rotationDegrees(side * (-20 + 6 * Mth.sin(age * .33f))));
            poses.scale(side * (.20f + .86f * open), .54f + .46f * open, 1);
            var matrix = poses.last().pose();
            for (int layer = 0; layer < 4; layer++) {
                int sheets = 11 - layer;
                for (int i = 0; i < sheets; i++) {
                    drawFold(matrix, paper, feather(layer, i, i / (float) (sheets - 1), age, open));
                }
            }
        } finally {
            poses.popPose();
        }
    }

    private static Sheet feather(int row, int index, float span, float age, float open) {
        float cascade = Mth.clamp((open - .12f * span - .09f * row) * 1.6f, .17f, 1);
        float reach = span * (1.70f - .25f * row);
        float shoulder = .10f + reach * cascade;
        float height = -.21f + row * .155f - span * (.66f - row * .07f);
        float length = (.40f + .57f * span - row * .087f) * (.38f + .62f * cascade);
        float motion = Mth.sin(age * .44f - index * .47f - row * .64f);
        float depth = -.035f * row + motion * (.023f + span * .042f);
        return new Sheet(shoulder, height, depth, length, motion * .069f, row);
    }

    private static void drawFold(Matrix4f matrix, VertexConsumer buf, Sheet s) {
        float x = s.x(), y = s.y(), z = s.depth();
        float span = s.length();
        int tone = 219 + s.layer() * 7;
        float curl = s.curl();
        vertex(matrix, buf, x - .12f, y, z, tone - 12);
        vertex(matrix, buf, x, y - .035f, z + .032f, tone);
        vertex(matrix, buf, x + .32f, y + span, z + .045f + curl, tone + 6);
        vertex(matrix, buf, x + .14f, y + span * .94f, z + .015f + curl, tone - 17);
        vertex(matrix, buf, x, y - .035f, z + .032f, tone);
        vertex(matrix, buf, x + .115f, y - .01f, z, tone - 6);
        vertex(matrix, buf, x + .43f, y + span * .88f, z + .024f + curl, tone - 11);
        vertex(matrix, buf, x + .32f, y + span, z + .045f + curl, tone + 6);
        vertex(matrix, buf, x, y - .035f, z + .035f, tone - 27);
        vertex(matrix, buf, x + .012f, y - .011f, z + .037f, tone - 29);
        vertex(matrix, buf, x + .296f, y + span * .92f, z + .050f + curl * .92f, tone - 16);
        vertex(matrix, buf, x + .283f, y + span * .90f, z + .051f + curl * .90f, tone - 24);
    }

    private static void vertex(Matrix4f matrix, VertexConsumer buf, float x, float y, float z, int tone) {
        buf.vertex(matrix, x, y, z).color(tone, tone - 6, tone - 15, 255).endVertex();
    }

    private record Sheet(float x, float y, float depth, float length, float curl, int layer) {}
}
