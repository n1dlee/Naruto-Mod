package com.sekwah.narutomod.abilities.jutsus;

import com.sekwah.narutomod.abilities.Ability;
import com.sekwah.narutomod.abilities.NarutoAbilities;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.config.NarutoConfig;
import com.sekwah.narutomod.util.RasenganCharge;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

public final class RasenganJutsuAbility extends Ability implements Ability.Channeled, Ability.AlternateActivation {
    @Override
    public ActivationType activationType() { return ActivationType.CHANNELED; }

    @Override
    public long defaultCombo() { return 212; }

    @Override
    public boolean hideChannelMessages() { return true; }

    @Override
    public boolean handleCost(Player player, INinjaData data, int elapsed) {
        var state = data.rasenganCharge();
        if (elapsed <= 0) {
            if (!start(player, data, state)) return false;
        } else if (state.phase() == RasenganCharge.Phase.CHARGING && data.getChakra() >= RasenganCharge.GROWTH_COST) {
            data.useChakra(RasenganCharge.GROWTH_COST, 5);
            state.grow(player.level().getGameTime());
            if (state.phase() == RasenganCharge.Phase.HELD) {
                player.playSound(SoundEvents.END_PORTAL_FRAME_FILL, .65f, .79f);
            }
        } else {
            return state.phase() == RasenganCharge.Phase.HELD;
        }
        data.syncRasengan();
        return true;
    }

    private boolean start(Player player, INinjaData data, RasenganCharge state) {
        if (data.getChakra() < RasenganCharge.START_COST) {
            player.displayClientMessage(Component.translatable("jutsu.fail.notenoughchakra",
                    Component.translatable(this.getTranslationKey(data))), true);
            return false;
        }
        if (!state.begin(NarutoConfig.rasenganFullChargeTicks, NarutoConfig.rasenganMaxDiameter)) return false;
        data.useChakra(RasenganCharge.START_COST, 10);
        return true;
    }

    @Override
    public void performServer(Player player, INinjaData data, int ticksActive) {
        data.rasenganCharge().release(player.level().getGameTime());
        data.syncRasengan();
    }

    @Override
    public boolean channelCommittedAt(INinjaData data, int ticksChanneled) { return data.isRasenganReady(); }

    @Override
    public boolean handleAlternate(Player player, INinjaData data) {
        return data.getCurrentlyChanneledAbility() == null && data.consumeHeldRasengan();
    }

    public static void cancel(Player player, INinjaData data) {
        if (NarutoAbilities.RASENGAN.getId().equals(data.getCurrentlyChanneledAbility())) {
            data.setCurrentlyChanneledAbility(player, null);
        }
        data.rasenganCharge().clear();
        data.syncRasengan();
    }

    @Override
    public SoundEvent castingSound() { return SoundEvents.END_PORTAL_FRAME_FILL; }
}
