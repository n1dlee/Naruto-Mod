package com.sekwah.narutomod.network.c2s;

import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerChooseMangekyoPacket(String form) {
    public static void encode(ServerChooseMangekyoPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.form, 12);
    }

    public static ServerChooseMangekyoPacket decode(FriendlyByteBuf buffer) {
        return new ServerChooseMangekyoPacket(buffer.readUtf(12));
    }

    public static void handle(ServerChooseMangekyoPacket packet, Supplier<NetworkEvent.Context> context) {
        var ctx = context.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null || player.isSpectator() || !MangekyoSignature.known(packet.form)) return;
            player.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> {
                if (data.chooseStartingMangekyo(packet.form)) {
                    player.displayClientMessage(Component.translatable("mangekyo.signature.awakened"), true);
                }
            });
        });
        ctx.setPacketHandled(true);
    }
}
