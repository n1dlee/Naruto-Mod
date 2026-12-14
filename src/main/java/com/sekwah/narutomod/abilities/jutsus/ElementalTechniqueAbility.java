package com.sekwah.narutomod.abilities.jutsus;

import com.sekwah.narutomod.abilities.Ability;
import com.sekwah.narutomod.abilities.utility.ElementalTechnique;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.events.ElementalTechniqueCombat;
import com.sekwah.narutomod.events.WindTechniques;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiConsumer;

public final class ElementalTechniqueAbility extends Ability
        implements Ability.Cooldown, Ability.DeferredInstant, Ability.AlternateActivation {
    private final ElementalTechnique technique;

    public ElementalTechniqueAbility(ElementalTechnique technique) {
        this.technique = technique;
    }

    @Override
    public ActivationType activationType() { return ActivationType.INSTANT; }

    @Override
    public long defaultCombo() { return this.technique.combo; }

    @Override
    public String element() { return this.technique.element; }

    @Override
    public int elementLevelRequired() { return this.technique.level; }

    @Override
    public int getCooldown() { return this.technique.cooldown; }

    @Override
    public HandsBusy builtOn() {
        return this.technique == ElementalTechnique.CHIDORI_SHARP_SPEAR ? HandsBusy.CHIDORI : null;
    }

    @Override
    public boolean sharinganCopyable() {
        return this.technique != ElementalTechnique.BLACK_PANTHER;
    }

    @Override
    public boolean handleCost(Player player, INinjaData data, int charge) {
        if (data.getChakra() >= this.technique.cost) return true;
        player.displayClientMessage(Component.translatable("jutsu.fail.notenoughchakra",
                Component.translatable(this.getTranslationKey(data)).withStyle(ChatFormatting.YELLOW)), true);
        return false;
    }

    @Override
    public void beginInstant(ServerPlayer actor, INinjaData data, BiConsumer<ServerPlayer, INinjaData> verified) {
        ElementalTechniqueCombat.begin(actor, data, this, this.technique, verified);
    }

    @Override
    public boolean handleAlternate(Player player, INinjaData data) {
        return this.technique == ElementalTechnique.VACUUM_BLADE && player instanceof ServerPlayer actor
                && WindTechniques.cut(actor);
    }

    @Override
    public void performServer(Player player, INinjaData data, int ticks) {}
}
