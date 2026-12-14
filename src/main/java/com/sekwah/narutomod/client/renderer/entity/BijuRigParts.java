package com.sekwah.narutomod.client.renderer.entity;

import com.sekwah.narutomod.entity.TailedBeastVariant;
import net.minecraft.client.model.geom.ModelPart;

public record BijuRigParts(ModelPart head, ModelPart eyes) {
    public static BijuRigParts bind(TailedBeastVariant variant, ModelPart root) {
        boolean alternate = variant == TailedBeastVariant.MATATABI || variant == TailedBeastVariant.KOKUO;
        ModelPart head = variant == TailedBeastVariant.KURAMA ? root.getChild("body").getChild("biped_head")
                : root.getChild(alternate ? "field_78148_b" : "field_78115_e")
                .getChild(alternate ? "field_78150_a" : "field_78116_c");
        ModelPart eyes = switch (variant) {
            case MATATABI -> root.getChild("highlight").getChild("eyes");
            case KOKUO -> root.getChild("eyesHighlight").getChild("headsync");
            case ISOBU -> root.getChild("field_178720_f").getChild("eye");
            case KURAMA -> root.getChild("biped_hat").getChild("eyes");
            case SHUKAKU, SON_GOKU, CHOMEI, GYUKI -> root.getChild("field_178720_f").getChild("eyes");
            case SAIKEN -> null;
        };
        if (variant == TailedBeastVariant.MATATABI) root.getChild("bodyFlamed").visible = false;
        return new BijuRigParts(head, eyes);
    }

    public void followHead() {
        if (this.eyes != null) this.eyes.copyFrom(this.head);
    }

    public void reset() {
        this.head.resetPose();
        if (this.eyes != null) this.eyes.resetPose();
    }
}
