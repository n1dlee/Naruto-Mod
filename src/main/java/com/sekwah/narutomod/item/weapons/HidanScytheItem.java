package com.sekwah.narutomod.item.weapons;

import com.sekwah.narutomod.entity.projectile.HidanScytheProjectile;
import com.sekwah.narutomod.item.NinjaTier;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.UUID;

public final class HidanScytheItem extends SwordItem {
    private static final String FLIGHT = "HidanScytheFlight";
    private static final String EXPIRES = "HidanScytheFlightExpires";
    private static final int WINDUP = 9;

    public HidanScytheItem(Properties properties) {
        super(NinjaTier.KATANA, 5, -2.85f, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (inFlight(stack, level.getGameTime()) || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level world, LivingEntity entity, int ticksRemaining) {
        if (!(world instanceof ServerLevel level) || !(entity instanceof Player player)
                || getUseDuration(stack) - ticksRemaining < WINDUP || inFlight(stack, level.getGameTime())
                || player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        var aim = player.getLookAngle();
        var start = player.getEyePosition().subtract(0, .19, 0).add(aim.scale(.72));
        if (!FinalChakraGeometry.clear(level, player, player.getEyePosition(), start)) {
            return;
        }
        var projectile = new HidanScytheProjectile(player, player.getUsedItemHand(), start, aim);
        if (!level.addFreshEntity(projectile)) {
            return;
        }
        player.getCooldowns().addCooldown(this, 60);
        player.playSound(SoundEvents.CHAIN_PLACE, 1, .81f);
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(2, player, actor -> actor.broadcastBreakEvent(player.getUsedItemHand()));
        }
        if (!stack.isEmpty()) {
            markThrown(stack, projectile);
        }
    }

    public static void markThrown(ItemStack stack, HidanScytheProjectile projectile) {
        var tag = stack.getOrCreateTag();
        tag.putUUID(FLIGHT, projectile.getUUID());
        tag.putLong(EXPIRES, projectile.level().getGameTime() + HidanScytheProjectile.MAX_TICKS);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide && stack.hasTag() && !inFlight(stack, level.getGameTime())) {
            clear(stack, null);
        }
    }

    public static boolean inFlight(ItemStack stack, long now) {
        var tag = stack.getTag();
        return tag != null && tag.hasUUID(FLIGHT) && tag.getLong(EXPIRES) > now;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        return inFlight(stack, player.level().getGameTime());
    }

    public static void clear(ItemStack stack, UUID projectile) {
        var tag = stack.getTag();
        if (tag != null && tag.hasUUID(FLIGHT) && (projectile == null || projectile.equals(tag.getUUID(FLIGHT)))) {
            tag.remove(FLIGHT);
            tag.remove(EXPIRES);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }
}
