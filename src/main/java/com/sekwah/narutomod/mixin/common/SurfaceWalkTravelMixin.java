package com.sekwah.narutomod.mixin.common;

import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
public abstract class SurfaceWalkTravelMixin {
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 narutomod$keepSingleInput(Vec3 input) {
        var player = (Player) (Object) this;
        return player.getCapability(NinjaCapabilityHandler.NINJA_DATA).map(INinjaData::isWallWalkAttached).orElse(false)
                ? Vec3.ZERO : input;
    }
}
