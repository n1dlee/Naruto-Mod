package com.sekwah.narutomod.abilities.jutsus;

import com.sekwah.narutomod.abilities.Ability;
import com.sekwah.narutomod.capabilities.INinjaData;
import net.minecraft.world.entity.player.Player;

public final class IceMirrorsAbility extends Ability {
    @Override
    public ActivationType activationType() { return ActivationType.INSTANT; }

    @Override
    public boolean playerUsable() { return false; }

    @Override
    public boolean handleCost(Player player, INinjaData data, int charge) { return false; }

    @Override
    public void performServer(Player player, INinjaData data, int ticksActive) {
    }
}
