package com.sekwah.narutomod.client.renderer.entity;

import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.util.BijuSignaturePose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

final class BijuModelMotion {
    private final TailedBeastVariant beast;
    private final List<ModelPart> parts = new ArrayList<>();
    private final List<ModelPart> paws = new ArrayList<>();

    BijuModelMotion(TailedBeastVariant beast, ModelPart root) {
        this.beast = beast;
        switch (beast) {
            case SHUKAKU, ISOBU -> {
                var body = root.getChild("field_78115_e");
                add(body, "field_178723_h");
                add(body, "field_178724_i");
            }
            case MATATABI -> {
                var body = root.getChild("field_78148_b");
                add(body, "tail00");
                add(body, "tail10");
                addPaws(body);
            }
            case KOKUO -> addPaws(root.getChild("field_78148_b"));
            case CHOMEI -> {
                var body = root.getChild("field_78115_e");
                add(body, "leftShoulder");
                add(body, "rightShoulder");
            }
            case GYUKI -> {
                for (int i = 0; i < 8; i++) {
                    String name = "tail" + i;
                    if (root.hasChild(name)) {
                        add(root.getChild(name), name + "0");
                    }
                }
            }
            default -> {}
        }
    }

    private void add(ModelPart parent, String child) {
        if (parent.hasChild(child)) {
            parts.add(parent.getChild(child));
        }
    }

    private void addPaws(ModelPart body) {
        for (String name : List.of("field_78149_c", "field_78146_d", "field_78144_f", "field_78147_e")) {
            this.paws.add(body.getChild(name));
        }
    }

    void pose(TailedBeastEntity entity, float partial) {
        var phase = entity.signaturePose();
        float age = entity.signatureAge() + partial;
        float frame = entity.tickCount + partial;
        reset();
        float stride = entity.walkAnimation.position(partial);
        float pace = Mth.clamp(entity.walkAnimation.speed(partial), 0, 1);
        for (int index = 0; index < this.paws.size(); index++) {
            var paw = this.paws.get(index);
            float step = Mth.sin(stride * .9f + index % 2 * Mth.PI) * pace;
            paw.xRot += step * .34f;
            paw.y -= Math.max(0, step) * 1.15f;
        }
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            int sign = (i & 1) == 0 ? 1 : -1;
            switch (beast) {
                case SHUKAKU -> {
                    if (phase == BijuSignaturePose.WIND_GATHER) {
                        float gather = Mth.clamp(age / 24, 0, 1);
                        part.xRot -= .5f * gather;
                        part.yRot += sign * (.14f + .35f * gather);
                    }
                }
                case ISOBU -> {
                    float tuck = switch (phase) {
                        case SHELL_TUCK -> Mth.clamp(age / 24, 0, 1);
                        case SHELL_ROLL -> 1;
                        case SHELL_SETTLE -> 1 - Mth.clamp(age / 9, 0, 1);
                        default -> 0;
                    };
                    part.xRot += .49f * tuck;
                    part.yRot += sign * .37f * tuck;
                    part.y -= tuck * 2.4f;
                }
                case MATATABI -> part.zRot += .22f * Mth.sin(frame * .14f - i * 1.18f);
                case CHOMEI -> part.zRot += sign * (phase == BijuSignaturePose.WING_DIVE ? .56f : .26f)
                        * Mth.sin(frame * (phase == BijuSignaturePose.WING_DIVE ? .91f : .48f));
                case GYUKI -> poseTentacle(part, phase, age, frame, i);
                default -> {}
            }
        }
    }

    private static void poseTentacle(ModelPart part, BijuSignaturePose phase, float age, float frame, int i) {
        float impulse = switch (phase) {
            case TENTACLE_GATHER -> -.58f * Mth.clamp((age - i * 1.3f) / 22, 0, 1);
            case TENTACLE_WAVE -> .85f * Mth.sin(Mth.clamp((age - i * 1.1f) / 16, 0, 1) * Mth.PI);
            default -> 0;
        };
        part.xRot += impulse + .13f * Mth.sin(frame * .09f - i * .6f);
    }

    void reset() {
        parts.forEach(ModelPart::resetPose);
        paws.forEach(ModelPart::resetPose);
    }
}
