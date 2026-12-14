package com.sekwah.narutomod.item.weapons;

import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.entity.jutsuprojectile.GustFrontEntity;
import com.sekwah.narutomod.item.NinjaTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

public final class HeroWeaponItem extends SwordItem {
    private static final String FOLLOW_THROUGH = "NarutoFollowThroughUntil";

    public enum Form {
        ANBU(7, 34, 4.1, .35, 6, 1, 0, 0xD5E1EF),
        WAR_SCYTHE(13, 74, 5.9, .42, 9, 4, 0, 0xCAB1E2),
        BLACK_RECEIVER(10, 95, 7.5, .29, 4, 1, 12, 0xE09DBD),
        YAGURA(11, 71, 6.8, .67, 7, 4, 12, 0x62D5FF),
        ENMA(16, 78, 8.4, .5, 10, 2, 0, 0xF1CA81),
        CHOKUTO(9, 56, 5.1, .35, 8, 1, 10, 0xA3C7FF),
        SOUND_GAUNTLET(11, 69, 5.5, .67, 5, 3, 8, 0xBBA1F5),
        RETRACTABLE_SPEAR(12, 47, 7.4, .23, 7, 2, 0, 0xC0DCE5),
        CLAW(6, 29, 3, .67, 5, 2, 0, 0xB9D4E8),
        KUNAI_KNIFE(5, 25, 2.9, .24, 5, 1, 0, 0xE2E8F1),
        CLEAVER(13, 53, 4.2, .67, 8, 3, 0, 0xE6D4B6),
        TEMARI(12, 85, 0, 0, 0, 0, 10, 0);

        final int windup;
        final int cooldown;
        final double reach;
        final double aperture;
        final float damage;
        final int maxVictims;
        final float chakra;
        final int tint;

        Form(int windup, int cooldown, double reach, double aperture, float damage, int maxVictims, float chakra, int tint) {
            this.windup = windup;
            this.cooldown = cooldown;
            this.reach = reach;
            this.aperture = aperture;
            this.damage = damage;
            this.maxVictims = maxVictims;
            this.chakra = chakra;
            this.tint = tint;
        }

        public int windup() {
            return windup;
        }

        boolean wide() {
            return switch (this) {
                case WAR_SCYTHE, YAGURA, SOUND_GAUNTLET, CLAW, CLEAVER -> true;
                default -> false;
            };
        }
    }

    private final Form form;

    public HeroWeaponItem(Properties properties, Form form, int damage, float speed) {
        super(NinjaTier.KATANA, damage, speed, properties);
        this.form = form;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)
                || getUseDuration(stack) - remaining < this.form.windup || player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        InteractionHand hand = player.getUsedItemHand();
        if (!perform(server, player, hand)) {
            return;
        }
        int followThrough = switch (this.form) {
            case TEMARI -> 8;
            case RETRACTABLE_SPEAR -> 5;
            default -> 0;
        };
        if (followThrough > 0) {
            showOpenState(stack, level, followThrough);
        }
        player.getCooldowns().addCooldown(this, this.form.cooldown);
        player.swing(hand, true);
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, weaponUser -> weaponUser.broadcastBreakEvent(hand));
        }
    }

    public static boolean inFollowThrough(ItemStack stack, Level level) {
        var tag = stack.getTag();
        if (level == null || tag == null || !tag.contains(FOLLOW_THROUGH)) {
            return false;
        }
        long remaining = tag.getLong(FOLLOW_THROUGH) - level.getGameTime();
        return remaining > 0 && remaining <= 30;
    }

    public static void showOpenState(ItemStack stack, Level level, int ticks) {
        stack.getOrCreateTag().putLong(FOLLOW_THROUGH, level.getGameTime() + Math.min(ticks, 30));
    }

    private boolean perform(ServerLevel level, Player player, InteractionHand hand) {
        if (this.form.chakra == 0 || player.getAbilities().instabuild) {
            return launch(level, player, hand);
        }
        var data = player.getCapability(NinjaCapabilityHandler.NINJA_DATA).resolve()
                .filter(pool -> pool.isNinjaModeEnabled() && pool.getChakra() >= this.form.chakra);
        if (data.isEmpty()) {
            player.displayClientMessage(Component.translatable("item.narutomod.hero_weapon.no_chakra"), true);
            return false;
        }
        if (!launch(level, player, hand)) {
            return false;
        }
        data.get().useChakra(this.form.chakra, 15);
        return true;
    }

    private boolean launch(ServerLevel level, Player player, InteractionHand hand) {
        if (this.form == Form.TEMARI) {
            return GustFrontEntity.temari(player, player.getLookAngle(), hand);
        }
        var strike = HeroWeaponStrike.prepare(level, player, this.form);
        if (strike.isEmpty()) {
            return false;
        }
        HeroWeaponStrike.perform(level, player, this.form, strike.get());
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".technique").withStyle(ChatFormatting.GRAY));
    }
}
