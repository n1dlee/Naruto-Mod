package com.sekwah.narutomod.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class MedicalScrollItem extends Item {
    public MedicalScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack scroll = player.getItemInHand(hand);
        if (player.getHealth() >= player.getMaxHealth() || player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(scroll);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(scroll);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level instanceof ServerLevel server && user instanceof Player player
                && player.isAlive() && player.getHealth() < player.getMaxHealth()) {
            float before = player.getHealth();
            player.heal(6);
            if (player.getHealth() <= before) {
                return stack;
            }
            player.getCooldowns().addCooldown(this, 180);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + .9, player.getZ(),
                    12, .43, .55, .43, 0);
            player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, .68f, 1.17f);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack item) {
        return 28;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack item) {
        return UseAnim.BRUSH;
    }
}
