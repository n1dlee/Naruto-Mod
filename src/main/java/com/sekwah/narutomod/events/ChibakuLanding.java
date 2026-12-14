package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class ChibakuLanding {
    private static final Map<ServerPlayer, Lift> LIFTS = new WeakHashMap<>();

    private ChibakuLanding() {}

    public static void track(ServerPlayer player, double baseline, int duration) {
        long now = player.level().getGameTime();
        var lift = LIFTS.get(player);
        boolean continuing = lift != null && lift.until >= now;
        double start = continuing ? lift.baseline : baseline;
        double peak = Math.max(player.getY() + 2, continuing ? lift.peak : start);
        LIFTS.put(player, new Lift(start, peak, now + duration));
    }

    public static void sustainLift(ServerPlayer player) {
        var existing = player.getEffect(MobEffects.LEVITATION);
        if (existing == null || existing.getDuration() < 3) {
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 6, 0, false, false, false));
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var lift = LIFTS.remove(player);
        if (lift != null && player.level().getGameTime() <= lift.until) {
            event.setDistance((float) remainingDistance(event.getDistance(), lift.baseline, lift.peak));
        }
    }

    public static double remainingDistance(double distance, double baseline, double peak) {
        return Math.max(0, distance - Math.max(0, peak - baseline));
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LIFTS.remove(player);
    }

    private record Lift(double baseline, double peak, long until) {}
}
