package com.sekwah.narutomod.item.weapons;

import com.sekwah.narutomod.entity.projectile.NinjaCapsuleEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class SmokeBombItem extends Item {
    private final boolean poison;

    public SmokeBombItem(Properties properties) {
        this(properties, false);
    }

    public SmokeBombItem(Properties properties, boolean poison) {
        super(properties);
        this.poison = poison;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this) || player.isSpectator()) {
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        var capsule = new NinjaCapsuleEntity(level, player);
        capsule.setItem(stack.copyWithCount(1));
        capsule.shootFromRotation(player, player.getXRot(), player.getYRot(), -3, poison ? 1.02f : 1.15f, .36f);
        if (!level.addFreshEntity(capsule)) {
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, .7f, .79f);
        player.getCooldowns().addCooldown(this, poison ? 64 : 40);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.consume(stack);
    }
}
