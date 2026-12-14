package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.entity.BijuHeadEntity;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class WindTechniques {
    private static final double PRESSURE_RADIUS = 5;
    private static final int TINT = 0xD4EFE3;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Map<ServerPlayer, Volley> VOLLEYS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Blade> BLADES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Pulse> CHARGES = new WeakHashMap<>();

    private WindTechniques() {}

    static void volley(ServerPlayer actor) {
        Vec3 at = actor.getEyePosition();
        Vec3 aim = actor.getLookAngle();
        List<Pulse> pulses = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            pulses.add(new Pulse(at, CombatRay.fan(aim, actor.getYRot(), i * .09), 22));
        }
        VOLLEYS.put(actor, new Volley(pulses, new HashMap<>()));
        MangekyoSignatureCombat.sound(actor, SoundEvents.ARROW_SHOOT, .9f, 1.6f);
    }

    static boolean coat(ServerPlayer actor) {
        var stack = actor.getMainHandItem();
        if (!(stack.is(NarutoItems.KUNAI_KNIFE.get()) || stack.is(NarutoItems.KUNAI.get())
                || stack.is(NarutoItems.ANBU_SWORD.get()) || stack.is(NarutoItems.KUSANAGI.get()))) return false;
        BLADES.put(actor, new Blade(stack, actor.getInventory().selected, actor.level().getGameTime() + 50));
        showCoating(actor);
        return true;
    }

    public static boolean cut(ServerPlayer actor) {
        var blade = BLADES.get(actor);
        if (blade == null) return false;
        BLADES.remove(actor);
        if (!validBlade(actor, blade)) return false;
        Vec3 at = actor.getEyePosition();
        Vec3 end = CombatRay.clip(actor.serverLevel(), actor, at, at.add(actor.getLookAngle().scale(5))).end();
        var hit = CombatRay.first(actor.serverLevel(), actor, at, end, .43);
        ElementalTechniqueCombat.line(actor, Phase.VACUUM_CUT, at, hit == null ? end : hit.point(), TINT);
        if (hit != null) damage(actor, hit.entity(), 12, at);
        MangekyoSignatureCombat.sound(actor, SoundEvents.PLAYER_ATTACK_SWEEP, .8f, 1.61f);
        return true;
    }

    static void pressure(ServerPlayer actor) {
        CHARGES.put(actor, new Pulse(actor.getEyePosition(), actor.getLookAngle(), 16));
        MangekyoSignatureCombat.sound(actor, SoundEvents.PHANTOM_FLAP, .9f, .57f);
    }

    @SubscribeEvent
    public static void melee(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor
                && (event.getTarget() instanceof LivingEntity || event.getTarget() instanceof BijuHeadEntity)
                && BLADES.containsKey(actor) && cut(actor)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        if (!actor.isAlive() || actor.isSpectator()) {
            clear(actor);
            return;
        }
        if (VOLLEYS.containsKey(actor)) tickVolley(actor);
        if (CHARGES.containsKey(actor)) tickPressure(actor);
        var blade = BLADES.get(actor);
        if (blade != null) {
            if (!validBlade(actor, blade)) BLADES.remove(actor);
            else if (actor.tickCount % 4 == 0) showCoating(actor);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor) clear(actor);
    }

    private static boolean validBlade(ServerPlayer actor, Blade blade) {
        return actor.getMainHandItem() == blade.stack && actor.getInventory().selected == blade.slot
                && actor.level().getGameTime() < blade.expires && !MangekyoSignatureCombat.locked(actor)
                && !MangekyoSignatureCombat.silenced(actor) && !WaterTechniques.holding(actor);
    }

    private static void showCoating(ServerPlayer actor) {
        Vec3 at = actor.getEyePosition().add(0, -.41, 0);
        ElementalTechniqueCombat.cue(actor, Phase.VACUUM_BLADE, at, actor.getLookAngle(), 1.62f, TINT);
    }

    private static void tickVolley(ServerPlayer actor) {
        var volley = VOLLEYS.get(actor);
        var next = new ArrayList<Pulse>();
        for (var shot : volley.pulses) {
            double travel = Math.min(shot.remaining, 2.6);
            var segment = CombatRay.clip(actor.serverLevel(), actor, shot.at, shot.at.add(shot.aim.scale(travel)));
            var contact = CombatRay.first(actor.serverLevel(), actor, shot.at, segment.end(), .25);
            Vec3 tip = contact == null ? segment.end() : contact.point();
            ElementalTechniqueCombat.line(actor, Phase.VACUUM_PULSE, shot.at, tip, TINT);
            if (contact != null) {
                if (volley.touched.getOrDefault(contact.entity().getUUID(), 0) < 2) {
                    volley.touched.merge(contact.entity().getUUID(), 1, Integer::sum);
                    damage(actor, contact.entity(), 6, shot.at);
                }
            } else if (!segment.stopped() && shot.remaining > travel) {
                next.add(new Pulse(tip, shot.aim, shot.remaining - travel));
            }
        }
        if (next.isEmpty()) VOLLEYS.remove(actor);
        else VOLLEYS.put(actor, new Volley(next, volley.touched));
    }

    private static void tickPressure(ServerPlayer actor) {
        var charge = CHARGES.get(actor);
        double travel = Math.min(charge.remaining, 1.75);
        var segment = CombatRay.clip(actor.serverLevel(), actor, charge.at, charge.at.add(charge.aim.scale(travel)));
        var contact = CombatRay.first(actor.serverLevel(), actor, charge.at, segment.end(), .55);
        Vec3 tip = contact == null ? segment.end() : contact.point();
        ElementalTechniqueCombat.line(actor, Phase.PRESSURE_FLIGHT, charge.at, tip, TINT);
        if (contact != null || segment.stopped() || charge.remaining <= travel) {
            CHARGES.remove(actor);
            if (tip.distanceToSqr(charge.at) > .001) burst(actor, tip.subtract(charge.aim.scale(.045)));
        } else {
            CHARGES.put(actor, new Pulse(tip, charge.aim, charge.remaining - travel));
        }
    }

    private static void burst(ServerPlayer actor, Vec3 at) {
        ElementalTechniqueCombat.cue(actor, Phase.PRESSURE_IMPACT, at, UP, (float) PRESSURE_RADIUS, TINT);
        for (var target : CombatRay.area(actor.serverLevel(), actor, at, PRESSURE_RADIUS)) {
            double distance = FinalChakraGeometry.sphericalDistance(at, target.getBoundingBox());
            float amount = (float) (18 - 2.25 * Math.min(distance, PRESSURE_RADIUS));
            if (damage(actor, target, target instanceof net.minecraft.world.entity.player.Player ? Math.min(11, amount) : amount, at)) {
                target.knockback(.42, at.x - target.getX(), at.z - target.getZ());
            }
        }
        FinalChakraEffects.sound(actor, new com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape(at, UP, (float) PRESSURE_RADIUS, TINT),
                SoundEvents.GENERIC_EXPLODE, .72f, 1.57f);
    }

    private static boolean damage(ServerPlayer actor, LivingEntity target, float amount, Vec3 source) {
        return target.hurt(NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.ELEMENTAL_WIND,
                actor, actor, source), amount);
    }

    private static void clear(ServerPlayer actor) {
        VOLLEYS.remove(actor);
        BLADES.remove(actor);
        CHARGES.remove(actor);
    }

    private record Pulse(Vec3 at, Vec3 aim, double remaining) {}
    private record Blade(ItemStack stack, int slot, long expires) {}
    private record Volley(List<Pulse> pulses, Map<UUID, Integer> touched) {}
}
