package com.sekwah.narutomod.network.c2s;

import com.sekwah.narutomod.abilities.NarutoAbilities;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.util.SurfaceWalkInput;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerWallWalkInputPacket(byte forward, byte strafe) {
    public static void encode(ServerWallWalkInputPacket packet, FriendlyByteBuf buffer) {
        buffer.writeByte(packet.forward).writeByte(packet.strafe);
    }

    public static ServerWallWalkInputPacket decode(FriendlyByteBuf buffer) {
        return new ServerWallWalkInputPacket(buffer.readByte(), buffer.readByte());
    }

    public static void handle(ServerWallWalkInputPacket packet, Supplier<NetworkEvent.Context> context) {
        var ctx = context.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null || !player.isAlive() || player.isSpectator() || player.isPassenger()) return;
            boolean walk = player.getCapability(NinjaCapabilityHandler.NINJA_DATA)
                    .map(data -> data.isNinjaModeEnabled() && data.getToggleAbilityData().getAbilitiesHashSet()
                            .contains(NarutoAbilities.WATER_WALK.getId())).orElse(false);
            if (walk) SurfaceWalkInput.accept(player, packet.forward, packet.strafe);
        });
        ctx.setPacketHandled(true);
    }
}
