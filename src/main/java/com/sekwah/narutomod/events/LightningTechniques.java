package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.entity.ShadowCloneEntity;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class LightningTechniques {
    private static final int WHITE = 0xB0E7FF;
    private static final int VIOLET = 0xB592FF;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double RAIDEN_MIN_RANGE = 3;
    private static final double RAIDEN_MAX_RANGE = 13;
    private static final Map<ServerPlayer, Panther> PANTHERS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Link> LINKS = new WeakHashMap<>();

    private LightningTechniques() {}

    static void spear(ServerPlayer actor) {
        Vec3 start = actor.getEyePosition();
        Vec3 aim = actor.getLookAngle();
        Vec3 end = CombatRay.clip(actor.serverLevel(), actor, start, start.add(aim.scale(11))).end();
        var hit = CombatRay.first(actor.serverLevel(), actor, start, end, .32);
        ElementalTechniqueCombat.line(actor, Phase.CHIDORI_SPEAR, start, hit == null ? end : hit.point(), WHITE);
        if (hit != null) strike(actor, hit.entity(), 17, start);
        MangekyoSignatureCombat.sound(actor, SoundEvents.LIGHTNING_BOLT_IMPACT, .69f, 1.59f);
    }

    static boolean panther(ServerPlayer actor) {
        if (!actor.onGround()) return false;
        Vec3 at = WaterTechniques.ground(actor, actor.position());
        if (at == null) return false;
        Vec3 aim = CombatRay.flat(actor.getLookAngle());
        PANTHERS.put(actor, new Panther(at, aim, 0));
        MangekyoSignatureCombat.sound(actor, SoundEvents.LIGHTNING_BOLT_THUNDER, .57f, 1.31f);
        return true;
    }

    static boolean link(ServerPlayer actor) {
        Vec3 from = anchor(actor);
        var level = actor.serverLevel();
        var clone = level.getEntitiesOfClass(ShadowCloneEntity.class, actor.getBoundingBox().inflate(RAIDEN_MAX_RANGE),
                        shadow -> shadow.isAlive() && shadow.getType() == com.sekwah.narutomod.entity.NarutoEntities.SHADOW_CLONE.get()
                                && shadow.getOwnerUUID().filter(actor.getUUID()::equals).isPresent()
                                && validDistance(from, anchor(shadow)) && FinalChakraGeometry.clear(level, actor, from, anchor(shadow)))
                .stream().min(Comparator.comparingDouble(actor::distanceToSqr)).orElse(null);
        if (clone == null) return false;
        LINKS.put(actor, new Link(clone, level.getGameTime() + 40, new HashSet<>()));
        MangekyoSignatureCombat.sound(actor, SoundEvents.BEACON_POWER_SELECT, .78f, 1.6f);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        if (!actor.isAlive() || actor.isSpectator()) {
            clear(actor);
            return;
        }
        if (PANTHERS.containsKey(actor)) run(actor);
        if (LINKS.containsKey(actor)) transmit(actor);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor) clear(actor);
    }

    private static void run(ServerPlayer actor) {
        var panther = PANTHERS.get(actor);
        int next = panther.step + 1;
        Vec3 start = panther.floor.add(0, leapOffset(panther.step), 0);
        Vec3 probed = WaterTechniques.ground(actor, panther.floor.add(panther.aim.scale(1.33)));
        if (probed == null) {
            PANTHERS.remove(actor);
            impact(actor, start, null);
            return;
        }
        Vec3 to = probed.add(0, leapOffset(next), 0);
        var segment = CombatRay.clip(actor.serverLevel(), actor, start, to);
        var contact = CombatRay.first(actor.serverLevel(), actor, start, segment.end(), .61);
        Vec3 end = contact == null ? segment.end() : contact.point();
        Vec3 travel = end.subtract(start);
        FinalChakraEffects.emit(actor, Phase.PANTHER_RUN, new Shape(start, travel.normalize(), (float) travel.length(), VIOLET),
                actor.level().getGameTime(), 0);
        if (segment.stopped() || contact != null || next >= 12) {
            PANTHERS.remove(actor);
            impact(actor, end.subtract(panther.aim.scale(.05)), contact == null ? null : contact.entity());
        } else {
            PANTHERS.put(actor, new Panther(probed, panther.aim, next));
        }
    }

    private static double leapOffset(int step) {
        return .38 + .38 * Math.abs(Math.sin(step * Math.PI / 3.5));
    }

    private static void impact(ServerPlayer actor, Vec3 at, LivingEntity primary) {
        ElementalTechniqueCombat.cue(actor, Phase.PANTHER_IMPACT, at, UP, 3.2f, VIOLET);
        if (primary == null || !strike(actor, primary, 18, at)) return;
        primary.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 21, 1, false, false, false), actor);
        CombatRay.area(actor.serverLevel(), actor, at, 3.2).stream().filter(target -> target != primary)
                .limit(2).forEach(target -> {
                    if (strike(actor, target, 8, at)) {
                        ElementalTechniqueCombat.line(actor, Phase.CHIDORI_SPEAR, at, CombatRay.center(target), VIOLET);
                    }
                });
    }

    private static void transmit(ServerPlayer actor) {
        var link = LINKS.get(actor);
        Vec3 from = anchor(actor);
        Vec3 to = anchor(link.shadow);
        if (!link.shadow.isAlive() || link.shadow.level() != actor.level() || !validDistance(from, to)
                || actor.level().getGameTime() >= link.expiry || MangekyoSignatureCombat.locked(actor)
                || !FinalChakraGeometry.clear(actor.serverLevel(), actor, from, to)) {
            LINKS.remove(actor);
            ElementalTechniqueCombat.cue(actor, Phase.RAIDEN_BREAK, from, UP, .75f, WHITE);
            return;
        }
        if (actor.tickCount % 2 == 0) ElementalTechniqueCombat.line(actor, Phase.RAIDEN_LINK, from, to, WHITE);
        for (var hit : CombatRay.living(actor.serverLevel(), actor, from, to, .35, target -> target != link.shadow)) {
            if (link.struck.add(hit.entity().getUUID())) strike(actor, hit.entity(), 14, hit.point());
        }
    }

    private static boolean validDistance(Vec3 owner, Vec3 clone) {
        double distance = owner.distanceToSqr(clone);
        return distance >= RAIDEN_MIN_RANGE * RAIDEN_MIN_RANGE && distance <= RAIDEN_MAX_RANGE * RAIDEN_MAX_RANGE;
    }

    private static Vec3 anchor(LivingEntity actor) {
        return actor.position().add(0, actor.getBbHeight() * .49, 0);
    }

    private static boolean strike(ServerPlayer actor, LivingEntity target, float amount, Vec3 at) {
        float raw = target instanceof net.minecraft.world.entity.player.Player ? Math.min(13, amount) : amount;
        return target.hurt(NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.CHIDORI, actor, actor, at), raw);
    }

    private static void clear(ServerPlayer actor) {
        LINKS.remove(actor);
        PANTHERS.remove(actor);
    }

    private record Panther(Vec3 floor, Vec3 aim, int step) {}
    private record Link(ShadowCloneEntity shadow, long expiry, Set<UUID> struck) {}
}
