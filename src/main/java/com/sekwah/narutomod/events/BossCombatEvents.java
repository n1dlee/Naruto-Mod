package com.sekwah.narutomod.events;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class BossCombatEvents {
    private BossCombatEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onResolvedDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof MangekyoBossEntity boss
                && boss.handlePhaseDamage(event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }
}
