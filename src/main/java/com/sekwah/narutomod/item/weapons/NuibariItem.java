package com.sekwah.narutomod.item.weapons;

import com.sekwah.narutomod.item.NinjaTier;
import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.NuibariPath;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Nuibari — the "longsword" of the Seven Swordsmen, shaped like a giant sewing needle.
 * Canon: it pierces everything in its path and stitches the victims together with its
 * thread. RMB skewers every enemy along a straight line, then binds them: each one is
 * dragged toward the next in the chain and rooted in place.
 */
public class NuibariItem extends SwordItem {

    private static final float PIERCE_DAMAGE = 7.0f;
    private static final int STITCH_TICKS = 68;
    private static final int COOLDOWN_TICKS = 140;
    private static final int MAX_VICTIMS = 6;

    public NuibariItem(Properties properties) {
        super(NinjaTier.KATANA, 4, -2.0f, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 fullReach = eye.add(look.scale(NuibariPath.RANGE));
        if (!FinalChakraGeometry.loaded(server, eye, fullReach)) {
            return InteractionResultHolder.fail(stack);
        }
        Vec3 end = server.clip(new ClipContext(eye, fullReach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        if (eye.distanceToSqr(end) < .36) {
            return InteractionResultHolder.fail(stack);
        }
        var stitched = stitch(server, player, eye, end);
        tighten(server, player, stitched);
        FinalChakraEffects.emit(player, Phase.NUIBARI_THREAD,
                new Shape(eye.add(look.scale(.25)), look, (float) eye.distanceTo(end) - .25f, 0xC5EDF1));
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0f, 1.6f);
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        player.swing(hand, true);
        return InteractionResultHolder.consume(stack);
    }

    private static List<LivingEntity> stitch(ServerLevel level, Player player, Vec3 eye, Vec3 end) {
        var contacts = new ArrayList<Contact>();
        var scope = new AABB(eye, end).inflate(NuibariPath.WIDTH);
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, scope, target ->
                FinalChakraGeometry.enemy(player, target))) {
            NuibariPath.contact(eye, end, candidate.getBoundingBox()).ifPresent(point -> {
                Vec3 skin = FinalChakraGeometry.nearest(candidate.getBoundingBox(), point);
                if (FinalChakraGeometry.clear(level, player, point, skin)) {
                    contacts.add(new Contact(candidate, eye.distanceToSqr(point)));
                }
            });
        }
        contacts.sort(Comparator.comparingDouble(Contact::distance));
        var stitched = new ArrayList<LivingEntity>();
        for (int i = 0; i < Math.min(MAX_VICTIMS, contacts.size()); i++) {
            LivingEntity victim = contacts.get(i).victim();
            if (victim.hurt(player.damageSources().playerAttack(player), PIERCE_DAMAGE)) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STITCH_TICKS, 2), player);
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STITCH_TICKS), player);
                stitched.add(victim);
            }
        }
        return stitched;
    }

    private static void tighten(ServerLevel level, Player player, List<LivingEntity> stitched) {
        for (int i = 0; i < stitched.size() - 1; i++) {
            var victim = stitched.get(i);
            Vec3 from = victim.getBoundingBox().getCenter();
            Vec3 to = stitched.get(i + 1).getBoundingBox().getCenter();
            if (FinalChakraGeometry.clear(level, player, from, to)) {
                victim.setDeltaMovement(victim.getDeltaMovement().add(to.subtract(from).normalize().scale(.34)));
                victim.hurtMarked = true;
            }
        }
    }

    private record Contact(LivingEntity victim, double distance) {}

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("weapon.nuibari.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
