package com.sekwah.narutomod.util;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

public final class SurfaceWalkInput {
    private static final int TIMEOUT = 9;
    private static final Map<ServerPlayer, Timed> INPUT = new WeakHashMap<>();

    private SurfaceWalkInput() {}

    public static void accept(ServerPlayer player, byte forward, byte strafe) {
        if (!valid(forward) || !valid(strafe)) return;
        INPUT.put(player, new Timed(new Axes(forward, strafe), player.level().getGameTime() + TIMEOUT));
    }

    public static Axes from(Player player) {
        if (player instanceof ServerPlayer server) {
            var last = INPUT.get(server);
            return last != null && last.until >= server.level().getGameTime() ? last.axes : Axes.NONE;
        }
        return new Axes(axis(player.zza), axis(player.xxa));
    }

    public static byte axis(float value) {
        return value > .01f ? (byte) 1 : value < -.01f ? (byte) -1 : 0;
    }

    public static boolean valid(byte value) { return value >= -1 && value <= 1; }

    private record Timed(Axes axes, long until) {}

    public record Axes(byte forward, byte strafe) {
        private static final Axes NONE = new Axes((byte) 0, (byte) 0);
    }
}
