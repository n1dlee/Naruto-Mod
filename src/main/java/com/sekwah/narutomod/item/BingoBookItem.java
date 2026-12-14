package com.sekwah.narutomod.item;

import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.entity.NarutoEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Bingo Book — the shinobi bounty ledger. Use it to draw a mission: hunt down N of a
 * target mob for a chakra-XP reward (kill tracking lives in PlayerEvents). Use it again
 * while a bounty is active to check progress. Higher-value marks pay better.
 */
public class BingoBookItem extends Item {

    /** target entity type, kill count, chakra XP reward */
    private record Bounty(EntityType<?> target, int count, float rewardXp) {}

    public BingoBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flags) {
        super.appendHoverText(stack, level, tooltip, flags);
        tooltip.add(Component.translatable("ninja.bounty.cloud.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        player.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(ninjaData -> {
            boolean legacy = ninjaData.getBountyTargetId().startsWith("minecraft:");
            if (ninjaData.getBountyRemaining() > 0 && !(legacy && player.isShiftKeyDown())) {
                player.displayClientMessage(Component.literal("Bounty in progress: ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(ninjaData.getBountyRemaining() + "x " + prettyName(ninjaData.getBountyTargetId()))
                                .withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal(" remaining").withStyle(ChatFormatting.GOLD)), false);
                return;
            }

            Bounty bounty = player.isShiftKeyDown()
                    ? new Bounty(NarutoEntities.UCHIHA_ROGUE.get(), 8, 3200)
                    : new Bounty(NarutoEntities.ROGUE_NINJA.get(), 7, 1100);
            String targetId = EntityType.getKey(bounty.target()).toString();
            ninjaData.setBounty(targetId, bounty.count(), bounty.rewardXp());
            player.displayClientMessage(Component.literal("New bounty: eliminate ")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(bounty.count() + "x " + prettyName(targetId)).withStyle(ChatFormatting.RED))
                    .append(Component.literal(" - reward " + (int) bounty.rewardXp() + " chakra XP").withStyle(ChatFormatting.GREEN)), false);
        });
        return InteractionResultHolder.consume(stack);
    }

    public static String prettyName(String entityTypeId) {
        int colon = entityTypeId.indexOf(':');
        String name = colon >= 0 ? entityTypeId.substring(colon + 1) : entityTypeId;
        return name.replace('_', ' ');
    }
}
