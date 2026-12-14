package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.abilities.jutsus.ElementalTechniqueAbility;
import com.sekwah.narutomod.abilities.utility.ElementalTechnique;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.damagetypes.NarutoDamageTypes;
import com.sekwah.narutomod.entity.projectile.KunaiEntity;
import com.sekwah.narutomod.entity.projectile.ShurikenEntity;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.util.CombatRay;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.HeroWeaponReach;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class ElementalTechniqueCombat {
    private static final Map<ServerPlayer, Preparation> PREPARATIONS = new WeakHashMap<>();
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int FIRE_TINT = 0xFF7D27;
    private static final double ASH_RADIUS = 2.4;

    private ElementalTechniqueCombat() {}

    public static boolean preparing(ServerPlayer actor) {
        return PREPARATIONS.containsKey(actor);
    }

    public static void begin(ServerPlayer actor, INinjaData data, ElementalTechniqueAbility ability, ElementalTechnique technique,
                             BiConsumer<ServerPlayer, INinjaData> verified) {
        if (!actor.isAlive() || preparing(actor)) return;
        var cast = new Cast(ability, technique, verified);
        switch (technique) {
            case DRAGON_FLAME_WIRE -> windupWire(actor, cast);
            case ASH_PILE_BURNING -> exhaleAsh(actor, cast);
            case PHOENIX_SCARLET_CLAW -> {
                if (launchScarlet(actor)) commit(actor, data, cast);
                else reject(actor, "jutsu.elemental.need_shuriken");
            }
            case WATER_PRISON -> {
                if (WaterTechniques.prison(actor)) commit(actor, data, cast);
            }
            case WATER_FORMATION_WALL -> {
                if (WaterTechniques.wall(actor)) commit(actor, data, cast);
            }
            case GREAT_WATERFALL -> {
                if (!data.isJutsuLearned("water_dragon")) {
                    reject(actor, "jutsu.elemental.need_water_dragon");
                } else if (actor.onGround()) {
                    cue(actor, Phase.WATERFALL_GATHER, actor.position().add(0, .3, 0), actor.getLookAngle(), 1, 0x57CEFF);
                    prepare(actor, cast, 8, ServerPlayer::onGround, WaterTechniques::waterfall);
                }
            }
            case VACUUM_SPHERE -> {
                WindTechniques.volley(actor);
                commit(actor, data, cast);
            }
            case VACUUM_BLADE -> {
                if (WindTechniques.coat(actor)) commit(actor, data, cast);
                else reject(actor, "jutsu.elemental.need_blade");
            }
            case PRESSURE_DAMAGE -> {
                cue(actor, Phase.PRESSURE_CHARGE, actor.getEyePosition(), actor.getLookAngle(), .84f, 0xD4EFE3);
                prepare(actor, cast, 12, owner -> true, WindTechniques::pressure);
            }
            case SWAMP_OF_UNDERWORLD -> {
                Vec3 at = EarthTechniques.targetFloor(actor, 9);
                if (at != null) {
                    cue(actor, Phase.SWAMP_GATHER, at, UP, 3, 0xB17B48);
                    prepare(actor, cast, 12, owner -> FinalChakraGeometry.clear(owner.serverLevel(), owner,
                            owner.getEyePosition(), at), owner -> EarthTechniques.swamp(owner, at));
                }
            }
            case MOVING_EARTH_CORE -> {
                if (EarthTechniques.platform(actor)) commit(actor, data, cast);
                else reject(actor, "jutsu.elemental.need_platform_space");
            }
            case LIGHT_WEIGHT_ROCK -> {
                if (EarthTechniques.lighten(actor)) commit(actor, data, cast);
            }
            case CHIDORI_SHARP_SPEAR -> {
                if (!data.isChidoriActive() || !data.isJutsuLearned("chidori")) {
                    reject(actor, "jutsu.elemental.need_chidori");
                } else {
                    data.setChidoriTicks(0);
                    LightningTechniques.spear(actor);
                    commit(actor, data, cast);
                }
            }
            case BLACK_PANTHER -> {
                if (LightningTechniques.panther(actor)) commit(actor, data, cast);
            }
            case LIGHTNING_TRANSMISSION -> {
                if (data.isJutsuLearned("shadow_clone") && LightningTechniques.link(actor)) commit(actor, data, cast);
                else reject(actor, "jutsu.elemental.need_clone");
            }
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer actor)) return;
        var preparation = PREPARATIONS.get(actor);
        if (preparation == null) return;
        if (!actor.isAlive() || actor.isSpectator() || MangekyoSignatureCombat.silenced(actor)
                || MangekyoSignatureCombat.locked(actor) || actor.position().distanceToSqr(preparation.origin) > 4) {
            PREPARATIONS.remove(actor);
            return;
        }
        if (actor.level().getGameTime() < preparation.end) return;
        PREPARATIONS.remove(actor);
        actor.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> {
            var cast = preparation.cast;
            if (data.isNinjaModeEnabled() && cast.ability.checkFreeHands(actor, data)
                    && cast.ability.checkElementRequirement(actor, data) && cast.ability.checkLearnedRequirement(actor, data)
                    && cast.ability.handleCost(actor, data, 0) && preparation.ready.test(actor)) {
                commit(actor, data, cast);
                preparation.effect.accept(actor);
            }
        });
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (!event.isCanceled() && event.getAmount() >= 2 && event.getEntity() instanceof ServerPlayer actor) {
            PREPARATIONS.remove(actor);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer actor) PREPARATIONS.remove(actor);
    }

    private static void windupWire(ServerPlayer actor, Cast cast) {
        Vec3 eye = actor.getEyePosition();
        Vec3 look = actor.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(14));
        var level = actor.serverLevel();
        var anchor = level.getEntitiesOfClass(KunaiEntity.class, new AABB(eye, end).inflate(.8),
                        kunai -> kunai.anchorsFlameWire(actor)).stream()
                .filter(kunai -> wireTip(actor, kunai) != null
                        && HeroWeaponReach.thrust(eye, end, kunai.getBoundingBox(), .65).isPresent())
                .min(Comparator.comparingDouble(kunai -> kunai.position().distanceToSqr(eye))).orElse(null);
        if (anchor == null) {
            reject(actor, "jutsu.elemental.need_kunai");
            return;
        }
        line(actor, Phase.FLAME_WIRE_HEAT, eye, wireTip(actor, anchor), FIRE_TINT);
        prepare(actor, cast, 8, owner -> wireTip(owner, anchor) != null, owner -> burnWire(owner, anchor));
    }

    private static Vec3 wireTip(ServerPlayer actor, KunaiEntity anchor) {
        var eye = actor.getEyePosition();
        var tip = anchor.position().add(anchor.position().vectorTo(eye).normalize().scale(.12));
        return anchor.anchorsFlameWire(actor) && eye.distanceToSqr(tip) <= 14 * 14
                && FinalChakraGeometry.clear(actor.serverLevel(), actor, eye, tip) ? tip : null;
    }

    private static void burnWire(ServerPlayer actor, KunaiEntity anchor) {
        Vec3 eye = actor.getEyePosition();
        Vec3 tip = wireTip(actor, anchor);
        if (tip == null) return;
        line(actor, Phase.FLAME_WIRE_BURN, eye, tip, FIRE_TINT);
        CombatRay.living(actor.serverLevel(), actor, eye, tip, .26, ignored -> true).stream().limit(2)
                .forEach(hit -> {
                    if (fire(actor, hit.entity(), 10, eye)) hit.entity().setSecondsOnFire(2);
                });
        MangekyoSignatureCombat.sound(actor, SoundEvents.FIRECHARGE_USE, .74f, 1.24f);
    }

    private static void exhaleAsh(ServerPlayer actor, Cast cast) {
        Vec3 eye = actor.getEyePosition();
        Vec3 aim = actor.getLookAngle().normalize();
        Vec3 at = CombatRay.clip(actor.serverLevel(), actor, eye, eye.add(aim.scale(6))).end().subtract(aim.scale(.18));
        if (at.distanceToSqr(eye) < 1.1) return;
        cue(actor, Phase.ASH_CLOUD, at, UP, (float) ASH_RADIUS, 0x777178);
        MangekyoSignatureCombat.sound(actor, SoundEvents.CAMPFIRE_CRACKLE, 1.2f, .73f);
        prepare(actor, cast, 16, owner -> FinalChakraGeometry.clear(owner.serverLevel(), owner, owner.getEyePosition(), at),
                owner -> detonateAsh(owner, at));
    }

    private static void detonateAsh(ServerPlayer actor, Vec3 at) {
        cue(actor, Phase.ASH_FLASH, at, UP, (float) ASH_RADIUS, FIRE_TINT);
        for (var target : CombatRay.area(actor.serverLevel(), actor, at, ASH_RADIUS)) fire(actor, target, 12, at);
        MangekyoSignatureCombat.sound(actor, SoundEvents.GENERIC_EXPLODE, .75f, 1.28f);
    }

    private static boolean launchScarlet(ServerPlayer actor) {
        Item ammo = NarutoItems.SHURIKEN.get();
        if (!actor.isCreative() && actor.getInventory().countItem(ammo) < 3) return false;
        Vec3 eye = actor.getEyePosition();
        Vec3 aim = actor.getLookAngle().normalize();
        Vec3 muzzle = eye.add(aim.scale(.65));
        if (CombatRay.clip(actor.serverLevel(), actor, eye, muzzle).stopped()) return false;
        var volley = new ShurikenEntity.ScarletVolley();
        for (int index = -1; index <= 1; index++) {
            Vec3 direction = CombatRay.fan(aim, actor.getYRot(), index * .12);
            var projectile = new ShurikenEntity(actor.level(), actor);
            projectile.setPos(muzzle);
            projectile.applyScarlet(volley);
            projectile.pickup = AbstractArrow.Pickup.DISALLOWED;
            projectile.setBaseDamage(2.08);
            projectile.shoot(direction.x, direction.y, direction.z, 2.35f, 0);
            if (!actor.serverLevel().addFreshEntity(projectile)) continue;
            if (!actor.isCreative()) takeShuriken(actor, ammo);
        }
        MangekyoSignatureCombat.sound(actor, SoundEvents.BLAZE_SHOOT, .79f, 1.32f);
        return true;
    }

    private static void takeShuriken(ServerPlayer actor, Item ammo) {
        var inventory = actor.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(ammo)) continue;
            stack.shrink(1);
            inventory.setChanged();
            return;
        }
    }

    private static void prepare(ServerPlayer actor, Cast cast, int ticks, Predicate<ServerPlayer> ready,
                                Consumer<ServerPlayer> effect) {
        PREPARATIONS.put(actor, new Preparation(cast, actor.level().getGameTime() + ticks, actor.position(), ready, effect));
    }

    private static void commit(ServerPlayer actor, INinjaData data, Cast cast) {
        data.useChakra(cast.technique.cost, 50);
        cast.verified.accept(actor, data);
    }

    private static boolean fire(ServerPlayer actor, LivingEntity target, float amount, Vec3 source) {
        return target.hurt(NarutoDamageTypes.getDamageSource(actor.level(), NarutoDamageTypes.FIREBALL, actor, actor, source), amount);
    }

    static void line(ServerPlayer actor, Phase phase, Vec3 from, Vec3 to, int tint) {
        var vector = to.subtract(from);
        cue(actor, phase, from, vector.normalize(), (float) vector.length(), tint);
    }

    static void cue(ServerPlayer actor, Phase phase, Vec3 at, Vec3 aim, float size, int tint) {
        FinalChakraEffects.emit(actor, phase, new Shape(at, aim, size, tint));
    }

    private static void reject(ServerPlayer actor, String key) {
        actor.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    private record Cast(ElementalTechniqueAbility ability, ElementalTechnique technique,
                        BiConsumer<ServerPlayer, INinjaData> verified) {}
    private record Preparation(Cast cast, long end, Vec3 origin, Predicate<ServerPlayer> ready, Consumer<ServerPlayer> effect) {}
}
