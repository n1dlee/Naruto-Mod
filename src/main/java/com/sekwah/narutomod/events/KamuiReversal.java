package com.sekwah.narutomod.events;

import com.sekwah.narutomod.abilities.utility.MangekyoSignature;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;

final class KamuiReversal {
    private static final int WINDOW = 50;
    private static final double RADIUS = 1.15;
    private static final float SPEED = 2.4f;
    private static final Map<ServerPlayer, State> WINDOWS = new WeakHashMap<>();

    private KamuiReversal() {}

    static boolean open(ServerPlayer actor) {
        Vec3 aim = actor.getLookAngle().normalize();
        Vec3 at = actor.getEyePosition().add(aim.scale(1.7));
        if (!FinalChakraGeometry.clear(actor.serverLevel(), actor, actor.getEyePosition(), at)) return false;
        WINDOWS.put(actor, new State(at, aim, actor.level().getGameTime() + WINDOW, null));
        cue(actor, Phase.REVERSAL_OPEN, at, aim);
        MangekyoSignatureCombat.sound(actor, SoundEvents.PORTAL_TRIGGER, .38f, 1.36f);
        return true;
    }

    static void tick(ServerPlayer actor, long now) {
        var state = WINDOWS.get(actor);
        if (state == null) return;
        if (now >= state.expires || MangekyoSignatureCombat.locked(actor)
                || !actor.getCapability(NinjaCapabilityHandler.NINJA_DATA).map(INinjaData::isSharinganActive).orElse(false)) {
            clear(actor);
            return;
        }
        if (state.captured == null) findCapture(actor, state, now);
        else if (now % 10 == 0) cue(actor, Phase.REVERSAL_CAPTURE, actor.getEyePosition(), actor.getLookAngle());
    }

    private static void findCapture(ServerPlayer actor, State state, long now) {
        var level = actor.serverLevel();
        var pick = level.getEntitiesOfClass(AbstractArrow.class, new AABB(state.at, state.at).inflate(8),
                        arrow -> capturable(actor, arrow))
                .stream().filter(arrow -> crosses(actor, state, arrow))
                .min(Comparator.comparingDouble(arrow -> arrow.position().distanceToSqr(state.at))).orElse(null);
        if (pick == null) return;
        double damage = Math.min(24, Math.ceil(pick.getBaseDamage() * pick.getDeltaMovement().length()));
        WINDOWS.put(actor, new State(state.at, state.aim, now + 100, new Captured(pick.getType(), damage)));
        pick.discard();
        cue(actor, Phase.REVERSAL_CAPTURE, state.at, state.aim);
        MangekyoSignatureCombat.sound(actor, SoundEvents.ENDERMAN_TELEPORT, .7f, 1.36f);
    }

    private static boolean crosses(ServerPlayer actor, State state, AbstractArrow arrow) {
        Vec3 at = arrow.position();
        Vec3 contact = CombatRay.inboundPlane(state.at, state.aim, at, arrow.getDeltaMovement());
        return contact != null && contact.distanceToSqr(state.at) <= RADIUS * RADIUS
                && FinalChakraGeometry.clear(actor.serverLevel(), arrow, at, contact);
    }

    static boolean release(ServerPlayer actor) {
        var state = WINDOWS.get(actor);
        if (state == null || state.captured == null || actor.level().getGameTime() >= state.expires) return false;
        Vec3 aim = actor.getLookAngle().normalize();
        Vec3 eye = actor.getEyePosition();
        Vec3 point = eye.add(aim.scale(.8));
        var level = actor.serverLevel();
        if (CombatRay.clip(level, actor, eye, point).stopped()) return true;
        if (state.captured.type.create(level) instanceof AbstractArrow arrow) {
            arrow.setOwner(actor);
            arrow.setPos(point);
            arrow.setBaseDamage(Math.max(0, state.captured.damage - .02) / SPEED);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.shoot(aim.x, aim.y, aim.z, SPEED, 0);
            if (level.addFreshEntity(arrow)) {
                clear(actor);
                cue(actor, Phase.REVERSAL_RELEASE, point, aim);
                MangekyoSignatureCombat.sound(actor, SoundEvents.TRIDENT_THROW, .85f, .8f);
            }
        }
        return true;
    }

    static void clear(ServerPlayer actor) {
        WINDOWS.remove(actor);
    }

    private static boolean capturable(ServerPlayer actor, AbstractArrow arrow) {
        var type = arrow.getType();
        return arrow.isAlive() && arrow.getDeltaMovement().lengthSqr() > .09
                && (type == EntityType.ARROW || type == NarutoEntities.KUNAI.get() || type == NarutoEntities.SENBON.get()
                || type == NarutoEntities.SHURIKEN.get() || type == NarutoEntities.FUMA_SHURIKEN.get())
                && arrow.getOwner() instanceof LivingEntity attacker && attacker != actor
                && FinalChakraGeometry.enemy(actor, attacker);
    }

    private static void cue(ServerPlayer actor, Phase phase, Vec3 at, Vec3 aim) {
        MangekyoSignatureCombat.cue(actor, phase, at, aim, (float) RADIUS, MangekyoSignature.OBITO);
    }

    private record State(Vec3 at, Vec3 aim, long expires, Captured captured) {}
    private record Captured(EntityType<?> type, double damage) {}
}
