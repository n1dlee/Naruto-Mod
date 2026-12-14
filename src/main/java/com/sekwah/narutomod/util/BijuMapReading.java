package com.sekwah.narutomod.util;

import net.minecraft.core.BlockPos;

public record BijuMapReading(String direction, String distance) {
    private static final String[] DIRECTIONS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    public static BijuMapReading from(BlockPos player, BlockPos beast) {
        double dx = (double) beast.getX() - player.getX();
        double dz = (double) beast.getZ() - player.getZ();
        double distance = Math.hypot(dx, dz);
        if (distance < 16) {
            return new BijuMapReading("here", "near");
        }
        int bearing = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), DIRECTIONS.length);
        return new BijuMapReading(DIRECTIONS[bearing], distance < 96 ? "near" : distance < 320 ? "medium" : "far");
    }
}
