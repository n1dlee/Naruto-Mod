package com.sekwah.narutomod.item;

import com.sekwah.narutomod.world.BijuEncounterDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class KuramaMemorySealItem extends Item {
    public KuramaMemorySealItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flags) {
        super.appendHoverText(stack, level, tooltip, flags);
        tooltip.add(Component.translatable("item.narutomod.kurama_memory_seal.source").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.narutomod.kurama_memory_seal.use").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack seal = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(seal, level.isClientSide);
        }
        player.getCooldowns().addCooldown(this, 20);
        if (!BijuEncounterDirector.beginKuramaMemory(serverPlayer)) {
            return InteractionResultHolder.fail(seal);
        }
        seal.shrink(1);
        return InteractionResultHolder.consume(seal);
    }
}
