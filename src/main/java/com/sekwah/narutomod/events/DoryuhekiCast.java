package com.sekwah.narutomod.events;

import com.sekwah.narutomod.block.DoryuhekiBlockEntity;
import com.sekwah.narutomod.block.NarutoBlocks;
import com.sekwah.narutomod.util.DoryuhekiLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.ArrayList;

public final class DoryuhekiCast {
    private DoryuhekiCast() {
    }

    public static boolean reserve(ServerLevel level, Player player) {
        if (!player.onGround() || player.isSpectator()) {
            return false;
        }
        var columns = DoryuhekiLayout.columns(player.blockPosition(), player.getDirection());
        for (var column : columns) {
            if (!columnFits(level, player, column.base())) return false;
        }
        var placed = new ArrayList<Placed>(DoryuhekiLayout.WIDTH * DoryuhekiLayout.HEIGHT);
        long now = level.getGameTime();
        for (var column : columns) {
            for (int row = 0; row < DoryuhekiLayout.HEIGHT; row++) {
                var cell = new Cell(column.base().above(row), DoryuhekiLayout.riseAt(now, column, row),
                        DoryuhekiLayout.retractAt(now, column, row));
                if (!candidate(level, player, cell.pos()) || !place(level, player, cell, placed)) {
                    for (int i = placed.size() - 1; i >= 0; i--) placed.get(i).rollback(level);
                    return false;
                }
            }
        }
        for (var column : columns) announce(level, column.base());
        level.playSound(null, columns.get(0).base(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.8f, 0.78f);
        return true;
    }

    private static boolean columnFits(ServerLevel level, Player player, BlockPos base) {
        if (!level.hasChunkAt(base) || !DoryuhekiBlockEntity.supported(level, base)
                || level.getBlockState(base.below()).is(NarutoBlocks.DORYUHEKI.get())) {
            return false;
        }
        for (int row = 0; row < DoryuhekiLayout.HEIGHT; row++) {
            if (!candidate(level, player, base.above(row))) return false;
        }
        return true;
    }

    private static void announce(ServerLevel level, BlockPos base) {
        var soil = level.getBlockState(base.below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, soil),
                base.getX() + 0.5, base.getY() + 0.06, base.getZ() + 0.5, 9, 0.35, 0.02, 0.35, 0.02);
    }

    private static boolean candidate(ServerLevel level, Player player, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(player, pos) && level.isEmptyBlock(pos)
                && level.getEntitiesOfClass(LivingEntity.class, DoryuhekiLayout.bounds(pos, DoryuhekiLayout.SOLID),
                entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    private static boolean place(ServerLevel level, Player player, Cell cell, ArrayList<Placed> placed) {
        BlockPos pos = cell.pos();
        var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, NarutoBlocks.DORYUHEKI.get().defaultBlockState(), Block.UPDATE_ALL)) {
            return false;
        }
        if (!(level.getBlockEntity(pos) instanceof DoryuhekiBlockEntity segment)) {
            if (level.getBlockState(pos).is(NarutoBlocks.DORYUHEKI.get())) snapshot.restore(true, false);
            return false;
        }
        placed.add(new Placed(pos, snapshot, segment));
        if (ForgeEventFactory.onBlockPlace(player, snapshot, Direction.UP) || level.getBlockEntity(pos) != segment) return false;
        segment.plan(cell.riseAt(), cell.retractAt());
        return true;
    }

    private record Cell(BlockPos pos, long riseAt, long retractAt) {}

    private record Placed(BlockPos pos, BlockSnapshot snapshot, DoryuhekiBlockEntity segment) {
        void rollback(ServerLevel level) {
            if (level.getBlockEntity(this.pos) == this.segment) this.snapshot.restore(true, false);
        }
    }
}
