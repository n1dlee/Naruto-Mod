package com.sekwah.narutomod.events;

import com.sekwah.narutomod.entity.BijuHeadEntity;
import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.abilities.jutsus.RasenganJutsuAbility;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.network.PacketHandler;
import com.sekwah.narutomod.network.s2c.RasenganImpactPacket;
import com.sekwah.narutomod.sounds.NarutoSounds;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.RasenganCharge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RasenganImpactEvents {
    private static final double EFFECT_RANGE = 48.0;

    private RasenganImpactEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker)) return;
        var struck = event.getTarget();
        LivingEntity target = struck instanceof BijuHeadEntity head ? head.getParent()
                : struck instanceof LivingEntity living ? living : null;
        if (target == null) return;
        attacker.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> {
            if (data.isNinjaModeEnabled() && data.isRasenganHeld()) {
                event.setCanceled(true);
                if (data.isRasenganReady()) {
                    strikeEntity(attacker, target, struck.getBoundingBox(), data);
                }
            }
        });
    }

    private static void strikeEntity(ServerPlayer attacker, LivingEntity target, AABB bounds, INinjaData data) {
        Vec3 eye = attacker.getEyePosition();
        Vec3 aim = attacker.getLookAngle();
        double reach = attacker.getEntityReach();
        Vec3 contact = contactOnTarget(bounds, eye, aim, reach);
        if (!FinalChakraGeometry.enemy(attacker, target) || contact.distanceToSqr(eye) > reach * reach
                || !FinalChakraGeometry.clear(attacker.serverLevel(), attacker, eye, contact)) {
            return;
        }
        float strength = data.getRasenganStrength();
        if (!data.consumeHeldRasengan()) return;
        attacker.resetAttackStrengthTicker();
        var source = NarutoDamageTypes.getDamageSource(attacker.level(), NarutoDamageTypes.RASENGAN, attacker, attacker);
        if (target.hurt(source, RasenganCharge.damage(strength))) {
            launchTarget(attacker, target, strength);
            Vec3 direction = contact.subtract(eye).normalize();
            broadcast(attacker.serverLevel(), contact, direction.lengthSqr() == 0 ? aim : direction, strength, -1);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.getEntity());
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        clear(event.getEntity());
    }

    private static void clear(Player player) {
        if (player instanceof ServerPlayer) {
            player.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> RasenganJutsuAbility.cancel(player, data));
        }
    }

    static Vec3 contactOnTarget(AABB box, Vec3 eye, Vec3 aim, double reach) {
        Vec3 center = box.getCenter();
        return box.clip(eye, eye.add(aim.scale(reach)))
                .or(() -> box.clip(eye, center))
                .orElse(center);
    }

    private static void launchTarget(Player attacker, LivingEntity target, float strength) {
        Vec3 offset = target.position().subtract(attacker.position());
        double horizontal = offset.horizontalDistance();
        if (horizontal <= 0.001) {
            return;
        }
        target.knockback(1.4 + strength * 2.0, -offset.x / horizontal, -offset.z / horizontal);
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(motion.x, Math.min(motion.y + .36 + strength * .32, 1.0), motion.z);
        target.hurtMarked = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || event.getUseBlock() == Event.Result.DENY || event.getUseItem() == Event.Result.DENY) {
            return;
        }
        BlockPos pos = event.getPos();
        player.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> strikeBlock(player, pos, data));
    }

    private static void strikeBlock(ServerPlayer player, BlockPos pos, INinjaData data) {
        if (!data.isNinjaModeEnabled() || !data.isRasenganReady()) return;
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) return;
        if (!(player.pick(player.getBlockReach(), 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) {
            return;
        }
        float strength = data.getRasenganStrength();
        if (data.consumeHeldRasengan()) {
            int blockStateId = Block.getId(level.getBlockState(pos));
            broadcast(level, hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()), strength, blockStateId);
        }
    }

    private static void broadcast(ServerLevel level, Vec3 contact, Vec3 direction, float strength, int blockStateId) {
        var packet = new RasenganImpactPacket(level.dimension().location(), contact, direction, strength,
                blockStateId, level.random.nextInt());
        PacketHandler.sendNear(packet, level, contact, EFFECT_RANGE);
        var sound = packet.hitsBlock() ? NarutoSounds.RASENGAN_HIT_BLOCK : NarutoSounds.RASENGAN_HIT_ENTITY;
        level.playSound(null, contact.x, contact.y, contact.z, sound.get(),
                packet.hitsBlock() ? SoundSource.BLOCKS : SoundSource.PLAYERS, 1.15F, 1.08F - strength * 0.14F);
    }
}
