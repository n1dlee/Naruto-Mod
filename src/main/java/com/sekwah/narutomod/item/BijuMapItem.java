package com.sekwah.narutomod.item;

import com.sekwah.narutomod.entity.BossEncounterLedger;
import com.sekwah.narutomod.entity.BossSpawnProgression;
import com.sekwah.narutomod.util.BijuMapReading;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class BijuMapItem extends Item {
    private static final int LOOKUP_RADIUS = 768;

    public BijuMapItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack map = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            server.getCooldowns().addCooldown(this, 40);
            server.displayClientMessage(read(server), true);
        }
        return InteractionResultHolder.sidedSuccess(map, level.isClientSide);
    }

    private static Component read(ServerPlayer player) {
        int rank = BossSpawnProgression.rank(player);
        if (rank < BossSpawnProgression.FIRST_BEAST_RANK) {
            return Component.translatable("item.narutomod.biju_map.rank");
        }
        var here = player.blockPosition();
        return BossEncounterLedger.of(player.serverLevel()).closestRoamingBiju(here, rank, LOOKUP_RADIUS)
                .map(result -> {
                    var reading = BijuMapReading.from(here, result.position());
                    return Component.translatable("item.narutomod.biju_map.result", result.variant().getDisplayName(),
                            Component.translatable("item.narutomod.biju_map.direction." + reading.direction()),
                            Component.translatable("item.narutomod.biju_map.distance." + reading.distance()));
                }).orElseGet(() -> Component.translatable("item.narutomod.biju_map.empty"));
    }
}
