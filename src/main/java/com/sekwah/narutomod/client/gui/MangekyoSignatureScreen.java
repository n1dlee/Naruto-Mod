package com.sekwah.narutomod.client.gui;

import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.network.PacketHandler;
import com.sekwah.narutomod.network.c2s.ServerChooseMangekyoPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class MangekyoSignatureScreen extends Screen {
    private int retryAfter;

    MangekyoSignatureScreen() {
        super(Component.translatable("mangekyo.signature.choose"));
    }

    @Override
    protected void init() {
        int top = (height - 110) / 2;
        int step = 0;
        for (var form : MangekyoSignature.values()) {
            this.addRenderableWidget(Button.builder(Component.translatable("narutomod:" + form.id),
                    ignored -> choose(form)).bounds((width - 236) / 2, top + step++ * 22, 236, 20).build());
        }
    }

    private void choose(MangekyoSignature form) {
        if (retryAfter == 0) {
            retryAfter = 16;
            PacketHandler.sendToServer(new ServerChooseMangekyoPacket(form.form()));
        }
    }

    @Override
    public void tick() {
        if (retryAfter > 0) retryAfter--;
        if (minecraft.player != null && !minecraft.player.getCapability(NinjaCapabilityHandler.NINJA_DATA)
                .map(INinjaData::needsStartingMangekyo).orElse(false)) this.onClose();
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui);
        gui.drawCenteredString(this.font, title, width / 2, (height - 110) / 2 - 20, 0xFFC0C0);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(new JutsuScreen());
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
