package com.sekwah.narutomod.abilities.jutsus;

import com.sekwah.narutomod.abilities.Ability;
import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.events.MangekyoSignatureCombat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiConsumer;

public final class MangekyoSignatureAbility extends Ability
        implements Ability.Cooldown, Ability.DeferredInstant, Ability.AlternateActivation {
    private final MangekyoSignature signature;

    public MangekyoSignatureAbility(MangekyoSignature signature) {
        this.signature = signature;
    }

    @Override
    public ActivationType activationType() { return ActivationType.INSTANT; }

    @Override
    public String requiredEye() { return "sharingan_ms"; }

    @Override
    public String requiredEyeForm() { return this.signature.form(); }

    @Override
    public long defaultCombo() { return this.signature.combo; }

    @Override
    public int getCooldown() { return this.signature.cooldown; }

    @Override
    public boolean handleCost(Player player, INinjaData data, int charge) {
        return data.isSharinganActive() && data.getChakra() >= this.signature.cost;
    }

    @Override
    public boolean handleAlternate(Player player, INinjaData data) {
        return player instanceof ServerPlayer server && this.signature == MangekyoSignature.OBITO
                && data.isSharinganActive() && this.checkFreeHands(player, data)
                && MangekyoSignatureCombat.releaseCaptured(server);
    }

    @Override
    public void beginInstant(ServerPlayer player, INinjaData data, BiConsumer<ServerPlayer, INinjaData> verified) {
        MangekyoSignatureCombat.begin(player, data, this, this.signature, verified);
    }

    @Override
    public void performServer(Player player, INinjaData data, int ticks) {}
}
