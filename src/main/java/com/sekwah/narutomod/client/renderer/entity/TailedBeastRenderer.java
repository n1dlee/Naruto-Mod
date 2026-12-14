package com.sekwah.narutomod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sekwah.narutomod.client.model.entity.OneTailModel;
import com.sekwah.narutomod.client.model.entity.TwoTailsModel;
import com.sekwah.narutomod.client.model.entity.ThreeTailsModel;
import com.sekwah.narutomod.client.model.entity.FourTailsModel;
import com.sekwah.narutomod.client.model.entity.FiveTailsModel;
import com.sekwah.narutomod.client.model.entity.KuramaFoxModel;
import com.sekwah.narutomod.client.model.entity.SixTailsModel;
import com.sekwah.narutomod.client.model.entity.SevenTailsModel;
import com.sekwah.narutomod.client.model.entity.EightTailsModel;
import com.sekwah.narutomod.client.renderer.FinalChakraRenderer;
import com.sekwah.narutomod.client.renderer.BijuWeaponVfx;
import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile.Style;
import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.util.BijudamaProfile;
import com.sekwah.narutomod.util.BijuSignaturePose;
import com.sekwah.narutomod.util.BijuRigGeometry;
import com.sekwah.narutomod.util.KamuiStep;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

public final class TailedBeastRenderer extends EntityRenderer<TailedBeastEntity> {
    private final Map<TailedBeastVariant, Rig> models = new EnumMap<>(TailedBeastVariant.class);

    public TailedBeastRenderer(EntityRendererProvider.Context context) {
        super(context);
        register(TailedBeastVariant.SHUKAKU, context.bakeLayer(OneTailModel.LAYER_LOCATION), OneTailModel::new);
        register(TailedBeastVariant.MATATABI, context.bakeLayer(TwoTailsModel.LAYER_LOCATION), TwoTailsModel::new);
        register(TailedBeastVariant.ISOBU, context.bakeLayer(ThreeTailsModel.LAYER_LOCATION), ThreeTailsModel::new);
        register(TailedBeastVariant.SON_GOKU, context.bakeLayer(FourTailsModel.LAYER_LOCATION), FourTailsModel::new);
        register(TailedBeastVariant.KOKUO, context.bakeLayer(FiveTailsModel.LAYER_LOCATION), FiveTailsModel::new);
        register(TailedBeastVariant.SAIKEN, context.bakeLayer(SixTailsModel.LAYER_LOCATION), SixTailsModel::new);
        register(TailedBeastVariant.CHOMEI, context.bakeLayer(SevenTailsModel.LAYER_LOCATION), SevenTailsModel::new);
        register(TailedBeastVariant.GYUKI, context.bakeLayer(EightTailsModel.LAYER_LOCATION), EightTailsModel::new);
        register(TailedBeastVariant.KURAMA, context.bakeLayer(KuramaFoxModel.LAYER_LOCATION), KuramaFoxModel::new);
    }

    private void register(TailedBeastVariant variant, ModelPart root, Function<ModelPart, Model> factory) {
        this.models.put(variant, new Rig(factory.apply(root), BijuRigParts.bind(variant, root), new BijuModelMotion(variant, root)));
    }

    @Override
    public void render(TailedBeastEntity entity, float yaw, float partial,
                       PoseStack poses, MultiBufferSource buffers, int light) {
        var variant = entity.getVariant();
        Rig rig = this.models.get(variant);
        if (rig == null) {
            return;
        }
        float scale = variant.getRenderScale();
        float body = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        float head = Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot);
        var frame = entity.rigFrame(partial, body, head);
        poses.pushPose();
        try {
            poses.translate(0, variant.getFeetOffset() * scale, 0);
            poses.mulPose(Axis.YP.rotationDegrees(180 - body));
            applySignatureStance(frame, poses);
            poses.scale(-scale, -scale, scale);
            rig.pose(entity, partial, frame);
            rig.model().renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(variant.getTexture())),
                    light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        } finally {
            rig.parts().reset();
            rig.motion().reset();
            poses.popPose();
        }
        if (entity.getBijudamaCharge() > 0) {
            Vec3 mouth = frame.mouth();
            var tint = variant.getChakraColour();
            var core = new FinalChakraRenderer.Core(entity.getBijudamaCharge(), BijudamaProfile.radius(variant, entity.getRage()),
                    FinalChakraEffects.rgb(tint.x(), tint.y(), tint.z()), entity.tickCount + partial, true);
            FinalChakraRenderer.bijuCore(poses.last().pose(), buffers, mouth, KamuiStep.facing(head), core);
        } else {
            drawSignatureCharge(entity, partial, poses, buffers, frame.mouth(), head);
        }
        super.render(entity, yaw, partial, poses, buffers, light);
    }

    private static void drawSignatureCharge(TailedBeastEntity entity, float partial, PoseStack poses,
                                           MultiBufferSource buffers, Vec3 mouth, float head) {
        Style style = switch (entity.signaturePose()) {
            case WIND_GATHER -> Style.WIND;
            case FLAME_GATHER -> Style.BLUE_FIRE;
            case LAVA_GATHER -> Style.MOLTEN;
            case ACID_GATHER -> Style.CORROSIVE;
            default -> null;
        };
        if (style != null) {
            float age = entity.signatureAge() + partial;
            BijuWeaponVfx.bijuSignatureBolt(poses.last().pose(), buffers, mouth, KamuiStep.facing(head), age,
                    style, .14f + .66f * Mth.clamp(age / 24, 0, 1));
        }
    }

    private static void applySignatureStance(BijuRigGeometry.Frame frame, PoseStack poses) {
        var variant = frame.variant();
        var stance = frame.stance();
        double pivot = stance.pivot(variant) - variant.getFeetOffset() * variant.getRenderScale();
        poses.translate(0, stance.lift() + pivot, 0);
        poses.mulPose(Axis.XP.rotationDegrees(stance.pitchDegrees()));
        poses.translate(0, -pivot, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(TailedBeastEntity entity) {
        return entity.getVariant().getTexture();
    }

    private record Rig(Model model, BijuRigParts parts, BijuModelMotion motion) {
        private void pose(TailedBeastEntity entity, float partial, BijuRigGeometry.Frame frame) {
            motion.pose(entity, partial);
            if (model instanceof KuramaFoxModel fox) {
                fox.waveTails(entity.tickCount + partial);
                float age = entity.signatureAge() + partial;
                if (entity.signaturePose() == BijuSignaturePose.FOX_GATHER) {
                    fox.strikeTails(.31f * Mth.clamp(age / 30, 0, 1));
                } else if (entity.signaturePose() == BijuSignaturePose.FOX_ROAR) {
                    fox.strikeTails(.32f + .68f * Mth.clamp(age / 23, 0, 1));
                }
            }
            parts.reset();
            var head = parts.head();
            head.yRot += frame.headYaw() * Mth.DEG_TO_RAD;
            head.xRot += frame.headPitch();
            parts.followHead();
        }
    }
}
